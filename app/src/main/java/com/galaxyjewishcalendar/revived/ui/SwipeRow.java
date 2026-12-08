package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.ViewConfiguration;
import android.widget.LinearLayout;
import java.util.function.IntConsumer;

/** A row that also answers a sideways swipe (finger right = +1 = forward, left = -1), while its buttons keep working as taps. */
final class SwipeRow extends LinearLayout {
    private final int slop;
    private final float minDist, minSpeed;
    private IntConsumer onSwipe;
    private float downX, downY;
    private boolean swiping;
    private VelocityTracker vt;

    SwipeRow(Context c) {
        super(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        minDist = Ui.dp(c, 36);
        minSpeed = Ui.dp(c, 500);
        setGravity(android.view.Gravity.CENTER_VERTICAL);
    }

    void setOnSwipe(IntConsumer l) { onSwipe = l; }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getRawX();
                downY = e.getRawY();
                swiping = false;
                recycle();
                vt = VelocityTracker.obtain();
                vt.addMovement(e);
                break;
            case MotionEvent.ACTION_MOVE:
                detect(e);
                return swiping;
            default:
                if (!swiping) recycle();
        }
        return false;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) return onSwipe != null; // a tap on empty space: stay in the gesture
        if (e.getActionMasked() == MotionEvent.ACTION_MOVE) detect(e); // a gesture that began on empty space comes only here
        if (e.getActionMasked() == MotionEvent.ACTION_UP && swiping && onSwipe != null && vt != null) {
            vt.addMovement(e);
            vt.computeCurrentVelocity(1000);
            float dx = e.getRawX() - downX;
            if (Math.abs(dx) > minDist || Math.abs(vt.getXVelocity()) > minSpeed) onSwipe.accept(dx > 0 ? 1 : -1);
        }
        if (e.getActionMasked() == MotionEvent.ACTION_UP || e.getActionMasked() == MotionEvent.ACTION_CANCEL) { swiping = false; recycle(); }
        return true;
    }

    private void detect(MotionEvent e) {
        if (vt != null) vt.addMovement(e);
        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
        if (!swiping && onSwipe != null && Math.abs(dx) > slop && Math.abs(dx) > Math.abs(dy)) {
            swiping = true;
            getParent().requestDisallowInterceptTouchEvent(true);
        }
    }

    private void recycle() { if (vt != null) { vt.recycle(); vt = null; } }
}
