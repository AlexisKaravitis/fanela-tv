package app.fanela.tv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.content.SharedPreferences;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Test;

/**
 * Bug 1: the Greek Cup's Olympiacos – Panathinaikos (3-0, 2 Dec 2026) never showed. ESPN, the football feed, has no
 * Greek Cup; the game came only from the Sport24 guide, which has no results, so after kick-off it went "in progress",
 * then "post" with no score, and every list of results skipped it. SofaScore fills the gaps: every official game no
 * primary feed lists, with its result. Samples (3 Dec 2026): SofaScore team 3245 (Olympiacos FC) and 3501 (Olympiacos
 * BC) last/next events and event 16924711, ESPN's schedule of club 435 (results and fixtures), Sport24 on 2 Dec.
 */
public class SofaFeedTest {
    static final long H = 3600000L;
    /** 3 Dec 2026 08:00 Athens, when the samples were taken. */
    static final long NOW = 1796277600000L;
    static final long CUP = 16924711L, PARIS_OFF = 16670698L;

    @After public void english() { I18n.use("en"); Where.use("GR"); }

    static String res(String name) throws Exception {
        File f = new File("src/test/resources/sofa/" + name);
        if (!f.exists()) f = new File("app/src/test/resources/sofa/" + name);
        return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
    }

    static Teams.Club olympiacos() {
        Teams.Club k = new Teams.Club();
        k.id = "435"; k.name = "Olympiacos"; k.gr = "Ολυμπιακός"; k.hasBasket = true; k.bcComp = "E"; k.bcCode = "OLY";
        return k;
    }

    static JSONArray events(String... files) throws Exception {
        JSONArray out = new JSONArray();
        for (String f : files) {
            JSONArray a = new JSONObject(res(f)).getJSONArray("events");
            for (int i = 0; i < a.length(); i++) out.put(a.get(i));
        }
        return out;
    }

    static List<Match> sofa(String team, long teamId, String... files) throws Exception {
        return SofaFeed.parse(events(files), olympiacos(), team, teamId, NOW);
    }

    static List<Match> football() throws Exception { return sofa("FC", 3245, "sofa_fc_last.json", "sofa_fc_next.json"); }

    /** ESPN's schedule of Olympiacos as Sources.espn parses it (results and fixtures). */
    static List<Match> espn() throws Exception {
        List<Match> out = new ArrayList<>();
        for (String f : new String[]{"espn_435_all.json", "espn_435_fixtures.json"}) {
            JSONArray ev = new JSONObject(res(f)).getJSONArray("events");
            for (int i = 0; i < ev.length(); i++) {
                Match m = Sources.espn(ev.getJSONObject(i), "all", "435");
                if (m != null) out.add(m);
            }
        }
        return out;
    }

    static Match byKey(List<Match> l, String key) {
        for (Match m : l) if (m.key.equals(key)) return m;
        return null;
    }

    static Set<String> keys(List<Match> l) {
        Set<String> s = new HashSet<>();
        for (Match m : l) s.add(m.key);
        return s;
    }

    // ---------- parsing ----------
    @Test public void theCupGameIsAResultWithItsScoreCompetitionAndCrests() throws Exception {
        Match m = byKey(football(), "435|sofa:" + CUP);
        assertNotNull(m);
        assertEquals("sofa", m.source);
        assertEquals("FC", m.team);
        assertEquals("post", m.state);
        assertEquals("FT", m.detail);
        assertEquals("3", m.hs);
        assertEquals("0", m.as);
        assertTrue(m.clubIsHome);
        assertEquals(1, m.clubWon);
        assertEquals("Olympiacos", m.home);
        assertEquals("Panathinaikos", m.away);
        assertEquals("gre.cup", m.comp);
        assertEquals(1796230800000L, m.start);  // 2 Dec 2026 19:00 Athens
        assertEquals("https://img.sofascore.com/api/v1/team/3245/image", m.homeCrest);
        assertEquals("https://img.sofascore.com/api/v1/team/3248/image", m.awayCrest);
        I18n.use("el");
        assertEquals("Κύπελλο Ελλάδας", I18n.comp(m.comp));
        assertEquals("Ολυμπιακός 3–0 Παναθηναϊκός", m.scoreLine());
        I18n.use("en");
        assertEquals("Greek Cup", I18n.comp(m.comp));
    }

