package app.fanela.tv;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * The sport sheet (SPEC-SPORT-CHOICE 4): OK on a club that has a football and a basketball side asks which games the
 * viewer wants to see. A scrim over the page and one centred panel (880 wide, surface1, radius 28): the club's crest on
 * its ivory squircle, its name, the question, then the three options (football and basketball, football only,
 * basketball only) and, for a followed club, "Stop following"; the footer says where to change it later. Nothing is
 * written until an option is pressed (Listener); Back closes it as it is. Focus stays in the rows: Up / Down, no wrap.
 */
final class SportSheet extends FrameLayout {
    static final float W = 880, X = 520, ROW_W = 768, ROW_H = 92, ROW_X = 56, ROW_Y = 184, ROW_STEP = 104, STOP_Y = 508;
    static final String STOP = "stop";
    /** The options' fixed order. */
    static final String[] CHOICES = {Teams.BOTH, Teams.FC, Teams.BC};

    interface Listener { void chosen(String choice); }

    final Teams.Club club;
    final float h, top;
    final List<Option> rows = new ArrayList<>();
    private final View scrim;
    private final Panel panel;
    private final FrameLayout group;
    private Option stop;

    /** The label of a choice ("Football only"). */
    static String words(String choice) {
        return I18n.t(Teams.FC.equals(choice) ? "sport_fc" : Teams.BC.equals(choice) ? "sport_bc" : "sport_both");
    }

    /**
     * The option focused when the sheet opens: the club's own choice when it is followed; else "Basketball only" from
     * a basketball league's grid, else sport_default.
     */
    static String firstFocus(String current, boolean basketballGrid, String sportDefault) {
        if (current != null) return current;
        return basketballGrid ? Teams.BC : sportDefault;
    }

    /** The panel's height: 590 with three options, 706 with "Stop following" too. */
    static float height(boolean followed) { return followed ? 706 : 590; }

