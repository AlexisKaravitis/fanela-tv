package app.fanela.tv;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The second-half watcher (SPEC-HALFTIME): a short foreground service, from 40 minutes after a followed game's kick-off
 * until its second half has started (about half an hour), that reads the game on Halftime's rhythm and puts the card up.
 * One small request per look, none while the screen is off. Its state is kept in prefs, so a restart picks up the
 * break where it was. It stops itself as soon as no game is open and leaves the alarm set for the next one.
 */
public final class HalftimeService extends Service {
    private static final String CHANNEL = "watch", STATE = "halftime_watch";
    private static final int NOTE = 41;

    private HandlerThread thread;
    private Handler worker;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final Runnable look = new Runnable() { public void run() { look(); } };
    private volatile int lastStart;
    /** Answers missed in a row, per game (this run only): a feed that keeps failing is asked less often. */
    private final Map<String, Integer> misses = new HashMap<>();
    /** The running watcher, if any (this process): the switch going off wakes it rather than stopping it from outside. */
    private static volatile HalftimeService live;

    /** The alarm: starts the watcher (a foreground service may only start from here, never from a stale job). */
    public static final class Alarm extends BroadcastReceiver {
        @Override public void onReceive(Context c, Intent i) {
            if (HalftimeWatch.on(c) && !start(c)) HalftimeWatch.watchdog(c);  // refused: try again in a couple of minutes
        }
    }

    /** Starts the watcher; false when Android refused (a start from the background it does not allow): retry later. */
    static boolean start(Context c) {
        try {
            c.startForegroundService(new Intent(c, HalftimeService.class));
            return true;
        } catch (Exception e) {
            android.util.Log.w("Fanela", "halftime watcher not started: " + e);
            return false;
        }
    }

    /**
     * The switch went off: the watcher's state goes, and a running watcher looks at once and stops itself. Never
     * stopService from outside: on Android 8 and 9 that kills the app when a start is still on its way.
     */
    static void forget(Context c) {
        c.getSharedPreferences(STATE, MODE_PRIVATE).edit().clear().apply();
        HalftimeService s = live;
        if (s != null) s.kick();
    }

    private void kick() {
        Handler w = worker;
        if (w == null) return;
        w.removeCallbacks(look);
        w.post(look);
    }

    @Override public void onCreate() {
        super.onCreate();
        thread = new HandlerThread("halftime", android.os.Process.THREAD_PRIORITY_BACKGROUND);
        thread.start();
        worker = new Handler(thread.getLooper());
        live = this;
    }

    @Override public int onStartCommand(Intent intent, int flags, int id) {
        lastStart = id;
        foreground();
        worker.removeCallbacks(look);
        worker.post(look);
        return START_NOT_STICKY;  // the watchdog alarm restarts it, from the foreground rules' safe path
    }

    @Override public void onDestroy() {
        if (live == this) live = null;
        worker.removeCallbacksAndMessages(null);
        thread.quitSafely();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent i) { return null; }

