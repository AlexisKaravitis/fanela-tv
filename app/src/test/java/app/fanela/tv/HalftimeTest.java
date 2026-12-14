package app.fanela.tv;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;

/** SPEC-HALFTIME: the games watched, the poll rhythm, and when the card says "soon" and "started". */
public class HalftimeTest {
    private static final long KO = 1_797_000_000_000L, MIN = 60000L;

    private static Match game(String key, String team, String state, String detail) {
        Match m = new Match();
        m.key = key; m.team = team; m.state = state; m.detail = detail; m.start = KO; m.club = key.substring(0, key.indexOf('|'));
        m.home = "Olympiacos"; m.away = "Panathinaikos"; m.hs = "1"; m.as = "0";
        return m;
    }

    private static Match fc(String state, String detail) { return game("435|espn:1", "FC", state, detail); }
    private static Match bc(String state, String detail) { return game("8|el:E2026:1", "BC", state, detail); }

    private static Halftime.Watch watch(Match m) { return Halftime.Watch.of(m); }

    // ---------- the usual evening ----------

    @Test public void footballSoonThenStarted() {
        Halftime.Watch w = watch(fc("pre", ""));
        long t = KO + 46 * MIN;
        assertEquals(Halftime.Show.NONE, Halftime.step(w, fc("in", "45'+1'"), 0, t));
        t += 2 * MIN;
        assertEquals(Halftime.Show.NONE, Halftime.step(w, fc("in", "HT"), 0, t));
        assertEquals(t, w.breakAt);
        assertEquals(Halftime.Show.NONE, Halftime.step(w, fc("in", "HT"), 0, t + 13 * MIN));
        assertEquals(Halftime.Show.SOON, Halftime.step(w, fc("in", "HT"), 0, t + 14 * MIN));
        assertEquals(Halftime.Show.NONE, Halftime.step(w, fc("in", "HT"), 0, t + 15 * MIN));  // once
        assertEquals(Halftime.Show.STARTED, Halftime.step(w, fc("in", "46'"), 0, t + 16 * MIN));
        assertTrue(w.done);
        assertEquals(Halftime.Show.NONE, Halftime.step(w, fc("in", "47'"), 0, t + 17 * MIN));
    }

    @Test public void theFeedsOwnBreakMomentWins() {
        Halftime.Watch w = watch(fc("in", "44'"));
        long now = KO + 50 * MIN, whistle = now - 90000;
        Halftime.step(w, fc("in", "HT"), whistle, now);
        assertEquals(whistle, w.breakAt);
        assertEquals(Halftime.Show.SOON, Halftime.step(w, fc("in", "HT"), 0, whistle + 14 * MIN));
    }

    @Test public void anImplausibleFeedMomentIsIgnored() {
        Halftime.Watch w = watch(fc("in", "44'"));
        long now = KO + 50 * MIN;
        Halftime.step(w, fc("in", "HT"), now + 5 * MIN, now);  // in the future
        assertEquals(now, w.breakAt);
        Halftime.Watch v = watch(fc("in", "44'"));
        Halftime.step(v, fc("in", "HT"), now - 50 * MIN, now);  // the first half's start, not the break's
        assertEquals(now, v.breakAt);
    }

    @Test public void aShortBreakSkipsTheSoonCard() {
        Halftime.Watch w = watch(fc("in", "44'"));
        long t = KO + 48 * MIN;
        Halftime.step(w, fc("in", "HT"), 0, t);
        assertEquals(Halftime.Show.STARTED, Halftime.step(w, fc("in", "46'"), 0, t + 13 * MIN));
        assertFalse(w.soonShown);
    }

    @Test public void theRestartArrivesWithTheSoonMomentStartedWins() {
        Halftime.Watch w = watch(fc("in", "44'"));
        long t = KO + 48 * MIN;
        Halftime.step(w, fc("in", "HT"), 0, t);
        assertEquals(Halftime.Show.STARTED, Halftime.step(w, fc("in", "46'"), 0, t + 14 * MIN));
    }

