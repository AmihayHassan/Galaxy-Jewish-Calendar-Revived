package com.galaxyjewishcalendar.revived.ui;

import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.PathInterpolator;

/**
 * The one gate for every animation. Motion is off when the system "remove animations" setting is on (animator duration
 * scale 0); then every change is an instant state change. Hand-written timers must call this too, they ignore the scale.
 */
public final class Motion {
    private Motion() {}

    // Durations in ms (expert panel: nothing above 250). Tuned on the real phone later.
    public static final long FADE = 120, MONTH = 150, SHEET_OPEN = 200, SHEET_CLOSE = 150, SCREEN = 260, SCREEN_BACK = 200;
    public static final float SHIFT_SCREEN = 0.20f, SHIFT_MONTH = 0.25f, RISE = 0.25f;

    // Home screen: month-swipe settle (by release speed, clamped), snap back, today pill, mode toggle, grid fade-through.
    public static final long SETTLE_MIN = 120, SETTLE_MAX = 220, SNAP_BACK = 150, TODAY_IN = 170, TODAY_OUT = 130, TOGGLE = 140, GRID_OUT = 70, GRID_IN = 90;
    public static final float COMMIT_FRACTION = 0.25f, FLING_DP = 500, TODAY_SCALE = 0.8f;
    // Elements that appear and disappear: vertical, small, text never fades out.
    public static final long ROW_IN = 240, ROW_OUT = 200, SELECT_IN = 160, SELECT_OUT = 120, TEXT_IN = 120, SNACK_IN = 180, SNACK_OUT = 130, PRESS_IN = 80, PRESS_OUT = 120;
    public static final float TEXT_SHIFT_DP = 6, SNACK_SHIFT_DP = 24, PRESS_SCALE = 0.94f, TEXT_FROM_ALPHA = 0.55f, SELECT_FROM_SCALE = 0.92f;
    // v0.1.7: switches, option marks, sliding labels and the day change all use one ease-in-out curve; the day change is a small cross-slide.
    public static final long PREVIEW = 420, CARD_IN = 260, CONTROL = 200, RESIZE = 260;
    public static final float CARD_SHIFT_DP = 32, LABEL_SHIFT_DP = 18;
    public static final TimeInterpolator SETTLE = new DecelerateInterpolator(1.5f), // no overshoot
            FAST_OUT_SLOW_IN = new PathInterpolator(0.4f, 0f, 0.2f, 1f),
            LINEAR_OUT_SLOW_IN = new PathInterpolator(0f, 0f, 0.2f, 1f),
            FAST_OUT_LINEAR_IN = new PathInterpolator(0.4f, 0f, 1f, 1f);

    public static boolean enabled(Context c) { return ValueAnimator.areAnimatorsEnabled(); }

    /** Duration to use: the given one, or 0 (instant) when motion is off. */
    public static long duration(Context c, long ms) { return enabled(c) ? ms : 0; }

    /** Changes a line's text and lets it settle in (a few dp down, fading up); the same text, or motion off, changes nothing visible. */
    public static void swap(android.widget.TextView t, String s) {
        if (s.contentEquals(t.getText())) return;
        t.setText(s);
        if (!enabled(t.getContext())) return;
        t.animate().cancel();
        t.setAlpha(TEXT_FROM_ALPHA);
        t.setTranslationY(-TEXT_SHIFT_DP * t.getResources().getDisplayMetrics().density);
        t.animate().alpha(1f).translationY(0).setDuration(TEXT_IN).setInterpolator(FAST_OUT_SLOW_IN).start();
    }

    private static final java.util.WeakHashMap<android.view.View, ValueAnimator> GHOSTS = new java.util.WeakHashMap<>();

    /** A picture of the view as it looks now (null when motion is off or the view has no size yet). Take it before changing the content. */
    public static android.graphics.Bitmap snapshot(android.view.View v) {
        if (!enabled(v.getContext()) || v.getWidth() == 0 || v.getHeight() == 0) return null;
        android.graphics.Bitmap b = android.graphics.Bitmap.createBitmap(v.getWidth(), v.getHeight(), android.graphics.Bitmap.Config.ARGB_8888);
        v.draw(new android.graphics.Canvas(b));
        return b;
    }

    /**
     * Cross-fade from the old look: {@code old} (a {@link #snapshot} taken before the change) is drawn over the host and fades out while
     * it drifts by {@code dx} px; {@code onFrame} gets 0..1 so the new content can fade and slide in at the same time.
     */
    public static void ghost(android.view.ViewGroup host, android.graphics.Bitmap old, float dx, java.util.function.Consumer<Float> onFrame) {
        ghost(host, old, dx, CARD_IN, false, onFrame);
    }

