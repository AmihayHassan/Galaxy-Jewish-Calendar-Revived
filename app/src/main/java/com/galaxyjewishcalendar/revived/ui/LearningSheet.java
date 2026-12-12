package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.Prefs;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.calendar.DailyLearning;
import com.galaxyjewishcalendar.revived.calendar.HolidayInfo;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The daily-learning card: one day's portion in each study cycle the user keeps (all of them to start with). Arrows or a
 * sideways swipe go to the previous or next day; the gear opens the settings, where the cycles are chosen. A card, because
 * it is only read.
 */
public final class LearningSheet {
    private final Context ctx;
    private final Sheet sheet;
    private final DailyLearning learning;
    private final Prefs prefs;
    private Runnable onChoose;
    private LocalDate day;

    public LearningSheet(Context c, Sheet sheet, DailyLearning learning, Prefs prefs) {
        ctx = c;
        this.sheet = sheet;
        this.learning = learning;
        this.prefs = prefs;
    }

    /** What the gear (and the button on an empty card) does: open the settings, where the cycles are picked. */
    public void setOnChoose(Runnable r) { onChoose = r; }

    public void show(LocalDate d) {
        day = d;
        refresh(0);
        sheet.show();
    }

    /** The cycles the user keeps, in their order. */
    private List<DailyLearning.Cycle> chosen() {
        Set<String> hidden = prefs.learningHidden();
        List<DailyLearning.Cycle> out = new ArrayList<>();
        for (DailyLearning.Cycle c : DailyLearning.Cycle.values()) if (!hidden.contains(c.id)) out.add(c);
        return out;
    }

    /** {@code dir} +1 / -1: the day moved forward / back; the old list slides away that way and the new one comes from the other side. */
    private void refresh(int dir) {
        int h0 = sheet.heightNow();
        LinearLayout b = sheet.body();
        android.graphics.Bitmap before = dir != 0 && sheet.isShowing() ? Motion.snapshot(b) : null;
        sheet.header().addView(titleBar());
        sheet.showCloseButton();
        sheet.claim(this);
        sheet.setOnSwipe(d -> step(d));
        b.removeAllViews();

        LinearLayout head = Widgets.row(ctx);
        head.addView(arrow(R.drawable.ic_chev_right, "היום הקודם", -1));
        LinearLayout mid = Widgets.column(ctx);
        mid.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView line = Widgets.text(ctx, 19, Colors.WHITE, Typeface.DEFAULT_BOLD);
        line.setText(MonthModel.dayName(day) + " · " + MonthModel.hebrewFull(day));
        line.setGravity(Gravity.CENTER);
        Ui.heading(line);
        line.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        mid.addView(line);
        TextView greg = Widgets.text(ctx, 14, Colors.MUTED, Typeface.DEFAULT);
        greg.setText(MonthModel.gregorianFull(day));
        greg.setGravity(Gravity.CENTER);
        mid.addView(greg);
        HolidayInfo info = HolidayInfo.of(day.getYear(), day.getMonthValue(), day.getDayOfMonth());
        if (!info.names.isEmpty()) {
            TextView names = Widgets.text(ctx, 14, Colors.kindTint(info.kind), Widgets.bold());
            names.setText(String.join(" · ", info.names));
            names.setGravity(Gravity.CENTER);
            mid.addView(names);
        }
        head.addView(mid, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        head.addView(arrow(R.drawable.ic_chev_left, "היום הבא", 1));
        b.addView(head);
        Widgets.gap(ctx, b, 12);

        List<DailyLearning.Cycle> cycles = chosen();
        if (cycles.isEmpty()) {
            TextView t = Widgets.text(ctx, 17, Colors.WHITE, Widgets.bold());
            t.setText("לא נבחרו מסלולי לימוד");
            t.setGravity(Gravity.CENTER);
            b.addView(t);
            Widgets.gap(ctx, b, 4);
            TextView s = Widgets.text(ctx, 14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
            s.setText("בהגדרות בוחרים אילו מסלולים יוצגו כאן");
            s.setGravity(Gravity.CENTER);
            b.addView(s);
            Widgets.gap(ctx, b, 16);
            TextView choose = Widgets.outline(ctx, "בחירת מסלולי לימוד", Colors.ACCENT, 48);
            choose.setOnClickListener(v -> choose());
            b.addView(choose, Widgets.fill(ctx, 48));
        } else {
            for (DailyLearning.Cycle c : cycles) {
                String text = learning.of(c, day);
                b.addView(row(c.label, text != null ? text : none(c)));
            }
        }
        sheet.resizeFrom(h0);
        if (before != null) Motion.crossSlide(b, before, dir);
    }

    /** A day without a portion: Yom Kippur and Tisha B'Av in the Yerushalmi, or a date before the cycle began. */
    private String none(DailyLearning.Cycle c) {
        return c == DailyLearning.Cycle.YERUSHALMI && learning.of(c, day.plusDays(1)) != null && learning.of(c, day.minusDays(1)) != null
                ? "אין דף היום" : "אין לימוד בתאריך זה";
    }

    private void step(int d) {
        day = day.plusDays(d);
        refresh(d);
    }

    private void choose() {
        sheet.dismiss();
        if (onChoose != null) onChoose.run();
    }

    /** The fixed title: the same bar as every card, with the gear that leads to the choice of cycles. */
    private View titleBar() {
        TopBar bar = new TopBar(ctx, R.drawable.ic_close, "סגירה", sheet::dismiss, false);
        bar.setTitle("לימוד יומי");
        bar.setLayoutParams(TopBar.size(ctx));
        ImageView g = new ImageView(ctx);
        g.setImageResource(R.drawable.ic_settings);
        g.setColorFilter(Colors.ACCENT);
        g.setScaleType(ImageView.ScaleType.CENTER);
        g.setBackground(Ui.ripple(ctx, 0x00000000, 24));
        g.setClickable(true);
        g.setContentDescription("בחירת מסלולי לימוד");
        g.setOnClickListener(v -> choose());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dpi(ctx, 48), Ui.dpi(ctx, 48));
        lp.setMarginEnd(Ui.dpi(ctx, 12));
        bar.addView(g, lp);
        return bar;
    }

    private View arrow(int res, String description, int dir) {
        ImageView v = Widgets.icon(ctx, res, Colors.WHITE, 48);
        v.setContentDescription(description);
        v.setBackground(Ui.ripple(ctx, 0x00000000, 24));
        v.setClickable(true);
        v.setOnClickListener(x -> step(dir));
        return v;
    }

    /** One cycle: its name small above, the day's portion large below; one TalkBack stop with both. */
    private View row(String label, String text) {
        LinearLayout r = Widgets.column(ctx);
        r.setBackground(Ui.round(ctx, Colors.BAR, 12));
        r.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 10), Ui.dpi(ctx, 16), Ui.dpi(ctx, 12));
        r.setMinimumHeight(Ui.dpi(ctx, 56));
        r.setFocusable(true);
        r.setContentDescription(label + ": " + text);
        TextView l = Widgets.text(ctx, 14, Colors.ACCENT, Widgets.bold());
        l.setText(label);
        l.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        r.addView(l);
        TextView t = Widgets.text(ctx, 18, Colors.WHITE, Widgets.medium());
        t.setText(text);
        t.setLineSpacing(0, 1.1f);
        t.setPadding(0, Ui.dpi(ctx, 2), 0, 0);
        t.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        r.addView(t);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dpi(ctx, 6);
        r.setLayoutParams(lp);
        return r;
    }
}