    @Test public void aMissedAnswerStillShowsSoonOnTime() {
        Halftime.Watch w = watch(fc("in", "44'"));
        long t = KO + 48 * MIN;
        Halftime.step(w, fc("in", "HT"), 0, t);
        assertEquals(Halftime.Show.SOON, Halftime.step(w, null, 0, t + 14 * MIN));
    }

    // ---------- feeds that wobble ----------

    @Test public void aLateFirstHalfClockAfterTheBreakIsNotTheRestart() {
        Halftime.Watch w = watch(fc("in", "44'"));
        long t = KO + 48 * MIN;
        Halftime.step(w, fc("in", "HT"), 0, t);
        assertEquals(Halftime.Show.NONE, Halftime.step(w, fc("in", "45'+4'"), 0, t + MIN));
        assertFalse(w.done);
        assertEquals(Halftime.Show.STARTED, Halftime.step(w, fc("in", "IN_PROGRESS"), 0, t + 16 * MIN));
    }

    @Test public void stoppedPlayIsNotTheRestart() {
        Halftime.Watch w = watch(fc("in", "44'"));
        long t = KO + 48 * MIN;
        Halftime.step(w, fc("in", "HT"), 0, t);
        assertEquals(Halftime.Show.NONE, Halftime.step(w, fc("in", "SUSPENDED"), 0, t + 16 * MIN));
        assertEquals(Halftime.Show.NONE, Halftime.step(w, fc("in", "DELAYED"), 0, t + 16 * MIN));
    }

    @Test public void tunedInDuringTheSecondHalfLetsGoQuietly() {
        Halftime.Watch w = watch(fc("in", "60'"));
        assertEquals(Halftime.Show.NONE, Halftime.step(w, fc("in", "61'"), 0, KO + 75 * MIN));
        assertTrue(w.done);
    }

    @Test public void tunedInDuringTheBreakGetsTheRestart() {
        Halftime.Watch w = watch(fc("in", "HT"));
        long t = KO + 55 * MIN;
        assertEquals(Halftime.Show.NONE, Halftime.step(w, fc("in", "HT"), 0, t));
        assertEquals(Halftime.Show.STARTED, Halftime.step(w, fc("in", "46'"), 0, t + 9 * MIN));
    }

    @Test public void theEndOrACallOffStops() {
        Halftime.Watch w = watch(fc("in", "44'"));
        Halftime.step(w, fc("in", "HT"), 0, KO + 48 * MIN);
        assertEquals(Halftime.Show.NONE, Halftime.step(w, fc("post", "FT"), 0, KO + 50 * MIN));
        assertTrue(w.done);
        Halftime.Watch v = watch(fc("pre", ""));
        assertEquals(Halftime.Show.NONE, Halftime.step(v, fc("off", "POSTPONED"), 0, KO + 41 * MIN));
        assertTrue(v.done);
    }

    @Test public void givesUpAfterThreeAndAHalfHours() {
        Halftime.Watch w = watch(fc("in", "44'"));
        assertEquals(Halftime.Show.NONE, Halftime.step(w, fc("in", "HT"), 0, KO + 211 * MIN));
        assertTrue(w.done);
    }

    // ---------- basketball ----------

    @Test public void basketballSoonThenStarted() {
        Halftime.Watch w = watch(bc("in", "Q2"));
        long t = KO + 60 * MIN;
        Halftime.step(w, bc("in", "HT"), 0, t);
        assertEquals(t + 13 * MIN, Halftime.soonAt(w));  // the 15-minute break: two minutes ahead
        assertEquals(Halftime.Show.NONE, Halftime.step(w, bc("in", "HT"), 0, t + 12 * MIN));
        assertEquals(Halftime.Show.SOON, Halftime.step(w, bc("in", "HT"), 0, t + 13 * MIN));
        Match q3 = bc("in", "Q3"); q3.quarter = 3;
        assertEquals(Halftime.Show.STARTED, Halftime.step(w, q3, 0, t + 15 * MIN + 20000));
    }

