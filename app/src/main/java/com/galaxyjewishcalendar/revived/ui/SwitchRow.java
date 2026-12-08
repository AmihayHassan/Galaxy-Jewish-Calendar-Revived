package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A whole-row on/off switch: title, help line, the word "פעיל"/"כבוי" and the large switch. Tapping anywhere runs {@code toggle}; {@link #set} changes it in place, with motion. */
public final class SwitchRow extends LinearLayout {
    private final String title;
    private final TextView help, word;
    private final SwitchView sv;
    private boolean on;

    public SwitchRow(Context c, String title, String helpText, boolean on, Runnable toggle) {
        super(c);
        this.title = title;
        setGravity(Gravity.CENTER_VERTICAL);
        setMinimumHeight(Ui.dpi(c, 72));
        setPadding(Ui.dpi(c, 16), Ui.dpi(c, 10), Ui.dpi(c, 16), Ui.dpi(c, 10));
        setBackground(Ui.ripple(c, 0x00000000, 16));
        setClickable(true);
        setOnClickListener(v -> toggle.run());
        LinearLayout texts = Widgets.column(c);
        TextView t = Widgets.text(c, 17, Colors.WHITE, Widgets.bold());
        t.setText(title);
        texts.addView(t);
        help = Widgets.text(c, 14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
        help.setLineSpacing(0, 1.1f);
        texts.addView(help);
        addView(texts, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        word = Widgets.text(c, 14, Colors.WHITE, Widgets.bold());
        word.setPadding(Ui.dpi(c, 8), 0, Ui.dpi(c, 10), 0);
        addView(word);
        sv = new SwitchView(c);
        sv.setOnAmt(a -> word.setTextColor(AmtView.mix(Colors.DISABLED_TEXT, Colors.WHITE, a)));
        addView(sv);
        setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Switch");
                info.setCheckable(true);
                info.setChecked(SwitchRow.this.on);
                info.setText(getContentDescription() + ", " + (SwitchRow.this.on ? "פעיל" : "כבוי"));
            }
        });
        set(on, helpText, false);
    }

    public void set(boolean on, String helpText, boolean animate) {
        this.on = on;
        boolean has = helpText != null && !helpText.isEmpty();
        if (animate) Motion.swap(help, has ? helpText : ""); else help.setText(has ? helpText : "");
        help.setVisibility(has ? VISIBLE : GONE);
        word.setText(on ? "פעיל" : "כבוי");
        sv.setOn(on, animate);
        word.setTextColor(AmtView.mix(Colors.DISABLED_TEXT, Colors.WHITE, sv.amt)); // the word fades with the switch (the listener below follows the motion)
        setContentDescription(title + (has ? ", " + helpText : ""));
    }
}
