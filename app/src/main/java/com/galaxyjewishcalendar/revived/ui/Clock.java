package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A time of day, {@code HH:MM}, read left to right: every digit is its own {@link SlideLabel} and rolls up or down only when it changes. */
final class Clock extends LinearLayout {
    private final SlideLabel[] digit = new SlideLabel[4];

    Clock(Context c, float sp, int color) {
        super(c);
        setGravity(Gravity.CENTER_VERTICAL);
        setLayoutDirection(LAYOUT_DIRECTION_LTR); // digits read left to right inside a right-to-left screen
        for (int i = 0; i < 4; i++) {
            digit[i] = new SlideLabel(c, sp, color).vertical().wrapping().quick();
            digit[i].setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); // the owner of the clock speaks the time as one
        }
        TextView colon = Widgets.text(c, sp, color, Widgets.bold());
        colon.setText(":");
        colon.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams wrap = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        addView(digit[0], wrap);
        addView(digit[1], wrap);
        addView(colon);
        addView(digit[2], wrap);
        addView(digit[3], wrap);
    }

    /**
     * Shows {@code minutes} after midnight. A digit that differs from what it showed rolls the way its part moved (the hours and the
     * minutes each the short way round, as their wheels do); with {@code animate} off, or the same time as {@code was}, nothing rolls.
     */
    void set(int minutes, int was, boolean animate) {
        int h = minutes / 60, m = minutes % 60;
        int hd = animate ? TimeSheet.way(was / 60, h, 24) : 0, md = animate ? TimeSheet.way(was % 60, m, 60) : 0;
        digit[0].set(String.valueOf(h / 10), hd);
        digit[1].set(String.valueOf(h % 10), hd);
        digit[2].set(String.valueOf(m / 10), md);
        digit[3].set(String.valueOf(m % 10), md);
    }
}
