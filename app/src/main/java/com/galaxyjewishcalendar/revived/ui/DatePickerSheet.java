package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.calendar.DatePickerModel;
import com.galaxyjewishcalendar.revived.calendar.DatePickerModel.Unit;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.galaxyjewishcalendar.revived.calendar.MonthModel.Mode;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;

/** "Go to date" sheet: calendar switch, three drag-scroll wheels, quick jump, typed fields. */
public final class DatePickerSheet {
    private static final Unit[] UNITS = {Unit.DAY, Unit.WEEK, Unit.MONTH, Unit.YEAR};
    private static final String[] UNIT_NAME = {"יום", "שבוע", "חודש", "שנה"};

    private final Context ctx;
    private final Sheet sheet;
    private DatePickerModel model;
    private int unit = 0;
    private LocalDate today;
    private Consumer<LocalDate> onPick;
    private EditText dayField, yearField;
    private boolean refreshing;
    // the wheels live across refreshes: rebuilding them under the finger would end the drag
    private boolean built;
    private LinearLayout top, bottom;
    private Wheel dayW, monW, yearW;
    private String title = "מעבר לתאריך";
    // these live across refreshes too, so a change can slide instead of being redrawn
    private Segmented modes;
    private SlideLabel unitName, monthName;
    private int unitDir, monthDir, lastMonthKey;
    private LocalDate lastDate; // the date the wheels showed before, to know which way a jump moved them

    public DatePickerSheet(Context c, Sheet sheet) {
        ctx = c;
        this.sheet = sheet;
    }

    public void show(Mode mode, LocalDate date, LocalDate today, Consumer<LocalDate> onPick) { show("מעבר לתאריך", mode, date, today, onPick); }

    public void show(String title, Mode mode, LocalDate date, LocalDate today, Consumer<LocalDate> onPick) {
        this.title = title;
        this.model = new DatePickerModel(mode, date);
        this.today = today;
        this.onPick = onPick;
        unit = 0;
        built = false;
        lastMonthKey = Integer.MIN_VALUE;
        lastDate = null;
        refresh();
        sheet.show();
    }

    /** A wheel step happened (redraw) or hit the end of its range. */
    private boolean moved(boolean changed) { if (changed) refresh(); return changed; }

    private void refresh() {
        refreshing = true;
        boolean fresh = !built; // the first draw after show() never animates
        if (!built) {
            LinearLayout body = sheet.body();
            body.removeAllViews();
            top = new LinearLayout(ctx);
            top.setOrientation(LinearLayout.VERTICAL);
            bottom = new LinearLayout(ctx);
            bottom.setOrientation(LinearLayout.VERTICAL);
            dayW = new Wheel(ctx, "יום", s -> { int was = model.day(); model.setDay(was + s); return moved(model.day() != was); });
            monW = new Wheel(ctx, "חודש", s -> { int was = model.monthIndex(); model.setMonthIndex(was + s); return moved(model.monthIndex() != was); });
            yearW = new Wheel(ctx, "שנה", s -> { int was = model.year(); model.setYear(was + s); return moved(model.year() != was); });
            LinearLayout cols = Widgets.row(ctx);
            cols.setBaselineAligned(false);
            cols.addView(dayW, Widgets.weight(ctx, 1f, 200, 4));
            cols.addView(monW, Widgets.weight(ctx, 1.4f, 200, 4));
            cols.addView(yearW, Widgets.weight(ctx, 1.2f, 200, 4));
            modes = new Segmented(ctx, new String[] {"עברי", "לועזי"}, 40);
            modes.setOnPick(i -> { model.setMode(i == 0 ? Mode.HEBREW : Mode.GREGORIAN); lastMonthKey = Integer.MIN_VALUE; lastDate = null; refresh(); });
            unitName = new SlideLabel(ctx, 16, Colors.WHITE);
            monthName = new SlideLabel(ctx, 16, Colors.WHITE);
            body.addView(top);
            body.addView(Widgets.wheelBand(ctx, cols));
            body.addView(bottom);
            built = true;
        }
        for (View keep : new View[] {modes, unitName, monthName}) if (keep.getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) keep.getParent()).removeView(keep); // they live on, only their rows are rebuilt
        top.removeAllViews();
        bottom.removeAllViews();
        LinearLayout b = top;
        boolean heb = model.mode() == Mode.HEBREW;
        LocalDate d = model.date();

