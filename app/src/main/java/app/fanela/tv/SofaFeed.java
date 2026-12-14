package app.fanela.tv;

import android.content.Context;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.json.JSONArray;
import org.json.JSONObject;

/**
 * SofaScore as the gap filler: every official first-team match of a followed club (both sports) that no primary feed
 * lists, with its live state and result. The primary feeds (ESPN, the EuroLeague / EuroCup API, TheSportsDB) miss
 * whole competitions: ESPN has no Greek Cup at all, TheSportsDB no Greek basketball cup, and a postponed league game
 * simply drops off ESPN's list. Before this, such a game came only from the Sport24 TV guide (Guide.discover), which
 * lists airings, never results: the game went "pre", then "in progress", then vanished with no score (bug 1: the Greek
 * Cup's Olympiacos – Panathinaikos 3-0 of 2 Dec 2026).
 *
 * Per club and sport: SofaScore's team events (last/0 and next/0), cached on the TV (next every 4 h, last every 12 h,
 * both every 15 min around a game only this source completes). An event is added only when no primary feed lists the
 * same game (kick-off within 3 h, or the same opponent within 36 h); friendlies never (ESPN lists the ones it knows,
 * and SofaScore's are often closed-door or youth trial games with unconfirmed times). A SofaScore team that shares no
 * game with the primary feed is a wrong match of the name and is not used. The same events complete a primary game
 * its own feed never closed (TheSportsDB without a final score, a feed stuck before kick-off). Live: the event itself,
 * at most once a minute per game, as a live source of Engine.tick.
 */
final class SofaFeed {
    static final String API = "https://www.sofascore.com/api/v1/";
    static final long H = 3600000L, MIN = 60000L;
    static final long NEXT_TTL = 4 * H, LAST_TTL = 12 * H, NEAR_TTL = 15 * MIN;
    /** Two listings of one game: kick-off this close (any opponent), or this close with the same opponent. */
    static final long SAME_TIME = 3 * H, SAME_OPPONENT = 36 * H;

    private SofaFeed() { }

    static String sport(String team) { return "BC".equals(team) ? "Basketball" : "Football"; }

    static String file(String club, String team) { return "sofa_ev_" + club + "_" + team + ".json"; }

    // ---------- the club's pass ----------
    /**
     * The gap-filling result for one club: its "sofa" matches (every team it shows), and, in place, the primary
     * matches of this pass that SofaScore completes. ok false only when a team has neither a cached nor a fresh answer:
     * its stored SofaScore matches are then carried over unchanged.
     */
    static Sources.Result fetch(Context c, Teams.Club k, String sports, List<Sources.Result> primary, List<Match> cached) {
        Sources.Result r = new Sources.Result("sofa");
        r.ok = true;
        if (k.nba()) return r;  // ESPN's NBA schedule is complete (the NBA Cup included)
        long now = System.currentTimeMillis();
        for (String team : k.teams(sports)) {
            try {
                List<Match> prim = primaryOf(primary, cached, k.id, team);
                Cache cache = Cache.load(c, k.id, team);
                long id = cache.team > 0 ? cache.team : Sofa.teamId(c, k.name, sport(team));
                if (id == 0) continue;  // SofaScore has no such team: nothing to add, nothing kept
                if (id < 0) { keepStored(r, cached, k.id, team); continue; }
                if (id != cache.team) { cache = new Cache(); cache.team = id; }
                boolean near = near(cached, k.id, team, now);
                boolean changed = false;
                if (now - cache.nextAt >= (near ? NEAR_TTL : NEXT_TTL)) {
                    JSONArray a = events(API + "team/" + id + "/events/next/0");
                    if (a != null) { cache.next = trim(a); cache.nextAt = now; changed = true; }
                }
                if (now - cache.lastAt >= (near ? NEAR_TTL : LAST_TTL)) {
                    JSONArray a = events(API + "team/" + id + "/events/last/0");
                    if (a != null) { cache.last = trim(a); cache.lastAt = now; changed = true; }
                }
                if (changed) cache.save(c, k.id, team);
                if (cache.next == null && cache.last == null) { keepStored(r, cached, k.id, team); continue; }
                List<Match> all = parse(cache.events(), k, team, id, now);
                if (!anchored(all, prim)) continue;  // not this club's team (a namesake): never used
                complete(prim, all, now);
                List<Match> gaps = gaps(all, prim);
                crests(gaps, cached, prim);
                for (Match m : gaps) Where.guess(m);
                r.list.addAll(gaps);
            } catch (Exception e) {
                keepStored(r, cached, k.id, team);
            }
        }
        return r;
    }