    @Test public void basketballFourthQuarterIsNoLongerNews() {
        Halftime.Watch w = watch(bc("in", "Q2"));
        long t = KO + 60 * MIN;
        Halftime.step(w, bc("in", "HT"), 0, t);
        Match q4 = bc("in", "Q4"); q4.quarter = 4;
        assertEquals(Halftime.Show.NONE, Halftime.step(w, q4, 0, t + 25 * MIN));
        assertTrue(w.done);
    }

    @Test public void basketballSecondQuarterAfterABreakIsNotTheRestart() {
        Halftime.Watch w = watch(bc("in", "Q2"));
        long t = KO + 60 * MIN;
        Halftime.step(w, bc("in", "HT"), 0, t);
        Match q2 = bc("in", "Q2"); q2.quarter = 2;
        assertEquals(Halftime.Show.NONE, Halftime.step(w, q2, 0, t + MIN));
    }

    @Test public void basketballTunedInLate() {
        Halftime.Watch w = watch(bc("in", "Q3"));
        Match q3 = bc("in", "Q3"); q3.quarter = 3;
        Halftime.step(w, q3, 0, KO + 80 * MIN);
        assertTrue(w.done);
    }

    // ---------- the rhythm ----------

    @Test public void pollRhythm() {
        Halftime.Watch w = watch(fc("pre", ""));
        assertEquals(40 * MIN - 5 * MIN, Halftime.nextPoll(w, KO + 5 * MIN));  // sleeps until 40'
        assertEquals(Halftime.SLOW, Halftime.nextPoll(w, KO + 41 * MIN));
        w.breakAt = KO + 48 * MIN;
        assertEquals(Halftime.SLOW, Halftime.nextPoll(w, KO + 49 * MIN));
        assertEquals(20000L, Halftime.nextPoll(w, w.breakAt + 12 * MIN - 20000L));  // lands on 12:00
        assertEquals(Halftime.FAST, Halftime.nextPoll(w, w.breakAt + 12 * MIN));
        assertEquals(w.breakAt + 14 * MIN, Halftime.soonAt(w));
        w.soonShown = true;
        assertEquals(Long.MAX_VALUE, Halftime.soonAt(w));
        Halftime.Watch b = watch(bc("pre", ""));
        assertEquals(35 * MIN, Halftime.nextPoll(b, KO));
    }

    // ---------- which games ----------

    @Test public void gamesOncePerEventAndOnlyCatchable() {
        Match a = fc("pre", ""), b = game("436|espn:1", "FC", "pre", ""), c = fc("post", "FT"), d = fc("pre", "");
        c.key = "435|espn:2"; d.key = "435|espn:3"; d.tbd = true;
        Match f1 = fc("pre", ""); f1.key = "435|f1:9"; f1.team = "F1";
        List<Match> g = Halftime.games(Arrays.asList(a, b, c, d, f1), KO - 60 * MIN);
        assertEquals(1, g.size());
        assertEquals("435|espn:1", g.get(0).key);
        Set<String> none = new HashSet<>();
        assertEquals(KO + 40 * MIN, Halftime.nextOpen(Arrays.asList(a, b, c, d), KO - 60 * MIN, none));
        assertEquals(KO + 50 * MIN, Halftime.nextOpen(Arrays.asList(a), KO + 50 * MIN, none));  // open already: now
        assertEquals(Long.MAX_VALUE, Halftime.nextOpen(Arrays.asList(a), KO + 211 * MIN, none));
        // a game already settled (its card shown) never starts the watcher again, though its feed still says "in"
        assertEquals(Long.MAX_VALUE, Halftime.nextOpen(Arrays.asList(a), KO + 70 * MIN, new HashSet<>(Arrays.asList(Halftime.event(a)))));
        Match s = fc("in", "SUSPENDED");
        assertFalse(Halftime.watchable(s, KO + 60 * MIN));
    }