    @Test public void theEventEndpointGivesTheSameGame() throws Exception {
        JSONObject e = new JSONObject(res("sofa_event_16924711.json")).getJSONObject("event");
        Match m = SofaFeed.event(e, olympiacos(), "FC", 3245, NOW);
        assertEquals(byKey(football(), "435|sofa:" + CUP).signature(), m.signature());
    }

    @Test public void friendliesAreNeverAdded() throws Exception {
        JSONArray all = events("sofa_fc_last.json", "sofa_fc_next.json");
        int friendlies = 0;
        for (int i = 0; i < all.length(); i++) if (SofaFeed.friendly(all.getJSONObject(i))) friendlies++;
        assertEquals(6, friendlies);  // Club Friendly Games, July 2026
        assertEquals(all.length() - friendlies, football().size());
        for (Match m : football()) assertFalse(m.comp, m.comp.toLowerCase().contains("friendl"));
    }

    @Test public void thePostponedDerbyIsOff() throws Exception {
        Match m = byKey(football(), "435|sofa:16559989");  // Olympiacos – AEK, 5 Dec, postponed
        assertEquals("off", m.state);
        assertEquals("POSTPONED", m.detail);
        assertNull(m.hs);
        assertEquals("gre.1", m.comp);
        assertEquals("AEK", m.away);
        assertEquals("ΑΕΚ", I18n.grName(m.away));
        // ESPN lists the return game (AEK – Olympiacos, March) only: the postponed derby is still added
        assertNotNull(byKey(SofaFeed.gaps(football(), espn()), m.key));
    }

    @Test public void comingGamesAreUpcomingWithTheirCompetitions() throws Exception {
        Match celje = byKey(football(), "435|sofa:16945525");
        assertEquals("pre", celje.state);
        assertEquals("uefa.europa", celje.comp);
        assertFalse(celje.clubIsHome);
        assertEquals("NK Celje", celje.home);
        Match nec = byKey(football(), "435|sofa:16578110");  // the Champions League qualifier lost after extra time
        assertEquals("uefa.champions_qual", nec.comp);
        assertEquals("FT_AET", nec.detail);
        assertEquals(-1, nec.clubWon);
    }

    @Test public void aTrimmedCacheReadsBackTheSameMatches() throws Exception {
        JSONArray raw = events("sofa_fc_last.json", "sofa_fc_next.json", "sofa_bc_last.json");
        JSONArray trimmed = new JSONArray(SofaFeed.trim(raw).toString());
        assertTrue(trimmed.toString().length() * 5 < raw.toString().length());
        for (String team : new String[]{"FC", "BC"}) {
            long id = "FC".equals(team) ? 3245 : 3501;
            List<Match> a = SofaFeed.parse(raw, olympiacos(), team, id, NOW), b = SofaFeed.parse(trimmed, olympiacos(), team, id, NOW);
            assertEquals(a.size(), b.size());
            for (int i = 0; i < a.size(); i++) assertEquals(a.get(i).signature(), b.get(i).signature());
        }
    }

    @Test public void aStaleNextEntryNeverHidesTheResult() throws Exception {
        JSONObject done = new JSONObject(res("sofa_event_16924711.json")).getJSONObject("event");
        JSONObject before = new JSONObject(done.toString());
        before.put("status", new JSONObject().put("code", 0).put("type", "notstarted"));
        before.remove("homeScore"); before.remove("awayScore");
        for (JSONArray order : new JSONArray[]{new JSONArray().put(before).put(done), new JSONArray().put(done).put(before)}) {
            List<Match> l = SofaFeed.parse(order, olympiacos(), "FC", 3245, NOW);
            assertEquals(1, l.size());
            assertEquals("post", l.get(0).state);
        }
    }

