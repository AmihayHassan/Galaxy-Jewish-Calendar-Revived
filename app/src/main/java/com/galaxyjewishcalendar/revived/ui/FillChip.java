package com.galaxyjewishcalendar.revived.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.drawable.InsetDrawable;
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

    FillChip(Context c, String text, int sp, int heightDp, String description) { this(c, text, sp, heightDp, heightDp, description); }

    /** {@code heightDp} is what you can hit, {@code drawnDp} how tall the chip looks (centred in it; the calendar's "היום" pill is drawn 36 and hit 48). */
    FillChip(Context c, String text, int sp, int heightDp, int drawnDp, String description) {
        super(c);
        float radius = drawnDp / 2f;
        int inset = Ui.dpi(c, (heightDp - drawnDp) / 2f);
        setBackground(new InsetDrawable(Widgets.ring(c, 0x00000000, Colors.OUTLINE, radius), 0, inset, 0, inset));
        setPadding(0, 0, 0, 0); // after the background: its inset would otherwise become padding and shrink the fill a second time
        fill = new View(c);
        fill.setBackground(Ui.round(c, Colors.PRIMARY, radius));
        LayoutParams fillSize = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT);
        fillSize.setMargins(0, inset, 0, inset);
        addView(fill, fillSize);
        label = Widgets.text(c, sp, Colors.ON_SURFACE, Widgets.bold());
        label.setText(text);
        label.setGravity(Gravity.CENTER);
        addView(label, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        setForeground(new InsetDrawable(Ui.ripple(c, 0x00000000, radius), 0, inset, 0, inset));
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

    /** A width that fits the label with room at both ends but is never under {@code minDp}, so a larger font widens the chip instead of clipping. */
    int widthFor(int minDp) {
        return Math.max(Ui.dpi(getContext(), minDp), (int) Math.ceil(label.getPaint().measureText(label.getText().toString())) + Ui.dpi(getContext(), 32));
    }

    void set(boolean on, boolean animate) {
        if (animate && on == this.on) return;
        this.on = on;
        int to = on ? Colors.ON_PRIMARY : Colors.ON_SURFACE, from = label.getCurrentTextColor();
        fill.animate().cancel();
        if (!animate || !Motion.enabled(getContext())) { fill.setAlpha(on ? 1f : 0f); label.setTextColor(to); return; }
        fill.animate().alpha(on ? 1f : 0f).setDuration(Motion.CONTROL).setInterpolator(Motion.STANDARD).start();
        ValueAnimator a = ValueAnimator.ofFloat(0f, 1f);
        a.setDuration(Motion.CONTROL);
        a.addUpdateListener(u -> label.setTextColor(AmtView.mix(from, to, (float) u.getAnimatedValue())));
        a.start();
    }
}
