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
    private FrameLayoutHolder holder;
    private String title = "מעבר לתאריך";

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
        refresh();
        sheet.show();
    }

    /** A wheel step happened (redraw) or hit the end of its range. */
    private boolean moved(boolean changed) { if (changed) refresh(); return changed; }

    private TextView text(float sp, int color, Typeface face) {
        TextView t = new TextView(ctx);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(face);
        return t;
    }

    private LinearLayout row() {
        LinearLayout r = new LinearLayout(ctx);
        r.setGravity(Gravity.CENTER_VERTICAL);
        return r;
    }

    private LinearLayout.LayoutParams weight(float w, int heightDp, int marginDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, Ui.dpi(ctx, heightDp), w);
        p.setMargins(Ui.dpi(ctx, marginDp), 0, Ui.dpi(ctx, marginDp), 0);
        return p;
    }

    private void space(LinearLayout parent, int dp) {
        parent.addView(new View(ctx), new LinearLayout.LayoutParams(1, Ui.dpi(ctx, dp)));
    }

    private void refresh() {
        refreshing = true;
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
            LinearLayout cols = row();
            cols.setBaselineAligned(false);
            cols.addView(dayW, weight(1f, 200, 4));
            cols.addView(monW, weight(1.4f, 200, 4));
            cols.addView(yearW, weight(1.2f, 200, 4));
            holder = new FrameLayoutHolder(ctx, cols);
            body.addView(top);
            body.addView(holder.view());
            body.addView(bottom);
            built = true;
        }
        top.removeAllViews();
        bottom.removeAllViews();
        LinearLayout b = top;
        boolean heb = model.mode() == Mode.HEBREW;
        LocalDate d = model.date();

        LinearLayout head = row();
        TextView titleView = text(20, Colors.WHITE, Typeface.DEFAULT_BOLD);
        titleView.setText(title);
        Ui.heading(titleView);
        head.addView(titleView, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView other = text(14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
        other.setText(MonthModel.dayName(d) + " · " + (heb ? MonthModel.gregorianFull(d) : MonthModel.hebrewFull(d)));
        other.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        head.addView(other);
        b.addView(head);
        space(b, 14);

        // calendar switch
        LinearLayout modes = row();
        modes.setBackground(Ui.round(ctx, Colors.BG, 24));
        modes.setPadding(Ui.dpi(ctx, 4), Ui.dpi(ctx, 4), Ui.dpi(ctx, 4), Ui.dpi(ctx, 4));
        modes.addView(modePill("עברי", Mode.HEBREW), weight(1, 40, 2));
        modes.addView(modePill("לועזי", Mode.GREGORIAN), weight(1, 40, 2));
        b.addView(modes);
        space(b, 14);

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
        dayW.setLabels(dl);
        monW.setLabels(ml);
        yearW.setLabels(yl);
        b = bottom;
        space(b, 14);

        // quick jump
        LinearLayout qh = row();
        TextView ql = text(13, Colors.DISABLED_TEXT, Typeface.DEFAULT);
        ql.setText("קפיצה מהירה");
        qh.addView(ql, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView todayBtn = pill("היום", Colors.SELECTED, Colors.WHITE, 32, 14);
        todayBtn.setOnClickListener(v -> { model.setDate(today); refresh(); });
        qh.addView(todayBtn, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dpi(ctx, 32)));
        b.addView(qh);
        space(b, 8);
        LinearLayout jump = row();
        TextView back = outline("אחורה");
        back.setContentDescription(UNIT_NAME[unit] + " אחורה");
        back.setOnClickListener(v -> { model.jump(UNITS[unit], -1); refresh(); });
        jump.addView(back, weight(1, 48, 4));
        jump.addView(unitSelector(), new LinearLayout.LayoutParams(Ui.dpi(ctx, 116), Ui.dpi(ctx, 48)));
        TextView fwd = outline("קדימה");
        fwd.setContentDescription(UNIT_NAME[unit] + " קדימה");
        fwd.setOnClickListener(v -> { model.jump(UNITS[unit], 1); refresh(); });
        jump.addView(fwd, weight(1, 48, 4));
        b.addView(jump);
        space(b, 14);

        // typed date
        TextView tl = text(13, Colors.DISABLED_TEXT, Typeface.DEFAULT);
        tl.setText("הקלדת תאריך");
        b.addView(tl);
        space(b, 6);
        LinearLayout typed = row();
        dayField = field("יום", model.dayText(day));
        typed.addView(dayField, weight(1f, 48, 4));
        typed.addView(monthStepper(months.get(mi)), weight(1.4f, 48, 4));
        yearField = field("שנה", heb ? Integer.toString(year) : model.yearText(year));
        typed.addView(yearField, weight(1.2f, 48, 4));
        b.addView(typed);
        space(b, 18);

        LinearLayout actions = row();
        TextView cancel = outline("ביטול");
        cancel.setBackground(ring(Colors.DIVIDER, 26));
        cancel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        cancel.setOnClickListener(v -> sheet.dismiss());
        actions.addView(cancel, weight(1, 52, 5));
        TextView go = pill("מעבר", Colors.ACCENT, Colors.ON_ACCENT, 52, 16);
        go.setTypeface(Typeface.DEFAULT_BOLD);
        go.setOnClickListener(v -> commit());
        actions.addView(go, weight(1, 52, 5));
        b.addView(actions);
        refreshing = false;
    }

    /** Just a holder so the columns row can carry a selection band behind the middle row. */
    private static final class FrameLayoutHolder {
        private final android.widget.FrameLayout f;

        FrameLayoutHolder(Context c, LinearLayout cols) {
            f = new android.widget.FrameLayout(c);
            View band = new View(c);
            band.setBackground(Ui.round(c, Colors.SELECTED, 14));
            band.setAlpha(0.55f);
            android.widget.FrameLayout.LayoutParams bp = new android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, Ui.dpi(c, 40));
            bp.topMargin = Ui.dpi(c, 80);
            f.addView(band, bp);
            f.addView(cols, new android.widget.FrameLayout.LayoutParams(android.widget.FrameLayout.LayoutParams.MATCH_PARENT, android.widget.FrameLayout.LayoutParams.WRAP_CONTENT));
        }

        View view() { return f; }
    }

    private TextView modePill(String label, Mode m) {
        boolean sel = model.mode() == m;
        TextView t = text(15, sel ? Colors.WHITE : Colors.GRAY, Typeface.create("sans-serif-medium", sel ? Typeface.BOLD : Typeface.NORMAL));
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.round(ctx, sel ? Colors.SELECTED : 0x00000000, 20));
        t.setClickable(true);
        t.setOnClickListener(v -> { if (!sel) { model.setMode(m); refresh(); } });
        return t;
    }

    private TextView pill(String label, int bg, int fg, int heightDp, float sp) {
        TextView t = text(sp, fg, Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setMinHeight(Ui.dpi(ctx, heightDp));
        t.setPadding(Ui.dpi(ctx, 14), 0, Ui.dpi(ctx, 14), 0);
        t.setBackground(Ui.ripple(ctx, bg, heightDp / 2f));
        t.setClickable(true);
        return t;
    }

    private android.graphics.drawable.Drawable ring(int color, float radiusDp) {
        android.graphics.drawable.GradientDrawable g = Ui.round(ctx, 0x00000000, radiusDp);
        g.setStroke(Ui.dpi(ctx, 1), color);
        return new android.graphics.drawable.RippleDrawable(android.content.res.ColorStateList.valueOf(0x33FFFFFF), g, Ui.round(ctx, Colors.WHITE, radiusDp));
    }

    private TextView outline(String label) {
        TextView t = text(15, Colors.WHITE, Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setText(label);
        t.setGravity(Gravity.CENTER);
        t.setBackground(ring(0xFF3D424D, 24));
        t.setClickable(true);
        return t;
    }

    private View unitSelector() {
        LinearLayout box = row();
        box.setBackground(ringFill(Colors.BG, 0xFF2A2E38, 24));
        box.addView(arrow(R_RIGHT, "יחידה קודמת", -1), new LinearLayout.LayoutParams(Ui.dpi(ctx, 30), LinearLayout.LayoutParams.MATCH_PARENT));
        TextView name = text(16, Colors.WHITE, Typeface.DEFAULT_BOLD);
        name.setText(UNIT_NAME[unit]);
        name.setGravity(Gravity.CENTER);
        name.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        box.addView(name, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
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
        v.setOnClickListener(x -> { unit = (unit + step + UNITS.length) % UNITS.length; refresh(); });
        return v;
    }

    private View monthStepper(String name) {
        LinearLayout box = row();
        box.setBackground(ringFill(Colors.BG, 0xFF3D424D, 14));
        int count = model.monthNames().size(), idx = model.monthIndex();
        android.widget.ImageView prev = (android.widget.ImageView) arrow(R_RIGHT, "חודש קודם", 0);
        prev.setOnClickListener(x -> { model.setMonthIndex((idx + count - 1) % count); refresh(); });
        android.widget.ImageView next = (android.widget.ImageView) arrow(R_LEFT, "חודש הבא", 0);
        next.setOnClickListener(x -> { model.setMonthIndex((idx + 1) % count); refresh(); });
        box.addView(prev, new LinearLayout.LayoutParams(Ui.dpi(ctx, 28), LinearLayout.LayoutParams.MATCH_PARENT));
        TextView t = text(16, Colors.WHITE, Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setText(name);
        t.setGravity(Gravity.CENTER);
        t.setSingleLine(true);
        box.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1));
        box.addView(next, new LinearLayout.LayoutParams(Ui.dpi(ctx, 28), LinearLayout.LayoutParams.MATCH_PARENT));
        return box;
    }

    private EditText field(String description, String value) {
        EditText e = new EditText(ctx);
        e.setText(value);
        e.setContentDescription(description);
        e.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        e.setTypeface(Typeface.DEFAULT_BOLD);
        e.setTextColor(Colors.WHITE);
        e.setGravity(Gravity.CENTER);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_TEXT);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        e.setBackground(ringFill(Colors.BG, 0xFF3D424D, 14));
        e.setPadding(0, 0, 0, 0);
        e.setOnEditorActionListener((v, action, ev) -> { applyTyped(); return false; });
        return e;
    }

    /** Take what was typed, if it changed, and redraw the columns. */
    private boolean applyTyped() {
        if (dayField == null) return false;
        DatePickerModel before = new DatePickerModel(model.mode(), model.date());
        String dayShown = model.dayText(model.day()), yearShown = model.mode() == Mode.HEBREW ? Integer.toString(model.year()) : model.yearText(model.year());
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
