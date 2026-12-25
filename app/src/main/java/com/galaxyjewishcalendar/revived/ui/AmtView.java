package com.galaxyjewishcalendar.revived.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.view.View;

/** A two-state control drawn from one number: {@code amt} runs from 0 (off) to 1 (on), eased, and is what onDraw reads. */
abstract class AmtView extends View {
    float amt;
    private ValueAnimator anim;

    AmtView(Context c) { super(c); }

    /** Set the state; {@code animate} eases there from wherever it is now, otherwise it jumps (also when motion is off). */
    void setOn(boolean v, boolean animate) {
        if (anim != null) anim.cancel();
        float to = v ? 1f : 0f;
        if (!animate || !Motion.enabled(getContext()) || amt == to) { amt = to; invalidate(); return; }
        anim = ValueAnimator.ofFloat(amt, to);
        anim.setDuration(Motion.CONTROL);
        anim.setInterpolator(Motion.STANDARD);
        anim.addUpdateListener(u -> { amt = (float) u.getAnimatedValue(); invalidate(); });
        anim.start();
    }

    @Override protected void onDetachedFromWindow() {
        if (anim != null) anim.cancel();
        super.onDetachedFromWindow();
    }

    static int mix(int a, int b, float f) {
        int r = 0;
        for (int s = 0; s <= 24; s += 8) r |= (int) (((a >> s) & 0xFF) + (((b >> s) & 0xFF) - ((a >> s) & 0xFF)) * f) << s;
        return r;
    }
}
