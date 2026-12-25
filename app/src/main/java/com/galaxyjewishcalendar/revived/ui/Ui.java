package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.View;

/** Small unit helpers. Text is always in sp (follows the user's font size), shapes in dp. */
public final class Ui {
    private Ui() {}

    public static float dp(Context c, float v) { return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, c.getResources().getDisplayMetrics()); }
    public static float sp(Context c, float v) { return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, c.getResources().getDisplayMetrics()); }
    public static int dpi(Context c, float v) { return Math.round(dp(c, v)); }

    /** Rounded rectangle background. */
    public static GradientDrawable round(Context c, int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    /** Rectangle rounded at the top corners only (bottom sheet). */
    public static GradientDrawable topRound(Context c, int color, float radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        float r = dp(c, radiusDp);
        g.setCornerRadii(new float[] {r, r, r, r, 0, 0, 0, 0});
        return g;
    }

    /** Buttons dip to 94 % while a finger is down and spring back; the touch itself is left to the click listener. Not for views that scale for other reasons. */
    @android.annotation.SuppressLint("ClickableViewAccessibility")
    public static void press(View v) {
        v.setOnTouchListener((x, e) -> {
            int a = e.getActionMasked();
            if (a == android.view.MotionEvent.ACTION_DOWN && Motion.enabled(x.getContext())) {
                x.animate().scaleX(Motion.PRESS_SCALE).scaleY(Motion.PRESS_SCALE).setDuration(Motion.PRESS_IN).setInterpolator(Motion.STANDARD).start();
            } else if (a == android.view.MotionEvent.ACTION_UP || a == android.view.MotionEvent.ACTION_CANCEL) { // always: a tap faster than one frame has not dipped yet, but its dip animation is running
                x.animate().scaleX(1f).scaleY(1f).setDuration(Motion.PRESS_OUT).setInterpolator(Motion.STANDARD).start();
            }
            return false;
        });
    }

    /** Rounded background with the system press ripple on top. */
    public static Drawable ripple(Context c, int color, float radiusDp) {
        GradientDrawable mask = round(c, Color.WHITE, radiusDp);
        return new RippleDrawable(ColorStateList.valueOf(Colors.PRESS), round(c, color, radiusDp), mask);
    }

    /** Opens a web page in the browser; with no browser installed nothing happens. */
    public static void openUrl(Context c, String url) {
        try { c.startActivity(new android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)); }
        catch (android.content.ActivityNotFoundException e) { /* no browser: nothing to open */ }
    }

    /** Mark a view as a heading for TalkBack (API 28+; older phones simply skip it). */
    public static void heading(android.view.View v) {
        if (android.os.Build.VERSION.SDK_INT >= 28) v.setAccessibilityHeading(true);
    }
}
