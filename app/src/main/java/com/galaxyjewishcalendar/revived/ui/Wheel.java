package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.function.IntPredicate;

/**
 * Five-row wheel: drag (40 dp per step, down = previous value) with a short fling, tap a neighbour, or TalkBack scroll actions.
 * {@code onStep} returns false when the value cannot move that way; the wheel then stretches a little and springs back.
 */
final class Wheel extends LinearLayout {
    private static final int ROWS = 5;
    private final TextView[] rows = new TextView[ROWS];
    private final IntPredicate onStep;
    private int stepping; // +1/-1 while a step is being applied (setLabels then glides), else 0
    private final String name;
    private final int stepPx, slop;
    private VelocityTracker tracker;
    private float downY, lastY, acc;
    private boolean dragging;
    private int flingLeft, flingTotal, flingDir;
    private final Runnable fling = new Runnable() {
        @Override public void run() {
            if (flingLeft <= 0) return;
            if (!onStep.test(flingDir)) { flingLeft = 0; bump(flingDir < 0 ? 1 : -1); return; }
            flingLeft--;
            if (flingLeft > 0) postDelayed(this, 25 + 20L * (flingTotal - flingLeft) / flingTotal); // slows from 25 to ~45 ms
        }
    };

    Wheel(Context c, String name, IntPredicate onStep) {
        super(c);
        this.name = name;
        this.onStep = s -> { stepping = s; try { return onStep.test(s); } finally { stepping = 0; } };
        stepPx = Ui.dpi(c, 40);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        setOrientation(VERTICAL);
        setContentDescription(name);
        for (int i = 0; i < ROWS; i++) {
            int off = i - 2;
            TextView t = Widgets.text(c, off == 0 ? 24 : 19, off == 0 ? Colors.ON_SURFACE : Math.abs(off) == 1 ? Colors.ON_SURFACE_DIM : Colors.OUTLINE,
                    off == 0 ? Typeface.DEFAULT_BOLD : Widgets.medium());
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setFontFeatureSettings("tnum");
            t.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            rows[i] = t;
            addView(t, new LayoutParams(LayoutParams.MATCH_PARENT, stepPx));
        }
    }

    void setLabels(String[] labels) { setLabels(labels, 0); }

    /** New values for the five rows; {@code dir} (+1 = the date moved forward) says which way they glide when the middle value changed and no step is being applied. */
    void setLabels(String[] labels, int dir) {
        boolean changed = !labels[2].contentEquals(rows[2].getText());
        for (int i = 0; i < ROWS; i++) rows[i].setText(labels[i]);
        setContentDescription(name + " " + labels[2]);
        int s = stepping != 0 ? stepping : dir;
        if (changed && s != 0 && Motion.enabled(getContext())) { // the values glide one row instead of jumping
            float step = Ui.dp(getContext(), 40);
            for (TextView t : rows) {
                t.animate().cancel();
                t.setTranslationY(Math.max(-step, Math.min(step, t.getTranslationY() + step * s))); // keeps flowing when steps come fast
                t.animate().translationY(0).setDuration(Motion.CONTROL * 7 / 10).setInterpolator(Motion.STANDARD).start();
            }
        }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                removeCallbacks(fling);
                flingLeft = 0;
                downY = lastY = e.getY();
                acc = 0;
                dragging = false;
                release();
                tracker = VelocityTracker.obtain();
                tracker.addMovement(e);
                getParent().requestDisallowInterceptTouchEvent(true);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (tracker == null) return true;
                tracker.addMovement(e);
                if (!dragging && Math.abs(e.getY() - downY) > slop) dragging = true;
                if (!dragging) return true;
                acc += e.getY() - lastY;
                lastY = e.getY();
                boolean blocked = false;
                while (acc >= stepPx && !blocked) { if (onStep.test(-1)) acc -= stepPx; else blocked = true; }
                while (acc <= -stepPx && !blocked) { if (onStep.test(1)) acc += stepPx; else blocked = true; }
                if (blocked) { // at the end of the range: follow the finger a little (smeared), never step
                    float max = stepPx + Ui.dp(getContext(), 24);
                    acc = Math.max(-max, Math.min(max, acc));
                    setTranslationY((acc > 0 ? acc - stepPx : acc + stepPx) * 0.35f);
                } else if (getTranslationY() != 0) setTranslationY(0);
                return true;
            case MotionEvent.ACTION_UP:
                if (tracker == null) return true;
                if (dragging) {
                    tracker.addMovement(e);
                    tracker.computeCurrentVelocity(1000);
                    float v = tracker.getYVelocity();
                    flingTotal = flingLeft = Math.min(15, (int) (Math.abs(v) / (stepPx * 6)));
                    flingDir = v > 0 ? -1 : 1;
                    if (flingLeft > 0) postDelayed(fling, 25);
                } else {
                    int off = (int) (downY / stepPx) - 2;
                    for (int i = 0; i < Math.abs(off); i++) if (!onStep.test(off < 0 ? -1 : 1)) { bump(off < 0 ? 1 : -1); break; }
                }
                release();
                settle();
                return true;
            case MotionEvent.ACTION_CANCEL:
                release();
                settle();
                return true;
            default:
                return true;
        }
    }

    /** Spring back to rest after a stretch or a bump. */
    private void settle() {
        animate().cancel();
        if (!Motion.enabled(getContext())) { setTranslationY(0); return; }
        animate().translationY(0).setDuration(Motion.SNAP_BACK).setInterpolator(Motion.DECELERATE).start();
    }

    /** A short nudge toward {@code dir} (+1 = down) that springs back: the wheel hit the end of its range. */
    private void bump(int dir) {
        if (!Motion.enabled(getContext())) return;
        animate().cancel();
        setTranslationY(dir * Ui.dp(getContext(), 7));
        settle();
    }

    private void release() {
        if (tracker != null) { tracker.recycle(); tracker = null; }
    }

    @Override protected void onDetachedFromWindow() {
        removeCallbacks(fling);
        super.onDetachedFromWindow();
    }

    @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
        super.onInitializeAccessibilityNodeInfo(info);
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
        info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
    }

    @Override public boolean performAccessibilityAction(int action, android.os.Bundle args) {
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) { onStep.test(1); return true; }
        if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) { onStep.test(-1); return true; }
        return super.performAccessibilityAction(action, args);
    }
}
