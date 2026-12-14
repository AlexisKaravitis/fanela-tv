package app.fanela.tv;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The second-half alert's decisions (SPEC-HALFTIME), plain Java so every case is tested: which followed games are
 * watched, when the watcher looks, and when the card says "soon" or "started". HalftimeWatch does the Android side.
 *
 * The timing comes from measurement: over 414 games (6 weeks, 8 competitions, ESPN's own whistle times) the second half
 * started 14.3 to 22.3 minutes after the half-time whistle, median 16.1, 90 % within 17.5. So the "soon" card, 14:00
 * after the whistle, is always early, and says "soon" rather than a minute count it cannot keep. Basketball's break is
 * fixed by the rules (15 minutes, FIBA and NBA) and keeps to it: over 41 NBA games, 15.2 to 17.3, median 15.4, so its
 * "soon" comes at 13:00, the same two-odd minutes ahead.
 */
final class Halftime {
    private Halftime() { }

    /** The "soon" card this long after the half-time whistle (football) or the end of the second quarter (basketball). */
    static final long SOON_FC = 14 * 60000L, SOON_BC = 13 * 60000L;
    /** A break this old is over whatever the feed says: past it, no card is ever late news (the longest break was 22.3). */
    static final long BREAK_MAX = 30 * 60000L;
    /** The watcher starts this long after kick-off: football's half-time comes at 45' + stoppage, basketball's later. */
    static final long OPEN_FC = 40 * 60000L, OPEN_BC = 35 * 60000L;
    /** It gives up this long after kick-off whatever the feed says (a feed that never closes the game). */
    static final long GIVE_UP = 210 * 60000L;
    /** Polls: every 30 s, every 10 s from 12 minutes into the break (the earliest restarts: 14.3 football, 15.2 basketball). */
    static final long SLOW = 30000L, FAST = 10000L, FAST_FROM = 12 * 60000L;

    enum Show { NONE, SOON, STARTED }

    /** One followed game being watched. Kept across a restarted service as one line (line / parse). */
    static final class Watch {
        String key;          // the match's key (club|source:id)
        String team;         // FC or BC
        long start;          // kick-off, UTC ms
        long breakAt;        // when its half-time began (the feed's own moment, else the first poll that saw it); 0: not yet
        boolean soonShown, done;

        static Watch of(Match m) {
            Watch w = new Watch();
            w.key = event(m); w.team = m.team; w.start = m.start;
            return w;
        }

        String line() { return key + "\t" + team + "\t" + start + "\t" + breakAt + "\t" + (soonShown ? 1 : 0) + "\t" + (done ? 1 : 0); }

        static Watch parse(String s) {
            String[] p = s.split("\t");
            if (p.length < 6) return null;
            try {
                Watch w = new Watch();
                w.key = p[0]; w.team = p[1]; w.start = Long.parseLong(p[2]); w.breakAt = Long.parseLong(p[3]);
                w.soonShown = "1".equals(p[4]); w.done = "1".equals(p[5]);
                return w;
            } catch (NumberFormatException e) {
                return null;
            }
        }
    }

    // ---------- which games ----------

    /** A followed football or basketball game with a fixed time, not over, that the watcher can still catch. */
    static boolean watchable(Match m, long now) {
        if (m == null || m.tbd || m.start <= 0) return false;
        if (!"FC".equals(m.team) && !"BC".equals(m.team)) return false;
        if (!"pre".equals(m.state) && !"in".equals(m.state)) return false;
        if ("SUSPENDED".equals(m.detail) || "POSTPONED".equals(m.detail)) return false;
        return now < m.start + GIVE_UP;
    }

    /** The games to watch, one per event (two followed clubs meeting are one game), in kick-off order. */
    static List<Match> games(List<Match> all, long now) {
        List<Match> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (Match m : all) {
            if (!watchable(m, now)) continue;
            String ev = event(m);
            if (seen.add(ev)) out.add(m);
        }
        java.util.Collections.sort(out, (a, b) -> Long.compare(a.start, b.start));
        return out;
    }

    /** When the watcher should start for a game. */
    static long opensAt(Match m) { return m.start + ("BC".equals(m.team) ? OPEN_BC : OPEN_FC); }

    /**
     * The next time the watcher must run for these games (now when one is open already); MAX_VALUE: none. done: the keys
     * of games already settled (shown, or let go), so a game in its second half never starts the watcher again.
     */
    static long nextOpen(List<Match> all, long now, Set<String> done) {
        long next = Long.MAX_VALUE;
        for (Match m : games(all, now)) if (!done.contains(event(m))) next = Math.min(next, Math.max(now, opensAt(m)));
        return next;
    }

    static String event(Match m) { return m.key.substring(m.key.indexOf('|') + 1); }

    // ---------- the game's phase ----------

    /** The half-time break (not extra time's short one). */
    static boolean isBreak(Match m) { return m != null && "in".equals(m.state) && "HT".equals(m.detail); }

    private static final Pattern MINUTE = Pattern.compile("^(\\d{1,3})'(\\+\\d+'?)?$");

    /** The clock still says first half: "12'", "45'", "45'+3'". False when it cannot tell. */
    static boolean firstHalfClock(Match m) {
        if (m == null || m.detail == null) return false;
        if ("BC".equals(m.team)) return "Q1".equals(m.detail) || "Q2".equals(m.detail) || (m.quarter >= 1 && m.quarter <= 2 && !isBreak(m));
        Matcher x = MINUTE.matcher(m.detail.trim());
        return x.matches() && Integer.parseInt(x.group(1)) <= 45;
    }

    /** The clock says second half or later: 46' on, the third quarter on. False when it cannot tell. */
    static boolean secondHalfClock(Match m) {
        if (m == null || m.detail == null) return false;
        String d = m.detail.trim();
        if ("BC".equals(m.team)) return "Q3".equals(d) || "Q4".equals(d) || d.startsWith("OT") || m.quarter >= 3;
        if ("END_90".equals(d) || "ET_HT".equals(d) || "END_120".equals(d) || "SHOOTOUT".equals(d)) return true;
        Matcher x = MINUTE.matcher(d);
        return x.matches() && Integer.parseInt(x.group(1)) >= 46;
    }

    /** Play is on (not a break, not stopped). */
    static boolean playing(Match m) {
        if (m == null || !"in".equals(m.state) || isBreak(m)) return false;
        String d = m.detail == null ? "" : m.detail;
        return !("SUSPENDED".equals(d) || "DELAYED".equals(d) || "BREAK".equals(d) || "AWAITING".equals(d));
    }

    // ---------- the decision ----------

    /**
     * Moves the watch on with a fresh reading (null: the feed gave no answer this time) and says what to show now.
     * breakFrom: the feed's own moment for the start of the break (0: it has none). The restart is a break seen and then
     * play again with a clock that is not the first half's; a game first seen in its second half is let go quietly.
     */
    static Show step(Watch w, Match fresh, long breakFrom, long now) {
        if (w.done) return Show.NONE;
        if (now > w.start + GIVE_UP) { w.done = true; return Show.NONE; }
        if (fresh != null) {
            if ("post".equals(fresh.state) || "off".equals(fresh.state)) { w.done = true; return Show.NONE; }
            if (isBreak(fresh)) {
                if (w.breakAt == 0) w.breakAt = breakFrom > 0 && breakFrom <= now && now - breakFrom < 30 * 60000L ? breakFrom : now;
            } else if (playing(fresh)) {
                if (w.breakAt > 0 && !firstHalfClock(fresh)) { w.done = true; return earlyInSecondHalf(fresh) ? Show.STARTED : Show.NONE; }
                if (w.breakAt == 0 && secondHalfClock(fresh)) { w.done = true; return Show.NONE; }  // tuned in too late
            }
        }
        if (w.breakAt > 0 && now > w.breakAt + BREAK_MAX) { w.done = true; return Show.NONE; }  // a TV back on at 75': quiet
        // "soon" only while the break is what the feed says (or it said nothing this time): never over a stoppage
        if (w.breakAt > 0 && !w.soonShown && now >= w.breakAt + soonAfter(w) && (fresh == null || isBreak(fresh))) {
            w.soonShown = true;
            return Show.SOON;
        }
        return Show.NONE;
    }

    /** How long until the next look at this game. */
    static long nextPoll(Watch w, long now) {
        long open = w.start + ("BC".equals(w.team) ? OPEN_BC : OPEN_FC);
        if (now < open) return open - now;
        if (w.breakAt > 0) {
            long in = now - w.breakAt;
            if (in >= FAST_FROM) return FAST;
            return Math.min(SLOW, FAST_FROM - in);  // exactly at 12:00, so the fast polls start on time
        }
        return SLOW;
    }

    /** The "soon" card's moment for a watch, when it is still to come (the watcher sleeps until then, not past it). */
    static long soonAt(Watch w) {
        return w.breakAt > 0 && !w.soonShown ? w.breakAt + soonAfter(w) : Long.MAX_VALUE;
    }

    static long soonAfter(Watch w) { return "BC".equals(w.team) ? SOON_BC : SOON_FC; }

    /**
     * The restart is still news: football up to the hour mark (or a clock it cannot read), basketball in the third
     * quarter. Later, the viewer has missed it anyway, and a card saying "under way" would be wrong.
     */
    static boolean earlyInSecondHalf(Match m) {
        String d = m.detail == null ? "" : m.detail.trim();
        if ("BC".equals(m.team)) return !("Q4".equals(d) || d.startsWith("OT") || m.quarter >= 4);
        Matcher x = MINUTE.matcher(d);
        if (x.matches()) return Integer.parseInt(x.group(1)) <= 60;
        return !("END_90".equals(d) || "ET_HT".equals(d) || "END_120".equals(d) || "SHOOTOUT".equals(d));
    }
}
