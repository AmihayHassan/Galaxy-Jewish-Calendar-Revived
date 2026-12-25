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
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.calendar.HolidayInfo;
import com.galaxyjewishcalendar.revived.calendar.Letters;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.galaxyjewishcalendar.revived.events.Event;
import com.galaxyjewishcalendar.revived.events.Event.Repeat;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;
import com.galaxyjewishcalendar.revived.zmanim.RestTimes;
import com.kosherjava.zmanim.util.GeoLocation;
import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;

/** New / edit event screen: title, start and end (date + time), repeat, reminder, save. Sheets are opened through {@link Callbacks}. */
public final class EventForm extends FormPage {
    public interface Callbacks {
        /** {@code min}: the earliest day that can be chosen, or null. */
        void pickDate(String title, LocalDate current, LocalDate min, Consumer<LocalDate> done);
        void pickTime(String title, int minutes, IntConsumer done);
        /** {@code selected} is {@link #repeatId()} of the form. */
        void pickRepeat(Event e, int selected, IntConsumer done);
        /** The place the Shabbat rule is judged in, and the calendar the lists read first. */
        GeoLocation place();
        boolean hebrewFirst();
        /** The list of the next starts of what is on the form, ten at a time. */
        void showNext(ChoiceSheets.Pager next);
        /** The question before the alert is allowed on Shabbat and holidays; {@code allow} runs on yes. */
        void confirmShabbat(Runnable allow);
        void pickReminder(Event e, IntConsumer done);
        void save(Event e, boolean isNew);
        void delete(Event e);
        /** User asked to leave; {@code dirty} tells if something changed. The host shows the discard question and then calls {@link #leaveNow}. */
        void leave(boolean dirty);
    }

    private final EditText titleField;
    private final TextView titleError, endError;
    private Event working, original;
    private boolean drawn; // the values have been drawn once since opening
    private LocalDate shownStart, shownEnd; // what the values showed last, to know which way a change moved them
    private int shownStartMin, shownEndMin;
    private boolean isNew;
    private LocalDate anchor; // the start day as it was set, before a repeat on days moved it to the first chosen day
    private boolean customDays; // the days of a repeat on days are being picked by hand (not the Sunday-to-Thursday preset)
    private long keptDays; // the days between start and end before the event became a repeat
    private boolean rolledEnd; // the end date is the next day only because the end time was set earlier than the start
    private Callbacks cb;

    // views that change with the state
    private TextView startDate, endDate, startLabel, endLabel, reminderValue;
    private RepeatBlock repeat;
    private LinearLayout shabbatCard;
    private SwitchRow shabbatRow;
    private GeoLocation place;
    private Clock startClock, endClock; // the times: each digit rolls up or down on its own
    private View endDateBox, endTimeBox;

