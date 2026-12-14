package app.fanela.tv;

import android.app.ActivityManager;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.provider.Settings;
import java.util.List;

/**
 * The second-half alert's Android side (SPEC-HALFTIME): the switch, the alarm that wakes the watcher for the next
 * followed game, and one reading of a game's live state. Halftime decides; HalftimeService watches; HalftimeCard shows.
 */
final class HalftimeWatch {
    private HalftimeWatch() { }

    static final String PREF = "halftime";
    private static final int ALARM = 41;

    static boolean on(Context c) { return settings(c).getBoolean(PREF, false); }

    static void set(Context c, boolean on) {
        settings(c).edit().putBoolean(PREF, on).commit();
        arm(c);
        try { Updater.schedule(c); } catch (Exception ignored) { }  // fixtures kept current for the alert, rows or not
    }

    private static SharedPreferences settings(Context c) { return c.getSharedPreferences("settings", Context.MODE_PRIVATE); }

    /** Fanela may draw over other apps (the card); without it the alert is a plain system message. */
    static boolean canDraw(Context c) { return Settings.canDrawOverlays(c); }

    /** The TV has Android's "Display over other apps" screen for Fanela (some Google TV builds have none). */
    static boolean hasPermissionScreen(Context c) { return permissionIntent(c) != null; }

    /** Android's screen for the permission, Fanela's own page when the TV has one, else the list. null: none. */
    static Intent permissionIntent(Context c) {
        Intent own = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + c.getPackageName()));
        if (own.resolveActivity(c.getPackageManager()) != null) return own;
        Intent list = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
        return list.resolveActivity(c.getPackageManager()) != null ? list : null;
    }

    /**
     * Sets (or cancels) the one alarm: the watcher's start for the next followed game. A game already open starts the
     * watcher now. The alarm doesn't wake a TV that is off; it arrives when the TV wakes and the watcher sees what is
     * left. Called after every refresh, at boot, after an update, and when the switch changes.
     */
    static void arm(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = alarmIntent(c);
        if (!on(c)) { am.cancel(pi); HalftimeService.forget(c); return; }
        long now = System.currentTimeMillis(), at = Halftime.nextOpen(Store.load(c), now, HalftimeService.done(c));
        if (at == Long.MAX_VALUE) { am.cancel(pi); return; }
        if (at <= now) { if (!HalftimeService.start(c)) watchdog(c); return; }  // refused: the alarm tries again
        alarm(am, at, 60000L, pi);
    }

    /** A watchdog while the watcher runs: should its process die, the alarm starts it again in two minutes. */
    static void watchdog(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) alarm(am, System.currentTimeMillis() + 120000L, 30000L, alarmIntent(c));
    }

    /**
     * An alarm that does not wake a sleeping TV (RTC: a dark screen gets no card anyway). Exact where Android lets the
     * app (12 and later stretch a short window to 10 minutes, and an exact alarm is also what lets the watcher start
     * from the background there); else a short window, which Android 8 to 11 keep.
     */
    private static void alarm(AlarmManager am, long at, long window, PendingIntent pi) {
        try {
            if (Build.VERSION.SDK_INT >= 31 && am.canScheduleExactAlarms()) { am.setExact(AlarmManager.RTC, at, pi); return; }
        } catch (SecurityException ignored) { }
        am.setWindow(AlarmManager.RTC, at, window, pi);
    }

    private static PendingIntent alarmIntent(Context c) {
        Intent i = new Intent(c, HalftimeService.Alarm.class);
        return PendingIntent.getBroadcast(c, ALARM, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    /** Fanela itself is on screen: its own screens show the game live, no card over them. */
    static boolean fanelaOnScreen(Context c) {
        ActivityManager am = (ActivityManager) c.getSystemService(Context.ACTIVITY_SERVICE);
        if (am == null) return false;
        List<ActivityManager.RunningAppProcessInfo> ps = am.getRunningAppProcesses();
        if (ps == null) return false;
        int me = android.os.Process.myPid();
        for (ActivityManager.RunningAppProcessInfo p : ps)
            if (p.pid == me) return p.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND;
        return false;
    }

    // ---------- one reading ----------

    /** Debug builds: the rehearsal game's scripted feed (DebugReceiver HALFTIME). */
    static volatile String fakeDetail;
    static volatile long fakeBreakFrom;

    /** A game's live state now, and the feed's own moment for the start of its break (0: none). */
    static final class Reading {
        Match m;
        long breakFrom;
    }

    /** read()'s answer for a game no live feed knows (a guide's or TheSportsDB's only): the watcher lets it go. */
    static final Reading NO_FEED = new Reading();

    /**
     * How late each feed reports a change, measured on 14 December 2026 against ESPN's own whistle times (four games):
     * SofaScore 2 to 20 s, ESPN's scoreboard 26 to 53 s. A break first seen in a feed began about this long before.
     */
    static final long SOFA_LAG = 10000L, FEED_LAG = 35000L;

    /** SofaScore said no (403 or 429, or no answer): it is left alone until then, and the clubs' own feeds answer. */
    private static volatile long sofaRestUntil;

    /**
     * The game's state now. The club's own live feed (ESPN, NBA, EuroLeague) while the break is far off; SofaScore, which
     * is 20 to 30 s quicker, only for the last minutes of the break (sharp) and for games no other feed has, so its
     * requests stay few: a site that is asked too often shuts the door (it did on 14 December, to a test recorder).
     * null: no answer this time.
     */
    static Reading read(Context c, Match m, boolean sharp) {
        long now = System.currentTimeMillis();
        Reading r = new Reading();
        if (BuildConfig.DEBUG && m.key.contains("|test:")) {  // DebugReceiver's rehearsal game: the feed it scripts
            if (fakeDetail == null) return null;
            r.m = m.copy();
            r.m.state = "FT".equals(fakeDetail) ? "post" : "in";
            r.m.detail = fakeDetail;
            r.breakFrom = fakeBreakFrom;
            return r;
        }
        boolean own = "espn".equals(m.source) || "nba".equals(m.source) || "el".equals(m.source) || "ec".equals(m.source);
        long id = (sharp || !own) && now >= sofaRestUntil ? SofaFeed.eventNear(c, m) : 0;
        if (id > 0) {
            try {
                Match n = SofaFeed.asMatch(m, SofaFeed.liveEvent(String.valueOf(id)), now);
                if (n != null) return reading(r, n, now, SOFA_LAG);
            } catch (Exception e) {
                sofaRestUntil = now + 20 * 60000L;  // blocked or down: the own feed for the next 20 minutes
            }
        }
        if (!own) return id > 0 || now < sofaRestUntil ? null : NO_FEED;
        try {
            Match n = "espn".equals(m.source) ? Sources.espnLive(m, null) : "nba".equals(m.source) ? Sources.nbaLive(m, null)
                : Sources.euroLive(m);
            if (n == null) return null;
            if (!m.club.equals(n.club) && n.club != null) n.clubIsHome = !n.clubIsHome;
            return reading(r, n, now, FEED_LAG);
        } catch (Exception e) {
            return null;
        }
    }

    /** A reading from a feed this many seconds late: a break it shows began about then (SofaScore's own break moment is
     * the first half's start, not the break's: checked 14 December, so the lag is the better guess). */
    private static Reading reading(Reading r, Match n, long now, long lag) {
        r.m = n;
        r.breakFrom = Halftime.isBreak(n) ? now - lag : 0;
        return r;
    }

    static boolean modern() { return Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE; }
}
