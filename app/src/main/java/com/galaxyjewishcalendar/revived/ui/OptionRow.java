package com.galaxyjewishcalendar.revived.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Radio row for option lists: title, optional help, 24 dp circle. Selected = filled ring with check, bold, tinted background; {@link #select} changes it in place, with motion. */
public final class OptionRow extends LinearLayout {
    private final TextView title, help;
    private final RadioMark ring;
    private final GradientDrawable tint;
    private int tintColor;
    private boolean sel;
    private ValueAnimator anim;

    public OptionRow(Context c, String titleText, String helpText, boolean sel, Runnable pick) {
        super(c);
        this.sel = sel;
        setGravity(Gravity.CENTER_VERTICAL);
        setMinimumHeight(Ui.dpi(c, 56));
        setPadding(Ui.dpi(c, 12), Ui.dpi(c, 8), Ui.dpi(c, 12), Ui.dpi(c, 8));
        tintColor = sel ? Colors.SELECTED : 0x00000000;
        tint = Ui.round(c, tintColor, 16);
        setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), tint, Ui.round(c, Color.WHITE, 16)));
        setClickable(true);
        setOnClickListener(v -> pick.run());
        LinearLayout texts = Widgets.column(c);
        title = Widgets.text(c, 16, Colors.WHITE, face(sel));
        texts.addView(title);
        help = Widgets.text(c, 13, Colors.MUTED, Typeface.DEFAULT);
        texts.addView(help);
        addView(texts, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        ring = new RadioMark(c, 0xFF0B1B33);
        ring.setOn(sel, false);
        addView(ring);
        setText(titleText, helpText);
        setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.RadioButton");
                info.setCheckable(true);
                info.setChecked(OptionRow.this.sel);
            }
        });
    }

    private static Typeface face(boolean sel) { return Typeface.create("sans-serif-medium", sel ? Typeface.BOLD : Typeface.NORMAL); }

    public void setText(String titleText, String helpText) {
        boolean has = helpText != null && !helpText.isEmpty();
        title.setText(titleText);
        help.setText(has ? helpText : "");
        help.setVisibility(has ? VISIBLE : GONE);
        setContentDescription(titleText + (has ? ", " + helpText : ""));
    }

    /** The circle fills, the tint fades and the title turns bold. */
    public void select(boolean sel, boolean animate) {
        if (sel == this.sel) return;
        this.sel = sel;
        title.setTypeface(face(sel));
        ring.setOn(sel, animate);
        int from = tintColor, to = sel ? Colors.SELECTED : 0x00000000;
        if (anim != null) anim.cancel();
        if (!animate || !Motion.enabled(getContext())) { tintColor = to; tint.setColor(to); return; }
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(Motion.CONTROL);
        anim.addUpdateListener(u -> { tintColor = AmtView.mix(from, to, (float) u.getAnimatedValue()); tint.setColor(tintColor); });
        anim.start();
    }
}
