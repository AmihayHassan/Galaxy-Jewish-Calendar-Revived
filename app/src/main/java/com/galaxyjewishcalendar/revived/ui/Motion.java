package com.galaxyjewishcalendar.revived.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.provider.Settings;

/**
 * The one gate for every animation. Motion is off when the system "remove animations" setting is on (animator duration
 * scale 0); then every change is an instant state change. Hand-written timers must call this too, they ignore the scale.
 */
public final class Motion {
    private Motion() {}

    // Durations in ms (expert panel: nothing above 250). Tuned on the real phone later.
    public static final long FADE_FAST = 100, FADE = 120, MONTH = 180, SHEET_OPEN = 200, SHEET_CLOSE = 150, SCREEN = 200, SCREEN_BACK = 160;
    public static final float SHIFT_SCREEN = 0.20f, SHIFT_MONTH = 0.25f;

    public static boolean enabled(Context c) {
        if (android.os.Build.VERSION.SDK_INT >= 26) return ValueAnimator.areAnimatorsEnabled();
        return Settings.Global.getFloat(c.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f;
    }

    /** Duration to use: the given one, or 0 (instant) when motion is off. */
    public static long duration(Context c, long ms) { return enabled(c) ? ms : 0; }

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
