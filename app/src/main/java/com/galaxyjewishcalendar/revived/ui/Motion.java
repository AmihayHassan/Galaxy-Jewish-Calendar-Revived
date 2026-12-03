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
}
