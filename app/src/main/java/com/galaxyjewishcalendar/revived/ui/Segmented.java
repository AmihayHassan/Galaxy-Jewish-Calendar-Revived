package com.galaxyjewishcalendar.revived.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.IntConsumer;

/**
 * Choose one of a few labels by tapping one or by dragging the thumb: it slides to the chosen one while the label colours cross-fade
 * (the same motion as the home calendar switch).
 */
final class Segmented extends FrameLayout {
    private final TextView[] pills;
    private final LinearLayout row;
    private final View thumb;
    private final int slop;
    private int sel;
    private ValueAnimator anim;
    private IntConsumer onPick;
    private float downX, thumbStart;
    private boolean dragging;

    Segmented(Context c, String[] labels, int heightDp) {
        super(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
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
        addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (anim == null && !dragging) place(); });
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

    /** The pill whose slot the thumb's middle is over. */
    private int nearest() {
        int best = 0;
        float bd = Float.MAX_VALUE;
        for (int i = 0; i < pills.length; i++) {
            float d = Math.abs(thumbX(i) - thumb.getTranslationX());
            if (d < bd) { bd = d; best = i; }
        }
        return best;
    }

    // ---- dragging the thumb
    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: downX = e.getRawX(); dragging = false; return false;
            case MotionEvent.ACTION_MOVE:
                if (!dragging && Math.abs(e.getRawX() - downX) > slop) {
                    dragging = true;
                    if (anim != null) anim.cancel();
                    anim = null;
                    thumbStart = thumb.getTranslationX();
                    downX = e.getRawX();
                    getParent().requestDisallowInterceptTouchEvent(true);
                }
                return dragging;
            default: return false;
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN: return true;
            case MotionEvent.ACTION_MOVE: {
                if (!dragging) return true;
                float lo = Math.min(thumbX(0), thumbX(pills.length - 1)), hi = Math.max(thumbX(0), thumbX(pills.length - 1));
                thumb.setTranslationX(Math.max(lo, Math.min(hi, thumbStart + e.getRawX() - downX)));
                return true;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (dragging) {
                    dragging = false;
                    int i = e.getActionMasked() == MotionEvent.ACTION_UP ? nearest() : sel;
                    if (i != sel && onPick != null) onPick.accept(i); // the picker then calls select(), which glides the thumb the rest of the way
                    else select(sel, true);
                }
                return true;
            default: return true;
        }
    }

    /** Choose pill {@code i}; {@code animate} slides the thumb there from wherever it is (restarts when tapped mid-way). */
    void select(int i, boolean animate) {
        int from = sel;
        if (anim != null) anim.cancel();
        anim = null;
        sel = i;
        for (int k = 0; k < pills.length; k++) { pills[k].setSelected(k == i); pills[k].setTypeface(Typeface.create("sans-serif-medium", k == i ? Typeface.BOLD : Typeface.NORMAL)); }
        if (pills[0].getWidth() == 0 || dragging) { for (int k = 0; k < pills.length; k++) pills[k].setTextColor(k == i ? Colors.WHITE : Colors.GRAY); place(); return; }
        if (thumb.getLayoutParams().width != pills[0].getWidth()) { thumb.getLayoutParams().width = pills[0].getWidth(); thumb.requestLayout(); }
        float x0 = thumb.getTranslationX(), x1 = thumbX(i);
        if (!animate || !Motion.enabled(getContext()) || Math.abs(x1 - x0) < 0.5f) {
            for (int k = 0; k < pills.length; k++) pills[k].setTextColor(k == i ? Colors.WHITE : Colors.GRAY);
            place();
            return;
        }
        int[] c0 = new int[pills.length];
        for (int k = 0; k < pills.length; k++) c0[k] = pills[k].getCurrentTextColor();
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(Motion.CONTROL);
        a.setInterpolator(Motion.FAST_OUT_SLOW_IN);
        a.addUpdateListener(u -> {
            float f = (float) u.getAnimatedValue();
            thumb.setTranslationX(x0 + (x1 - x0) * f);
            for (int k = 0; k < pills.length; k++) pills[k].setTextColor(AmtView.mix(c0[k], k == i ? Colors.WHITE : Colors.GRAY, f));
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator x) { if (anim == a) { anim = null; place(); } }
        });
        anim = a;
        a.start();
    }
}