    /** One list of team events; null when SofaScore did not answer (a 403 / 429 backs the host off: Net). */
    private static JSONArray events(String url) {
        try {
            JSONArray a = new JSONObject(Net.http(url)).optJSONArray("events");
            return a == null ? new JSONArray() : a;
        } catch (Exception e) {
            // a team with no coming or past events answers 404: an empty list, not a failure
            return e.getMessage() != null && e.getMessage().contains("HTTP 404") ? new JSONArray() : null;
        }
    }

    private static void keepStored(Sources.Result r, List<Match> cached, String club, String team) {
        r.ok = false;
        for (Match m : cached == null ? new ArrayList<Match>() : cached)
            if (club.equals(m.club) && team.equals(m.team) && "sofa".equals(m.source)) r.list.add(m.copy());
    }

    /**
     * The primary feeds' matches of this club and sport: this pass's answers, and the stored matches of a feed that
     * failed this time (they stay, Store.mergeInto). Never the guide (s24) or SofaScore itself.
     */
    static List<Match> primaryOf(List<Sources.Result> primary, List<Match> cached, String club, String team) {
        List<Match> out = new ArrayList<>();
        List<String> failed = new ArrayList<>();
        for (Sources.Result r : primary) {
            if ("sofa".equals(r.source)) continue;
            if (!r.ok) failed.add(r.source);
            for (Match m : r.list) if (club.equals(m.club) && team.equals(m.team)) out.add(m);
        }
        for (Match m : cached == null ? new ArrayList<Match>() : cached)
            if (club.equals(m.club) && team.equals(m.team) && failed.contains(m.source) && !has(out, m.key)) out.add(m);
        return out;
    }

    private static boolean has(List<Match> l, String key) {
        for (Match m : l) if (m.key.equals(key)) return true;
        return false;
    }

    /**
     * A game only SofaScore completes is close (kick-off within 30 min, or under way or awaiting its result for up to
     * 4 h after it): both lists are then asked for every 15 minutes, as the club's own refresh comes round.
     */
    static boolean near(List<Match> cached, String club, String team, long now) {
        for (Match m : cached == null ? new ArrayList<Match>() : cached) {
            if (!club.equals(m.club) || !team.equals(m.team)) continue;
            boolean weak = "sofa".equals(m.source) || "s24".equals(m.source) || "tsdb".equals(m.source);
            boolean done = "post".equals(m.state) && m.hasScore() || "off".equals(m.state);
            if (weak && !done && m.start > now - 4 * H && m.start < now + 30 * MIN) return true;
        }
        return false;
    }

    // ---------- parsing (pure) ----------
    /** The events of both lists by id; for one in both, the entry that is further on (a stale "next" says not started). */
    static List<Match> parse(JSONArray events, Teams.Club k, String team, long teamId, long now) {
        Map<Long, Match> out = new LinkedHashMap<>();
        for (int i = 0; events != null && i < events.length(); i++) {
            try {
                Match m = event(events.getJSONObject(i), k, team, teamId, now);
                if (m == null) continue;
                long id = events.getJSONObject(i).optLong("id");
                Match old = out.get(id);
                if (old == null || rank(m) >= rank(old)) out.put(id, m);
            } catch (Exception ignored) { }
        }
        return new ArrayList<>(out.values());
    }

    static int rank(Match m) {
        if ("post".equals(m.state)) return 3;
        if ("off".equals(m.state)) return 2;
        if ("in".equals(m.state)) return 1;
        return 0;
    }

