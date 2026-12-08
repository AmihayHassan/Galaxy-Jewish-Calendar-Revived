package com.galaxyjewishcalendar.revived.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.FrameLayout;
import android.widget.TextView;

/** A round chip: a ring, with the accent fill fading in over it (and the label darkening) when it is chosen. */
final class FillChip extends FrameLayout {
    private final View fill;
    private final TextView label;
    private boolean on;

    FillChip(Context c, String text, int sp, int heightDp, String description) {
        super(c);
        float radius = heightDp / 2f;
        setBackground(Widgets.ring(c, 0x00000000, Widgets.EDGE, radius));
        fill = new View(c);
        fill.setBackground(Ui.round(c, Colors.ACCENT, radius));
        addView(fill, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        label = Widgets.text(c, sp, Colors.WHITE, Widgets.bold());
        label.setText(text);
        label.setGravity(Gravity.CENTER);
        addView(label, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        setForeground(Ui.ripple(c, 0x00000000, radius));
        setClickable(true);
        setContentDescription(description);
        fill.setAlpha(0f);
        setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setCheckable(true);
                info.setChecked(on);
            }
        });
    }

    void set(boolean on, boolean animate) {
        if (animate && on == this.on) return;
        this.on = on;
        int to = on ? Colors.ON_ACCENT : Colors.WHITE, from = label.getCurrentTextColor();
        fill.animate().cancel();
        if (!animate || !Motion.enabled(getContext())) { fill.setAlpha(on ? 1f : 0f); label.setTextColor(to); return; }
        fill.animate().alpha(on ? 1f : 0f).setDuration(Motion.CONTROL).setInterpolator(Motion.FAST_OUT_SLOW_IN).start();
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(Motion.CONTROL);
        a.addUpdateListener(u -> label.setTextColor(AmtView.mix(from, to, (float) u.getAnimatedValue())));
        a.start();
    }
}