    public EventForm(Context c) {
        super(c);

        // title
        TextView tl = Widgets.text(c, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
        tl.setText("כותרת");
        body.addView(tl);
        Widgets.gap(c, body, 6);
        titleField = new EditText(c);
        titleField.setHint("הקלדת כותרת");
        titleField.setHintTextColor(Colors.OUTLINE);
        titleField.setTextColor(Colors.ON_SURFACE);
        titleField.setTextSize(Type.HEADING);
        titleField.setSingleLine(true);
        titleField.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(Event.MAX_TITLE)});
        titleField.setPadding(Ui.dpi(c, 16), 0, Ui.dpi(c, 16), 0);
        titleField.setContentDescription("כותרת");
        titleField.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c2) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c2) { }
            @Override public void afterTextChanged(Editable s) {
                if (working != null) working.title = s.toString();
                if (titleError.getVisibility() == VISIBLE && !s.toString().trim().isEmpty()) { Motion.reveal(titleError, false); styleTitle(false); }
            }
        });
        body.addView(titleField, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)));
        titleError = error("נדרשת כותרת");
        body.addView(titleError);
        Widgets.gap(c, body, 16);

        // start and end
        LinearLayout when = Widgets.card(c, 20);
        when.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 4), Ui.dpi(c, 16), Ui.dpi(c, 4));
        when.addView(dateTimeRow("מתחיל", true));
        when.addView(Widgets.divider(ctx));
        when.addView(dateTimeRow("מסתיים", false));
        endError = error("שעת הסיום מוקדמת מההתחלה");
        when.addView(endError);
        body.addView(when);
        Widgets.gap(c, body, 16);

        // repeat and reminder
        LinearLayout opts = RepeatBlock.card(c);
        repeat = new RepeatBlock(c, () -> { hideKeyboard(); if (cb != null) cb.pickRepeat(working, repeatId(), this::pickRepeatId); }, this::toggleDay,
                () -> { hideKeyboard(); if (cb != null) cb.showNext(nextStarts()); });
        opts.addView(repeat);
        opts.addView(Widgets.divider(ctx));
        reminderValue = Widgets.text(c, Type.TITLE, Colors.PRIMARY, Widgets.bold());
        opts.addView(Widgets.bleed(Widgets.linkRow(c, R.drawable.ic_bell, "תזכורת", null, () -> { hideKeyboard(); if (cb != null) cb.pickReminder(working, i -> { working.reminder = i; refresh(); }); }, reminderValue, Widgets.chevron(c)), 10));
        body.addView(opts);

        // silent on Shabbat and holidays: only for a repeat that has a reminder (a day picked by hand always rings)
        shabbatCard = Widgets.card(c, 20);
        shabbatRow = new SwitchRow(c, ZmanReminderText.SHABBAT_TITLE, "", true, this::toggleShabbat);
        shabbatCard.addView(shabbatRow);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        sp.topMargin = Ui.dpi(c, 16);
        body.addView(shabbatCard, sp);
    }

    @Override void delete() { if (cb != null && original != null) cb.delete(original); }

    @Override void save() { if (saveBtn.isEnabled()) trySave(); }

    // ---------- building blocks ----------
    private TextView error(String msg) {
        TextView t = Widgets.text(ctx, Type.BODY, Colors.ERROR, Typeface.DEFAULT);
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
        d.setTint(Colors.ERROR);
        return d;
    }

    private View dateTimeRow(String label, boolean isStart) {
        LinearLayout col = Widgets.column(ctx);
        col.setPadding(0, Ui.dpi(ctx, 12), 0, Ui.dpi(ctx, 12));
        TextView l = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
        l.setText(label);
        col.addView(l);
        Widgets.gap(ctx, col, 8);
        LinearLayout r = Widgets.row(ctx);
        TextView date = Widgets.text(ctx, Type.TITLE, Colors.ON_SURFACE, Widgets.bold());
        date.setPadding(Ui.dpi(ctx, 14), Ui.dpi(ctx, 6), Ui.dpi(ctx, 14), Ui.dpi(ctx, 6));
        date.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        date.setMinHeight(Ui.dpi(ctx, 56));
        date.setClickable(true);
        date.setBackground(boxBg(false));
        date.setOnClickListener(v -> { hideKeyboard(); if (cb != null) cb.pickDate(isStart ? "תאריך התחלה" : "תאריך סיום", isStart ? working.start : working.end, isStart ? null : working.start, d -> setDate(isStart, d)); });
        Clock time = new Clock(ctx, Type.XLARGE, Colors.ON_SURFACE);
        time.setGravity(Gravity.CENTER);
        time.setMinimumHeight(Ui.dpi(ctx, 56));
        time.setClickable(true);
        time.setBackground(boxBg(false));
        time.setContentDescription(isStart ? "שעת התחלה" : "שעת סיום");
        time.setOnClickListener(v -> { hideKeyboard(); if (cb != null) cb.pickTime(isStart ? "שעת התחלה" : "שעת סיום", isStart ? working.startMin : working.endMin, m -> setTime(isStart, m)); });
        r.addView(date, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(Ui.dpi(ctx, 104), LayoutParams.WRAP_CONTENT);
        tp.setMarginStart(Ui.dpi(ctx, 8));
        r.addView(time, tp);
        col.addView(r);
        if (isStart) startLabel = l; else endLabel = l;
        if (isStart) { startDate = date; startClock = time; } else { endDate = date; endClock = time; endDateBox = date; endTimeBox = time; }
        return col;
    }

    private GradientDrawable boxBg(boolean error) {
        GradientDrawable g = Ui.round(ctx, Colors.SURFACE_CONTAINER_HIGH, 16);
        g.setStroke(Ui.dpi(ctx, 2), error ? Colors.DANGER : 0x00000000);
        return g;
    }

    private void styleTitle(boolean error) {
        GradientDrawable g = Ui.round(ctx, Colors.SURFACE_CONTAINER, 16);
        g.setStroke(Ui.dpi(ctx, 2), error ? Colors.DANGER : Colors.OUTLINE);
        titleField.setBackground(g);
    }

    // ---------- state ----------
    /** Open for a new event on {@code day}, or to edit {@code e}. */
    public void open(Event e, LocalDate day, Callbacks callbacks, Runnable onLeft) {
        cb = callbacks;
        place = cb.place();
        this.onLeft = onLeft;
        isNew = e == null;
        rolledEnd = false;
        keptDays = 0;
        if (isNew) {
            LocalTime n = Today.time();
            int start = n.getHour() * 60 + n.getMinute();
            LocalDateTime end = LocalDateTime.of(day, LocalTime.of(start / 60, start % 60)).plusHours(1);
            working = new Event(0, "", day, start, end.toLocalDate(), end.getHour() * 60 + end.getMinute(), Repeat.ONCE, 1);
            original = null;
        } else {
            working = e.copy();
            original = e.copy();
        }
        customDays = working.repeat == Repeat.DAYS && working.days != Event.WEEKDAYS;
        anchor = working.start;
        heading.setText(isNew ? "אירוע חדש" : "עריכת אירוע");
        deleteBtn.setVisibility(isNew ? GONE : VISIBLE);
        deleteBtn.setCompoundDrawablesRelativeWithIntrinsicBounds(deleteIcon(), null, null, null);
        titleField.setText(working.title);
        titleError.setVisibility(GONE);
        endError.setVisibility(GONE);
        styleTitle(false);
        drawn = false;
        shownStart = working.start;
        shownEnd = working.end;
        shownStartMin = working.startMin;
        shownEndMin = working.endMin;
        refresh();
        if (isNew) titleField.postDelayed(() -> { titleField.requestFocus(); InputMethodManager im = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE); if (im != null) im.showSoftInput(titleField, 0); }, 120);
    }

    private android.graphics.drawable.Drawable deleteIcon() {
        android.graphics.drawable.Drawable d = ctx.getDrawable(R.drawable.ic_trash).mutate();
        d.setTint(Colors.DANGER);
        return d;
    }

    /** The values settle in place when they change (a date sideways the way it moved; a time rolls, digit by digit: {@link Clock}), but the first look after opening is drawn as it is. */
    private void put(TextView t, CharSequence s, boolean animate, int dir) { if (animate) Motion.swap(t, s, dir); else t.setText(s); }

    private void refresh() {
        boolean animate = drawn;
        drawn = true;
        boolean repeats = working.repeat != Repeat.ONCE; // a repeat covers the start day of each occurrence: no end date, only the time it ends
        put(startDate, spanned(dateMain(working.start), dateSub(working.start)), animate, Long.signum(working.start.toEpochDay() - shownStart.toEpochDay()));
        long gap = working.end.toEpochDay() - working.start.toEpochDay();
        put(startLabel, repeats ? "מתחיל ב" : "מתחיל", animate, 0);
        put(endLabel, repeats ? "מסתיים בשעה" : "מסתיים" + (gap == 0 ? "" : gap == 1 ? " (למחרת)" : " (ביום אחר)"), animate, 0);
        Motion.pop(endDateBox, !repeats, animate); // stays in the layout, so the end time stays under the start time
        put(endDate, spanned(dateMain(working.end), dateSub(working.end)), animate, Long.signum(working.end.toEpochDay() - shownEnd.toEpochDay()));
        startClock.set(working.startMin, shownStartMin, animate);
        endClock.set(working.endMin, shownEndMin, animate);
        startClock.setContentDescription("שעת התחלה, " + com.galaxyjewishcalendar.revived.events.Event.hhmm(working.startMin)); // the digits are silent: the box says the time
        endClock.setContentDescription("שעת סיום, " + com.galaxyjewishcalendar.revived.events.Event.hhmm(working.endMin));
        startDate.setContentDescription("תאריך התחלה, " + dateMain(working.start) + ", " + dateSub(working.start)); // the two boxes often show the same date
        endDate.setContentDescription("תאריך סיום, " + dateMain(working.end) + ", " + dateSub(working.end));
        shownStart = working.start;
        shownEnd = working.end;
        shownStartMin = working.startMin;
        shownEndMin = working.endMin;
        boolean bad = endBeforeStart();
        endDateBox.setBackground(boxBg(bad && endError.getVisibility() == VISIBLE));
        endTimeBox.setBackground(boxBg(bad && endError.getVisibility() == VISIBLE));
        if (!bad) Motion.reveal(endError, false);
        boolean never = working.repeat == Repeat.DAYS && working.days == 0;
        saveBtn.setEnabled(!never);
        saveBtn.setAlpha(never ? 0.4f : 1f);
        put(reminderValue, Event.REMINDER_LABEL[working.reminder], animate, 0);
        long next = repeats ? nextStartMillis() : -1;
        boolean custom = working.repeat == Repeat.DAYS && customDays;
        repeat.set(working.repeat == Repeat.DAYS && !customDays ? Event.WEEKDAYS_LABEL : Event.REPEAT_LABEL[working.repeat.ordinal()], custom, working.days,
                repeats ? repeatSummary(working, working.repeat) : "", " בשעה " + Event.hhmm(working.startMin), animate);
        repeat.showMore(repeats, animate);
        String line = next >= 0 ? "הבא: " + ZmanReminderText.when(next, Today.zone()) : null;
        repeat.next(line, Colors.PRIMARY, true, line + ", לחצו לרשימת האירועים הבאים", animate);
        show(shabbatCard, repeats && working.reminder > 0, animate);
        shabbatRow.set(!working.shabbat, ZmanReminderText.shabbatHelp(!working.shabbat), animate);
    }

    /** The sheet's choice for what is on the form: the Sunday-to-Thursday preset has an id of its own, beside the repeats' numbers. */
    private static final int WEEKDAYS_ID = 100;

    private int repeatId() { return working.repeat != Repeat.DAYS ? working.repeat.ordinal() : customDays ? Repeat.DAYS.ordinal() : WEEKDAYS_ID; }

    private void pickRepeatId(int id) {
        Repeat r = id == WEEKDAYS_ID ? Repeat.DAYS : Repeat.values()[id];
        if (r == Repeat.DAYS) {
            customDays = id != WEEKDAYS_ID;
            if (id == WEEKDAYS_ID) working.days = Event.WEEKDAYS;
            else if (working.repeat != Repeat.DAYS) working.days = Event.dayBit(working.start); // a start for the days to grow from
        }
        setRepeat(r);
    }

    /** A chip is tapped. With no day left on the event never happens, so it cannot be saved (as with a reminder). */
    private void toggleDay(int bit) {
        working.days ^= bit;
        alignStart();
        refresh();
    }

    /** A repeat on days starts on the first chosen day from where the start was set: choosing more days can bring it back earlier, leaving the repeat gives the day back. */
    private void alignStart() {
        long gap = working.end.toEpochDay() - working.start.toEpochDay();
        working.start = anchor;
        working.end = anchor.plusDays(gap);
        working.alignStart();
    }

    /** A repeat has no end date: its end is the time on the start day (the next day for an overnight one). Going back to a one-time event brings the end date back. */
    private void setRepeat(Repeat r) {
        if (r != Repeat.ONCE && working.repeat == Repeat.ONCE) {
            keptDays = working.end.toEpochDay() - working.start.toEpochDay();
            working.end = working.start;
            rolledEnd = false;
            rollEndIfBeforeStart();
        } else if (r == Repeat.ONCE && working.repeat != Repeat.ONCE && keptDays > 0) {
            working.end = working.start.plusDays(keptDays);
        }
        working.repeat = r;
        alignStart();
        refresh();
    }

    /** The next start that still rings (a start whose reminder falls in Shabbat is passed), or -1. */
    private long nextStartMillis() {
        java.time.ZoneId zone = Today.zone();
        LocalDateTime s = working.nextRingingStartAfter(LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(Today.millis()), zone), zone, RestTimes.in(place));
        return s == null ? -1 : s.atZone(zone).toInstant().toEpochMilli();
    }

    /** The list of next starts for what is on the form now (not yet saved), ten at a time, up to ten years ahead. */
    private ChoiceSheets.Pager nextStarts() {
        Event w = working.copy();
        GeoLocation where = place; // the list is built on a worker thread: its own copies
        java.time.ZoneId zone = Today.zone();
        NextLines rows = new NextLines(cb.hebrewFirst());
        LocalDateTime[] last = {LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(Today.millis()), zone)};
        LocalDateTime until = last[0].plusYears(10);
        return n -> {
            List<ChoiceSheets.Line> lines = new ArrayList<>();
            while (lines.size() < n) {
                LocalDateTime s = w.nextRingingStartAfter(last[0], zone, RestTimes.in(where));
                if (s == null || s.isAfter(until)) break;
                last[0] = s;
                lines.add(rows.next(s.atZone(zone).toInstant().toEpochMilli(), zone, s.toLocalDate()));
            }
            return lines;
        };
    }

    /** Not alerting on Shabbat and holidays is the safe default; allowing it needs a second, explicit yes. */
    private void toggleShabbat() {
        if (working.shabbat) { working.shabbat = false; refresh(); }
        else if (cb != null) cb.confirmShabbat(() -> { working.shabbat = true; refresh(); });
    }

    private static String dateMain(LocalDate d) { return MonthModel.dayName(d) + ", " + MonthModel.gregorianFull(d).replace(' ', '\u00a0'); } // a narrow box wraps after the weekday, never before the year

    private static String dateSub(LocalDate d) { return MonthModel.hebrewFull(d); }

    private android.text.SpannableStringBuilder spanned(String main, String sub) {
        android.text.SpannableStringBuilder s = new android.text.SpannableStringBuilder(main + "\n" + sub);
        int from = main.length() + 1;
        s.setSpan(new android.text.style.RelativeSizeSpan(0.72f), from, s.length(), 0);
        s.setSpan(new android.text.style.ForegroundColorSpan(Colors.ON_SURFACE_DIM), from, s.length(), 0);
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
            anchor = d;
            alignStart();
        } else working.end = d; // the picker does not confirm a day before the start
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
                || original.startMin != working.startMin || original.endMin != working.endMin || original.repeat != working.repeat || original.reminder != working.reminder || original.shabbat != working.shabbat || original.days != working.days;
    }

    @Override public void requestLeave() {
        hideKeyboard();
        if (cb != null) cb.leave(dirty());
    }

    @Override public void leaveNow() {
        hideKeyboard();
        super.leaveNow();
    }

    private void hideKeyboard() {
        InputMethodManager im = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(titleField.getWindowToken(), 0);
    }

    private void trySave() {
        working.title = titleField.getText().toString().trim();
        boolean noTitle = working.title.isEmpty(), bad = endBeforeStart();
        Motion.reveal(titleError, noTitle);
        styleTitle(noTitle);
        Motion.reveal(endError, bad);
        refresh();
        if (noTitle) { titleField.requestFocus(); return; }
        if (bad) return;
        hideKeyboard();
        cb.save(working.copy(), isNew);
    }

    /** The wording for the discard question. */
    public String discardText() { return isNew ? "האירוע החדש לא יישמר." : "השינויים באירוע לא יישמרו."; }

    // ---------- repeat options (used by the host) ----------
    /** What a repeat means for this event, in one line (under the repeat row, and under each choice of the repeat sheet). */
    public static String repeatSummary(Event e, Repeat r) {
        String at = " בשעה " + Event.hhmm(e.startMin);
        JewishDate h = new JewishDate(e.start);
        int hd = h.getJewishDayOfMonth(), hm = h.getJewishMonth(), gd = e.start.getDayOfMonth();
        String hebDay = Letters.number(hd), last = hd == 30 ? " · בחודש של 29 יום: ב־29" : "";
        switch (r) {
            case DAILY: return "כל יום" + at;
            case DAYS: return e.days == 0 ? "" : (e.days == Event.WEEKDAYS ? Event.WEEKDAYS_HELP : ZmanReminderText.dayList(e.days)) + at;
            case WEEKLY: return "בכל " + MonthModel.dayName(e.start) + at;
            case HEB_MONTHLY: return "ב-" + hebDay + " בכל חודש עברי" + at + last;
            case HEB_YEARLY: // only these months can have 30 days in one year and 29 in another
                return "כל " + hebDay + " ב" + HolidayInfo.monthName(h) + at + (hm >= 12 ? " · בשנה רגילה: באדר" : "")
                        + (hm == JewishDate.CHESHVAN || hm == JewishDate.KISLEV || hm == JewishDate.ADAR ? last : "");
            case GREG_MONTHLY: return "ב-" + gd + " בכל חודש" + at + (gd >= 29 ? " · אם אין יום " + gd + ", האירוע ידלג" : "");
            case GREG_YEARLY: return "כל " + gd + " ב" + com.galaxyjewishcalendar.revived.calendar.DatePickerModel.GREG_MONTH[e.start.getMonthValue() - 1] + at;
            default: return "";
        }
    }

    /** Option list for the repeat sheet: the plain repeats, then the two calendars' groups (closed until one holds the current choice), the Hebrew one first when the calendar is Hebrew. */
    public static List<ChoiceSheets.Item> repeatItems(Event e, boolean hebFirst) {
        List<ChoiceSheets.Item> all = new ArrayList<>();
        for (Repeat r : new Repeat[] {Repeat.ONCE, Repeat.DAILY}) all.add(ChoiceSheets.Item.choice(r.ordinal(), Event.REPEAT_LABEL[r.ordinal()], repeatSummary(e, r)));
        Event preset = e.copy();
        preset.days = Event.WEEKDAYS;
        all.add(ChoiceSheets.Item.choice(WEEKDAYS_ID, Event.WEEKDAYS_LABEL, repeatSummary(preset, Repeat.DAYS)));
        all.add(ChoiceSheets.Item.choice(Repeat.DAYS.ordinal(), Event.REPEAT_LABEL[Repeat.DAYS.ordinal()], Event.DAYS_HELP));
        all.add(ChoiceSheets.Item.choice(Repeat.WEEKLY.ordinal(), Event.REPEAT_LABEL[Repeat.WEEKLY.ordinal()], repeatSummary(e, Repeat.WEEKLY)));
        ChoiceSheets.Item heb = ChoiceSheets.Item.group("לפי לוח עברי", "א", List.of(
                ChoiceSheets.Item.choice(Repeat.HEB_MONTHLY.ordinal(), "מדי חודש", repeatSummary(e, Repeat.HEB_MONTHLY)),
                ChoiceSheets.Item.choice(Repeat.HEB_YEARLY.ordinal(), "מדי שנה", repeatSummary(e, Repeat.HEB_YEARLY))));
        ChoiceSheets.Item greg = ChoiceSheets.Item.group("לפי לוח לועזי", "123", List.of(
                ChoiceSheets.Item.choice(Repeat.GREG_MONTHLY.ordinal(), "מדי חודש", repeatSummary(e, Repeat.GREG_MONTHLY)),
                ChoiceSheets.Item.choice(Repeat.GREG_YEARLY.ordinal(), "מדי שנה", repeatSummary(e, Repeat.GREG_YEARLY))));
        all.add(hebFirst ? heb : greg);
        all.add(hebFirst ? greg : heb);
        return all;
    }
}