    /** current: the followed club's choice (null: not followed, no "Stop following"); crest: the tile's, or null. */
    SportSheet(Context c, Teams.Club club, Bitmap crest, String current, final Listener l) {
        super(c);
        this.club = club;
        h = height(current != null);
        top = (Ui.H - h) / 2;
        setClipChildren(false);
        scrim = new SettingsViews.Scrim(c);
        addView(scrim, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        panel = new Panel(c, club, crest, h);
        addView(panel, AppViews.at(c, X, top, W, h));
        // the three options are one single-choice group for screen readers ("selected, 2 of 3")
        group = new FrameLayout(c);
        group.setClipChildren(false);
        group.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setCollectionInfo(AccessibilityNodeInfo.CollectionInfo.obtain(CHOICES.length, 1, false,
                    AccessibilityNodeInfo.CollectionInfo.SELECTION_MODE_SINGLE));
            }
        });
        addView(group, AppViews.at(c, X + ROW_X, top + ROW_Y, ROW_W, ROW_STEP * (CHOICES.length - 1) + ROW_H));
        for (int i = 0; i < CHOICES.length; i++) {
            final String ch = CHOICES[i];
            Option o = new Option(c, ch, words(ch), i, ch.equals(current));
            o.setOnClickListener(new OnClickListener() { public void onClick(View v) { l.chosen(ch); } });
            group.addView(o, AppViews.at(c, 0, i * ROW_STEP, ROW_W, ROW_H));
            rows.add(o);
        }
        if (current != null) {
            stop = new Option(c, STOP, I18n.t("sport_stop"), -1, false);
            stop.setOnClickListener(new OnClickListener() { public void onClick(View v) { l.chosen(STOP); } });
            addView(stop, AppViews.at(c, X + ROW_X, top + STOP_Y, ROW_W, ROW_H));
            rows.add(stop);
        }
        if (android.os.Build.VERSION.SDK_INT >= 28) setAccessibilityPaneTitle(club.label() + ". " + I18n.t("sport_q"));
    }

    void setScrimClick(OnClickListener l) { scrim.setOnClickListener(l); }

    /**
     * The club's crest arrived after the sheet opened (a sheet reopened after re-creation, or OK pressed before the
     * tile had its crest): it takes the monogram's place.
     */
    void crest(Bitmap b) {
        if (b == null || b == panel.crest) return;
        panel.crest = b;
        panel.invalidate();
    }

    /** The row of a choice (or STOP); null when the sheet has none. */
    Option row(String choice) {
        for (Option o : rows) if (o.choice.equals(choice)) return o;
        return null;
    }

    /** Up / Down move one row, no wrap; Left / Right do nothing. null: nothing that way. */
    View move(View from, int dir) {
        int i = rows.indexOf(from);
        if (i < 0) return rows.get(0);
        int to = SportSheet.step(i, rows.size(), dir);
        return to == i ? null : rows.get(to);
    }

    /** The row reached from row i of n by a D-pad direction (SettingsLogic.UP / DOWN); i itself when it goes nowhere. */
    static int step(int i, int n, int dir) {
        if (dir == SettingsLogic.UP) return Math.max(0, i - 1);
        if (dir == SettingsLogic.DOWN) return Math.min(n - 1, i + 1);
        return i;
    }

    /** Opens: scrim and panel fade in over 160 ms, the panel and its rows rising 16 px (no motion with animations off). */
    void open() {
        float rise = Ui.PUSH_RISE * Ui.scale(getContext());
        setAlpha(0);
        animate().alpha(1).setDuration(Ui.WATCH_MS).setInterpolator(Ui.FAST_OUT_SLOW_IN).start();
        for (View v : new View[]{panel, group, stop}) {
            if (v == null) continue;
            v.setTranslationY(rise);
            v.animate().translationY(0).setDuration(Ui.WATCH_MS).setInterpolator(Ui.FAST_OUT_SLOW_IN).start();
        }
    }

    /** Closes: a 120 ms fade, then end runs. */
    void close(Runnable end) {
        animate().cancel();
        animate().alpha(0).setDuration(Ui.SWAP_MS).setInterpolator(Ui.FAST_OUT_SLOW_IN).withEndAction(end).start();
    }

    /** The panel behind the rows: the crest, the name, the question and the footer hint. */
    private static final class Panel extends AppViews.Spec {
        private final Teams.Club club;
        Bitmap crest;
        private final float h;

        Panel(Context c, Teams.Club club, Bitmap crest, float h) {
            super(c);
            this.club = club; this.crest = crest; this.h = h;
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);  // the pane title says it
        }

        @Override void paint(Canvas cv) {
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(Ui.S1);
            cv.drawRoundRect(new RectF(0, 0, W, h), 28, 28, p);
            // the tile's ivory squircle at 96 (radius 26, crest fitted in 72), its shadow scaled
            RectF sq = new RectF(56, 52, 152, 148);
            float k = 96f / 116f;
            SettingsViews.shadow(cv, sq, 26, 8 * k, 20 * k, 0.4f);
            p.setColor(SettingsViews.IVORY);
            cv.drawRoundRect(sq, 26, 26, p);
            if (crest == null || crest.isRecycled()) AppArt.monogram(cv, club.name, sq.centerX(), sq.centerY(), 96, false, 1);
            else {
                float f = Math.min(72f / crest.getWidth(), 72f / crest.getHeight());
                float cw = crest.getWidth() * f, ch = crest.getHeight() * f;
                cv.drawBitmap(crest, null, new RectF(sq.centerX() - cw / 2, sq.centerY() - ch / 2, sq.centerX() + cw / 2, sq.centerY() + ch / 2),
                    new Paint(AppArt.FILTER));
            }
            Paint name = Ui.paint(Ui.BOLD, 48, Ui.TXT);
            cv.drawText(Cards.ellipsize(name, club.label(), 644), 180, Ui.baselineTop(Ui.BOLD, 48, 54, 53), name);
            Paint q = Ui.paint(Ui.REGULAR, 28, Ui.alpha(Ui.TXT, 0.68f));
            cv.drawText(Cards.ellipsize(q, I18n.t("sport_q"), 644), 180, Ui.baselineTop(Ui.REGULAR, 28, 111, 36), q);
            Paint hint = Ui.paint(Ui.REGULAR, 24, Ui.alpha(Ui.TXT, 0.55f));
            cv.drawText(Cards.ellipsize(hint, I18n.t("sport_hint"), W - 112), 56, Ui.baselineTop(Ui.REGULAR, 24, h - 48 - 30, 30), hint);
        }
    }

    /**
     * An option row (768 x 92, radius 18, surface2; surface3 focused, the ring is the FocusLayer's; no scale): the two
     * sport glyphs in fixed slots (bright when the option includes the sport), the label, and the check badge on the
     * followed club's current choice. "Stop following" has the label alone.
     */
    static final class Option extends AppViews.Cell {
        final String choice, label;
        final int index;
        final boolean current;

        Option(Context c, String choice, String label, int index, boolean current) {
            super(c);
            this.choice = choice; this.label = label; this.index = index; this.current = current;
            setTag("sport:" + choice);
            setContentDescription(label);
        }

        @Override float radius() { return 18; }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            if (index < 0) { info.setClassName(android.widget.Button.class.getName()); return; }
            info.setClassName(android.widget.RadioButton.class.getName());
            info.setCheckable(true);
            info.setChecked(current);
            info.setCollectionItemInfo(AccessibilityNodeInfo.CollectionItemInfo.obtain(index, 1, 0, 1, false, current));
        }

        @Override void paint(Canvas cv) {
            float w = w(), h = h(), cy = h / 2;
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(AppViews.blend(Ui.S2, Ui.S3, focus));
            cv.drawRoundRect(new RectF(0, 0, w, h), 18, 18, p);
            if (index >= 0) {
                AppKit.sport(cv, "FC", 51, cy, 30, Ui.alpha(0xFFFFFFFF, Teams.BC.equals(choice) ? 0.26f : 0.92f));
                AppKit.sport(cv, "BC", 91, cy, 30, Ui.alpha(0xFFFFFFFF, Teams.FC.equals(choice) ? 0.26f : 0.92f));
            }
            Paint t = Ui.paint(Ui.MEDIUM, 32, Ui.TXT);
            cv.drawText(Cards.ellipsize(t, label, w - 130 - 102), 130, Ui.baseline(Ui.MEDIUM, 32, cy), t);
            if (current) SettingsViews.checkBadge(cv, w - 58, cy, 44);
        }
    }
}
