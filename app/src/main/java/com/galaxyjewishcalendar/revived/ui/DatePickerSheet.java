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
    private static final String JUMP_TITLE = "מעבר לתאריך";
    private String title = JUMP_TITLE;
    // these live across refreshes too, so a change can slide instead of being redrawn
    private Segmented modes;
    private SlideLabel unitName, monthName;
    private View todayBtn;
    private static final int GAP_DP = 4, MIN_PILL_ROOM_DP = 12; // between the pieces of the date; the least free room each side of the pill
    private LinearLayout dateRow; // the weekday and the other calendar's date: four fixed slots, each rolling with the wheels
    private SlideLabel[] dateParts;
    private TextView dateDot; // the still "·" between the weekday and the date, as on the day cards: it does not roll, and goes with the weekday
    private int dotPx;
    private int[][] slotPx; // per calendar shown (0 Gregorian, 1 Hebrew), per piece: the widest text it can take (they add up to the width of the date's room)
    private int unitDir, monthDir, lastMonthKey;
    private LocalDate lastDate; // the date the wheels showed before, to know which way a jump moved them

    public DatePickerSheet(Context c, Sheet sheet) {
        ctx = c;
        this.sheet = sheet;
    }

    /** Going to a day ("מעבר"): any day will do. */
    public void show(Mode mode, LocalDate date, LocalDate today, Consumer<LocalDate> onPick) { show(JUMP_TITLE, mode, date, today, null, onPick); }

    /** Choosing a day for something ("אישור"). */
    public void show(String title, Mode mode, LocalDate date, LocalDate today, Consumer<LocalDate> onPick) { show(title, mode, date, today, null, onPick); }

    /** As above, but the wheels cannot go to a day before {@code min} (when not null), as they cannot go before the year limits. */
    public void show(String title, Mode mode, LocalDate date, LocalDate today, LocalDate min, Consumer<LocalDate> onPick) {
        this.title = title;
        this.model = new DatePickerModel(mode, date);
        model.setMin(min);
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

    /** The four slots are made once, each as wide as the widest text it can take, so the line is always the same width. */
    private void buildDateRow() {
        dateRow = Widgets.row(ctx);
        dateRow.setGravity(Gravity.END | Gravity.CENTER_VERTICAL); // the date sits at the left edge of its room, which keeps one width
        dateRow.setFocusable(true);
        dateRow.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        dateRow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        dateParts = new SlideLabel[4];
        slotPx = new int[2][4];
        android.graphics.Paint paint = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT).getPaint();
        for (int h = 0; h < 2; h++) for (int i = 0; i < 4; i++) for (String s : MonthModel.datePartSamples(i, h == 1)) slotPx[h][i] = Math.max(slotPx[h][i], (int) Math.ceil(paint.measureText(s)));
        dateDot = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
        dateDot.setText("·");
        dateDot.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        dotPx = (int) Math.ceil(paint.measureText("·"));
        for (int i = 0; i < 4; i++) {
            dateParts[i] = new SlideLabel(ctx, Type.BODY, Colors.ON_SURFACE_DIM).regular().vertical().wrapping().quick(); // each as wide as its text, so the date reads as one line
            dateParts[i].setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            if (i > 0) p.setMarginStart(Ui.dpi(ctx, GAP_DP));
            dateRow.addView(dateParts[i], p);
            if (i == 0) {
                LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
                dp.setMarginStart(Ui.dpi(ctx, GAP_DP));
                dateRow.addView(dateDot, dp);
            }
        }
    }

    /**
     * Whether the date, with or without its weekday, has room in the title row beside the whole title and the pill (with the weekday: with room around the
     * pill too). Judged by the widest date, so the line never changes as the date does. On a narrow screen or with a large font the weekday is left out, and
     * when even the rest does not fit, the date goes under the title.
     */
    private boolean fits(TextView titleView, int[] slots, boolean weekday) {
        int used = Ui.dpi(ctx, GAP_DP) * (weekday ? 4 : 2) + (int) Math.ceil(titleView.getPaint().measureText(titleView.getText().toString()));
        todayBtn.measure(0, 0);
        used += Math.max(Ui.dpi(ctx, 56), todayBtn.getMeasuredWidth()) + Ui.dpi(ctx, weekday ? 2 * MIN_PILL_ROOM_DP : MIN_PILL_ROOM_DP) + (weekday ? dotPx : 0); // the pill and the room beside it
        for (int i = weekday ? 0 : 1; i < slots.length; i++) used += slots[i];
        return used <= ctx.getResources().getDisplayMetrics().widthPixels - 2 * Ui.dpi(ctx, 20); // the sheet's own side padding
    }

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
            unitName = new SlideLabel(ctx, Type.TITLE, Colors.ON_SURFACE);
            monthName = new SlideLabel(ctx, Type.TITLE, Colors.ON_SURFACE);
            buildDateRow();
            todayBtn = Widgets.todayPill(ctx, 48, () -> { model.setDate(today); refresh(); });
            todayBtn.setContentDescription("בחירת התאריך של היום"); // here it picks a value, it does not go back
            body.addView(top);
            body.addView(Widgets.wheelBand(ctx, cols));
            body.addView(bottom);
            built = true;
        }
        for (View keep : new View[] {modes, unitName, monthName, todayBtn, dateRow}) if (keep.getParent() instanceof android.view.ViewGroup) ((android.view.ViewGroup) keep.getParent()).removeView(keep); // they live on, only their rows are rebuilt
        top.removeAllViews();
        bottom.removeAllViews();
        LinearLayout b = top;
        boolean heb = model.mode() == Mode.HEBREW;
        LocalDate d = model.date();

        int dd = lastDate == null ? 0 : Integer.signum(d.compareTo(lastDate)); // wheels glide, and the date line slides, the way a jump, today or typing moved the date
        lastDate = d;
        LinearLayout head = Widgets.row(ctx);
        TextView titleView = Widgets.text(ctx, Type.HEADING, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
        titleView.setText(title);
        Ui.heading(titleView);
        head.addView(titleView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TopBar.pin(head, titleView, todayBtn); // the "היום" pill, right after the title: the date after it is wider in one calendar than in the other, so a pill in the middle of the free room would move
        Motion.pop(todayBtn, !d.equals(today) && model.reaches(today), !fresh); // today may be before the start of an event
        String[] parts = MonthModel.dateParts(d, !heb); // the other calendar's date
        for (int i = 0; i < 4; i++) dateParts[i].set(parts[i], dd);
        dateRow.setContentDescription(MonthModel.dayName(d) + ", " + parts[1] + " " + parts[2] + " " + parts[3]); // spoken with "יום", as one line
        int[] slots = slotPx[heb ? 0 : 1]; // the shown date is the other calendar's
        boolean weekday = fits(titleView, slots, true);
        dateParts[0].setVisibility(weekday ? View.VISIBLE : View.GONE);
        dateDot.setVisibility(weekday ? View.VISIBLE : View.GONE);
        int room = Ui.dpi(ctx, GAP_DP) * (weekday ? 4 : 2) + (weekday ? dotPx : 0);
        for (int i = weekday ? 0 : 1; i < 4; i++) room += slots[i];
        boolean below = !weekday && !fits(titleView, slots, false); // beside the date the title would be squeezed, or the date cut
        (below ? b : head).addView(dateRow, new LinearLayout.LayoutParams(room, LinearLayout.LayoutParams.WRAP_CONTENT)); // the room is as wide as the widest date of this calendar; the date sits at its start
        b.addView(head, below ? 0 : b.getChildCount());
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
            dl[i] = day + o >= 1 && day + o <= dayCount && model.dayVisible(day + o) ? model.dayText(day + o) : "";
            ml[i] = mi + o >= 0 && mi + o < months.size() && model.monthVisible(mi + o) ? months.get(mi + o) : "";
            yl[i] = model.yearVisible(year + o) ? model.yearText(year + o) : "";
        }
        dayW.setLabels(dl, dd);
        monW.setLabels(ml, dd);
        yearW.setLabels(yl, dd);
        b = bottom;
        Widgets.gap(ctx, b, 14);

        // quick jump
        TextView ql = Widgets.text(ctx, Type.SMALL, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
        ql.setText("קפיצה מהירה");
        b.addView(ql);
        Widgets.gap(ctx, b, 8);
        LinearLayout jump = Widgets.row(ctx);
        TextView back = Widgets.outline(ctx, "אחורה", Colors.ON_SURFACE, 48, Type.BODY);
        back.setContentDescription(UNIT_NAME[unit] + " אחורה");
        back.setOnClickListener(v -> { model.jump(UNITS[unit], -1); refresh(); });
        jump.addView(back, Widgets.weight(ctx, 1, 48, 4));
        jump.addView(unitSelector(), new LinearLayout.LayoutParams(Ui.dpi(ctx, 116), Ui.dpi(ctx, 48)));
        TextView fwd = Widgets.outline(ctx, "קדימה", Colors.ON_SURFACE, 48, Type.BODY);
        fwd.setContentDescription(UNIT_NAME[unit] + " קדימה");
        fwd.setOnClickListener(v -> { model.jump(UNITS[unit], 1); refresh(); });
        jump.addView(fwd, Widgets.weight(ctx, 1, 48, 4));
        b.addView(jump);
        Widgets.gap(ctx, b, 14);

        // typed date
        TextView tl = Widgets.text(ctx, Type.SMALL, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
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
        TextView cancel = Widgets.outline(ctx, "ביטול", Colors.ON_SURFACE, 52);
        cancel.setBackground(Widgets.ring(ctx, 0x00000000, Colors.OUTLINE_VARIANT, 26));
        cancel.setOnClickListener(v -> sheet.dismiss());
        actions.addView(cancel, Widgets.weight(ctx, 1, 52, 5));
        TextView go = pill(title.equals(JUMP_TITLE) ? "מעבר" : "אישור", Colors.PRIMARY, Colors.ON_PRIMARY, 52, Type.TITLE);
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
        box.setBackground(ringFill(Colors.SURFACE, Colors.OUTLINE_VARIANT, 24));
        box.addView(arrow(R_RIGHT, "יחידה קודמת", -1), new LinearLayout.LayoutParams(Ui.dpi(ctx, ARROW_DP), LinearLayout.LayoutParams.MATCH_PARENT));
        unitName.set(UNIT_NAME[unit], unitDir);
        unitDir = 0;
        unitName.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        box.addView(unitName, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
        box.addView(arrow(R_LEFT, "יחידה הבאה", 1), new LinearLayout.LayoutParams(Ui.dpi(ctx, ARROW_DP), LinearLayout.LayoutParams.MATCH_PARENT));
        return box;
    }

    private static final int ARROW_DP = 34;
    private static final int R_RIGHT = com.galaxyjewishcalendar.revived.R.drawable.ic_chev_right, R_LEFT = com.galaxyjewishcalendar.revived.R.drawable.ic_chev_left;

    private android.graphics.drawable.Drawable ringFill(int fill, int stroke, float radiusDp) {
        android.graphics.drawable.GradientDrawable g = Ui.round(ctx, fill, radiusDp);
        g.setStroke(Ui.dpi(ctx, 1), stroke);
        return g;
    }

    private View arrow(int res, String description, int step) {
        android.widget.ImageView v = Widgets.symbol(ctx, res, Colors.ON_SURFACE_VARIANT, ARROW_DP, 28); // wider than the old 28 dp, with a pressed state; 48 dp does not fit beside the name
        v.setBackground(Ui.ripple(ctx, 0x00000000, 14));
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
        box.setBackground(ringFill(Colors.SURFACE, Colors.OUTLINE, 14));
        int key = model.year() * 100 + model.monthIndex();
        int dir = monthDir != 0 ? monthDir : lastMonthKey == Integer.MIN_VALUE ? 0 : Integer.compare(key, lastMonthKey); // wheels and typing slide the way the date moved
        monthDir = 0;
        lastMonthKey = key;
        android.widget.ImageView prev = (android.widget.ImageView) arrow(R_RIGHT, "חודש קודם", 0);
        prev.setOnClickListener(x -> stepMonth(-1));
        android.widget.ImageView next = (android.widget.ImageView) arrow(R_LEFT, "חודש הבא", 0);
        next.setOnClickListener(x -> stepMonth(1));
        box.addView(prev, new LinearLayout.LayoutParams(Ui.dpi(ctx, ARROW_DP), LinearLayout.LayoutParams.MATCH_PARENT));
        monthName.set(name, dir);
        box.addView(monthName, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
        box.addView(next, new LinearLayout.LayoutParams(Ui.dpi(ctx, ARROW_DP), LinearLayout.LayoutParams.MATCH_PARENT));
        return box;
    }

    /** Refuses an edit whose result is not (the start of) a possible value, with a short sideways nudge so it is clear the key was heard. */
    private android.text.InputFilter guard(EditText[] self, java.util.function.Predicate<String> ok) {
        return (src, st, en, dest, ds, de) -> {
            String r = dest.subSequence(0, ds).toString() + src.subSequence(st, en) + dest.subSequence(de, dest.length());
            if (ok.test(r)) return null;
            if (self[0] != null) Motion.nudge(self[0]);
            return "";
        };
    }

    private EditText field(String description, String value, java.util.function.Predicate<String> ok) {
        EditText e = new EditText(ctx);
        e.setText(value);
        e.setContentDescription(description);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, Type.HEADING);
        e.setTypeface(Typeface.DEFAULT_BOLD);
        e.setTextColor(Colors.ON_SURFACE);
        e.setGravity(Gravity.CENTER);
        e.setSingleLine(true);
        e.setSelectAllOnFocus(true); // typing replaces what is there
        e.setInputType(model.mode() == Mode.HEBREW ? InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS : InputType.TYPE_CLASS_NUMBER); // digits only for the Gregorian calendar
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        e.setBackground(ringFill(Colors.SURFACE, Colors.OUTLINE, 14));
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
