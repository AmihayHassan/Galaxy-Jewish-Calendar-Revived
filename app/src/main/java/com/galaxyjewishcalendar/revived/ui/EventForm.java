package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.calendar.HolidayInfo;
import com.galaxyjewishcalendar.revived.calendar.Letters;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.galaxyjewishcalendar.revived.events.Event;
import com.galaxyjewishcalendar.revived.events.Event.Repeat;
import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** New / edit event screen: title, start and end (date + time), repeat, reminder, save. Sheets are opened through {@link Callbacks}. */
public final class EventForm extends LinearLayout {
    public interface Callbacks {
        void pickDate(String title, LocalDate current, Consumer<LocalDate> done);
        void pickTime(String title, int minutes, IntConsumer done);
        void pickRepeat(Event e, IntConsumer done);
        void pickReminder(Event e, IntConsumer done);
        void save(Event e, boolean isNew);
        void delete(Event e);
        /** User asked to leave; {@code dirty} tells if something changed. The host shows the discard question and then calls {@link #leaveNow}. */
        void leave(boolean dirty);
    }

    private final Context ctx;
    private final TextView heading;
    private final TextView deleteBtn;
    private final EditText titleField;
    private final TextView titleError, endError;
    private final LinearLayout body;
    private Event working, original;
    private boolean isNew;
    private boolean rolledEnd; // the end date is the next day only because the end time was set earlier than the start
    private Callbacks cb;
    private Runnable onLeft;

    // views that change with the state
    private TextView startDate, startTime, endDate, endTime, repeatValue, reminderValue;
    private View endDateBox, endTimeBox;

