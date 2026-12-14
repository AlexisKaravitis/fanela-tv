package app.fanela.tv;

import android.os.SystemClock;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.widget.Toast;

/**
 * The second-half card (SPEC-HALFTIME): a small graphite card at the top right of whatever is on the TV, inside the
 * safe area. Left the score unit in fixed positions (home crest, score, away crest), a hairline, then the live dot
 * and the eyebrow ("SECOND HALF") over the line ("Starting soon" / "Under way"). It never takes the remote (not
 * focusable, not touchable), makes no sound, and fades after 10 s. A "started" that arrives while "soon" is up changes
 * it in place. Without the overlay permission: a plain system message with the same words.
 */
final class HalftimeCard {
    private HalftimeCard() { }

    /** On the 1920 canvas: the card's height, radius, insets, the crest box and the shadow margin around it. */
    static final float H = 116, R = 28, PAD = 30, CREST = 52, GAP = 14, RULE_GAP = 26, SHADOW = 28;
    static final long HOLD_MS = 10000L;

    /** The crests, decoded off the main thread before the card goes up. */
    static final class Art {
        AppArt.Decal home, away;

        static Art of(Context c, Match m) {
            Ui.fonts(c);
            Art a = new Art();
            try { a.home = AppArt.crest(c, m.homeCrest, m.home, CREST, true, true); } catch (Throwable ignored) { }
            try { a.away = AppArt.crest(c, m.awayCrest, m.away, CREST, true, true); } catch (Throwable ignored) { }
            return a;
        }
    }

    private static Card current;
    private static long currentSince;
    /** Cards for other games, waiting for the one on screen to leave (two followed games restarting together). */
    private static final java.util.ArrayDeque<Runnable> waiting = new java.util.ArrayDeque<>();

    /**
     * The sample card's game: the favourite club's (else any followed club's) latest result, else its next game at 0–0;
     * football first, as the "soon" card is football's. null: nothing followed yet.
     */
    static Match sample(Context c) {
        java.util.List<Match> all = Store.load(c);
        String fav = Teams.favourite(c);
        Match best = null;
        int bestRank = Integer.MAX_VALUE;
        for (Match m : all) {
            if (!"FC".equals(m.team) && !"BC".equals(m.team)) continue;
            int rank = (fav != null && fav.equals(m.club) ? 0 : 4) + ("FC".equals(m.team) ? 0 : 2) + (m.listedResult() && m.hasScore() ? 0 : 1);
            if (best == null || rank < bestRank || (rank == bestRank && (m.hasScore() ? m.start > best.start : m.start < best.start))) {
                best = m; bestRank = rank;
            }
        }
        if (best == null) return null;
        Match m = best.copy();
        m.team = "FC".equals(m.team) ? "FC" : "BC";
        if (!m.hasScore()) { m.hs = "0"; m.as = "0"; }
        return m;
    }

    /** Main thread. Puts the card up, or changes the one already up. */
    static void show(Context c, Match m, Halftime.Show s, Art art) {
        I18n.load(c);
        String eyebrow = I18n.t("BC".equals(m.team) ? "ht_eyebrow_bc" : "ht_eyebrow");
        String line = I18n.t(s == Halftime.Show.SOON ? "ht_soon" : s == Halftime.Show.STARTED ? ("BC".equals(m.team) ? "ht_started_bc" : "ht_started") : "ht_sample");
        String label = I18n.t("BC".equals(m.team) ? "ht_label_bc" : "ht_label");
        announce(c, label, line, m);
        if (!HalftimeWatch.canDraw(c)) {
            Toast.makeText(c.getApplicationContext(), toastText(label, line, m), Toast.LENGTH_LONG).show();
            return;
        }
        if (current != null && SystemClock.uptimeMillis() - currentSince > HOLD_MS + 5000L) current.remove();  // never stuck
        if (current != null) {
            if (current.same(m) && !current.leaving) { current.update(m, eyebrow, line, art); currentSince = SystemClock.uptimeMillis(); return; }
            final Context app = c.getApplicationContext();  // another game: after this card, never over it
            waiting.add(new Runnable() { public void run() { show(app, m, s, art); } });
            return;
        }
        WindowManager wm = (WindowManager) c.getSystemService(Context.WINDOW_SERVICE);
        if (wm == null) return;
        Card v = new Card(c.getApplicationContext(), m, eyebrow, line, art);
        float s0 = Ui.scale(c);
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
            Math.round((v.cardW() + 2 * SHADOW) * s0), Math.round((H + 2 * SHADOW) * s0),
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
                | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.END;
        lp.x = Math.round((Ui.SAFE_X - SHADOW) * s0);
        lp.y = Math.round((Ui.SAFE_Y - SHADOW) * s0);
        lp.setTitle("Fanela");
        try {
            wm.addView(v, lp);
        } catch (Exception e) {  // the permission went between the check and now
            Toast.makeText(c.getApplicationContext(), toastText(label, line, m), Toast.LENGTH_LONG).show();
            return;
        }
        current = v;
        currentSince = SystemClock.uptimeMillis();
        v.enter(wm);
    }