    // ---------- against ESPN ----------
    @Test public void onlyTheGamesEspnMissesAreAdded() throws Exception {
        List<Match> gaps = SofaFeed.gaps(football(), espn());
        // the season's four Greek Cup games and the postponed derby ESPN dropped; nothing ESPN lists, nothing from the
        // season before (SofaScore's last 30 reach back to May)
        assertEquals(new HashSet<>(Arrays.asList("435|sofa:16921200", "435|sofa:16924687", "435|sofa:16924708",
            "435|sofa:" + CUP, "435|sofa:16559989")), keys(gaps));
        for (Match m : gaps) if (!m.key.endsWith("16559989")) assertEquals("gre.cup", m.comp);
    }

    @Test public void sameGameAcrossFeeds() throws Exception {
        Match aris = byKey(espn(), "435|espn:401896720");  // Aris v Olympiacos, 29 Nov
        Match sofaAris = byKey(football(), "435|sofa:16559979");
        assertTrue(SofaFeed.same(aris, sofaAris));
        assertTrue(SofaFeed.sameSide("Panathinaikos FC", "Panathinaikos"));
        assertTrue(SofaFeed.sameSide("POT Iraklis", "Iraklis"));
        assertTrue(SofaFeed.sameSide("APS Atromitos Athinon", "Atromitos"));
        assertFalse(SofaFeed.sameSide("AEK Athens", "Panathinaikos"));
        assertFalse(SofaFeed.sameSide("Real Madrid", "Real Betis"));
        // a TBA time: the same opponent on another day of the same week is the same game, another opponent is not
        Match tba = aris.copy(); tba.tbd = true; tba.start += 20 * H;
        assertTrue(SofaFeed.same(tba, sofaAris));
        Match other = byKey(football(), "435|sofa:16559975");  // Olympiacos v Iraklis, a week earlier
        assertFalse(SofaFeed.same(aris, other));
    }

    @Test public void aNamesakeTeamIsNeverUsed() throws Exception {
        // the basketball team's games, as if the name search had picked it for the football club...
        List<Match> asFootball = new ArrayList<>();
        for (Match m : sofa("BC", 3501, "sofa_bc_last.json", "sofa_bc_next.json")) { m.team = "FC"; asFootball.add(m); }
        assertFalse(SofaFeed.anchored(asFootball, espn()));  // ...shares no game with the football club's feed
        assertTrue(SofaFeed.anchored(football(), espn()));
        assertTrue(SofaFeed.anchored(football(), new ArrayList<Match>()));  // nothing to compare: the name search stands
    }

