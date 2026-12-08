package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.TextView;

/** One line of text that slides sideways to its next value: the old text leaves one way while the new comes in from the other (a horizontal wheel). */
final class SlideLabel extends FrameLayout {
    private final float sp;
    private final int color;
    private TextView cur;

    SlideLabel(Context c, float sp, int color) {
        super(c);
        this.sp = sp;
        this.color = color;
        setClipChildren(true);
        cur = make("");
        addView(cur);
    }

    private TextView make(String s) {
        TextView t = Widgets.text(getContext(), sp, color, Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setText(s);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        t.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        return t;
    }

    String text() { return cur.getText().toString(); }

    /** Show {@code s}; {@code dir} +1 = forward (new text comes from the left, the screen is right to left), -1 = back, 0 = no motion. */
    void set(String s, int dir) {
        if (s.equals(cur.getText().toString())) return;
        if (dir == 0 || !Motion.enabled(getContext()) || getWidth() == 0) { cur.animate().cancel(); cur.setTranslationX(0); cur.setAlpha(1f); cur.setText(s); return; }
        float shift = Ui.dp(getContext(), Motion.LABEL_SHIFT_DP);
        TextView old = cur;
        old.animate().cancel();
        old.animate().translationX(dir * shift).alpha(0f).setDuration(Motion.CONTROL).setInterpolator(Motion.FAST_OUT_SLOW_IN)
                .withEndAction(() -> removeView(old)).start();
        cur = make(s);
        cur.setTranslationX(-dir * shift);
        cur.setAlpha(0f);
        addView(cur);
        cur.animate().translationX(0f).alpha(1f).setDuration(Motion.CONTROL).setInterpolator(Motion.FAST_OUT_SLOW_IN).start();
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        for (int i = getChildCount() - 1; i >= 0; i--) if (getChildAt(i) != cur) { getChildAt(i).animate().cancel(); removeViewAt(i); } // a half-gone old label must not stay behind
        cur.animate().cancel();
        cur.setTranslationX(0);
        cur.setAlpha(1f);
    }
}