    /** The plain message and the spoken words: "Second half · Under way", then the score line. */
    static String toastText(String label, String line, Match m) {
        return label + " · " + line + "\n" + m.scoreLine();
    }

    /** Screen readers hear it too: the card is not focusable, so it is announced. */
    private static void announce(Context c, String label, String line, Match m) {
        AccessibilityManager am = (AccessibilityManager) c.getSystemService(Context.ACCESSIBILITY_SERVICE);
        if (am == null || !am.isEnabled()) return;
        AccessibilityEvent e = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_ANNOUNCEMENT);
        e.getText().add(toastText(label, line, m));
        e.setPackageName(c.getPackageName());
        e.setClassName(HalftimeCard.class.getName());
        try { am.sendAccessibilityEvent(e); } catch (Exception ignored) { }
    }

    /** The card itself, drawn on the 1920 canvas (AppViews.Spec), with its shadow margin around it. */
    static final class Card extends AppViews.Spec {
        private Match m;
        private String eyebrow, line;
        private Art art;
        private float pulse = 1f, swap = 1f;
        private ValueAnimator dot;
        private WindowManager wm;
        private final Runnable leave = new Runnable() { public void run() { leave(); } };

        Card(Context c, Match m, String eyebrow, String line, Art art) {
            super(c);
            this.m = m; this.eyebrow = eyebrow; this.line = line; this.art = art;
            setAlpha(0f);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);  // announced instead (it can't take focus)
        }

        private Paint score() { return Ui.paint(Ui.COND_BOLD, 50, Ui.TXT); }
        private Paint eyebrowPaint() { return AppKit.caps(Ui.BOLD, 22, Ui.alpha(Ui.TXT, Ui.A2), Ui.TRACK_EYEBROW); }
        private Paint linePaint() { return Ui.paint(Ui.MEDIUM, 32, Ui.TXT); }
        private String scoreText() { return (m.hs == null ? "0" : m.hs) + "–" + (m.as == null ? "0" : m.as); }

        /** The card's width: the score unit, the rule, and the wider of the two text lines (both states, so it never jumps). */
        float cardW() {
            float unit = CREST + GAP + score().measureText(scoreText()) + GAP + CREST;
            Paint l = linePaint();
            float text = Math.max(eyebrowPaint().measureText(eyebrow) + 22, Math.max(l.measureText(line),
                Math.max(l.measureText(I18n.t("ht_soon")), l.measureText(I18n.t("BC".equals(m.team) ? "ht_started_bc" : "ht_started")))));
            return PAD + unit + RULE_GAP + 2 + RULE_GAP + text + PAD + 6;
        }

        void enter(WindowManager wm) {
            this.wm = wm;
            setTranslationX(24 * s);
            animate().alpha(1f).translationX(0).setDuration(Ui.SWITCH_MS).setInterpolator(Ui.DECELERATE).start();
            dot = ValueAnimator.ofFloat(1f, 0.55f);
            dot.setDuration(Ui.PULSE_MS / 2);
            dot.setRepeatMode(ValueAnimator.REVERSE);
            dot.setRepeatCount(ValueAnimator.INFINITE);
            dot.addUpdateListener(a -> { pulse = (float) a.getAnimatedValue(); invalidate(); });
            dot.start();
            postDelayed(leave, HOLD_MS);
        }

        /** "Soon" became "started" (or a new score): the words cross-fade, and the card stays another 10 s. */
        void update(Match next, String eyebrow, String line, Art art) {
            this.m = next; this.eyebrow = eyebrow; this.art = art != null ? art : this.art;
            final String to = line;
            ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
            a.setDuration(Ui.SWAP_MS * 2);
            final boolean[] swapped = {false};
            a.addUpdateListener(x -> {
                float f = (float) x.getAnimatedValue();
                if (f >= 0.5f && !swapped[0]) { swapped[0] = true; this.line = to; }
                swap = Math.abs(1f - 2f * f);
                invalidate();
            });
            a.start();
            removeCallbacks(leave);
            animate().cancel();
            setAlpha(1f);
            postDelayed(leave, HOLD_MS);
        }

        boolean leaving;

        /** The same game as this card's (a "soon" turning "started"). */
        boolean same(Match o) { return m != null && o != null && Halftime.event(m).equals(Halftime.event(o)); }

        private void leave() {
            leaving = true;
            animate().alpha(0f).setDuration(Ui.PUSH_MS).withEndAction(new Runnable() { public void run() { remove(); } }).start();
        }

        private void remove() {
            if (dot != null) dot.cancel();
            removeCallbacks(leave);
            try { if (wm != null && isAttachedToWindow()) wm.removeView(this); } catch (Exception ignored) { }
            if (current != this) return;
            current = null;
            Runnable next = waiting.poll();
            if (next != null) postOnMain(next);
        }

        @Override void paint(Canvas cv) {
            float x0 = SHADOW, y0 = SHADOW, w = w() - 2 * SHADOW, cy = y0 + H / 2;
            RectF box = new RectF(x0, y0, x0 + w, y0 + H);
            Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
            bg.setColor(SportViews.GRAPHITE);  // opaque: over another app nothing may show through (a clock did, at 96 %)
            bg.setShadowLayer(14, 0, 8, 0x73000000);
            cv.drawRoundRect(box, R, R, bg);
            Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(2);
            ring.setColor(0x24FFFFFF);
            cv.drawRoundRect(box, R, R, ring);

            // the score unit, in fixed positions: home crest, score, away crest
            float x = x0 + PAD;
            crest(cv, art == null ? null : art.home, m.home, x + CREST / 2, cy);
            x += CREST + GAP;
            Paint sp = score();
            String sc = scoreText();
            cv.drawText(sc, x, Ui.baseline(Ui.COND_BOLD, 50, cy), sp);
            x += sp.measureText(sc) + GAP;
            crest(cv, art == null ? null : art.away, m.away, x + CREST / 2, cy);
            x += CREST + RULE_GAP;
            Paint rule = new Paint();
            rule.setColor(Ui.STROKE);
            cv.drawRect(x, cy - 30, x + 2, cy + 30, rule);
            x += 2 + RULE_GAP;

            // the live dot and the eyebrow, the line under them
            Paint d = new Paint(Paint.ANTI_ALIAS_FLAG);
            d.setColor(Ui.alpha(Ui.LIVE, pulse));
            float ey = cy - 16;
            cv.drawCircle(x + 6, ey - 8, 6, d);
            Paint ep = eyebrowPaint();
            cv.drawText(eyebrow, x + 22 - AppKit.lead(ep), ey, ep);
            Paint lp = linePaint();
            lp.setAlpha(Math.round(255 * swap));
            cv.drawText(line, x, cy + 30, lp);
        }

        private void crest(Canvas cv, AppArt.Decal dcl, String raw, float cx, float cy) {
            if (dcl != null) dcl.draw(cv, cx, cy, null);
            else AppArt.monogram(cv, raw, cx, cy, CREST);
        }
    }

    // ---------- the news note ----------

    /** How many times the home screen has shown the "New: second-half alert" note (at most twice). */
    static final String NEWS = "ht_news";

    /**
     * The note for the home screen, or null: shown the first two times Fanela opens after the update, to a viewer who
     * follows a club and hasn't turned the alert on. Counted when shown.
     */
    static News news(Context c) {
        android.content.SharedPreferences sp = c.getSharedPreferences("settings", Context.MODE_PRIVATE);
        if (sp.getInt(NEWS, 0) >= 2 || HalftimeWatch.on(c) || Teams.followed(c).isEmpty()) return null;
        sp.edit().putInt(NEWS, sp.getInt(NEWS, 0) + 1).apply();
        return new News(c);
    }

    /**
     * A quiet capsule at the foot of the home screen, in the event screen's foot-line look: "New: second-half alert ·
     * Settings > Options". It takes no keys and fades after 8 s.
     */
    static final class News extends AppViews.Spec {
        private final String main = I18n.t("ht_new"), sub = I18n.t("ht_new_where");

        News(Context c) {
            super(c);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            setFocusable(false);
            setAlpha(0f);
        }

        /** Fades in, stays 8 s, fades out and leaves its parent. */
        void play() {
            animate().alpha(1f).setStartDelay(1200).setDuration(Ui.SWITCH_MS).start();
            announceForAccessibility(main + ". " + sub);
            postDelayed(new Runnable() { public void run() {
                animate().alpha(0f).setStartDelay(0).setDuration(Ui.PUSH_MS).withEndAction(new Runnable() { public void run() {
                    if (getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) getParent()).removeView(News.this);
                }}).start();
            }}, 9200);
        }

        @Override void paint(Canvas cv) {
            Paint t = AppKit.text(Ui.MEDIUM, 30, SportViews.IVORY);
            Paint s2 = AppKit.text(Ui.REGULAR, 26, Ui.alpha(SportViews.IVORY, Ui.A2));
            String dot = "  \u00b7  ";
            float dotW = 12 + 14, w = dotW + t.measureText(main) + s2.measureText(dot + sub);
            float pad = 36, h = 72, cy = 1010, x0 = (Ui.W - w) / 2;
            Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
            bg.setColor(Ui.alpha(SportViews.GRAPHITE, 0.96f));
            bg.setShadowLayer(14, 0, 8, 0x73000000);
            RectF box = new RectF(x0 - pad, cy - h / 2, x0 + w + pad, cy + h / 2);
            cv.drawRoundRect(box, h / 2, h / 2, bg);
            Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
            ring.setStyle(Paint.Style.STROKE);
            ring.setStrokeWidth(2);
            ring.setColor(0x24FFFFFF);
            cv.drawRoundRect(box, h / 2, h / 2, ring);
            Paint d = new Paint(Paint.ANTI_ALIAS_FLAG);
            d.setColor(Ui.LIVE);
            cv.drawCircle(x0 + 6, cy, 6, d);
            float x = x0 + dotW, base = Ui.baseline(Ui.MEDIUM, 30, cy);
            cv.drawText(main, x, base, t);
            x += t.measureText(main);
            cv.drawText(dot + sub, x, base, s2);
        }
    }

    private static void postOnMain(Runnable r) { new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(r, 600); }
}
