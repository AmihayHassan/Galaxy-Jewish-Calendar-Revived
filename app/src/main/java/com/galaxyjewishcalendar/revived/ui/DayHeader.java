package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.calendar.HolidayInfo;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import java.time.LocalDate;
import java.util.function.IntConsumer;

/** The head of the day cards: arrows either side of the day's name, its Gregorian date and its holidays. */
final class DayHeader {
    final LinearLayout view;
    private final TextView line, greg, holidays;
    private final android.widget.FrameLayout fold; // the holiday line's own box: it grows and folds, the text inside only changes

    /** {@code step} gets -1 (the arrow for the day before) or +1 (the day after). */
    DayHeader(Context ctx, IntConsumer step) {
        view = Widgets.row(ctx);
        view.addView(arrow(ctx, R.drawable.ic_chev_right, "היום הקודם", -1, step));
        LinearLayout mid = Widgets.column(ctx);
        mid.setGravity(Gravity.CENTER_HORIZONTAL);
        line = Widgets.text(ctx, Type.HEADING, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
        line.setGravity(Gravity.CENTER);
        Ui.heading(line);
        line.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        mid.addView(line);
        greg = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        greg.setGravity(Gravity.CENTER);
        mid.addView(greg);
        holidays = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_VARIANT, Widgets.bold());
        holidays.setGravity(Gravity.CENTER);
        fold = new android.widget.FrameLayout(ctx);
        fold.addView(holidays);
        mid.addView(fold);
        view.addView(mid, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        view.addView(arrow(ctx, R.drawable.ic_chev_left, "היום הבא", 1, step));
    }

    /**
     * Writes the day in. {@code dir} 0: as it is built, nothing moves; +1 / -1: the day moved on / back, and each line changes where it
     * stands, its new text arriving from the side it came from; the holiday line grows or folds away.
     */
    void show(LocalDate day, int dir) {
        set(line, MonthModel.dayName(day) + " · " + MonthModel.hebrewFull(day), dir);
        set(greg, MonthModel.gregorianFull(day), dir);
        HolidayInfo info = HolidayInfo.of(day.getYear(), day.getMonthValue(), day.getDayOfMonth());
        if (!info.names.isEmpty()) {
            holidays.setTextColor(Colors.kindTint(info.kind));
            set(holidays, String.join(" · ", info.names), dir);
        }
        if (dir == 0) fold.setVisibility(info.names.isEmpty() ? View.GONE : View.VISIBLE);
        else Motion.reveal(fold, !info.names.isEmpty());
    }

    /** The "היום" pill in a card's title bar: there only while another day than today is shown; it pops in or out with a day step, and is set at once when the card is built. */
    static void syncToday(View pill, LocalDate day, int dir) { Motion.pop(pill, !day.equals(Today.date()), dir != 0); }

    private static void set(TextView t, String s, int dir) {
        if (dir == 0) t.setText(s); else Motion.swap(t, s, dir);
    }

    private static View arrow(Context ctx, int res, String description, int dir, IntConsumer step) {
        ImageView v = Widgets.symbol(ctx, res, Colors.ON_SURFACE, 48, 32);
        v.setContentDescription(description);
        v.setBackground(Ui.ripple(ctx, 0x00000000, 24));
        v.setClickable(true);
        v.setOnClickListener(x -> step.accept(dir));
        return v;
    }
}