    @Test public void basketballAddsTheGreekLeagueTheFeedsMiss() throws Exception {
        List<Match> bc = sofa("BC", 3501, "sofa_bc_last.json", "sofa_bc_next.json");
        Match doxa = byKey(bc, "435|sofa:17111605");  // Doxa Lefkadas – Olympiacos, Basket League, 6 Dec
        assertEquals("gbl", doxa.comp);
        assertEquals("gbl", doxa.league);
        assertEquals("pre", doxa.state);
        assertFalse(doxa.clubIsHome);
        Match maccabi = byKey(bc, "435|sofa:16665366");  // a EuroLeague game won in overtime
        assertEquals("euroleague", maccabi.comp);
        assertEquals("FT_AET", maccabi.detail);
        assertEquals(1, maccabi.clubWon);
        // the EuroLeague's own feed lists its games: only the Basket League's are added
        List<Match> el = new ArrayList<>();
        for (Match m : bc) if ("euroleague".equals(m.comp)) { Match x = m.copy(); x.source = "el"; x.key = "435|el:" + m.key; el.add(x); }
        Set<String> comps = new HashSet<>();
        for (Match m : SofaFeed.gaps(bc, el)) comps.add(m.comp);
        // the league, the Greek Super Cup (AEK, Sept) and the EuroLeague's own pre-season SuperCup (18-19 Sept), which the
        // EuroLeague's game list does not carry: under its own name, never as a EuroLeague game
        assertEquals(new HashSet<>(Arrays.asList("gbl", "gbl.super_cup", "Euroleague SuperCup")), comps);
        assertEquals("Euroleague SuperCup", byKey(bc, "435|sofa:16972433").comp);
        assertTrue(SofaFeed.gaps(bc, el).size() >= 8);
        // the EuroLeague game SofaScore still lists as postponed (15 Jan) is the one the EuroLeague moved (26 Jan)
        Match moved = byKey(bc, "435|sofa:" + PARIS_OFF);
        assertEquals("off", moved.state);
        Match paris = moved.copy(); paris.source = "el"; paris.key = "435|el:E2026:300"; paris.state = "pre"; paris.detail = "";
        paris.start = moved.start + 11 * 86400000L;
        assertTrue(SofaFeed.movedTo(moved, paris));
        assertNull(byKey(SofaFeed.gaps(bc, Arrays.asList(paris)), moved.key));
        Match reverse = paris.copy(); reverse.clubIsHome = false; reverse.home = paris.away; reverse.away = paris.home;
        assertFalse(SofaFeed.movedTo(moved, reverse));  // the return game is another fixture
        Match superCup = byKey(bc, "435|sofa:17135038");
        I18n.use("el");
        assertEquals("Super Cup μπάσκετ", I18n.comp(superCup.comp));
    }

    // ---------- completing what a primary feed leaves open ----------
    @Test public void aTheSportsDbGameWithoutItsResultIsCompleted() throws Exception {
        List<Match> bc = sofa("BC", 3501, "sofa_bc_last.json", "sofa_bc_next.json");
        Match src = byKey(bc, "435|sofa:17111589");  // Aris – Olympiacos 100-78, Basket League
        Match t = new Match();
        t.club = "435"; t.team = "BC"; t.source = "tsdb"; t.key = "435|tsdb:1"; t.comp = "gbl"; t.league = "gbl";
        t.home = "Aris"; t.away = "Olympiacos"; t.clubIsHome = false; t.state = "pre"; t.tbd = true;
        t.start = src.start - 7 * H;  // TheSportsDB's midnight placeholder for that day
        SofaFeed.complete(new ArrayList<>(Arrays.asList(t)), bc, NOW);
        assertEquals("post", t.state);
        assertEquals("100", t.hs);
        assertEquals("78", t.as);
        assertEquals(-1, t.clubWon);
        assertFalse(t.tbd);
        assertEquals(src.start, t.start);
        // and the gap filler does not list it twice
        assertNull(byKey(SofaFeed.gaps(bc, Arrays.asList(t)), "435|sofa:17111589"));
    }

    @Test public void aGoodFeedIsNeverOverwritten() throws Exception {
        List<Match> sofa = football();
        Match aris = byKey(espn(), "435|espn:401896720");
        String before = aris.signature();
        SofaFeed.complete(new ArrayList<>(Arrays.asList(aris)), sofa, NOW);
        assertEquals(before, aris.signature());
        Match stuck = aris.copy();  // a fixture ESPN left "pre" long after kick-off: completed
        stuck.state = "pre"; stuck.hs = null; stuck.as = null; stuck.clubWon = 9; stuck.detail = "";
        SofaFeed.complete(new ArrayList<>(Arrays.asList(stuck)), sofa, NOW);
        assertEquals("post", stuck.state);
        assertEquals("0", stuck.hs);
        assertEquals("2", stuck.as);
        assertEquals(1, stuck.clubWon);
    }

