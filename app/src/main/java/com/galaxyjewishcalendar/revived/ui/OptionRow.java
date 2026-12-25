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

/** Radio row for option lists: title, optional help, 24 dp circle. Selected = filled ring with check, bold, tinted background; {@link #select} changes it in place, with motion (the weight itself switches at once: two weights cannot cross-fade without ghosting). */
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
        tintColor = sel ? Colors.PRIMARY_CONTAINER : 0x00000000;
        tint = Ui.round(c, tintColor, 16);
        setBackground(new RippleDrawable(ColorStateList.valueOf(Colors.PRESS), tint, Ui.round(c, Color.WHITE, 16)));
        setClickable(true);
        setOnClickListener(v -> pick.run());
        LinearLayout texts = Widgets.column(c);
        title = Widgets.text(c, Type.TITLE, Colors.ON_SURFACE, face(sel));
        texts.addView(title);
        help = Widgets.text(c, Type.SMALL, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        texts.addView(help);
        addView(texts, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        ring = new RadioMark(c, Colors.ON_PRIMARY);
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

    /** A small pill beside the text: {@code colors[1..]} as a line of dots on {@code colors[0]}; only to be seen (the words say what it shows). */
    void dots(int[] colors) {
        Context c = getContext();
        LinearLayout pill = Widgets.row(c);
        GradientDrawable g = Ui.round(c, colors[0], 12);
        g.setStroke(Ui.dpi(c, 1), Colors.OUTLINE);
        pill.setBackground(g);
        pill.setPadding(Ui.dpi(c, 6), Ui.dpi(c, 7), Ui.dpi(c, 6), Ui.dpi(c, 7));
        pill.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        for (int i = 1; i < colors.length; i++) {
            View dot = new View(c);
            dot.setBackground(Ui.round(c, colors[i], 5));
            LayoutParams p = new LayoutParams(Ui.dpi(c, 10), Ui.dpi(c, 10));
            p.setMargins(Ui.dpi(c, 2), 0, Ui.dpi(c, 2), 0);
            pill.addView(dot, p);
        }
        LayoutParams p = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        p.setMargins(Ui.dpi(c, 12), 0, Ui.dpi(c, 12), 0);
        addView(pill, indexOfChild(ring), p);
    }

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
        int from = tintColor, to = sel ? Colors.PRIMARY_CONTAINER : 0x00000000;
        if (anim != null) anim.cancel();
        if (!animate || !Motion.enabled(getContext())) { tintColor = to; tint.setColor(to); return; }
        anim = ValueAnimator.ofFloat(0f, 1f);
        anim.setDuration(Motion.CONTROL);
        anim.addUpdateListener(u -> { tintColor = AmtView.mix(from, to, (float) u.getAnimatedValue()); tint.setColor(tintColor); });
        anim.start();
    }
}