    /**
     * True for a friendly (pre-season or mid-season) or a pre-season tournament ("ABA Liga Preseason"): never added
     * from here.
     */
    static boolean friendly(JSONObject e) {
        JSONObject t = e.optJSONObject("tournament");
        if (t == null) return false;
        JSONObject ut = t.optJSONObject("uniqueTournament");
        String n = (t.optString("name") + " " + (ut == null ? "" : ut.optString("name"))).toLowerCase(Locale.ROOT);
        return n.contains("friendl") || n.contains("preseason") || n.contains("pre-season") || n.contains("pre season");
    }

    /** One SofaScore event as the followed club's match; null for a friendly or an event without this team. */
    static Match event(JSONObject e, Teams.Club k, String team, long teamId, long now) {
        JSONObject ht = e.optJSONObject("homeTeam"), at = e.optJSONObject("awayTeam");
        if (ht == null || at == null || friendly(e)) return null;
        boolean home = ht.optLong("id") == teamId;
        if (!home && at.optLong("id") != teamId) return null;
        long start = e.optLong("startTimestamp") * 1000L;
        if (start <= 0) return null;
        Match m = new Match();
        m.club = k.id; m.team = team; m.source = "sofa";
        m.key = k.id + "|sofa:" + e.optLong("id");
        m.start = start;
        m.clubIsHome = home;
        JSONObject opp = home ? at : ht;
        m.home = home ? k.name : name(ht);  // the followed side by its own name, as every feed's match shows it
        m.away = home ? name(at) : k.name;
        m.homeCrest = Sofa.crestUrl(ht.optLong("id"));
        m.awayCrest = Sofa.crestUrl(at.optLong("id"));
        if (opp.optLong("id") <= 0) { if (home) m.awayCrest = null; else m.homeCrest = null; }
        m.comp = comp(e, team);
        m.league = "BC".equals(team) ? ("gbl.cup".equals(m.comp) ? "gbl" : m.comp) : m.comp;
        status(m, e, now);
        return m;
    }

    /**
     * The name the app knows: SofaScore's short name ("Panathinaikos"), else its full one ("Stade Rennais") when only
     * that one has a Greek form, else the short one as it is.
     */
    static String name(JSONObject t) {
        String full = t.optString("name").trim(), sn = t.optString("shortName").trim();
        if (sn.isEmpty()) sn = full;
        for (String n : new String[]{sn, full}) if (!n.isEmpty() && !I18n.grName(n).equals(n)) return n;
        return sn;
    }

    /** State, score and detail from the event's status (codes as SofaScore gives them for football and basketball). */
    static void status(Match m, JSONObject e, long now) {
        JSONObject st = e.optJSONObject("status");
        int code = st == null ? 0 : st.optInt("code");
        String type = st == null ? "" : st.optString("type");
        String hs = score(e.optJSONObject("homeScore")), as = score(e.optJSONObject("awayScore"));
        m.detail = "";
        switch (type) {
            case "finished":
                m.state = "post";
                m.detail = code == 110 ? "FT_AET" : code == 120 ? "FT_PEN" : "FT";
                break;
            case "inprogress":
                m.state = "in";
                m.detail = liveDetail(m.team, code, e.optJSONObject("time"), now);
                m.seenLiveAt = now;
                break;
            case "postponed":
                m.state = "off"; m.detail = "POSTPONED"; break;
            case "canceled": case "cancelled":
                m.state = "off"; m.detail = "CANCELLED"; break;
            case "interrupted": case "suspended":
                m.state = "in"; m.detail = "SUSPENDED"; break;
            case "abandoned": case "removed": case "walkover": case "retired":
                m.state = "off"; m.detail = "ABANDONED"; break;
            default:
                m.state = "pre";
                if (code == 60) { m.state = "off"; m.detail = "POSTPONED"; }
                else if (code == 70) { m.state = "off"; m.detail = "CANCELLED"; }
                break;
        }
        boolean scored = "post".equals(m.state) || "in".equals(m.state) || "ABANDONED".equals(m.detail);
        if (scored && hs != null && as != null) { m.hs = hs; m.as = as; }
        String hp = pens(e.optJSONObject("homeScore")), ap = pens(e.optJSONObject("awayScore"));
        if ("post".equals(m.state) && hp != null && ap != null) m.pens = hp + "–" + ap;
        if ("post".equals(m.state) && m.hasScore()) {
            int w = e.optInt("winnerCode");  // 1 home, 2 away, 3 draw: penalties included
            m.clubWon = w == 1 ? (m.clubIsHome ? 1 : -1) : w == 2 ? (m.clubIsHome ? -1 : 1) : w == 3 ? 0
                : Integer.compare(Match.toInt(m.clubScore()), Match.toInt(m.oppScore()));
        }
    }