    @Test public void clocks() {
        assertTrue(Halftime.firstHalfClock(fc("in", "45'+3'")));
        assertTrue(Halftime.firstHalfClock(fc("in", "1'")));
        assertFalse(Halftime.firstHalfClock(fc("in", "46'")));
        assertFalse(Halftime.firstHalfClock(fc("in", "IN_PROGRESS")));
        assertTrue(Halftime.secondHalfClock(fc("in", "90'+4'")));
        assertTrue(Halftime.secondHalfClock(fc("in", "END_90")));
        assertFalse(Halftime.secondHalfClock(fc("in", "45'+2'")));
        assertFalse(Halftime.secondHalfClock(fc("in", "IN_PROGRESS")));
    }

    @Test public void watchSurvivesAServiceRestart() {
        Halftime.Watch w = watch(fc("in", "HT"));
        w.breakAt = KO + 48 * MIN; w.soonShown = true;
        Halftime.Watch v = Halftime.Watch.parse(w.line());
        assertNotNull(v);
        assertEquals(w.key, v.key); assertEquals(w.team, v.team); assertEquals(w.start, v.start);
        assertEquals(w.breakAt, v.breakAt); assertTrue(v.soonShown); assertFalse(v.done);
        assertNull(Halftime.Watch.parse("broken"));
    }

    @Test public void theWatcherNeverSleepsForHours() {
        assertEquals(-1, HalftimeService.keepFor(false, Long.MAX_VALUE));  // nothing at all
        assertEquals(-1, HalftimeService.keepFor(false, 3 * 24 * 60 * MIN));  // the card shown, next game in 3 days: stop
        assertEquals(-1, HalftimeService.keepFor(true, Long.MAX_VALUE));
        assertEquals(4 * MIN, HalftimeService.keepFor(false, 4 * MIN));  // the next game opens in 4 minutes: wait for it
        assertEquals(10000L, HalftimeService.keepFor(true, 10000L));
        assertEquals(1000L, HalftimeService.keepFor(true, 5L));
    }

    // ---------- never late news ----------

    @Test public void aTvBackOnLateGetsNoCard() {
        Halftime.Watch w = watch(fc("in", "44'"));
        long t = KO + 48 * MIN;
        Halftime.step(w, fc("in", "HT"), 0, t);  // then the TV went dark (no looks) until the 75th minute
        assertEquals(Halftime.Show.NONE, Halftime.step(w, fc("in", "61'"), 0, t + 28 * MIN));
        assertTrue(w.done);
    }

    @Test public void aBreakThatNeverEndsIsLetGo() {
        Halftime.Watch w = watch(fc("in", "44'"));
        long t = KO + 48 * MIN;
        Halftime.step(w, fc("in", "HT"), 0, t);
        Halftime.step(w, fc("in", "HT"), 0, t + 14 * MIN);  // soon
        assertEquals(Halftime.Show.NONE, Halftime.step(w, fc("in", "HT"), 0, t + 31 * MIN));
        assertTrue(w.done);
        Halftime.Watch v = watch(fc("in", "44'"));
        Halftime.step(v, fc("in", "HT"), 0, t);
        assertEquals(Halftime.Show.NONE, Halftime.step(v, null, 0, t + 31 * MIN));  // a feed gone silent: no stale "soon"
        assertTrue(v.done);
    }

    @Test public void twoFollowedClubsInOneGameAreOneWatch() {
        Match a = game("435|espn:9", "FC", "in", "HT"), b = game("436|espn:9", "FC", "in", "HT");
        assertEquals(Halftime.Watch.of(a).key, Halftime.Watch.of(b).key);
        java.util.Set<String> done = new java.util.HashSet<>(java.util.Collections.singleton(Halftime.Watch.of(a).key));
        assertEquals(Long.MAX_VALUE, Halftime.nextOpen(java.util.Arrays.asList(b), KO + 50 * MIN, done));
    }
}
