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
        return t;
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
        ImageView ring = new ImageView(c);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(sel ? Colors.ACCENT : 0x00000000);
        g.setStroke(Ui.dpi(c, 2), sel ? Colors.ACCENT : 0xFF8A93A3);
        ring.setBackground(g);
        if (sel) { ring.setImageResource(R.drawable.ic_check); ring.setColorFilter(0xFF0B1B33); ring.setScaleType(ImageView.ScaleType.CENTER); }
        row.addView(ring, new LinearLayout.LayoutParams(Ui.dpi(c, 24), Ui.dpi(c, 24)));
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

    /** Five-row wheel-like column: the middle value is chosen, the others can be tapped. {@code labels[i]} for offset i-2 (empty = no row). */
    public static View wheelColumn(Context c, String[] labels, int selectedStyleSp, java.util.function.IntConsumer pick) {
        LinearLayout col = column(c);
        for (int i = 0; i < 5; i++) {
            final int off = i - 2;
            String s = labels[i];
            TextView t = text(c, off == 0 ? selectedStyleSp : selectedStyleSp - 5, off == 0 ? Colors.WHITE : Math.abs(off) == 1 ? Colors.GRAY : 0xFF8A93A3,
                    off == 0 ? Typeface.DEFAULT_BOLD : medium());
            t.setText(s);
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setFontFeatureSettings("tnum");
            if (!s.isEmpty() && off != 0) {
                t.setBackground(Ui.ripple(c, 0x00000000, 14));
                t.setClickable(true);
                t.setOnClickListener(v -> pick.accept(off));
            }
            col.addView(t, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dpi(c, 40)));
        }
        return col;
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