    private static String score(JSONObject s) {
        if (s == null || !s.has("current")) return null;
        Object v = s.opt("current");
        if (v == null || v == JSONObject.NULL) return null;
        try { return String.valueOf((int) Double.parseDouble(v.toString())); } catch (Exception x) { return null; }
    }

    private static String pens(JSONObject s) {
        if (s == null || !s.has("penalties") || s.isNull("penalties")) return null;
        return String.valueOf(s.optInt("penalties"));
    }

    /**
     * The phase of a game in play: football the minute (from the period's start) or the break; basketball the quarter.
     * Codes: 6/7 halves, 41/42 extra-time halves, 31 half-time, 32 waiting for extra time, 33 extra-time break,
     * 34 waiting for penalties, 50 penalties; 13-16 quarters, 30 a break, 40 overtime.
     */
    static String liveDetail(String team, int code, JSONObject time, long now) {
        if ("BC".equals(team)) {
            if (code >= 13 && code <= 16) return "Q" + (code - 12);
            if (code == 40) return "OT";
            if (code == 31) return "HT";
            if (code == 30) return "BREAK";
            return "IN_PROGRESS";
        }
        switch (code) {
            case 31: return "HT";
            case 32: return "END_90";
            case 33: return "ET_HT";
            case 34: case 50: return "SHOOTOUT";
            default: break;
        }
        long from = time == null ? 0 : time.optLong("currentPeriodStartTimestamp");
        if (from <= 0 || (code != 6 && code != 7 && code != 41 && code != 42)) return "IN_PROGRESS";
        int base = code == 6 ? 0 : code == 7 ? 45 : code == 41 ? 90 : 105, len = code >= 41 ? 15 : 45;
        long played = Math.max(0, now / 1000L - from) / 60L;
        int minute = (int) Math.min(played + 1, len);
        return played + 1 > len ? (base + len) + "'+" + (played + 1 - len) + "'" : (base + minute) + "'";
    }

