package com.galaxyjewishcalendar.revived.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.view.View;
import java.util.function.Consumer;

/** A two-state control drawn from one number: {@code amt} runs from 0 (off) to 1 (on), eased, and is what onDraw reads. */
abstract class AmtView extends View {
    float amt;
    private boolean on;
    private ValueAnimator anim;
    private Consumer<Float> listener;

    AmtView(Context c) { super(c); }

    boolean isOn() { return on; }

    /** Called with every step of the change (the row uses it to fade its own words along). */
    void setOnAmt(Consumer<Float> l) { listener = l; }

    /** Set the state; {@code animate} eases there from wherever it is now, otherwise it jumps (also when motion is off). */
    void setOn(boolean v, boolean animate) {
        on = v;
        if (anim != null) anim.cancel();
        float to = v ? 1f : 0f;
        if (!animate || !Motion.enabled(getContext()) || amt == to) { amt = to; if (listener != null) listener.accept(amt); invalidate(); return; }
        anim = ValueAnimator.ofFloat(amt, to);
        anim.setDuration(Motion.CONTROL);
        anim.setInterpolator(Motion.FAST_OUT_SLOW_IN);
        anim.addUpdateListener(u -> { amt = (float) u.getAnimatedValue(); if (listener != null) listener.accept(amt); invalidate(); });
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
