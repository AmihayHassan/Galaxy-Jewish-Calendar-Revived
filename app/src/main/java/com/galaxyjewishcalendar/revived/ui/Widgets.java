package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.RippleDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;

/** Small building blocks shared by the sheets and the event form (same look as the mockup). */
public final class Widgets {
    private Widgets() { }

    /** The "היום" pill (the calendar's and the cards'): accent, drawn 36 dp tall and {@code touchDp} tall to hit; it says where it goes. */
    public static TextView todayPill(Context c, int touchDp, Runnable go) {
        TextView t = new TextView(c);
        t.setText("היום");
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, Type.BODY);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dpi(c, touchDp));
        t.setTextColor(Colors.ON_PRIMARY);
        int inset = Ui.dpi(c, (touchDp - 36) / 2);
        t.setBackground(new InsetDrawable(Ui.round(c, Colors.PRIMARY, 18), 0, inset, 0, inset));
        t.setPadding(Ui.dpi(c, 13), 0, Ui.dpi(c, 13), 0); // after the background: a drawable's own padding (the inset) would replace it
        t.setContentDescription("חזרה להיום");
        t.setOnClickListener(v -> go.run());
        return t;
    }

    public static TextView text(Context c, float sp, int color, Typeface face) {
        TextView t = new TextView(c);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(face);
        return t;
    }

    /** The title at the top of a card or of a group in it (a heading for screen readers). */
    public static TextView cardTitle(Context c, String title, int bottomDp) {
        TextView t = text(c, Type.TITLE, Colors.ON_SURFACE, Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setText(title);
        Ui.heading(t);
        t.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 14), Ui.dpi(c, 16), Ui.dpi(c, bottomDp));
        return t;
    }

    public static Typeface bold() { return Typeface.create("sans-serif-medium", Typeface.BOLD); }

    /** A 1 dp separating line across a column (colour {@code divider}; on a card use {@link Colors#EDGE} instead). */
    public static View divider(Context c) { return divider(c, Colors.OUTLINE_VARIANT); }

    public static View divider(Context c, int color) {
        View v = new View(c);
        v.setBackgroundColor(color);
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

    /** An icon button's picture: the 24 dp symbol drawn at {@code glyphDp}, centred in a {@code boxDp} square. 32 dp in a 48 dp target keeps the thin Material strokes easy to see; {@link #icon} draws at 24 dp. */
    public static ImageView symbol(Context c, int res, int tint, int boxDp, int glyphDp) {
        ImageView v = new ImageView(c);
        v.setImageResource(res);
        v.setColorFilter(tint);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int pad = Ui.dpi(c, (boxDp - glyphDp) / 2f);
        v.setPadding(pad, pad, pad, pad);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dpi(c, boxDp), Ui.dpi(c, boxDp)));
        return v;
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
        return new RippleDrawable(ColorStateList.valueOf(Colors.PRESS), g, Ui.round(c, 0xFFFFFFFF, radiusDp));
    }

    /**
     * A tappable row of a card: icon, title, then the {@code end} views (a value, a chevron). With a {@code subtitle} under the title it
     * is the taller settings row (72 dp, 17 sp title); the side padding is 16 dp either way, and a caller may change it.
     */
    public static LinearLayout linkRow(Context c, int iconRes, String title, String subtitle, Runnable click, View... end) {
        boolean two = subtitle != null;
        LinearLayout r = row(c);
        r.setMinimumHeight(Ui.dpi(c, two ? 72 : 64));
        r.setPadding(Ui.dpi(c, 16), two ? Ui.dpi(c, 10) : 0, Ui.dpi(c, 16), two ? Ui.dpi(c, 10) : 0);
        r.setBackground(Ui.ripple(c, 0x00000000, two ? 16 : 12));
        r.setClickable(true);
        r.setOnClickListener(v -> click.run());
        r.addView(icon(c, iconRes, Colors.PRIMARY, 24));
        LinearLayout texts = column(c);
        texts.setPadding(0, 0, Ui.dpi(c, 12), 0); // right = start (the screen is always right to left; setPaddingRelative came out mirrored)
        TextView t = text(c, Type.TITLE, Colors.ON_SURFACE, bold());
        t.setText(title);
        t.setTextDirection(View.TEXT_DIRECTION_RTL); // a Latin name (KosherJava) still sits at the start, on the right
        texts.addView(t);
        if (two) {
            TextView h = text(c, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
            h.setTextDirection(View.TEXT_DIRECTION_RTL);
            h.setText(subtitle);
            texts.addView(h);
        }
        r.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        for (View v : end) r.addView(v);
        return r;
    }

    /**
     * Gives a row of a card a highlight (pressed, ripple) that reaches {@code padDp} past its content on both sides, so the content sits inside
     * it and not on its edge. The parents must not clip ({@code setClipToPadding(false)}, and {@code setClipChildren(false)} above a nested one).
     */
    public static <T extends LinearLayout> T bleed(T row, int padDp) {
        int pad = Ui.dpi(row.getContext(), padDp);
        row.setPadding(pad, row.getPaddingTop(), pad, row.getPaddingBottom());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(-pad, 0, -pad, 0);
        row.setLayoutParams(lp);
        return row;
    }

    /** The chevron at the end of a row that opens something. */
    public static ImageView chevron(Context c) { return symbol(c, R.drawable.ic_chev_left, Colors.ON_SURFACE_VARIANT, 32, 32); }

    /** A card on a page: a column in the card colour with rounded corners (the event form's are rounder than settings' and the reminder's). */
    public static LinearLayout card(Context c, float radiusDp) {
        LinearLayout l = column(c);
        l.setBackground(Ui.round(c, Colors.SURFACE_CONTAINER, radiusDp));
        return l;
    }

    /** Filled pill button (primary: light blue). */
    public static TextView primary(Context c, String label, int heightDp) {
        TextView t = text(c, Type.BODY, Colors.ON_PRIMARY, bold());
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dpi(c, heightDp));
        t.setBackground(Ui.ripple(c, Colors.PRIMARY, heightDp / 2f));
        t.setClickable(true);
        Ui.press(t);
        return t;
    }

    /** Outlined pill button; {@code color} is the text and edge colour (white or danger red). */
    public static TextView outline(Context c, String label, int color, int heightDp) { return outline(c, label, color, heightDp, Type.TITLE); }

    /** {@link #outline} with another text size. */
    public static TextView outline(Context c, String label, int color, int heightDp, float sp) {
        TextView t = text(c, sp, color, bold());
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dpi(c, heightDp));
        t.setBackground(ring(c, 0x00000000, color == Colors.ON_SURFACE ? Colors.OUTLINE : color, heightDp / 2f));
        t.setClickable(true);
        Ui.press(t);
        return t;
    }

    /** Radio row for option lists: title, optional help, 24 dp circle. Selected = filled ring with check, bold, tinted background. */
    public static View optionRow(Context c, String title, String help, boolean sel, Runnable pick) { return inset(new OptionRow(c, title, help, sel, pick), 0); }

    /** An option row inside a card: kept off the card edge (2 dp above and below each option, 8 dp at the sides) so its tint is a rounded block, the same in every card. */
    public static OptionRow inset(OptionRow r) { return inset(r, 8); }

    /** {@link #inset(OptionRow)} with its own {@code sideDp} (0 where the parent, like a sheet, already pads the sides). */
    public static OptionRow inset(OptionRow r, int sideDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(Ui.dpi(r.getContext(), sideDp), Ui.dpi(r.getContext(), 2), Ui.dpi(r.getContext(), sideDp), Ui.dpi(r.getContext(), 2)); // 4 dp between two options; a card adds 4 dp above the first and below the last
        r.setLayoutParams(lp);
        return r;
    }

    /** Wheel columns with the selection band behind the middle row. */
    public static View wheelBand(Context c, View columns) {
        android.widget.FrameLayout f = new android.widget.FrameLayout(c);
        View band = new View(c);
        band.setBackground(Ui.round(c, Colors.PRIMARY_CONTAINER, 14));
        band.setAlpha(0.55f);
        android.widget.FrameLayout.LayoutParams bp = new android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, Ui.dpi(c, 40));
        bp.topMargin = Ui.dpi(c, 80);
        f.addView(band, bp);
        f.addView(columns, new android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.WRAP_CONTENT));
        return f;
    }
}