    /** As above with its own duration; {@code symmetric} fades the old look out in step with the new one fading in (a true cross-fade in place). */
    public static void ghost(android.view.ViewGroup host, android.graphics.Bitmap old, float dx, long ms, boolean symmetric, java.util.function.Consumer<Float> onFrame) {
        ValueAnimator prev = GHOSTS.remove(host);
        if (prev != null) prev.cancel();
        if (old == null) return;
        android.graphics.drawable.BitmapDrawable d = new android.graphics.drawable.BitmapDrawable(host.getResources(), old);
        d.setBounds(0, 0, old.getWidth(), old.getHeight());
        host.getOverlay().add(d);
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(ms);
        a.setInterpolator(FAST_OUT_SLOW_IN);
        a.addUpdateListener(u -> {
            float f = (float) u.getAnimatedValue();
            d.setAlpha((int) (255 * Math.max(0f, symmetric ? 1 - f : 1 - 1.4f * f))); // the old look is gone a little before the new one has arrived
            d.setBounds((int) (dx * f), 0, (int) (dx * f) + old.getWidth(), old.getHeight());
            if (onFrame != null) onFrame.accept(f);
            host.invalidate();
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator x) {
                host.getOverlay().remove(d);
                if (GHOSTS.get(host) == a) GHOSTS.remove(host);
                if (onFrame != null) onFrame.accept(1f);
            }
        });
        GHOSTS.put(host, a);
        a.start();
    }

    /** The day change: the old picture fades out toward the later side while the new content arrives from the other (dir +1 later, -1 earlier). */
    public static void crossSlide(android.view.ViewGroup host, android.graphics.Bitmap before, int dir) {
        float shift = Ui.dp(host.getContext(), CARD_SHIFT_DP) * dir;
        ghost(host, before, shift, f -> {
            for (int i = 0; i < host.getChildCount(); i++) { host.getChildAt(i).setAlpha(f); host.getChildAt(i).setTranslationX(-shift * (1 - f)); }
        });
    }

    /** Show a screen layer: slides in a little from the start edge (right in RTL) while fading in. */
    public static void slideIn(Context c, android.view.View v, int parentWidth) {
        v.setVisibility(android.view.View.VISIBLE);
        v.animate().cancel();
        if (!enabled(c)) { v.setTranslationX(0); v.setAlpha(1); return; }
        v.setTranslationX(parentWidth * SHIFT_SCREEN);
        v.setAlpha(0f);
        v.animate().translationX(0).alpha(1f).setDuration(SCREEN).setInterpolator(FAST_OUT_SLOW_IN).start();
    }

    /** Hide a screen layer the same way in reverse. */
    private static final java.util.WeakHashMap<android.view.View, ValueAnimator> REVEALS = new java.util.WeakHashMap<>();

    /** Shows or hides a line (an error message) by growing / shrinking it and fading, so what is below it glides instead of jumping. */
    public static void reveal(android.view.View v, boolean show) {
        if ((v.getVisibility() == android.view.View.VISIBLE) == show && REVEALS.get(v) == null) return;
        ValueAnimator old = REVEALS.remove(v);
        int from = old != null ? v.getLayoutParams().height : (show ? 0 : v.getHeight());
        if (old != null) old.cancel();
        android.view.View parent = (android.view.View) v.getParent();
        if (!enabled(v.getContext()) || parent == null || parent.getWidth() == 0) {
            v.getLayoutParams().height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
            v.setAlpha(1f);
            v.setVisibility(show ? android.view.View.VISIBLE : android.view.View.GONE);
            return;
        }
        v.getLayoutParams().height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
        v.measure(android.view.View.MeasureSpec.makeMeasureSpec(parent.getWidth(), android.view.View.MeasureSpec.AT_MOST), android.view.View.MeasureSpec.UNSPECIFIED);
        int full = v.getMeasuredHeight();
        int to = show ? full : 0;
        if (show && v.getVisibility() != android.view.View.VISIBLE) { v.setAlpha(0f); v.setVisibility(android.view.View.VISIBLE); from = 0; }
        ValueAnimator a = ValueAnimator.ofInt(from, to);
        a.setDuration(show ? ROW_IN : ROW_OUT);
        a.setInterpolator(FAST_OUT_SLOW_IN);
        a.addUpdateListener(u -> {
            int h = (int) u.getAnimatedValue();
            v.getLayoutParams().height = h;
            v.setAlpha(full == 0 ? 1f : Math.min(1f, h / (float) full));
            v.requestLayout();
        });
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            private boolean cancelled;
            @Override public void onAnimationCancel(android.animation.Animator x) { cancelled = true; }
            @Override public void onAnimationEnd(android.animation.Animator x) {
                if (cancelled) return;
                REVEALS.remove(v);
                v.getLayoutParams().height = android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
                v.setAlpha(1f);
                if (!show) v.setVisibility(android.view.View.GONE);
                v.requestLayout();
            }
        });
        REVEALS.put(v, a);
        a.start();
    }

    /** A full page that rises from the bottom, like the cards (travels a quarter of the height while fading in). */
    public static void riseIn(Context c, android.view.View v, int parentHeight) {
        v.setVisibility(android.view.View.VISIBLE);
        v.animate().cancel();
        if (!enabled(c)) { v.setTranslationY(0); v.setAlpha(1); return; }
        v.setTranslationY(parentHeight * RISE);
        v.setAlpha(0f);
        v.animate().translationY(0).alpha(1f).setDuration(CARD_IN).setInterpolator(FAST_OUT_SLOW_IN).start();
    }

    public static void riseOut(Context c, android.view.View v, int parentHeight) {
        v.animate().cancel();
        if (!enabled(c)) { v.setVisibility(android.view.View.GONE); return; }
        v.animate().translationY(parentHeight * RISE).alpha(0f).setDuration(SCREEN_BACK).setInterpolator(FAST_OUT_SLOW_IN)
                .withEndAction(() -> { v.setVisibility(android.view.View.GONE); v.setTranslationY(0); v.setAlpha(1f); }).start();
    }

    public static void slideOut(Context c, android.view.View v, int parentWidth) {
        v.animate().cancel();
        if (!enabled(c)) { v.setVisibility(android.view.View.GONE); return; }
        v.animate().translationX(parentWidth * SHIFT_SCREEN).alpha(0f).setDuration(SCREEN_BACK)
                .setInterpolator(FAST_OUT_SLOW_IN).withEndAction(() -> v.setVisibility(android.view.View.GONE)).start();
    }
}
