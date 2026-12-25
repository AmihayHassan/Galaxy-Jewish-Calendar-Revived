package com.galaxyjewishcalendar.revived.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;

/**
 * Sideways swipe between months: the grid follows the finger and the neighbour month slides in beside it. The screen is right to left,
 * so a finger moving right is "forward" (like turning a Hebrew book): the next month comes in from the left.
 * It owns the gesture state only; what a month is, and what changes when one is reached, stays with the screen ({@link Pager}).
 */
final class MonthSwipe {
    /** What the swipe needs from the month screen. */
    interface Pager {
        MonthGrid grid();
        /** The neighbour grid; it and {@link #grid()} swap roles when a swipe commits. */
        MonthGrid peek();
        /** Fill the neighbour grid with the month next to the current one ({@code dir} +1 next, -1 previous). */
        void fillPeek(int dir);
        /** Redraw the current grid from the current state. */
        void rebuildGrid();
        /** The swiped-to month becomes the current one: new state and chrome, the two grids swap roles. */
        void commit(int dir);
    }

    private final Context ctx;
    private final View screen; // whose touches these are
    private final View gridHost; // a swipe has to start on the calendar itself, not on the card or the title
    private final Pager pager;

    private float downX, downY, startTx;
    private boolean dragging, downOnGrid;
    private int peekDir; // which neighbour the peek grid shows: +1 next, -1 previous, 0 none; it sits at -peekDir * width from the grid
    private ValueAnimator settler;
    private VelocityTracker velocity;

    MonthSwipe(Context ctx, View screen, View gridHost, Pager pager) {
        this.ctx = ctx;
        this.screen = screen;
        this.gridHost = gridHost;
        this.pager = pager;
    }

    boolean active() { return dragging || settler != null || peekDir != 0; }

    private void track(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN && velocity != null) { velocity.recycle(); velocity = null; }
        if (velocity == null) velocity = VelocityTracker.obtain();
        velocity.addMovement(e);
    }

    boolean intercept(MotionEvent e) {
        track(e);
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getRawX(); downY = e.getRawY(); dragging = false;
                int[] at = new int[2];
                gridHost.getLocationOnScreen(at);
                downOnGrid = downX >= at[0] && downX <= at[0] + gridHost.getWidth() && downY >= at[1] && downY <= at[1] + gridHost.getHeight();
                if (downOnGrid && settler != null) { beginDrag(); return true; } // grabbed while settling
                break;
            case MotionEvent.ACTION_MOVE: {
                float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                if (downOnGrid && Math.abs(dx) > ViewConfiguration.get(ctx).getScaledTouchSlop() && Math.abs(dx) > Math.abs(dy)) { beginDrag(); return true; }
                break;
            }
            default: break;
        }
        return false;
    }

    /** True when the swipe took the touch; false means it is not dragging and the screen handles the touch as usual. */
    boolean touch(MotionEvent e) {
        track(e);
        if (!dragging) return false;
        int a = e.getActionMasked();
        if (a == MotionEvent.ACTION_MOVE) drag(startTx + e.getRawX() - downX);
        else if (a == MotionEvent.ACTION_UP || a == MotionEvent.ACTION_CANCEL) {
            velocity.computeCurrentVelocity(1000);
            release(velocity.getXVelocity(), a == MotionEvent.ACTION_UP);
            velocity.recycle();
            velocity = null;
            dragging = false;
        }
        return true;
    }

    private void beginDrag() {
        stopSettling();
        pager.grid().animate().cancel();
        pager.grid().setAlpha(1);
        pager.rebuildGrid(); // a cancelled fade or slide may have left the grid half done
        startTx = pager.grid().getTranslationX();
        dragging = true;
        if (screen.getParent() != null) screen.getParent().requestDisallowInterceptTouchEvent(true);
    }

    private void drag(float tx) {
        float w = pager.grid().getWidth();
        tx = Math.max(-w, Math.min(w, tx));
        int side = tx > 0 ? 1 : tx < 0 ? -1 : 0;
        if (side != 0 && side != peekDir) showPeek(side);
        place(tx);
    }

    /** Grid at {@code tx}, the neighbour one width beyond it on the side the grid is moving away from. */
    private void place(float tx) {
        pager.grid().setTranslationX(tx);
        pager.peek().setTranslationX(tx - peekDir * pager.grid().getWidth());
    }

    private void showPeek(int dir) {
        peekDir = dir;
        pager.fillPeek(dir);
        MonthGrid peek = pager.peek();
        peek.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        peek.setTranslationX(pager.grid().getTranslationX() - dir * pager.grid().getWidth()); // before it becomes visible
        peek.setVisibility(View.VISIBLE);
    }

    private void release(float vx, boolean allowCommit) {
        float tx = pager.grid().getTranslationX(), w = pager.grid().getWidth();
        int dir = tx > 0 ? 1 : tx < 0 ? -1 : 0;
        // distance counts from where this grab started (so grabbing a settling grid and letting go does not flip months)
        boolean far = (tx - startTx) * dir > Motion.COMMIT_FRACTION * w, fast = vx * dir > Ui.dp(ctx, Motion.FLING_DP);
        boolean commit = allowCommit && dir != 0 && dir == peekDir && (far || fast);
        if (commit) {
            tx -= dir * w; // the neighbour becomes the grid; start from where it is now
            pager.commit(dir);
            peekDir = -dir; // the old month is now on the other side
            place(tx);
        }
        float dist = Math.abs(tx);
        long ms = !commit ? Motion.SNAP_BACK
                : Math.max(Motion.SETTLE_MIN, Math.min(Motion.SETTLE_MAX, (long) (1000 * dist / Math.max(1f, vx * dir > 0 ? Math.abs(vx) : 0f))));
        if (!Motion.enabled(ctx) || dist == 0) { end(); return; }
        ValueAnimator a = ValueAnimator.ofFloat(tx, 0f);
        a.setDuration(ms);
        a.setInterpolator(Motion.DECELERATE);
        a.addUpdateListener(v -> place((float) v.getAnimatedValue()));
        a.addListener(new AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(Animator x) { settler = null; end(); }
        });
        settler = a;
        a.start();
    }

    private void stopSettling() {
        if (settler == null) return;
        settler.removeAllListeners();
        settler.removeAllUpdateListeners();
        settler.cancel();
        settler = null;
    }

    /** Everything back to rest: grid centred, neighbour hidden, no running settle. */
    void end() {
        stopSettling();
        dragging = false;
        peekDir = 0;
        pager.peek().setVisibility(View.INVISIBLE);
        pager.peek().setTranslationX(0);
        pager.grid().setTranslationX(0);
        pager.grid().setAlpha(1);
    }
}
