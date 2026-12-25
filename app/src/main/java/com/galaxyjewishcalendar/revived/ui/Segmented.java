package com.galaxyjewishcalendar.revived.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Paint;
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
 * (the home calendar switch and the date picker's use the same one).
 */
final class Segmented extends FrameLayout {
    private final TextView[] pills;
    private final LinearLayout row;
    private final View thumb;
    private final int slop;
    private final long duration;
    private int sel;
    private ValueAnimator anim;
    private IntConsumer onPick;
    private float downX, thumbStart;
    private boolean dragging;

    /** Fills the width it is given: equal pills, body-size labels, 4 dp around the thumb. */
    Segmented(Context c, String[] labels, int heightDp) { this(c, labels, heightDp, Type.BODY, 4, false, Motion.CONTROL); }

    /**
     * {@code fit}: as wide as its labels, each pill as wide as the widest bold label plus 10 dp on each side (one thumb fits either and
     * the bold label never rewraps). Pills are at least {@code heightDp} tall and grow with a large system font; the thumb follows.
     */
    Segmented(Context c, String[] labels, int heightDp, float textSp, int padDp, boolean fit, long duration) {
        super(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        this.duration = duration;
        setBackground(Ui.round(c, Colors.SURFACE, heightDp / 2f + padDp));
        setPadding(Ui.dpi(c, padDp), Ui.dpi(c, padDp), Ui.dpi(c, padDp), Ui.dpi(c, padDp));
        thumb = new View(c);
        thumb.setBackground(Ui.round(c, Colors.PRIMARY_CONTAINER, heightDp / 2f));
        thumb.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        addView(thumb, new LayoutParams(0, Ui.dpi(c, heightDp), Gravity.CENTER_VERTICAL));
        row = new LinearLayout(c);
        addView(row, new LayoutParams(fit ? LayoutParams.WRAP_CONTENT : LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        pills = new TextView[labels.length];
        int pillW = 0;
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView t = Widgets.text(c, textSp, i == 0 ? Colors.ON_SURFACE : Colors.ON_SURFACE_DIM, Typeface.create("sans-serif-medium", Typeface.NORMAL));
            t.setText(labels[i]);
            t.setGravity(Gravity.CENTER);
            t.setMinHeight(Ui.dpi(c, heightDp));
            t.setClickable(true);
            t.setOnClickListener(v -> { if (idx != sel && onPick != null) onPick.accept(idx); });
            pills[i] = t;
            Paint bold = new Paint(t.getPaint());
            bold.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
            pillW = Math.max(pillW, (int) Math.ceil(bold.measureText(labels[i])) + 2 * Ui.dpi(c, 10));
        }
        for (TextView t : pills) row.addView(t, fit ? new LinearLayout.LayoutParams(pillW, LayoutParams.MATCH_PARENT) : new LinearLayout.LayoutParams(0, LayoutParams.MATCH_PARENT, 1));
        addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> { if (anim == null && !dragging) place(); });
    }

    void setOnPick(IntConsumer l) { onPick = l; }

    int selected() { return sel; }

    private int first; // the first pill shown

    /** Takes the first pill out (or puts it back); the others share the width. */
    void hideFirst(boolean hide) {
        first = hide ? 1 : 0;
        pills[0].setVisibility(hide ? GONE : VISIBLE);
    }

    float thumbShift() { return thumb.getTranslationX(); } // for tests

    private float thumbX(int i) { return row.getLeft() + pills[i].getLeft() - thumb.getLeft(); }

    private void place() {
        if (pills[first].getWidth() == 0) return;
        fitThumb();
        thumb.setTranslationX(thumbX(sel));
    }

    /** The thumb has the size of a pill. */
    private void fitThumb() {
        LayoutParams lp = (LayoutParams) thumb.getLayoutParams();
        TextView p = pills[first];
        if (lp.width != p.getWidth() || lp.height != p.getHeight()) { lp.width = p.getWidth(); lp.height = p.getHeight(); thumb.requestLayout(); }
    }

    /** Stops a running slide where it is (its end must not jump the thumb to the old target first). */
    private void stop() {
        ValueAnimator a = anim;
        anim = null;
        if (a != null) a.cancel();
    }

    /** The pill whose slot the thumb's middle is over. */
    private int nearest() {
        int best = first;
        float bd = Float.MAX_VALUE;
        for (int i = first; i < pills.length; i++) {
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
                    stop();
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
                float lo = Math.min(thumbX(first), thumbX(pills.length - 1)), hi = Math.max(thumbX(first), thumbX(pills.length - 1));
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
        stop();
        sel = i;
        for (int k = 0; k < pills.length; k++) { pills[k].setSelected(k == i); pills[k].setTypeface(Typeface.create("sans-serif-medium", k == i ? Typeface.BOLD : Typeface.NORMAL)); }
        if (pills[first].getWidth() == 0 || dragging) { for (int k = 0; k < pills.length; k++) pills[k].setTextColor(k == i ? Colors.ON_SURFACE : Colors.ON_SURFACE_DIM); place(); return; }
        fitThumb();
        float x0 = thumb.getTranslationX(), x1 = thumbX(i);
        if (!animate || !Motion.enabled(getContext()) || Math.abs(x1 - x0) < 0.5f) {
            for (int k = 0; k < pills.length; k++) pills[k].setTextColor(k == i ? Colors.ON_SURFACE : Colors.ON_SURFACE_DIM);
            place();
            return;
        }
        int[] c0 = new int[pills.length];
        for (int k = 0; k < pills.length; k++) c0[k] = pills[k].getCurrentTextColor();
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(duration);
        a.setInterpolator(Motion.STANDARD);
        a.addUpdateListener(u -> {
            float f = (float) u.getAnimatedValue();
            thumb.setTranslationX(x0 + (x1 - x0) * f);
            for (int k = 0; k < pills.length; k++) pills[k].setTextColor(AmtView.mix(c0[k], k == i ? Colors.ON_SURFACE : Colors.ON_SURFACE_DIM, f));
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator x) { if (anim == a) { anim = null; place(); } }
        });
        anim = a;
        a.start();
    }
}
