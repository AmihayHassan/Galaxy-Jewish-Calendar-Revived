package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.LinearLayout;

/**
 * The bottom card: a sideways swipe on it picks the previous or next day, or, when it starts on the event row and the day has several events, the previous or next event.
 * Like the month swipe, a finger moving right is "forward" (the screen is right to left). Taps and the buttons inside work as usual.
 */
public final class SwipeCard extends LinearLayout {
    public interface Listener { void onSwipe(int dir, boolean onEventRow); }

    private final View eventRow;
    private Listener listener;
    private boolean paging; // the event row has several events to page through
    private float downX, downY;
    private boolean tracking, onRow;
    private VelocityTracker velocity;

    public SwipeCard(Context c, View eventRow) {
        super(c);
        this.eventRow = eventRow;
        setOrientation(VERTICAL);
    }

    public void setListener(Listener l) { listener = l; }

    public void setPaging(boolean p) { paging = p; }

    public boolean paging() { return paging; }

    @Override public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX(); downY = e.getY(); tracking = false;
                onRow = paging && eventRow.getVisibility() == VISIBLE && downY >= eventRow.getTop() && downY <= eventRow.getBottom();
                if (velocity != null) velocity.recycle();
                velocity = VelocityTracker.obtain();
                velocity.addMovement(e);
                return false;
            case MotionEvent.ACTION_MOVE:
                if (velocity != null) velocity.addMovement(e);
                return startsSwipe(e);
            default: return false;
        }
    }

    /** Whether this move is a sideways drag past the slop; then the card takes the gesture. */
    private boolean startsSwipe(MotionEvent e) {
        if (Math.abs(e.getX() - downX) <= ViewConfiguration.get(getContext()).getScaledTouchSlop() || Math.abs(e.getX() - downX) <= Math.abs(e.getY() - downY)) return false;
        tracking = true;
        if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
        return true;
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_DOWN) return true; // take the gesture even where nothing is clickable
        if (velocity != null) velocity.addMovement(e);
        if (!tracking && !(a == MotionEvent.ACTION_MOVE && startsSwipe(e))) return false; // a touch that began on nothing clickable (the portion pill's row) is only seen here
        if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            tracking = false;
            float dx = e.getX() - downX;
            velocity.computeCurrentVelocity(1000);
            float vx = velocity.getXVelocity();
            boolean far = Math.abs(dx) > getWidth() * 0.18f, fast = Math.abs(vx) > Ui.dp(getContext(), 500) && Math.abs(dx) > ViewConfiguration.get(getContext()).getScaledTouchSlop();
            if (a == MotionEvent.ACTION_UP && (far || fast) && listener != null) listener.onSwipe(dx > 0 ? 1 : -1, onRow);
            velocity.recycle();
            velocity = null;
        }
        return true;
    }
}
