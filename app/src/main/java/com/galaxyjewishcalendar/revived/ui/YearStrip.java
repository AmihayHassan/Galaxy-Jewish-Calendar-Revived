package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The years above a list of dates: the Hebrew one at the start, the Gregorian one at the end. They are the first row's, until a new year's
 * title in the list rises into the strip and takes its place. A list tags each row with {@link #row} and takes its titles from
 * {@link #heading}.
 */
final class YearStrip extends LinearLayout {
    private final int size, height, headingInset;
    private final YearSlot heb, greg;

    /** {@code size}: the text's (sp); {@code height}: of the line, {@code inset} and {@code headingInset}: the sides of the strip and of a title (dp). */
    YearStrip(Context c, int size, int height, int inset, int headingInset) {
        super(c);
        this.size = size;
        this.height = height = Math.round(height * Math.max(1, c.getResources().getConfiguration().fontScale)); // a bigger font needs a taller line
        this.headingInset = headingInset;
        setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        setPadding(Ui.dpi(c, inset), Ui.dpi(c, 4), Ui.dpi(c, inset), 0); // no gap under it, so a title rises into the strip without a jump
        setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO); // every row already says its own years
        heb = new YearSlot(c, Gravity.START);
        greg = new YearSlot(c, Gravity.END);
        addView(heb, new LayoutParams(0, Ui.dpi(c, height), 1));
        addView(greg, new LayoutParams(0, Ui.dpi(c, height), 1));
    }

    private static final class Years {
        final String heb, greg;
        final boolean head;
        Years(String heb, String greg, boolean head) { this.heb = heb; this.greg = greg; this.head = head; }
    }

    /** The tag of a row that falls in these years. */
    static Object row(String hebYear, String gregYear) { return new Years(hebYear, gregYear, false); }

    /** The small title where a new year starts: only the year that changes (the other is null), at its own side, where the strip shows it. */
    View heading(String hebYear, String gregYear) {
        Context c = getContext();
        LinearLayout h = Widgets.row(c);
        h.setPadding(Ui.dpi(c, headingInset), Ui.dpi(c, 16), Ui.dpi(c, headingInset), Ui.dpi(c, 4));
        h.setTag(new Years(hebYear, gregYear, true));
        h.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        h.addView(year(hebYear, Gravity.START), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1)); // the first child sits at the start (right)
        h.addView(year(gregYear, Gravity.END), new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        return h;
    }

    private TextView year(String s, int gravity) {
        TextView t = Widgets.text(getContext(), size, Colors.PRIMARY, Widgets.bold());
        t.setGravity(gravity | Gravity.TOP); // a title's text and the strip's start alike, so one carries on from the other
        t.setText(s);
        return t;
    }

    /** Puts into the strip the years of {@code table} scrolled {@code scrollY} down (of the same scroller that holds it). */
    void show(ViewGroup table, int scrollY) {
        int top = scrollY - table.getTop();
        for (int i = 0; i < table.getChildCount(); i++) {
            Object tag = table.getChildAt(i).getTag();
            if (!(tag instanceof Years) || ((Years) tag).head) continue;
            slide(heb, ((Years) tag).heb, table, top, true);
            slide(greg, ((Years) tag).greg, table, top, false);
            return;
        }
    }

    /** A title of this calendar's years takes over only once its text reaches the top edge; it is pushed in over the strip's height. */
    private void slide(YearSlot slot, String year, ViewGroup table, int top, boolean hebrew) {
        int h = Ui.dpi(getContext(), height);
        String coming = null;
        int rise = 0;
        for (int i = 0; i < table.getChildCount(); i++) {
            View c = table.getChildAt(i);
            if (!(c.getTag() instanceof Years) || !((Years) c.getTag()).head) continue;
            String y = hebrew ? ((Years) c.getTag()).heb : ((Years) c.getTag()).greg;
            if (y == null) continue;
            if (c.getHeight() == 0) break; // just added, not laid out yet: its top says nothing (it would read as scrolled past, and the next year would show for a moment)
            int t = c.getTop() + c.getPaddingTop() - top; // where the title's own text starts, measured from the top edge
            if (t <= -h) { year = y; continue; }
            if (t <= 0) { coming = y; rise = t; }
            break;
        }
        slot.show(year, coming, rise);
    }

    /** One year in the strip. The next year, when one is coming, rides in from below as the old one leaves upwards: both follow the title as it rises. */
    private final class YearSlot extends FrameLayout {
        private final TextView now, next;

        YearSlot(Context c, int gravity) {
            super(c);
            now = year("", gravity);
            next = year("", gravity);
            next.setVisibility(INVISIBLE);
            addView(now, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
            addView(next, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
        }

        /** {@code rise} is how far the coming title's text has gone above the top edge of the list (0 or less), down to minus the strip's height. */
        void show(String year, String coming, int rise) {
            if (!year.contentEquals(now.getText())) now.setText(year);
            float h = Ui.dpi(getContext(), height), shift = Math.max(-h, Math.min(0, rise));
            now.setTranslationY(coming == null ? 0 : shift);
            next.setVisibility(coming == null ? INVISIBLE : VISIBLE);
            if (coming != null) {
                if (!coming.contentEquals(next.getText())) next.setText(coming);
                next.setTranslationY(h + shift);
            }
        }
    }
}