    public EventForm(Context c) {
        super(c);
        ctx = c;
        setOrientation(VERTICAL);
        setBackgroundColor(Colors.BG);

        LinearLayout bar = Widgets.row(c);
        bar.setBackgroundColor(Colors.BAR);
        bar.setPadding(Ui.dpi(c, 4), 0, Ui.dpi(c, 8), 0);
        addView(bar, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)));
        ImageView close = Widgets.icon(c, R.drawable.ic_close, Colors.WHITE, 48);
        close.setContentDescription("סגירה");
        close.setBackground(Ui.ripple(c, 0x00000000, 24));
        close.setClickable(true);
        close.setOnClickListener(v -> requestLeave());
        bar.addView(close);
        heading = Widgets.text(c, 22, Colors.WHITE, Widgets.medium());
        heading.setPadding(0, 0, Ui.dpi(c, 8), 0); // right = start (the screen is always right to left; setPaddingRelative came out mirrored)
        Ui.heading(heading);
        bar.addView(heading, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        deleteBtn = Widgets.text(c, 16, Widgets.DANGER, Widgets.bold());
        deleteBtn.setText("מחק");
        deleteBtn.setGravity(Gravity.CENTER);
        deleteBtn.setCompoundDrawablePadding(Ui.dpi(c, 6));
        deleteBtn.setPadding(Ui.dpi(c, 14), 0, Ui.dpi(c, 14), 0);
        deleteBtn.setBackground(Ui.ripple(c, 0x00000000, 24));
        deleteBtn.setClickable(true);
        deleteBtn.setOnClickListener(v -> { if (cb != null && original != null) cb.delete(original); });
        bar.addView(deleteBtn, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, Ui.dpi(c, 48)));

        ScrollView scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.setFillViewport(false);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        body = Widgets.column(c);
        body.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 16), Ui.dpi(c, 16), Ui.dpi(c, 8));
        scroll.addView(body, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        // title
        TextView tl = Widgets.text(c, 14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
        tl.setText("כותרת");
        body.addView(tl);
        Widgets.gap(c, body, 6);
        titleField = new EditText(c);
        titleField.setHint("הקלדת כותרת");
        titleField.setHintTextColor(0xFF8A93A3);
        titleField.setTextColor(Colors.WHITE);
        titleField.setTextSize(20);
        titleField.setSingleLine(true);
        titleField.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(Event.MAX_TITLE)});
        titleField.setPadding(Ui.dpi(c, 16), 0, Ui.dpi(c, 16), 0);
        titleField.setContentDescription("כותרת");
        titleField.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c2) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c2) { }
            @Override public void afterTextChanged(Editable s) {
                if (working != null) working.title = s.toString();
                if (titleError.getVisibility() == VISIBLE && !s.toString().trim().isEmpty()) { titleError.setVisibility(GONE); styleTitle(false); }
            }
        });
        body.addView(titleField, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)));
        titleError = error("נדרשת כותרת");
        body.addView(titleError);
        Widgets.gap(c, body, 16);

        // start and end
        LinearLayout when = card(c);
        when.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 4), Ui.dpi(c, 16), Ui.dpi(c, 4));
        when.addView(dateTimeRow("מתחיל", true));
        when.addView(divider());
        when.addView(dateTimeRow("מסתיים", false));
        endError = error("שעת הסיום מוקדמת מההתחלה");
        when.addView(endError);
        body.addView(when);
        Widgets.gap(c, body, 16);

        // repeat and reminder
        LinearLayout opts = card(c);
        opts.setPadding(Ui.dpi(c, 16), 0, Ui.dpi(c, 16), 0);
        repeatValue = Widgets.text(c, 16, Colors.ACCENT, Widgets.bold());
        opts.addView(optionLine(R.drawable.ic_repeat, "חזרה", repeatValue, () -> { hideKeyboard(); if (cb != null) cb.pickRepeat(working, i -> { working.repeat = Repeat.values()[i]; refresh(); }); }));
        opts.addView(divider());
        reminderValue = Widgets.text(c, 16, Colors.ACCENT, Widgets.bold());
        opts.addView(optionLine(R.drawable.ic_bell, "תזכורת", reminderValue, () -> { hideKeyboard(); if (cb != null) cb.pickReminder(working, i -> { working.reminder = i; refresh(); }); }));
        body.addView(opts);

        LinearLayout foot = Widgets.column(c);
        foot.setBackgroundColor(Colors.BG);
        foot.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 12), Ui.dpi(c, 16), Ui.dpi(c, 20));
        TextView save = Widgets.primary(c, "שמירה", 56);
        save.setTextSize(17);
        save.setOnClickListener(v -> trySave());
        foot.addView(save, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)));
        addView(foot, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    // ---------- building blocks ----------
    private static LinearLayout card(Context c) {
        LinearLayout l = Widgets.column(c);
        l.setBackground(Ui.round(c, Colors.CARD, 20));
        return l;
    }

    private View divider() {
        View v = new View(ctx);
        v.setBackgroundColor(Colors.DIVIDER);
        v.setLayoutParams(new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(ctx, 1)));
        return v;
    }

    private TextView error(String msg) {
        TextView t = Widgets.text(ctx, 14, Widgets.ERROR, Typeface.DEFAULT);
        t.setText(msg);
        t.setCompoundDrawablesRelativeWithIntrinsicBounds(alertIcon(), null, null, null);
        t.setCompoundDrawablePadding(Ui.dpi(ctx, 6));
        t.setPadding(0, Ui.dpi(ctx, 6), 0, Ui.dpi(ctx, 6));
        t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_ASSERTIVE);
        t.setVisibility(GONE);
        return t;
    }

    private android.graphics.drawable.Drawable alertIcon() {
        android.graphics.drawable.Drawable d = ctx.getDrawable(R.drawable.ic_alert).mutate();
        d.setTint(Widgets.ERROR);
        return d;
    }

    private View dateTimeRow(String label, boolean isStart) {
        LinearLayout col = Widgets.column(ctx);
        col.setPadding(0, Ui.dpi(ctx, 12), 0, Ui.dpi(ctx, 12));
        TextView l = Widgets.text(ctx, 14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
        l.setText(label);
        col.addView(l);
        Widgets.gap(ctx, col, 8);
        LinearLayout r = Widgets.row(ctx);
        TextView date = Widgets.text(ctx, 17, Colors.WHITE, Widgets.bold());
        date.setPadding(Ui.dpi(ctx, 14), Ui.dpi(ctx, 6), Ui.dpi(ctx, 14), Ui.dpi(ctx, 6));
        date.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        date.setMinHeight(Ui.dpi(ctx, 56));
        date.setClickable(true);
        date.setBackground(boxBg(false));
        date.setOnClickListener(v -> { hideKeyboard(); if (cb != null) cb.pickDate(isStart ? "תאריך התחלה" : "תאריך סיום", isStart ? working.start : working.end, d -> setDate(isStart, d)); });
        TextView time = Widgets.text(ctx, 24, Colors.WHITE, Typeface.DEFAULT_BOLD);
        time.setTextDirection(View.TEXT_DIRECTION_LTR);
        time.setGravity(Gravity.CENTER);
        time.setFontFeatureSettings("tnum");
        time.setMinHeight(Ui.dpi(ctx, 56));
        time.setClickable(true);
        time.setBackground(boxBg(false));
        time.setContentDescription(isStart ? "שעת התחלה" : "שעת סיום");
        time.setOnClickListener(v -> { hideKeyboard(); if (cb != null) cb.pickTime(isStart ? "שעת התחלה" : "שעת סיום", isStart ? working.startMin : working.endMin, m -> setTime(isStart, m)); });
        r.addView(date, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(Ui.dpi(ctx, 104), LayoutParams.WRAP_CONTENT);
        tp.setMarginStart(Ui.dpi(ctx, 8));
        r.addView(time, tp);
        col.addView(r);
        if (isStart) { startDate = date; startTime = time; } else { endDate = date; endTime = time; endDateBox = date; endTimeBox = time; }
        return col;
    }

    private GradientDrawable boxBg(boolean error) {
        GradientDrawable g = Ui.round(ctx, Colors.BAR, 16);
        g.setStroke(Ui.dpi(ctx, 2), error ? Widgets.DANGER : 0x00000000);
        return g;
    }

    private View optionLine(int iconRes, String label, TextView value, Runnable click) {
        LinearLayout r = Widgets.row(ctx);
        r.setMinimumHeight(Ui.dpi(ctx, 64));
        r.setClickable(true);
        r.setBackground(Ui.ripple(ctx, 0x00000000, 12));
        r.setOnClickListener(v -> click.run());
        r.addView(Widgets.icon(ctx, iconRes, Colors.ACCENT, 24));
        TextView l = Widgets.text(ctx, 16, Colors.WHITE, Widgets.bold());
        l.setText(label);
        l.setPadding(0, 0, Ui.dpi(ctx, 12), 0); // right = start (the screen is always right to left; setPaddingRelative came out mirrored)
        r.addView(l, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        r.addView(value);
        ImageView chev = Widgets.icon(ctx, R.drawable.ic_chev_left, Colors.DISABLED_TEXT, 28);
        r.addView(chev);
        return r;
    }

    private void styleTitle(boolean error) {
        GradientDrawable g = Ui.round(ctx, Colors.CARD, 16);
        g.setStroke(Ui.dpi(ctx, 2), error ? Widgets.DANGER : 0xFF6B7280);
        titleField.setBackground(g);
    }

    // ---------- state ----------
    /** Open for a new event on {@code day}, or to edit {@code e}. */
    public void open(Event e, LocalDate day, Callbacks callbacks, Runnable onLeft) {
        cb = callbacks;
        this.onLeft = onLeft;
        isNew = e == null;
        rolledEnd = false;
        if (isNew) {
            LocalTime n = LocalTime.now();
            int start = n.getHour() * 60 + n.getMinute();
            LocalDateTime end = LocalDateTime.of(day, LocalTime.of(start / 60, start % 60)).plusHours(1);
            working = new Event(0, "", day, start, end.toLocalDate(), end.getHour() * 60 + end.getMinute(), Repeat.ONCE, 1);
            original = null;
        } else {
            working = e.copy();
            original = e.copy();
        }
        heading.setText(isNew ? "אירוע חדש" : "עריכת אירוע");
        deleteBtn.setVisibility(isNew ? GONE : VISIBLE);
        deleteBtn.setCompoundDrawablesRelativeWithIntrinsicBounds(deleteIcon(), null, null, null);
        titleField.setText(working.title);
        titleError.setVisibility(GONE);
        endError.setVisibility(GONE);
        styleTitle(false);
        refresh();
        if (isNew) titleField.postDelayed(() -> { titleField.requestFocus(); InputMethodManager im = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE); if (im != null) im.showSoftInput(titleField, 0); }, 120);
    }

    private android.graphics.drawable.Drawable deleteIcon() {
        android.graphics.drawable.Drawable d = ctx.getDrawable(R.drawable.ic_trash).mutate();
        d.setTint(Widgets.DANGER);
        return d;
    }

    private void refresh() {
        startDate.setText(dateMain(working.start));
        startDate.setText(spanned(dateMain(working.start), dateSub(working.start)));
        boolean nextDay = working.end.equals(working.start.plusDays(1));
        endDate.setText(spanned(dateMain(working.end), dateSub(working.end) + (nextDay ? " · למחרת" : "")));
        startTime.setText(Event.hhmm(working.startMin));
        endTime.setText(Event.hhmm(working.endMin));
        boolean bad = endBeforeStart();
        endDateBox.setBackground(boxBg(bad && endError.getVisibility() == VISIBLE));
        endTimeBox.setBackground(boxBg(bad && endError.getVisibility() == VISIBLE));
        if (!bad) endError.setVisibility(GONE);
        repeatValue.setText(Event.REPEAT_LABEL[working.repeat.ordinal()]);
        reminderValue.setText(Event.REMINDER_LABEL[working.reminder]);
    }

    private static String dateMain(LocalDate d) { return MonthModel.dayName(d) + ", " + MonthModel.gregorianFull(d); }

    private static String dateSub(LocalDate d) { return MonthModel.hebrewFull(d); }

    private android.text.SpannableStringBuilder spanned(String main, String sub) {
        android.text.SpannableStringBuilder s = new android.text.SpannableStringBuilder(main + "\n" + sub);
        int from = main.length() + 1;
        s.setSpan(new android.text.style.RelativeSizeSpan(0.72f), from, s.length(), 0);
        s.setSpan(new android.text.style.ForegroundColorSpan(Colors.DISABLED_TEXT), from, s.length(), 0);
        s.setSpan(new android.text.style.StyleSpan(Typeface.NORMAL), from, s.length(), 0);
        return s;
    }

    private LocalDateTime startAt() { return LocalDateTime.of(working.start, LocalTime.of(working.startMin / 60, working.startMin % 60)); }

    private LocalDateTime endAt() { return LocalDateTime.of(working.end, LocalTime.of(working.endMin / 60, working.endMin % 60)); }

    private boolean endBeforeStart() { return endAt().isBefore(startAt()); }

    /** Moving the start moves the end by the same amount, so the length stays. */
    private void setDate(boolean isStart, LocalDate d) {
        if (isStart) {
            long days = working.end.toEpochDay() - working.start.toEpochDay();
            working.start = d;
            working.end = d.plusDays(days);
        } else working.end = d.isBefore(working.start) ? working.start : d; // the end date never goes before the start date
        rolledEnd = false;
        rollEndIfBeforeStart();
        refresh();
    }

    /** An end time earlier than the start on the same day means the next day (22:00 to 02:00), so the form never holds an end before the start. */
    private void rollEndIfBeforeStart() { if (endBeforeStart()) { working.end = working.end.plusDays(1); rolledEnd = true; } }

    private void setTime(boolean isStart, int minutes) {
        if (isStart) {
            long len = java.time.Duration.between(startAt(), endAt()).toMinutes();
            working.startMin = minutes;
            rolledEnd = false;
            LocalDateTime e = startAt().plusMinutes(Math.max(len, 0));
            working.end = e.toLocalDate();
            working.endMin = e.getHour() * 60 + e.getMinute();
        } else {
            working.endMin = minutes;
            if (rolledEnd) working.end = working.start; // the next day was only our guess: try the same day again
            rolledEnd = false;
            rollEndIfBeforeStart();
        }
        refresh();
    }

    private boolean dirty() {
        if (isNew) return !working.title.trim().isEmpty();
        return !original.title.equals(working.title) || !original.start.equals(working.start) || !original.end.equals(working.end)
                || original.startMin != working.startMin || original.endMin != working.endMin || original.repeat != working.repeat || original.reminder != working.reminder;
    }

    public void requestLeave() {
        hideKeyboard();
        if (cb != null) cb.leave(dirty());
    }

    /** Called by the host after the user confirmed leaving (or when nothing changed). */
    public void leaveNow() {
        hideKeyboard();
        if (onLeft != null) onLeft.run();
    }

    private void hideKeyboard() {
        InputMethodManager im = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(titleField.getWindowToken(), 0);
    }

    private void trySave() {
        working.title = titleField.getText().toString().trim();
        boolean noTitle = working.title.isEmpty(), bad = endBeforeStart();
        titleError.setVisibility(noTitle ? VISIBLE : GONE);
        styleTitle(noTitle);
        endError.setVisibility(bad ? VISIBLE : GONE);
        refresh();
        if (noTitle) { titleField.requestFocus(); return; }
        if (bad) return;
        hideKeyboard();
        cb.save(working.copy(), isNew);
    }

    /** True when the form is hidden away from the user and holds an unfinished edit (used by the host for the back button). */
    public boolean isDirty() { return dirty(); }

    /** The wording for the discard question. */
    public String discardText() { return isNew ? "האירוע החדש לא יישמר." : "השינויים באירוע לא יישמרו."; }

    // ---------- repeat options (used by the host) ----------
    /** Option list for the repeat sheet, in the order of the design: Hebrew group first when the calendar is Hebrew. */
    public static List<ChoiceSheets.Item> repeatItems(Event e, boolean hebFirst) {
        JewishDate h = new JewishDate(e.start);
        String at = " בשעה " + Event.hhmm(e.startMin);
        int hd = h.getJewishDayOfMonth(), gd = e.start.getDayOfMonth();
        String hebDay = Letters.number(hd), hebMonth = HolidayInfo.monthName(h);
        List<ChoiceSheets.Item> hebG = new ArrayList<>(), grG = new ArrayList<>(), all = new ArrayList<>();
        hebG.add(ChoiceSheets.Item.header("לפי לוח עברי", "א"));
        hebG.add(ChoiceSheets.Item.choice(Repeat.HEB_MONTHLY.ordinal(), "מדי חודש", "ב-" + hebDay + " בכל חודש עברי" + at + (hd == 30 ? " · אם אין יום ל׳, האירוע ידלג" : "")));
        hebG.add(ChoiceSheets.Item.choice(Repeat.HEB_YEARLY.ordinal(), "מדי שנה", "כל " + hebDay + " ב" + hebMonth + at));
        grG.add(ChoiceSheets.Item.header("לפי לוח לועזי", "123"));
        grG.add(ChoiceSheets.Item.choice(Repeat.GREG_MONTHLY.ordinal(), "מדי חודש", "ב-" + gd + " בכל חודש" + at + (gd >= 29 ? " · אם אין יום " + gd + ", האירוע ידלג" : "")));
        grG.add(ChoiceSheets.Item.choice(Repeat.GREG_YEARLY.ordinal(), "מדי שנה", "כל " + gd + " ב" + com.galaxyjewishcalendar.revived.calendar.DatePickerModel.GREG_MONTH[e.start.getMonthValue() - 1] + at));
        all.add(ChoiceSheets.Item.choice(Repeat.ONCE.ordinal(), "חד-פעמי", ""));
        all.add(ChoiceSheets.Item.choice(Repeat.DAILY.ordinal(), "יומי", "כל יום" + at));
        all.add(ChoiceSheets.Item.choice(Repeat.WEEKLY.ordinal(), "שבועי", "בכל " + MonthModel.dayName(e.start) + at));
        all.addAll(hebFirst ? hebG : grG);
        all.addAll(hebFirst ? grG : hebG);
        return all;
    }
}
