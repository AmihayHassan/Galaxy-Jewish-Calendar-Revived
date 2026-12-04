package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;

/** Message bar ("deleted: ..." with undo). Every message has a close button and can be swiped away; it never blocks anything for long. */
public final class Snack extends FrameLayout {
    private final LinearLayout bar;
    private final TextView message, undo;
    private final android.widget.ImageView close;
    private final Runnable hide = this::dismiss;
    private boolean leaving, atTop;
    private Runnable onUndo;

    public Snack(Context c) {
        super(c);
        setVisibility(GONE);
        bar = Widgets.row(c);
        bar.setBackground(Ui.round(c, 0xFF2E3440, 16));
        bar.setPadding(Ui.dpi(c, 2), Ui.dpi(c, 8), Ui.dpi(c, 20), Ui.dpi(c, 8)); // physical: the screen is right to left, so right = text side, left = close button side
        bar.setMinimumHeight(Ui.dpi(c, 64));
        message = Widgets.text(c, 16, Colors.WHITE, Typeface.DEFAULT);
        message.setMaxLines(3);
        message.setEllipsize(android.text.TextUtils.TruncateAt.END);
        message.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        bar.addView(message, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        undo = Widgets.text(c, 16, Colors.ACCENT, Widgets.bold());
        undo.setText("ביטול");
        undo.setGravity(Gravity.CENTER);
        undo.setMinWidth(Ui.dpi(c, 72));
        undo.setMinHeight(Ui.dpi(c, 48));
        undo.setClickable(true);
        undo.setOnClickListener(v -> { Runnable r = onUndo; hideNow(); if (r != null) r.run(); });
        bar.addView(undo);
        close = Widgets.icon(c, R.drawable.ic_close, Colors.WHITE, 24);
        close.setContentDescription("סגור הודעה");
        close.setPadding(Ui.dpi(c, 12), Ui.dpi(c, 12), Ui.dpi(c, 12), Ui.dpi(c, 12));
        close.setClickable(true);
        close.setOnClickListener(v -> dismiss());
        bar.addView(close, new LinearLayout.LayoutParams(Ui.dpi(c, 48), Ui.dpi(c, 48)));
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
        lp.setMargins(Ui.dpi(c, 12), 0, Ui.dpi(c, 12), Ui.dpi(c, 12));
        addView(bar, lp);
    }

    // Swipe to dismiss, like a system notification: past a third of the width, or a fling. Intercepting here lets a drag that starts on the undo button work too.
    private float downX;
    private boolean tracking, dragging;
    private android.view.VelocityTracker vt;

    @Override public boolean onInterceptTouchEvent(android.view.MotionEvent ev) {
        if (getVisibility() != VISIBLE) return false;
        switch (ev.getActionMasked()) {
            case android.view.MotionEvent.ACTION_DOWN:
                tracking = ev.getX() >= bar.getLeft() && ev.getX() <= bar.getRight() && ev.getY() >= bar.getTop() && ev.getY() <= bar.getBottom();
                dragging = false;
                downX = ev.getRawX();
                if (tracking) { removeCallbacks(hide); if (vt != null) vt.recycle(); vt = android.view.VelocityTracker.obtain(); vt.addMovement(ev); }
                return false;
            case android.view.MotionEvent.ACTION_MOVE:
                if (!tracking) return false;
                vt.addMovement(ev);
                if (Math.abs(ev.getRawX() - downX) > android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop()) { dragging = true; return true; }
                return false;
            case android.view.MotionEvent.ACTION_UP:
            case android.view.MotionEvent.ACTION_CANCEL:
                if (tracking && !dragging) { tracking = false; postDelayed(hide, onUndo == null ? 3000 : 6000); }
                return false;
            default: return false;
        }
    }

    @Override public boolean onTouchEvent(android.view.MotionEvent ev) {
        if (!tracking) return false;
        vt.addMovement(ev);
        float dx = ev.getRawX() - downX;
        if (!dragging && ev.getActionMasked() == android.view.MotionEvent.ACTION_DOWN) return true; // take the gesture even off the buttons
        if (!dragging && ev.getActionMasked() == android.view.MotionEvent.ACTION_MOVE && Math.abs(dx) > android.view.ViewConfiguration.get(getContext()).getScaledTouchSlop()) dragging = true;
        if (!dragging) {
            if (ev.getActionMasked() == android.view.MotionEvent.ACTION_UP || ev.getActionMasked() == android.view.MotionEvent.ACTION_CANCEL) { tracking = false; postDelayed(hide, onUndo == null ? 3000 : 6000); }
            return true;
        }
        switch (ev.getActionMasked()) {
            case android.view.MotionEvent.ACTION_MOVE:
                bar.setTranslationX(dx);
                bar.setAlpha(1f - Math.min(1f, Math.abs(dx) / bar.getWidth()));
                return true;
            case android.view.MotionEvent.ACTION_UP:
            case android.view.MotionEvent.ACTION_CANCEL: {
                vt.computeCurrentVelocity(1000);
                float vx = vt.getXVelocity();
                tracking = dragging = false;
                long ms = Motion.enabled(getContext()) ? 160 : 0;
                if (Math.abs(dx) > bar.getWidth() / 3f || Math.abs(vx) > 1200) {
                    float to = (dx != 0 ? Math.signum(dx) : Math.signum(vx)) * bar.getWidth();
                    bar.animate().translationX(to).alpha(0f).setDuration(ms).withEndAction(this::hideNow).start();
                } else {
                    bar.animate().translationX(0f).alpha(1f).setDuration(ms).start();
                    postDelayed(hide, onUndo == null ? 3000 : 6000);
                }
                return true;
            }
            default: return true;
        }
    }

    /** Show a message; {@code onUndo} null hides the undo button. */
    public void show(String text, Runnable onUndo) { show(text, onUndo, false); }

    /** {@code top}: show under the status bar instead, so a bottom sheet's buttons stay reachable. */
    public void show(String text, Runnable onUndo, boolean top) {
        this.onUndo = onUndo;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) bar.getLayoutParams();
        lp.gravity = top ? Gravity.TOP : Gravity.BOTTOM;
        lp.setMargins(Ui.dpi(getContext(), 12), top ? Ui.dpi(getContext(), 56) : 0, Ui.dpi(getContext(), 12), top ? 0 : Ui.dpi(getContext(), 12));
        bar.setLayoutParams(lp);
        message.setText(text);
        undo.setVisibility(onUndo == null ? View.GONE : View.VISIBLE);
        removeCallbacks(hide);
        setVisibility(VISIBLE);
        leaving = false;
        atTop = top;
        bar.animate().cancel();
        bar.setTranslationX(0f);
        if (Motion.enabled(getContext())) { // comes in from the edge it sits on
            bar.setAlpha(0f);
            bar.setTranslationY(shift());
            bar.animate().alpha(1f).translationY(0f).setDuration(Motion.SNACK_IN).setInterpolator(Motion.LINEAR_OUT_SLOW_IN).start();
        } else {
            bar.setAlpha(1f);
            bar.setTranslationY(0f);
        }
        postDelayed(hide, onUndo == null ? 3000 : 6000);
    }

    private float shift() { return (atTop ? -1 : 1) * Ui.dp(getContext(), Motion.SNACK_SHIFT_DP); }

    /** Timeout or close button: slides back out. */
    private void dismiss() {
        removeCallbacks(hide);
        if (getVisibility() != VISIBLE || leaving) return;
        if (!Motion.enabled(getContext())) { hideNow(); return; }
        leaving = true;
        bar.animate().cancel();
        bar.animate().alpha(0f).translationY(shift()).setDuration(Motion.SNACK_OUT).setInterpolator(Motion.FAST_OUT_LINEAR_IN)
                .withEndAction(() -> { if (leaving) hideNow(); }).start(); // a message shown meanwhile clears `leaving`
    }

    private void hideNow() {
        leaving = false;
        removeCallbacks(hide);
        onUndo = null;
        setVisibility(GONE);
    }
}