    // ---------- live ----------
    @Test public void liveMinutesAndBreaks() {
        long now = 1796230800000L + 70 * 60000L;
        JSONObject time = new JSONObject();
        try { time.put("currentPeriodStartTimestamp", 1796230800L + 62 * 60); } catch (Exception e) { throw new RuntimeException(e); }
        assertEquals("54'", SofaFeed.liveDetail("FC", 7, time, now));  // 8 full minutes into the second half: the 54th
        assertEquals("HT", SofaFeed.liveDetail("FC", 31, time, now));
        assertEquals("ET_HT", SofaFeed.liveDetail("FC", 33, time, now));
        assertEquals("SHOOTOUT", SofaFeed.liveDetail("FC", 50, time, now));
        assertEquals("45'+4'", SofaFeed.liveDetail("FC", 6, time, 1796230800000L + (62 + 48) * 60000L));  // first-half stoppage
        assertEquals("Q3", SofaFeed.liveDetail("BC", 15, time, now));
        assertEquals("OT", SofaFeed.liveDetail("BC", 40, time, now));
        assertEquals("IN_PROGRESS", SofaFeed.liveDetail("FC", 7, null, now));
    }

    @Test public void competitionLabelsAreCodesOrNames() throws Exception {
        assertEquals("gbl.cup", SofaFeed.comp(tournament("Greek Basketball Cup", "GR"), "BC"));
        assertEquals("gre.super_cup", SofaFeed.comp(tournament("Super Cup", "GR"), "FC"));
        assertEquals("esp.copa_del_rey", SofaFeed.comp(tournament("Copa del Rey", "ES"), "FC"));
        assertEquals("Copa del Rey", SofaFeed.comp(tournament("Copa del Rey", "ES"), "BC"));  // basketball's: its own name
        assertEquals("esp.acb", SofaFeed.comp(tournament("Liga ACB", "ES"), "BC"));
        assertEquals("Scottish Premiership", SofaFeed.comp(tournament("Scottish Premiership", "GB"), "FC"));
        assertEquals("euroleague", SofaFeed.comp(tournament("Euroleague", ""), "BC"));
        assertEquals("Euroleague SuperCup", SofaFeed.comp(tournament("Euroleague SuperCup", ""), "BC"));  // not a EuroLeague game
        assertEquals("eurocup", SofaFeed.comp(tournament("EuroCup", ""), "BC"));
    }

    @Test public void aPreSeasonTournamentIsAFriendly() throws Exception {
        assertTrue(SofaFeed.friendly(tournament("ABA Liga Preseason", "")));
        assertTrue(SofaFeed.friendly(tournament("Pre-season Cup", "")));
        assertFalse(SofaFeed.friendly(tournament("Greek Basketball Super Cup", "GR")));
        assertFalse(SofaFeed.friendly(tournament("Euroleague SuperCup", "")));
    }

    @Test public void theSeasonStartsInJulyWhenTheFeedHasOnlyTwoGames() throws Exception {
        // TheSportsDB's free key: one last and one next game (AEK BC on 3 Dec: 18 Nov and 5 Dec). Its first game is not
        // the season's start: the Basket League's October games stay, last season's play-offs (June) do not come back.
        List<Match> bc = sofa("BC", 3501, "sofa_bc_last.json", "sofa_bc_next.json");
        Match src = byKey(bc, "435|sofa:17111556");  // Karditsa – Olympiacos, 22 Nov
        Match t = src.copy(); t.source = "tsdb"; t.key = "435|tsdb:1";
        List<Match> gaps = SofaFeed.gaps(bc, Arrays.asList(t));
        assertNotNull(byKey(gaps, "435|sofa:17111483"));  // Olympiacos – Kolossos, 11 Oct
        assertNotNull(byKey(gaps, "435|sofa:17135038"));  // the Greek Super Cup, 26 Sept
        assertNull(byKey(gaps, "435|sofa:17111556"));     // TheSportsDB's own game is not listed twice
        long july = SofaFeed.seasonStart(NOW);
        assertEquals(1782864000000L, july);  // 1 July 2026, 00:00 UTC
        for (Match m : gaps) assertTrue(m.key + " is last season's", m.start >= july);
        boolean june = false;
        for (Match m : bc) june |= m.start < july;
        assertTrue(june);  // the sample does reach into last season
        // no primary game at all: the same season
        for (Match m : SofaFeed.gaps(bc, new ArrayList<Match>())) assertTrue(m.key, m.start >= july);
        // a feed with the whole season keeps its own start (a week's grace)
        Match el = byKey(bc, "435|sofa:16665366").copy(); el.source = "el"; el.key = "435|el:1";
        for (Match m : SofaFeed.gaps(bc, Arrays.asList(el))) assertTrue(m.key, m.start >= el.start - 7 * 86400000L);
        assertEquals(1782864000000L, SofaFeed.seasonStart(1782864000000L));
        assertEquals(1751328000000L, SofaFeed.seasonStart(1782863999999L));  // 30 June 2026: the season of 2025
    }