    /**
     * The competition: the app's own code where it has a label (the Greek Cup is gre.cup and gbl.cup, the European cups
     * ESPN's slugs), else SofaScore's own name, never a slug.
     */
    static String comp(JSONObject e, String team) {
        JSONObject t = e.optJSONObject("tournament");
        if (t == null) return "";
        JSONObject ut = t.optJSONObject("uniqueTournament"), cat = t.optJSONObject("category");
        String name = (ut != null ? ut.optString("name") : t.optString("name")).trim();
        String round = t.optString("name").toLowerCase(Locale.ROOT);
        String n = name.toLowerCase(Locale.ROOT);
        String cc = cat == null ? "" : cat.optString("alpha2", cat.optJSONObject("country") == null ? "" : cat.optJSONObject("country").optString("alpha2"));
        boolean gr = "GR".equals(cc) || n.contains("greek") || n.contains("greece");
        boolean cup = n.contains("cup") || n.contains("copa") || n.contains("coppa") || n.contains("pokal") || n.contains("coupe")
            || n.contains("taça") || n.contains("taca") || n.contains("beker") || n.contains("kupa") || n.contains("kypello");
        boolean qual = round.contains("qualification") || round.contains("qualifying");
        if ("BC".equals(team)) {
            // the EuroLeague's own pre-season SuperCup is another competition: its own name, never "EuroLeague"
            boolean superCup = n.contains("supercup") || n.contains("super cup");
            if (n.contains("euroleague") && !superCup) return "euroleague";
            if (n.contains("eurocup") && !superCup) return "eurocup";
            if ((n.contains("euroleague") || n.contains("eurocup")) && superCup) return name;
            if (gr && cup) return n.contains("super") ? "gbl.super_cup" : "gbl.cup";
            if (cup && !gr) return name;  // a foreign cup keeps its own name, never mistaken for a league
            return Sources.bcComp(name);
        }
        if (n.contains("uefa champions league")) return qual ? "uefa.champions_qual" : "uefa.champions";
        if (n.contains("uefa europa league")) return qual ? "uefa.europa_qual" : "uefa.europa";
        if (n.contains("conference league")) return qual ? "uefa.europa.conf_qual" : "uefa.europa.conf";
        if (n.contains("uefa super cup")) return "uefa.super_cup";
        if (gr && n.contains("super cup")) return "gre.super_cup";
        if (gr && cup) return "gre.cup";
        if (gr && n.contains("super league") && !n.contains("2")) return "gre.1";
        if (n.contains("fa cup") && !n.contains("women")) return "eng.fa";
        if (n.contains("efl cup") || n.contains("carabao") || n.equals("league cup")) return "eng.league_cup";
        if (n.contains("copa del rey")) return "esp.copa_del_rey";
        if (n.contains("coppa italia")) return "ita.coppa_italia";
        if (n.contains("dfb pokal") || n.contains("dfb-pokal")) return "ger.dfb_pokal";
        if (n.contains("coupe de france")) return "fra.coupe_de_france";
        if (n.contains("taça de portugal") || n.contains("taca de portugal")) return "por.taca.portugal";
        if (n.contains("knvb")) return "ned.cup";
        if (n.contains("us open cup")) return "usa.open";
        return name;
    }

    // ---------- against the primary feeds (pure) ----------
    /** The same game in two listings: kick-off within 3 h, or the same opponent within 36 h (a TBA time, a new date). */
    static boolean same(Match a, Match b) {
        if (!a.team.equals(b.team)) return false;
        long d = Math.abs(a.start - b.start);
        if (d < SAME_TIME && !a.tbd && !b.tbd) return true;
        if ((a.tbd || b.tbd) && Store.sameAthensDay(a.start, b.start)) return true;
        return d < SAME_OPPONENT && sameSide(a.opponentRaw(), b.opponentRaw());
    }

    private static final java.util.Set<String> GENERIC = new java.util.HashSet<>(java.util.Arrays.asList(
        "CLUB", "CITY", "UNITED", "REAL", "SPORTING", "ATHLETIC", "ATLETICO", "FOOTBALL", "BASKETBALL", "BASKET", "ATHENS",
        "SPORT", "SPORTS", "OLYMPIQUE", "RACING", "UNION", "DYNAMO", "DINAMO", "ROYAL", "SAINT"));

    /** Two names of one club ("Panathinaikos FC" / "Panathinaikos", "POT Iraklis" / "Iraklis"). */
    static boolean sameSide(String a, String b) {
        if (a == null || b == null) return false;
        String ga = Cards.key(I18n.grName(a)).trim(), gb = Cards.key(I18n.grName(b)).trim();
        if (!ga.isEmpty() && ga.equals(gb)) return true;
        String[] wa = Cards.key(I18n.enName(a)).split("[^A-Z0-9\\u0370-\\u03FF]+"), wb = Cards.key(I18n.enName(b)).split("[^A-Z0-9\\u0370-\\u03FF]+");
        for (String x : wa) {
            if (x.length() < 4 || GENERIC.contains(x)) continue;
            for (String y : wb) {
                if (y.length() < 4 || GENERIC.contains(y)) continue;
                if (x.equals(y) || (x.length() >= 5 && y.length() >= 5 && (x.startsWith(y.substring(0, 5)) || y.startsWith(x.substring(0, 5)))))
                    return true;
            }
        }
        return false;
    }