        LinearLayout head = Widgets.row(ctx);
        TextView titleView = Widgets.text(ctx, 20, Colors.WHITE, Typeface.DEFAULT_BOLD);
        titleView.setText(title);
        Ui.heading(titleView);
        head.addView(titleView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView other = Widgets.text(ctx, 14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
        other.setText(MonthModel.dayName(d) + " · " + (heb ? MonthModel.gregorianFull(d) : MonthModel.hebrewFull(d)));
        other.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        head.addView(other);
        b.addView(head);
        Widgets.gap(ctx, b, 14);

        // calendar switch (the thumb slides)
        modes.select(heb ? 0 : 1, !fresh);
        b.addView(modes, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        Widgets.gap(ctx, b, 14);

        // three wheels, five rows each; the middle row is the chosen value
        int day = model.day(), dayCount = model.dayCount(), mi = model.monthIndex(), year = model.year();
        List<String> months = model.monthNames();
        String[] dl = new String[5], ml = new String[5], yl = new String[5];
        for (int i = 0; i < 5; i++) {
            int o = i - 2;
            dl[i] = day + o >= 1 && day + o <= dayCount ? model.dayText(day + o) : "";
            ml[i] = mi + o >= 0 && mi + o < months.size() ? months.get(mi + o) : "";
            yl[i] = model.yearText(year + o);
        }
        int dd = lastDate == null ? 0 : Integer.signum(d.compareTo(lastDate)); // wheels glide the way a jump, today or typing moved the date
        lastDate = d;
        dayW.setLabels(dl, dd);
        monW.setLabels(ml, dd);
        yearW.setLabels(yl, dd);
        b = bottom;
        Widgets.gap(ctx, b, 14);

        // quick jump
        LinearLayout qh = Widgets.row(ctx);
        TextView ql = Widgets.text(ctx, 13, Colors.DISABLED_TEXT, Typeface.DEFAULT);
        ql.setText("קפיצה מהירה");
        qh.addView(ql, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView todayBtn = pill("היום", Colors.SELECTED, Colors.WHITE, 32, 14);
        todayBtn.setOnClickListener(v -> { model.setDate(today); refresh(); });
        qh.addView(todayBtn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dpi(ctx, 32)));
        b.addView(qh);
        Widgets.gap(ctx, b, 8);
        LinearLayout jump = Widgets.row(ctx);
        TextView back = Widgets.outline(ctx, "אחורה", Colors.WHITE, 48, 15);
        back.setContentDescription(UNIT_NAME[unit] + " אחורה");
        back.setOnClickListener(v -> { model.jump(UNITS[unit], -1); refresh(); });
        jump.addView(back, Widgets.weight(ctx, 1, 48, 4));
        jump.addView(unitSelector(), new LinearLayout.LayoutParams(Ui.dpi(ctx, 116), Ui.dpi(ctx, 48)));
        TextView fwd = Widgets.outline(ctx, "קדימה", Colors.WHITE, 48, 15);
        fwd.setContentDescription(UNIT_NAME[unit] + " קדימה");
        fwd.setOnClickListener(v -> { model.jump(UNITS[unit], 1); refresh(); });
        jump.addView(fwd, Widgets.weight(ctx, 1, 48, 4));
        b.addView(jump);
        Widgets.gap(ctx, b, 14);

        // typed date
        TextView tl = Widgets.text(ctx, 13, Colors.DISABLED_TEXT, Typeface.DEFAULT);
        tl.setText("הקלדת תאריך");
        b.addView(tl);
        Widgets.gap(ctx, b, 6);
        LinearLayout typed = Widgets.row(ctx);
        dayField = field("יום", model.dayText(day), model::allowsDay);
        typed.addView(dayField, Widgets.weight(ctx, 1f, 48, 4));
        typed.addView(monthStepper(months.get(mi)), Widgets.weight(ctx, 1.4f, 48, 4));
        yearField = field("שנה", model.yearText(year), model::allowsYear); // Hebrew years as letters too
        typed.addView(yearField, Widgets.weight(ctx, 1.2f, 48, 4));
        b.addView(typed);
        Widgets.gap(ctx, b, 18);

        LinearLayout actions = Widgets.row(ctx);
        TextView cancel = Widgets.outline(ctx, "ביטול", Colors.WHITE, 52);
        cancel.setBackground(Widgets.ring(ctx, 0x00000000, Colors.DIVIDER, 26));
        cancel.setOnClickListener(v -> sheet.dismiss());
        actions.addView(cancel, Widgets.weight(ctx, 1, 52, 5));
        TextView go = pill("מעבר", Colors.ACCENT, Colors.ON_ACCENT, 52, 16);
        go.setTypeface(Typeface.DEFAULT_BOLD);
        go.setOnClickListener(v -> commit());
        actions.addView(go, Widgets.weight(ctx, 1, 52, 5));
        b.addView(actions);
        refreshing = false;
    }

    private TextView pill(String label, int bg, int fg, int heightDp, float sp) {
        TextView t = Widgets.text(ctx, sp, fg, Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dpi(ctx, heightDp));
        t.setPadding(Ui.dpi(ctx, 14), 0, Ui.dpi(ctx, 14), 0);
        t.setBackground(Ui.ripple(ctx, bg, heightDp / 2f));
        t.setClickable(true);
        return t;
    }

    private View unitSelector() {
        SwipeRow box = new SwipeRow(ctx);
        box.setOnSwipe(dir -> { unit = (unit + dir + UNITS.length) % UNITS.length; unitDir = dir; refresh(); }); // swipe or the arrows
        box.setBackground(ringFill(Colors.BG, 0xFF2A2E38, 24));
        box.addView(arrow(R_RIGHT, "יחידה קודמת", -1), new LinearLayout.LayoutParams(Ui.dpi(ctx, 30), LinearLayout.LayoutParams.MATCH_PARENT));
        unitName.set(UNIT_NAME[unit], unitDir);
        unitDir = 0;
        unitName.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        box.addView(unitName, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
        box.addView(arrow(R_LEFT, "יחידה הבאה", 1), new LinearLayout.LayoutParams(Ui.dpi(ctx, 30), LinearLayout.LayoutParams.MATCH_PARENT));
        return box;
    }

    private static final int R_RIGHT = com.galaxyjewishcalendar.revived.R.drawable.ic_chev_right, R_LEFT = com.galaxyjewishcalendar.revived.R.drawable.ic_chev_left;

    private android.graphics.drawable.Drawable ringFill(int fill, int stroke, float radiusDp) {
        android.graphics.drawable.GradientDrawable g = Ui.round(ctx, fill, radiusDp);
        g.setStroke(Ui.dpi(ctx, 1), stroke);
        return g;
    }

    private View arrow(int res, String description, int step) {
        android.widget.ImageView v = new android.widget.ImageView(ctx);
        v.setImageResource(res);
        v.setColorFilter(Colors.GRAY);
        v.setScaleType(android.widget.ImageView.ScaleType.CENTER);
        v.setContentDescription(description);
        v.setClickable(true);
        v.setOnClickListener(x -> { unit = (unit + step + UNITS.length) % UNITS.length; unitDir = step; refresh(); });
        return v;
    }

    private void stepMonth(int dir) {
        int n = model.monthNames().size();
        monthDir = dir;
        model.setMonthIndex((model.monthIndex() + dir + n) % n);
        refresh();
    }

    private View monthStepper(String name) {
        SwipeRow box = new SwipeRow(ctx);
        box.setOnSwipe(this::stepMonth); // swipe or the arrows
        box.setBackground(ringFill(Colors.BG, 0xFF3D424D, 14));
        int key = model.year() * 100 + model.monthIndex();
        int dir = monthDir != 0 ? monthDir : lastMonthKey == Integer.MIN_VALUE ? 0 : Integer.compare(key, lastMonthKey); // wheels and typing slide the way the date moved
        monthDir = 0;
        lastMonthKey = key;
        android.widget.ImageView prev = (android.widget.ImageView) arrow(R_RIGHT, "חודש קודם", 0);
        prev.setOnClickListener(x -> stepMonth(-1));
        android.widget.ImageView next = (android.widget.ImageView) arrow(R_LEFT, "חודש הבא", 0);
        next.setOnClickListener(x -> stepMonth(1));
        box.addView(prev, new LinearLayout.LayoutParams(Ui.dpi(ctx, 28), LinearLayout.LayoutParams.MATCH_PARENT));
        monthName.set(name, dir);
        box.addView(monthName, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
        box.addView(next, new LinearLayout.LayoutParams(Ui.dpi(ctx, 28), LinearLayout.LayoutParams.MATCH_PARENT));
        return box;
    }

    /** Refuses an edit whose result is not (the start of) a possible value, with a short sideways nudge so it is clear the key was heard. */
    private android.text.InputFilter guard(EditText[] self, java.util.function.Predicate<String> ok) {
        return (src, st, en, dest, ds, de) -> {
            String r = dest.subSequence(0, ds).toString() + src.subSequence(st, en) + dest.subSequence(de, dest.length());
            if (ok.test(r)) return null;
            if (Motion.enabled(ctx) && self[0] != null) {
                float d = Ui.dp(ctx, 5);
                EditText f = self[0];
                f.animate().cancel();
                f.animate().translationX(d).setDuration(45).withEndAction(() -> f.animate().translationX(-d).setDuration(60)
                        .withEndAction(() -> f.animate().translationX(0).setDuration(45).start()).start()).start();
            }
            return "";
        };
    }

    private EditText field(String description, String value, java.util.function.Predicate<String> ok) {
        EditText e = new EditText(ctx);
        e.setText(value);
        e.setContentDescription(description);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        e.setTypeface(Typeface.DEFAULT_BOLD);
        e.setTextColor(Colors.WHITE);
        e.setGravity(Gravity.CENTER);
        e.setSingleLine(true);
        e.setSelectAllOnFocus(true); // typing replaces what is there
        e.setInputType(model.mode() == Mode.HEBREW ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS : InputType.TYPE_CLASS_NUMBER); // digits only for the Gregorian calendar
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        e.setBackground(ringFill(Colors.BG, 0xFF3D424D, 14));
        e.setPadding(0, 0, 0, 0);
        e.setOnEditorActionListener((v, action, ev) -> { applyTyped(); return false; });
        e.setFilters(new android.text.InputFilter[] {guard(new EditText[] {e}, ok)}); // after setText: only typing is checked
        return e;
    }

    /** Take what was typed, if it changed, and redraw the columns. */
    private boolean applyTyped() {
        if (dayField == null) return false;
        DatePickerModel before = new DatePickerModel(model.mode(), model.date());
        String dayShown = model.dayText(model.day()), yearShown = model.yearText(model.year());
        String d = dayField.getText().toString().trim(), y = yearField.getText().toString().trim();
        if (!d.equals(dayShown)) model.typedDay(d);
        if (!y.equals(yearShown)) model.typedYear(y);
        boolean changed = !before.date().equals(model.date());
        if (changed || !d.equals(model.dayText(model.day()))) { refresh(); }
        return changed;
    }

    private void commit() {
        applyTyped();
        LocalDate d = model.date();
        sheet.dismiss();
        if (onPick != null) onPick.accept(d);
    }
}