    static JSONObject tournament(String name, String cc) throws Exception {
        return new JSONObject().put("tournament", new JSONObject().put("name", name)
            .put("uniqueTournament", new JSONObject().put("name", name)).put("category", new JSONObject().put("alpha2", cc)));
    }

    // ---------- the merge ----------
    static final class NoPrefs implements SharedPreferences.Editor {
        public SharedPreferences.Editor putString(String k, String v) { return this; }
        public SharedPreferences.Editor putStringSet(String k, Set<String> v) { return this; }
        public SharedPreferences.Editor putInt(String k, int v) { return this; }
        public SharedPreferences.Editor putLong(String k, long v) { return this; }
        public SharedPreferences.Editor putFloat(String k, float v) { return this; }
        public SharedPreferences.Editor putBoolean(String k, boolean v) { return this; }
        public SharedPreferences.Editor remove(String k) { return this; }
        public SharedPreferences.Editor clear() { return this; }
        public boolean commit() { return true; }
        public void apply() { }
    }

    /** The guide-found cup game (Guide.discover's shape), kicking off at start. */
    static Match guideGame(long start) {
        Match m = new Match();
        m.club = "435"; m.team = "FC"; m.source = "s24"; m.key = "435|s24:134575"; m.start = start; m.state = "pre";
        m.clubIsHome = true; m.home = "Olympiacos"; m.away = "Παναθηναϊκός"; m.comp = "gre.cup"; m.league = "gre.cup";
        m.channel = "ΣΠΟΡ FM TV4 · ΣΚΑΪ"; m.channelSure = true; m.channelApp = Cards.SPORTFM;
        return m;
    }

    /** The SofaScore game moved to the test's clock: kick-off at start. */
    static Match sofaGame(long start) throws Exception {
        Match m = byKey(football(), "435|sofa:" + CUP);
        m.start = start;
        return m;
    }

    @Test public void theSofaGameReplacesTheGuideGame() throws Exception {
        long now = System.currentTimeMillis(), ko = now - 13 * H;
        List<Match> stored = new ArrayList<>(Arrays.asList(guideGame(ko)));
        Sources.Result espn = new Sources.Result("espn"); espn.ok = true;
        Sources.Result sofa = new Sources.Result("sofa"); sofa.ok = true; sofa.list.add(sofaGame(ko));
        List<Match> out = Store.mergeInto(stored, "435", Arrays.asList(espn, sofa), new ArrayList<Match>(), new NoPrefs());
        assertEquals(1, out.size());
        Match m = out.get(0);
        assertEquals("sofa", m.source);
        assertEquals("3", m.hs);
        assertTrue(Cards.results(out, "435", "FC", 2).contains(m));
        assertEquals(m, Cards.pickLast(out, "435", "FC"));
        assertEquals(m.key, HomeModel.latest(out, "435", new String[]{"FC"}, null).get(0).key);
        // the form guide counts it
        Match next = byKey(football(), "435|sofa:16945525");
        next.start = now + 7 * 86400000L;
        List<Match> all = new ArrayList<>(out); all.add(next);
        List<MatchFacts.Form> form = MatchFacts.recent(all, next).cells;
        assertEquals(m.key, form.get(form.size() - 1).m.key);  // oldest first: the cup game is the newest
    }

