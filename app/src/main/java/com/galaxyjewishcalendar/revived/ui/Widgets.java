package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;

/** Small building blocks shared by the sheets and the event form (same look as the mockup). */
public final class Widgets {
    private Widgets() { }

    public static final int DANGER = 0xFFFF8A80, ERROR = 0xFFFFB4AB, EDGE = 0xFF3D424D;

    public static TextView text(Context c, float sp, int color, Typeface face) {
        TextView t = new TextView(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(face);
        return t;
    }

    public static Typeface bold() { return Typeface.create("sans-serif-medium", Typeface.BOLD); }

    /** A 1 dp separating line across a column (colour {@code divider}; on a card use {@link #EDGE} instead). */
    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(Colors.DIVIDER);
        v.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dpi(c, 1)));
        return v;
    }

    public static Typeface medium() { return Typeface.create("sans-serif-medium", Typeface.NORMAL); }

    public static LinearLayout row(Context c) {
        LinearLayout r = new LinearLayout(c);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    public static LinearLayout column(Context c) {
        LinearLayout r = new LinearLayout(c);
        r.setOrientation(LinearLayout.VERTICAL);
        return r;
    }

    public static LinearLayout.LayoutParams weight(Context c, float w, int heightDp, int marginDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, heightDp < 0 ? LinearLayout.LayoutParams.WRAP_CONTENT : Ui.dpi(c, heightDp), w);
        p.setMargins(Ui.dpi(c, marginDp), 0, Ui.dpi(c, marginDp), 0);
        return p;
    }

    public static LinearLayout.LayoutParams fill(Context c, int heightDp) {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dpi(c, heightDp));
    }

    public static void gap(Context c, LinearLayout parent, int dp) {
        parent.addView(new View(c), new LinearLayout.LayoutParams(1, Ui.dpi(c, dp)));
    }

    public static ImageView icon(Context c, int res, int tint, int sizeDp) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        v.setColorFilter(tint);
        v.setScaleType(ImageView.ScaleType.CENTER);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dpi(c, sizeDp), Ui.dpi(c, sizeDp)));
        return v;
    }

    /** Outline rectangle with ripple. */
    public static android.graphics.drawable.Drawable ring(Context c, int fill, int stroke, float radiusDp) {
        GradientDrawable g = Ui.round(c, fill, radiusDp);
        g.setStroke(Ui.dpi(c, 1), stroke);
        return new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), g, Ui.round(c, 0xFFFFFFFF, radiusDp));
    }

    /** Filled pill button (primary: light blue). */
    public static TextView primary(Context c, String label, int heightDp) {
        TextView t = text(c, 16, Colors.ON_ACCENT, bold());
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dpi(c, heightDp));
        t.setBackground(Ui.ripple(c, Colors.ACCENT, heightDp / 2f));
        t.setClickable(true);
        Ui.press(t);
        return t;
    }

    /** Outlined pill button; {@code color} is the text and edge colour (white or danger red). */
    public static TextView outline(Context c, String label, int color, int heightDp) {
        TextView t = text(c, 16, color, bold());
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dpi(c, heightDp));
        t.setBackground(ring(c, 0x00000000, color == Colors.WHITE ? EDGE : color, heightDp / 2f));
        t.setClickable(true);
        Ui.press(t);
        return t;
    }

    /** A whole-row on/off switch: title, help line, the word "פעיל"/"כבוי" and the large switch. Tapping anywhere runs {@code toggle}. */
    public static View switchRow(Context c, String title, String help, boolean on, Runnable toggle) {
        LinearLayout row = row(c);
        row.setMinimumHeight(Ui.dpi(c, 72));
        row.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 10), Ui.dpi(c, 16), Ui.dpi(c, 10));
        row.setBackground(Ui.ripple(c, 0x00000000, 16));
        row.setClickable(true);
        row.setOnClickListener(v -> toggle.run());
        LinearLayout texts = column(c);
        TextView t = text(c, 17, Colors.WHITE, bold());
        t.setText(title);
        texts.addView(t);
        if (help != null && !help.isEmpty()) {
            TextView h = text(c, 14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
            h.setText(help);
            h.setLineSpacing(0, 1.1f);
            texts.addView(h);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView word = text(c, 14, on ? Colors.WHITE : Colors.DISABLED_TEXT, bold());
        word.setText(on ? "פעיל" : "כבוי");
        word.setPadding(Ui.dpi(c, 8), 0, Ui.dpi(c, 10), 0);
        row.addView(word);
        SwitchView sv = new SwitchView(c);
        sv.setOn(on);
        row.addView(sv);
        String said = title + (help == null || help.isEmpty() ? "" : ", " + help);
        row.setContentDescription(said);
        row.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Switch");
                info.setCheckable(true);
                info.setChecked(on);
                info.setText(said + ", " + (on ? "פעיל" : "כבוי"));
            }
        });
        return row;
    }

    /** Radio row for option lists: title, optional help, 24 dp circle. Selected = filled ring with check, bold, tinted background. */
    public static View optionRow(Context c, String title, String help, boolean sel, Runnable pick) {
        LinearLayout row = row(c);
        row.setMinimumHeight(Ui.dpi(c, 56));
        row.setPadding(Ui.dpi(c, 12), Ui.dpi(c, 8), Ui.dpi(c, 12), Ui.dpi(c, 8));
        row.setBackground(Ui.ripple(c, sel ? Colors.SELECTED : 0x00000000, 16));
        row.setClickable(true);
        row.setOnClickListener(v -> pick.run());
        LinearLayout texts = column(c);
        TextView t = text(c, 16, Colors.WHITE, Typeface.create("sans-serif-medium", sel ? Typeface.BOLD : Typeface.NORMAL));
        t.setText(title);
        texts.addView(t);
        if (help != null && !help.isEmpty()) {
            TextView h = text(c, 13, Colors.MUTED, Typeface.DEFAULT);
            h.setText(help);
            texts.addView(h);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        RadioMark ring = new RadioMark(c, 0xFF0B1B33);
        ring.setOn(sel, false);
        row.addView(ring);
        row.setContentDescription(title + (help == null || help.isEmpty() ? "" : ", " + help));
        row.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.RadioButton");
                info.setCheckable(true);
                info.setChecked(sel);
            }
        });
        return row;
    }

    /** Wheel columns with the selection band behind the middle row. */
    public static View wheelBand(Context c, View columns) {
        android.widget.FrameLayout f = new android.widget.FrameLayout(c);
        View band = new View(c);
        band.setBackground(Ui.round(c, Colors.SELECTED, 14));
        band.setAlpha(0.55f);
        android.widget.FrameLayout.LayoutParams bp = new android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, Ui.dpi(c, 40));
        bp.topMargin = Ui.dpi(c, 80);
        f.addView(band, bp);
        f.addView(columns, new android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.WRAP_CONTENT));
        return f;
    }
}
