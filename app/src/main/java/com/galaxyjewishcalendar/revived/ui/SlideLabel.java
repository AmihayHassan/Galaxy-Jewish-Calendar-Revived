package com.galaxyjewishcalendar.revived.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

/**
 * A value that changes in place: the old text slides out while the new one slides in. By default sideways, in the direction the value
 * moved ({@link #set}). {@link #vertical} rolls it like a counter (up when it grows); {@link #wrapping} makes the width follow the text
 * and glide between two widths; {@link #regular} is for plain text.
 */
final class SlideLabel extends FrameLayout {
    private final float sp;
    private final int color;
    private boolean vertical, wrap, quick, uncut;
    private Typeface face; // null = the bold one
    private TextView cur;
    private ValueAnimator widthAnim, riseAnim;
    private float rise = 1;

    SlideLabel(Context c, float sp, int color) {
        super(c);
        this.sp = sp;
        this.color = color;
        setClipChildren(true);
        cur = make("");
        addView(cur);
    }

    /** Rolls up or down instead of sideways: +1 (the value grew) brings the new text in from below. */
    SlideLabel vertical() { vertical = true; return restyle(); }

    /** Sizes itself to the text, and glides to the new width when the text changes (a badge, a value at the end of a row). */
    SlideLabel wrapping() { wrap = true; return restyle(); }

    /** Normal weight instead of bold. */
    SlideLabel regular() { return face(Typeface.DEFAULT); }

    SlideLabel face(Typeface f) { face = f; return restyle(); }

    /** Never cut to "…": a single digit, narrower than its text while the width glides. */
    SlideLabel uncut() { uncut = true; return restyle(); }

    /** As fast as the wheels glide ({@code CONTROL * 7 / 10}), for a label that follows a wheel. */
    SlideLabel quick() { quick = true; return this; }

    private long duration() { return quick ? Motion.CONTROL * 7 / 10 : Motion.CONTROL; }

    /** The first text view was made before the options were known: make it again with them. */
    private SlideLabel restyle() {
        removeView(cur);
        cur = make(cur.getText());
        addView(cur);
        return this;
    }

    private TextView make(CharSequence s) {
        TextView t = Widgets.text(getContext(), sp, color, face != null ? face : Widgets.bold());
        t.setText(s);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setEllipsize(uncut ? null : android.text.TextUtils.TruncateAt.END); // only when the room is short
        t.setLayoutParams(new LayoutParams(wrap ? LayoutParams.WRAP_CONTENT : LayoutParams.MATCH_PARENT, wrap ? LayoutParams.WRAP_CONTENT : LayoutParams.MATCH_PARENT, Gravity.CENTER));
        return t;
    }

    String text() { return cur.getText().toString(); }

    /** Show {@code s}; {@code dir} +1 = forward (sideways: new text comes from the left, the screen is right to left), -1 = back, 0 = no motion. */
    void set(CharSequence s, int dir) {
        if (s.toString().equals(cur.getText().toString())) return;
        if (dir == 0 || !Motion.enabled(getContext()) || (getWidth() == 0 && !vertical)) { settle(s); return; } // a rolling label may start before its first layout (a screen rebuilt on a change)
        TextView old = cur;
        old.animate().cancel();
        cur = make(s);
        float shift = vertical ? (getHeight() > 0 ? getHeight() : Ui.dp(getContext(), sp * 1.3f)) : Ui.dp(getContext(), Motion.LABEL_SHIFT_DP);
        float out = (vertical ? -dir : dir) * shift;
        old.animate().translationX(vertical ? 0 : out).translationY(vertical ? out : 0).alpha(0f).setDuration(duration()).setInterpolator(Motion.STANDARD)
                .withEndAction(() -> removeView(old)).start();
        if (vertical) cur.setTranslationY(-out); else cur.setTranslationX(-out);
        cur.setAlpha(0f);
        addView(cur);
        cur.animate().translationX(0f).translationY(0f).alpha(1f).setDuration(duration()).setInterpolator(Motion.STANDARD).start();
        if (wrap && isLaidOut()) glideWidthTo(cur); // an empty label is 0 wide and glides open from there
    }

    float rise() { return rise; }

    /** A tab on the top edge of a card: its shape slides up out of the card edge ({@link EdgeBadgeBackground#setRise}) while the text slides up and fades in; going, the reverse. */
    void tuck(boolean show, boolean animate) {
        ValueAnimator old = riseAnim;
        riseAnim = null;
        if (old != null) old.cancel();
        if (!animate || !Motion.enabled(getContext())) { setRise(1f); setVisibility(show ? VISIBLE : INVISIBLE); return; }
        if (show && getVisibility() != VISIBLE) setRise(0f);
        setVisibility(VISIBLE);
        ValueAnimator a = ValueAnimator.ofFloat(rise, show ? 1f : 0f).setDuration(show ? Motion.TAB_IN : Motion.TAB_OUT);
        a.setInterpolator(show ? Motion.EMPHASIZED_DECELERATE : Motion.EMPHASIZED_ACCELERATE);
        a.addUpdateListener(x -> setRise((float) x.getAnimatedValue()));
        a.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator x) { if (riseAnim == x && !show) setVisibility(INVISIBLE); }
        });
        riseAnim = a;
        a.start();
    }

    private void setRise(float p) {
        rise = p;
        cur.setAlpha(p);
        cur.setTranslationY((1 - p) * Ui.dp(getContext(), Motion.TEXT_SHIFT_DP));
        if (getBackground() instanceof EdgeBadgeBackground) ((EdgeBadgeBackground) getBackground()).setRise(p);
    }

    /** No motion: the text is just the new one. */
    private void settle(CharSequence s) {
        cur.animate().cancel();
        cur.setTranslationX(0);
        cur.setTranslationY(0);
        cur.setAlpha(1f);
        cur.setText(s);
        stopWidth();
    }

    private void glideWidthTo(TextView next) {
        ViewGroup.LayoutParams lp = getLayoutParams();
        if (lp == null) return;
        next.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
        int to = Math.max(next.getMeasuredWidth() + getPaddingLeft() + getPaddingRight(), getMinimumWidth());
        int from = getWidth();
        if (widthAnim != null) widthAnim.cancel();
        widthAnim = ValueAnimator.ofInt(from, to).setDuration(duration());
        widthAnim.setInterpolator(Motion.STANDARD);
        widthAnim.addUpdateListener(a -> { lp.width = (int) a.getAnimatedValue(); requestLayout(); });
        widthAnim.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override public void onAnimationEnd(android.animation.Animator a) { lp.width = LayoutParams.WRAP_CONTENT; requestLayout(); }
        });
        widthAnim.start();
    }

    private void stopWidth() {
        if (widthAnim != null) widthAnim.cancel(); // its end puts the width back to following the text
        widthAnim = null;
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        stopWidth();
        for (int i = getChildCount() - 1; i >= 0; i--) if (getChildAt(i) != cur) { getChildAt(i).animate().cancel(); removeViewAt(i); } // a half-gone old label must not stay behind
        cur.animate().cancel();
        cur.setTranslationX(0);
        cur.setTranslationY(0);
        cur.setAlpha(1f);
    }
}