    @Test public void aFailedSofaScoreKeepsItsGames() throws Exception {
        long now = System.currentTimeMillis();
        List<Match> stored = new ArrayList<>(Arrays.asList(sofaGame(now - 13 * H)));
        Sources.Result sofa = new Sources.Result("sofa");  // no answer: ok false
        List<Match> out = Store.mergeInto(stored, "435", Arrays.asList(sofa), null, new NoPrefs());
        assertEquals(1, out.size());
    }

    // ---------- a past game nobody completes stays, honestly ----------
    @Test public void aPastGuideGameStaysVisibleAsAwaitingItsResult() throws Exception {
        long now = System.currentTimeMillis();
        Match g = guideGame(now - 13 * H);
        List<Match> all = new ArrayList<>(Arrays.asList(g));
        Engine.timeStates(all, now);
        assertEquals("post", g.state);
        assertEquals("AWAITING", g.detail);
        assertNull(g.hs);
        assertTrue(g.awaiting());
        assertEquals(g, Cards.pickLast(all, "435", "FC"));
        assertEquals(1, Cards.results(all, "435", "FC", 2).size());
        assertEquals(1, HomeModel.latest(all, "435", new String[]{"FC"}, null).size());
        Match later = guideGame(now + 86400000L); later.key = "435|s24:later";
        assertTrue(MatchFacts.recent(all, later).cells.isEmpty());  // no outcome: not in the form guide
        I18n.use("el");
        assertEquals("ΑΝΑΜΟΝΗ ΣΚΟΡ", CardModel.of(g, true, false, now).stateLine);
        assertEquals("Αναμονή αποτελέσματος", Cards.finalWord(g));
        assertEquals("?", AppKit.shown(g.hs));
        // the guide no longer lists it (it lists a day back): the store keeps it for a week, then lets it go
        Sources.Result espn = new Sources.Result("espn"); espn.ok = true;
        Match stored = guideGame(now - 3 * 86400000L);
        assertEquals(1, Store.mergeInto(new ArrayList<>(Arrays.asList(stored)), "435", Arrays.asList(espn), new ArrayList<Match>(), new NoPrefs()).size());
        Match old = guideGame(now - 8 * 86400000L);
        assertEquals(0, Store.mergeInto(new ArrayList<>(Arrays.asList(old)), "435", Arrays.asList(espn), new ArrayList<Match>(), new NoPrefs()).size());
    }

    @Test public void aFixtureLeftBeforeKickOffBecomesAwaiting() {
        long now = System.currentTimeMillis();
        Match espn = StoreTest.match("9", "pre", null, null);
        espn.start = now - 7 * H;
        Match tba = StoreTest.match("10", "pre", null, null);
        tba.source = "tsdb"; tba.tbd = true; tba.start = now - 40 * H;
        Match tbaToday = StoreTest.match("11", "pre", null, null);
        tbaToday.source = "tsdb"; tbaToday.tbd = true; tbaToday.start = now - 5 * H;
        Match coming = StoreTest.match("12", "pre", null, null);
        coming.start = now - 2 * H;  // a live feed's game in play: its feed says when it ends
        List<Match> all = new ArrayList<>(Arrays.asList(espn, tba, tbaToday, coming));
        Engine.timeStates(all, now);
        assertTrue(espn.awaiting());
        assertTrue(tba.awaiting());
        assertEquals("pre", tbaToday.state);
        assertEquals("pre", coming.state);
    }

    @Test public void aGameSofaScoreCompletesIsALiveSource() {
        Match m = new Match();
        m.source = "sofa";
        assertTrue(Engine.liveSource(m));
    }
}