    /**
     * The SofaScore team is the club's: of the primary feed's games in the span SofaScore covers, at least half are
     * SofaScore games too (the real team shares all but the odd friendly; a namesake shares a chance kick-off time at
     * most). Nothing to compare: accepted (the name search matched).
     */
    static boolean anchored(List<Match> sofa, List<Match> primary) {
        if (sofa.isEmpty()) return true;
        long lo = Long.MAX_VALUE, hi = Long.MIN_VALUE;
        for (Match s : sofa) { lo = Math.min(lo, s.start); hi = Math.max(hi, s.start); }
        int inSpan = 0, shared = 0;
        for (Match p : primary) {
            if (p.start < lo - 86400000L || p.start > hi + 86400000L) continue;
            inSpan++;
            for (Match s : sofa) if (same(p, s)) { shared++; break; }
        }
        return inSpan == 0 || shared * 2 >= inSpan;
    }

    /**
     * A game SofaScore lists as put off (postponed, cancelled) that the primary feed already lists at its new date: the
     * same opponent, the same side (home / away) and the same competition, within two months.
     */
    static boolean movedTo(Match off, Match p) {
        if (!"off".equals(off.state) || !off.team.equals(p.team) || off.clubIsHome != p.clubIsHome) return false;
        if (Math.abs(off.start - p.start) > 60L * 86400000L || off.comp == null || !off.comp.equals(p.comp)) return false;
        return sameSide(off.opponentRaw(), p.opponentRaw());
    }

    /**
     * SofaScore's games that no primary feed lists, from the primary feed's season on: its list starts with the season
     * (ESPN's results go back to the summer), and SofaScore's last 30 games may reach into the season before. TheSportsDB
     * alone (one last and one next game) or no primary game at all says nothing of the season's start: then the season
     * starts on 1 July, so a Basket League club's October games stay and last season's play-offs do not come back.
     */
    static List<Match> gaps(List<Match> sofa, List<Match> primary) {
        List<Match> out = new ArrayList<>();
        long first = Long.MAX_VALUE, last = Long.MIN_VALUE;
        boolean season = false;  // a feed that lists the whole season
        for (Match p : primary) { first = Math.min(first, p.start); season |= !"tsdb".equals(p.source); }
        for (Match s : sofa) last = Math.max(last, s.start);
        long from = first == Long.MAX_VALUE ? Long.MIN_VALUE : first - 7 * 86400000L;
        if (!season) from = seasonStart(first != Long.MAX_VALUE ? first : last);
        for (Match s : sofa) {
            if (s.start < from) continue;
            boolean listed = false;
            for (Match p : primary) if (same(p, s) || movedTo(s, p)) { listed = true; break; }
            if (!listed) out.add(s);
        }
        return out;
    }

    /** 1 July (UTC) of the season that t falls in: football's and basketball's seasons start in the summer. */
    static long seasonStart(long t) {
        if (t == Long.MIN_VALUE || t == Long.MAX_VALUE) return Long.MIN_VALUE;
        java.util.Calendar c = java.util.Calendar.getInstance(java.util.TimeZone.getTimeZone("UTC"), Locale.ROOT);
        c.setTimeInMillis(t);
        int year = c.get(java.util.Calendar.YEAR) - (c.get(java.util.Calendar.MONTH) < java.util.Calendar.JULY ? 1 : 0);
        c.clear();
        c.set(year, java.util.Calendar.JULY, 1, 0, 0, 0);
        return c.getTimeInMillis();
    }

