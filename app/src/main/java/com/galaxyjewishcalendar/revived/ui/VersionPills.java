package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;

/** "Installed" and "available" as two pills with an arrow from the old to the new (the row reads right to left, so the arrow points left). */
public final class VersionPills {
    private VersionPills() {}

    public static View build(Context c, String installed, String available) {
        LinearLayout row = new LinearLayout(c);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setGravity(Gravity.CENTER);
        row.addView(column(c, "מותקנת", installed, Colors.SURFACE_CONTAINER_HIGHEST, Colors.ON_SURFACE));
        row.addView(arrow(c));
        row.addView(column(c, "זמינה", available, Colors.PRIMARY, Colors.ON_PRIMARY));
        row.setContentDescription("מותקנת " + installed + ", זמינה " + available);
        return row;
    }

    /** The arrow sits in a column like the others: an invisible label and an invisible pill-high box keep it level with the pill centers. */
    private static View arrow(Context c) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        col.addView(label(c, "מותקנת", View.INVISIBLE));
        FrameLayout box = new FrameLayout(c);
        TextView height = pillText(c, "", Colors.ON_SURFACE); // same font and padding as a pill: the box is as high as one
        height.setVisibility(View.INVISIBLE);
        box.addView(height);
        ImageView arrow = Widgets.icon(c, R.drawable.ic_arrow_left, Colors.ON_SURFACE_VARIANT, 24);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(Ui.dpi(c, 24), Ui.dpi(c, 24), Gravity.CENTER);
        lp.setMargins(Ui.dpi(c, 14), 0, Ui.dpi(c, 14), 0);
        box.addView(arrow, lp);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bp.topMargin = Ui.dpi(c, 6);
        col.addView(box, bp);
        return col;
    }

    private static View column(Context c, String label, String version, int fill, int ink) {
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        col.addView(label(c, label, View.VISIBLE));
        TextView p = pillText(c, version, ink);
        p.setBackground(Ui.round(c, fill, 100)); // a radius past half the height makes a full pill
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dpi(c, 6);
        col.addView(p, lp);
        return col;
    }

    /** As wide as its pill, text centered over it. */
    private static TextView label(Context c, String text, int visibility) {
        TextView l = Widgets.text(c, Type.SMALL, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        l.setText(text);
        l.setGravity(Gravity.CENTER);
        l.setVisibility(visibility);
        l.setLayoutParams(new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        return l;
    }

    private static TextView pillText(Context c, String version, int ink) {
        TextView p = Widgets.text(c, Type.HEADING, ink, Typeface.MONOSPACE);
        p.setText(version);
        p.setGravity(Gravity.CENTER);
        p.setTextDirection(View.TEXT_DIRECTION_LTR);
        p.getPaint().setStyle(Paint.Style.FILL_AND_STROKE); // an outline of 3% of the size: a touch heavier than regular
        p.getPaint().setStrokeWidth(p.getTextSize() * 0.03f);
        p.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 5), Ui.dpi(c, 16), Ui.dpi(c, 5));
        return p;
    }
}
