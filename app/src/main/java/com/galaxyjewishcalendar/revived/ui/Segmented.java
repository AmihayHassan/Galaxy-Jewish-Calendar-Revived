package com.galaxyjewishcalendar.revived.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.IntConsumer;

/** Choose one of a few labels: a thumb slides to the chosen one while the two label colours cross-fade (same motion as the home calendar switch). */
final class Segmented extends FrameLayout {
    private final TextView[] pills;
    private final LinearLayout row;
    private final View thumb;
    private int sel;
    private ValueAnimator anim;
    private IntConsumer onPick;

    Segmented(Context c, String[] labels, int heightDp) {
        super(c);
        setBackground(Ui.round(c, Colors.BG, heightDp / 2f + 4));
        setPadding(Ui.dpi(c, 4), Ui.dpi(c, 4), Ui.dpi(c, 4), Ui.dpi(c, 4));
        thumb = new View(c);
        thumb.setBackground(Ui.round(c, Colors.SELECTED, heightDp / 2f));
        thumb.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(thumb, new LayoutParams(0, Ui.dpi(c, heightDp), Gravity.CENTER_VERTICAL));
        row = new LinearLayout(c);
        addView(row, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, heightDp)));
        pills = new TextView[labels.length];
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView t = Widgets.text(c, 15, i == 0 ? Colors.WHITE : Colors.GRAY, Typeface.create("sans-serif-medium", Typeface.NORMAL));
            t.setText(labels[i]);
            t.setGravity(Gravity.CENTER);
            t.setClickable(true);
            t.setOnClickListener(v -> { if (idx != sel && onPick != null) onPick.accept(idx); });
            pills[i] = t;
            row.addView(t, new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1));
        }
        addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (anim == null) place(); });
    }

    void setOnPick(IntConsumer l) { onPick = l; }

    int selected() { return sel; }

    float thumbShift() { return thumb.getTranslationX(); } // for tests

    private float thumbX(int i) { return row.getLeft() + pills[i].getLeft() - thumb.getLeft(); }

    private void place() {
        if (pills[0].getWidth() == 0) return;
        if (thumb.getLayoutParams().width != pills[0].getWidth()) { thumb.getLayoutParams().width = pills[0].getWidth(); thumb.requestLayout(); }
        thumb.setTranslationX(thumbX(sel));
    }

    /** Choose pill {@code i}; {@code animate} slides the thumb there (restarts from where it is when tapped mid-way). */
    void select(int i, boolean animate) {
        int from = sel;
        if (anim != null) anim.cancel();
        anim = null;
        sel = i;
        for (int k = 0; k < pills.length; k++) { pills[k].setSelected(k == i); pills[k].setTypeface(Typeface.create("sans-serif-medium", k == i ? Typeface.BOLD : Typeface.NORMAL)); }
        if (!animate || !Motion.enabled(getContext()) || from == i || pills[0].getWidth() == 0) {
            for (int k = 0; k < pills.length; k++) pills[k].setTextColor(k == i ? Colors.WHITE : Colors.GRAY);
            place();
            return;
        }
        float x0 = thumb.getTranslationX(), x1 = thumbX(i);
        int on0 = pills[i].getCurrentTextColor(), off0 = pills[from].getCurrentTextColor();
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(Motion.CONTROL);
        a.setInterpolator(Motion.FAST_OUT_SLOW_IN);
        a.addUpdateListener(u -> {
            float f = (float) u.getAnimatedValue();
            thumb.setTranslationX(x0 + (x1 - x0) * f);
            pills[i].setTextColor(AmtView.mix(on0, Colors.WHITE, f));
            pills[from].setTextColor(AmtView.mix(off0, Colors.GRAY, f));
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator x) { if (anim == a) { anim = null; place(); } }
        });
        anim = a;
        a.start();
    }
}