    /**
     * A primary game its feed never completes, completed from SofaScore's listing of it: TheSportsDB's (a midnight
     * placeholder time, a score that never comes) at once, any other feed's once it is 6 h past kick-off and still
     * not over. Only ever forward (a result, a postponement), never back.
     */
    static void complete(List<Match> primary, List<Match> sofa, long now) {
        for (Match p : primary) {
            boolean weak = "tsdb".equals(p.source);
            boolean stuck = ("pre".equals(p.state) || "in".equals(p.state)) && now >= p.start + 6 * H;
            if (!weak && !stuck) continue;
            if ("post".equals(p.state) && p.hasScore()) continue;
            Match s = null;
            for (Match x : sofa) if (same(p, x) && (s == null || Math.abs(x.start - p.start) < Math.abs(s.start - p.start))) s = x;
            if (s == null) continue;
            if (weak && p.tbd && !s.tbd && "pre".equals(p.state)) { p.start = s.start; p.tbd = false; }
            boolean forward = rank(s) > rank(p) || ("in".equals(s.state) && "in".equals(p.state) && weak);
            if (!forward || ("off".equals(s.state) && !weak)) continue;
            p.state = s.state; p.detail = s.detail; p.hs = s.hs; p.as = s.as; p.pens = s.pens; p.seenLiveAt = s.seenLiveAt;
            if (p.clubIsHome != s.clubIsHome && s.hasScore()) { p.hs = s.as; p.as = s.hs; }  // the feeds disagree on who is home: keep ours
            p.clubWon = s.clubWon;
            if (!s.tbd) { p.start = s.start; p.tbd = false; }
        }
    }

    /** The crests the app already shows for these teams (ESPN's, the EuroLeague's), SofaScore's only where none is known. */
    static void crests(List<Match> gaps, List<Match> cached, List<Match> primary) {
        Map<String, String> known = new HashMap<>();
        List<Match> all = new ArrayList<>(primary);
        if (cached != null) all.addAll(cached);
        for (Match m : all) {
            if ("sofa".equals(m.source)) continue;
            if (m.homeCrest != null && !m.homeCrest.isEmpty()) known.put(m.team + Cards.key(I18n.grName(m.home)), m.homeCrest);
            if (m.awayCrest != null && !m.awayCrest.isEmpty()) known.put(m.team + Cards.key(I18n.grName(m.away)), m.awayCrest);
        }
        for (Match m : gaps) {
            String h = known.get(m.team + Cards.key(I18n.grName(m.home))), a = known.get(m.team + Cards.key(I18n.grName(m.away)));
            if (h != null) m.homeCrest = h;
            if (a != null) m.awayCrest = a;
        }
    }

    // ---------- live ----------
    private static final Map<String, Long> asked = new HashMap<>();

    /** Live state of a SofaScore game (Engine.tick): the event itself, at most once a minute per game. null: no answer. */
    static Match live(Match m) {
        String id = m.key.substring(m.key.indexOf("sofa:") + 5);
        long now = System.currentTimeMillis();
        synchronized (asked) {
            Long at = asked.get(id);
            if (at != null && now - at < MIN) return null;
            asked.put(id, now);
        }
        try {
            return asMatch(m, liveEvent(id), now);
        } catch (Exception e) {
            return null;
        }
    }

    /** The event itself, fresh (no cache, no throttle: the second-half watcher keeps its own rhythm). */
    static JSONObject liveEvent(String id) throws Exception {
        return new JSONObject(Net.httpLive(API + "event/" + id)).getJSONObject("event");
    }

    /** A live event as m's update: its state and score, m's names, crests and competition. null: not this club's game. */
    static Match asMatch(Match m, JSONObject e, long now) {
        Teams.Club k = new Teams.Club();
        k.id = m.club; k.name = m.clubIsHome ? m.home : m.away;
        JSONObject mine = e.optJSONObject(m.clubIsHome ? "homeTeam" : "awayTeam");
        Match n = event(e, k, m.team, mine == null ? 0 : mine.optLong("id"), now);
        if (n == null) return null;
        n.homeCrest = m.homeCrest; n.awayCrest = m.awayCrest; n.home = m.home; n.away = m.away; n.comp = m.comp; n.league = m.league;
        return n;
    }

