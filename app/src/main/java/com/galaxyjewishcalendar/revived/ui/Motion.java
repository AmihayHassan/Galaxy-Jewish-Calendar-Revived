package com.galaxyjewishcalendar.revived.ui;

import android.animation.TimeInterpolator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.provider.Settings;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.PathInterpolator;

/**
 * The one gate for every animation. Motion is off when the system "remove animations" setting is on (animator duration
 * scale 0); then every change is an instant state change. Hand-written timers must call this too, they ignore the scale.
 */
public final class Motion {
    private Motion() {}

    // Durations in ms (expert panel: nothing above 250). Tuned on the real phone later.
    public static final long FADE_FAST = 100, FADE = 120, MONTH = 150, SHEET_OPEN = 200, SHEET_CLOSE = 150, SCREEN = 200, SCREEN_BACK = 160;
    public static final float SHIFT_SCREEN = 0.20f, SHIFT_MONTH = 0.25f;

    // Home screen: month-swipe settle (by release speed, clamped), snap back, today pill, mode toggle, grid fade-through.
    public static final long SETTLE_MIN = 120, SETTLE_MAX = 220, SNAP_BACK = 150, TODAY_IN = 170, TODAY_OUT = 130, TOGGLE = 140, GRID_OUT = 70, GRID_IN = 90;
    public static final float COMMIT_FRACTION = 0.25f, FLING_DP = 500, TODAY_SCALE = 0.8f;
    // Elements that appear and disappear: vertical, small, text never fades out.
    public static final long ROW_IN = 240, ROW_OUT = 200, SELECT_IN = 160, SELECT_OUT = 120, TEXT_IN = 120, SNACK_IN = 180, SNACK_OUT = 130, PRESS_IN = 80, PRESS_OUT = 120;
    public static final float ROW_SHIFT_DP = 20, TEXT_SHIFT_DP = 6, SNACK_SHIFT_DP = 24, PRESS_SCALE = 0.94f, TEXT_FROM_ALPHA = 0.55f, SELECT_FROM_SCALE = 0.92f;
    // v0.1.7: switches, option marks, sliding labels and the day change all use one ease-in-out curve; the day change is a small cross-slide.
    public static final long PREVIEW = 420, CARD_IN = 260, CONTROL = 200, RESIZE = 260;
    public static final float CARD_SHIFT_DP = 32, LABEL_SHIFT_DP = 18;
    public static final TimeInterpolator SETTLE = new DecelerateInterpolator(1.5f), // no overshoot
            FAST_OUT_SLOW_IN = new PathInterpolator(0.4f, 0f, 0.2f, 1f),
            LINEAR_OUT_SLOW_IN = new PathInterpolator(0f, 0f, 0.2f, 1f),
            FAST_OUT_LINEAR_IN = new PathInterpolator(0.4f, 0f, 1f, 1f);

    public static boolean enabled(Context c) {
        if (android.os.Build.VERSION.SDK_INT >= 26) return ValueAnimator.areAnimatorsEnabled();
        return Settings.Global.getFloat(c.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f;
    }

    /** Duration to use: the given one, or 0 (instant) when motion is off. */
    public static long duration(Context c, long ms) { return enabled(c) ? ms : 0; }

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

    /** Show a screen layer: slides in a little from the start edge (right in RTL) while fading in. */
    public static void slideIn(Context c, android.view.View v, int parentWidth) {
        v.setVisibility(android.view.View.VISIBLE);
        v.animate().cancel();
        if (!enabled(c)) { v.setTranslationX(0); v.setAlpha(1); return; }
        v.setTranslationX(parentWidth * SHIFT_SCREEN);
        v.setAlpha(0f);
        v.animate().translationX(0).alpha(1f).setDuration(SCREEN).setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
    }

    /** Hide a screen layer the same way in reverse. */
    public static void slideOut(Context c, android.view.View v, int parentWidth) {
        v.animate().cancel();
        if (!enabled(c)) { v.setVisibility(android.view.View.GONE); return; }
        v.animate().translationX(parentWidth * SHIFT_SCREEN).alpha(0f).setDuration(SCREEN_BACK)
                .setInterpolator(new android.view.animation.AccelerateInterpolator()).withEndAction(() -> v.setVisibility(android.view.View.GONE)).start();
    }
}