    private void foreground() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null && nm.getNotificationChannel(CHANNEL) == null) {
            I18n.load(this);
            NotificationChannel ch = new NotificationChannel(CHANNEL, I18n.t("ht_channel"), NotificationManager.IMPORTANCE_MIN);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        I18n.load(this);
        Notification n = new Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.splash_mark)
            .setContentTitle(I18n.t("ht_watching"))
            .setOngoing(true)
            .setCategory(Notification.CATEGORY_SERVICE)
            .build();
        if (HalftimeWatch.modern()) startForeground(NOTE, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(NOTE, n);
    }

    // ---------- the loop ----------

    private void look() {
        Context c = getApplicationContext();
        long delay;
        try {
            delay = once(c);
        } catch (Throwable t) {  // never a crash over a TV's evening: look again in a minute
            android.util.Log.w("Fanela", "halftime look failed", t);
            delay = 60000L;
        }
        worker.removeCallbacks(look);  // a start that came during this look queued one: one loop, never two
        if (delay < 0) {
            if (HalftimeWatch.on(c)) HalftimeWatch.arm(c);  // the next game's alarm (or none); off: arm() cancelled it
            // only if no start came meanwhile (then its look is queued): stopping a pending start crashes Android 8 and 9
            if (stopSelfResult(lastStart)) return;
            worker.post(look);
            return;
        }
        HalftimeWatch.watchdog(c);
        worker.postDelayed(look, delay);
    }

    /** One look at every open game. Returns the wait until the next look, or -1 when nothing is open. */
    private long once(Context c) {
        if (!HalftimeWatch.on(c)) return -1;
        I18n.load(c);
        Where.load(c);
        long now = System.currentTimeMillis();
        List<Match> games = Halftime.games(Store.load(c), now);
        Map<String, Halftime.Watch> ws = load(c);
        boolean screen = Engine.screenOn(c);
        long next = Long.MAX_VALUE;
        boolean active = false;  // a game still being watched after this look
        for (Match m : games) {
            String ev = Halftime.event(m);
            Halftime.Watch w = ws.get(ev);
            if (w != null && w.done) continue;
            if (now < Halftime.opensAt(m)) { next = Math.min(next, Halftime.opensAt(m) - now); continue; }  // not yet: no state
            if (w == null) { w = Halftime.Watch.of(m); ws.put(ev, w); }
            w.start = m.start;  // a moved kick-off
            if (!screen) { active = true; next = Math.min(next, 60000L); continue; }  // no requests while the TV is dark
            // sharp: the last minutes of the break, when seconds count (SofaScore, quicker, is asked only then)
            boolean sharp = w.breakAt > 0 && now >= w.breakAt + Halftime.FAST_FROM - 30000L;
            HalftimeWatch.Reading r = HalftimeWatch.read(c, m, sharp);
            if (r == HalftimeWatch.NO_FEED) { w.done = true; continue; }  // no live feed knows this game: let it go at once
            Integer missed = misses.get(ev);
            misses.put(ev, r == null ? (missed == null ? 1 : missed + 1) : 0);
            Halftime.Show s = Halftime.step(w, r == null ? null : r.m, r == null ? 0 : r.breakFrom, now);
            if (s != Halftime.Show.NONE) show(c, m, r == null ? null : r.m, s);
            if (w.done) continue;  // settled now: it no longer keeps the watcher
            active = true;
            long poll = Halftime.nextPoll(w, now);
            if (r == null && misses.get(ev) >= 6) poll = Math.max(poll, 60000L);  // three minutes of silence: once a minute
            next = Math.min(next, Math.min(poll, Math.max(1000L, Halftime.soonAt(w) - now)));
        }
        if (!HalftimeWatch.on(c)) return -1;  // switched off during this look: nothing is written back
        prune(ws, now);
        save(c, ws);
        return keepFor(active, next);
    }

    /**
     * The wait before the next look, or -1 to stop: with nothing being watched and nothing opening within 5 minutes the
     * alarm takes over (a foreground service never sleeps for hours).
     */
    static long keepFor(boolean active, long next) {
        if (next == Long.MAX_VALUE) return -1;
        if (!active && next > 5 * 60000L) return -1;
        return Math.max(1000L, next);
    }

    private void show(final Context c, Match stored, Match fresh, final Halftime.Show s) {
        if (HalftimeWatch.fanelaOnScreen(c)) return;
        final Match m = stored.copy();
        if (fresh != null) { m.hs = fresh.hs; m.as = fresh.as; }
        final HalftimeCard.Art art = HalftimeCard.Art.of(c, m);  // crests ready here, off the main thread
        main.post(new Runnable() { public void run() { HalftimeCard.show(c, m, s, art); } });
    }

    // ---------- state ----------

    private static Map<String, Halftime.Watch> load(Context c) {
        Map<String, Halftime.Watch> out = new LinkedHashMap<>();
        for (Map.Entry<String, ?> e : c.getSharedPreferences(STATE, MODE_PRIVATE).getAll().entrySet()) {
            Halftime.Watch w = e.getValue() instanceof String ? Halftime.Watch.parse((String) e.getValue()) : null;
            if (w != null) out.put(w.key, w);
        }
        return out;
    }

    private static void save(Context c, Map<String, Halftime.Watch> ws) {
        SharedPreferences.Editor ed = c.getSharedPreferences(STATE, MODE_PRIVATE).edit().clear();
        for (Halftime.Watch w : ws.values()) ed.putString(w.key, w.line());
        ed.apply();
    }

    /** A game's watch is kept until it can no longer be caught (so a game once shown is never shown twice). */
    private static void prune(Map<String, Halftime.Watch> ws, long now) {
        List<String> gone = new ArrayList<>();
        for (Halftime.Watch w : ws.values()) if (now > w.start + Halftime.GIVE_UP) gone.add(w.key);
        for (String k : gone) ws.remove(k);
    }

    /** The games already settled: the card shown, or the game let go. */
    static java.util.Set<String> done(Context c) {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (Halftime.Watch w : load(c).values()) if (w.done) out.add(w.key);
        return out;
    }

    /** Debug builds: the state as lines (DebugReceiver). */
    static Map<String, String> dump(Context c) {
        Map<String, String> out = new HashMap<>();
        for (Halftime.Watch w : load(c).values()) out.put(w.key, w.line());
        return out;
    }
}