    /**
     * The SofaScore event of a followed game that came from another feed (ESPN, EuroLeague, TheSportsDB, a guide): the
     * club's cached SofaScore list, the event that kicks off within 30 minutes of it. 0: none.
     */
    static long eventNear(Context c, Match m) {
        if (m.key.contains("|sofa:")) {
            try { return Long.parseLong(m.key.substring(m.key.indexOf("sofa:") + 5)); } catch (NumberFormatException e) { return 0; }
        }
        JSONArray a = Cache.load(c, m.club, m.team).events();
        long best = 0, gap = 30 * MIN + 1;
        for (int i = 0; i < a.length(); i++) {
            JSONObject e = a.optJSONObject(i);
            if (e == null) continue;
            long d = Math.abs(e.optLong("startTimestamp") * 1000L - m.start);
            if (d < gap) { gap = d; best = e.optLong("id"); }
        }
        return best;
    }

    // ---------- the cache ----------
    /** A club's two lists for one sport, trimmed to what parse() reads, with when each was fetched. */
    static final class Cache {
        long team, nextAt, lastAt;
        JSONArray next, last;

        JSONArray events() {
            JSONArray a = new JSONArray();
            for (JSONArray l : new JSONArray[]{last, next}) for (int i = 0; l != null && i < l.length(); i++) a.put(l.opt(i));
            return a;
        }

        static Cache load(Context c, String club, String team) {
            Cache k = new Cache();
            try {
                File f = new File(c.getFilesDir(), file(club, team));
                if (!f.exists()) return k;
                JSONObject o = new JSONObject(new String(java.nio.file.Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8));
                k.team = o.optLong("team"); k.nextAt = o.optLong("nextAt"); k.lastAt = o.optLong("lastAt");
                k.next = o.optJSONArray("next"); k.last = o.optJSONArray("last");
            } catch (Exception ignored) { }
            return k;
        }

        void save(Context c, String club, String team) {
            try {
                JSONObject o = new JSONObject().put("team", this.team).put("nextAt", nextAt).put("lastAt", lastAt);
                if (next != null) o.put("next", next);
                if (last != null) o.put("last", last);
                Store.writeAtomic(new File(c.getFilesDir(), file(club, team)), o.toString());
            } catch (Exception ignored) { }
        }
    }

    /** The cached "next" list of a club's team when it is fresher than maxAge (Sofa.airings reads it instead of asking again). */
    static JSONArray cachedNext(Context c, String club, String team, long teamId, long maxAge) {
        Cache k = Cache.load(c, club, team);
        return k.team == teamId && k.next != null && System.currentTimeMillis() - k.nextAt < maxAge ? k.next : null;
    }

    private static final String[] KEEP = {"id", "startTimestamp", "status", "homeScore", "awayScore", "winnerCode", "time"};

    /** Only the fields parse() and Sofa.airings read (a raw list is about 140 KB; trimmed, a tenth of that). */
    static JSONArray trim(JSONArray events) {
        JSONArray out = new JSONArray();
        for (int i = 0; i < events.length(); i++) {
            try {
                JSONObject e = events.getJSONObject(i), o = new JSONObject();
                for (String key : KEEP) if (e.has(key)) o.put(key, e.get(key));
                for (String side : new String[]{"homeTeam", "awayTeam"}) {
                    JSONObject t = e.optJSONObject(side);
                    if (t != null) o.put(side, new JSONObject().put("id", t.optLong("id")).put("name", t.optString("name"))
                        .put("shortName", t.optString("shortName")));
                }
                JSONObject t = e.optJSONObject("tournament");
                if (t != null) {
                    JSONObject to = new JSONObject().put("name", t.optString("name"));
                    JSONObject ut = t.optJSONObject("uniqueTournament"), cat = t.optJSONObject("category");
                    if (ut != null) to.put("uniqueTournament", new JSONObject().put("id", ut.optLong("id")).put("name", ut.optString("name")));
                    if (cat != null) to.put("category", new JSONObject().put("name", cat.optString("name")).put("alpha2", cat.optString("alpha2",
                        cat.optJSONObject("country") == null ? "" : cat.optJSONObject("country").optString("alpha2"))));
                    o.put("tournament", to);
                }
                out.put(o);
            } catch (Exception ignored) { }
        }
        return out;
    }
}
