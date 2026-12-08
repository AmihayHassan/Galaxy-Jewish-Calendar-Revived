package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.InputFilter;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.galaxyjewishcalendar.revived.events.ZmanOffset;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;
import com.galaxyjewishcalendar.revived.zmanim.ZmanReminderTimes;
import com.galaxyjewishcalendar.revived.zmanim.ZmanimRows;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * New / edit screen of one time-of-day reminder. It reads top to bottom as the decisions are made, and each choice only changes what is
 * below it: the time, before / at / after, then how it repeats (a day only for "once", chips only for chosen days), then the Shabbat
 * switch. It is drawn once; every change updates the same views, so the control, the lines and the cards can all move.
 */
public final class ZmanReminderForm extends FormPage {
    public interface Callbacks {
        void pickZman(String currentKey, Consumer<String> done);
        /** The day of a one-time reminder of this time (for candle lighting only the evenings that have it). */
        void pickDay(String key, LocalDate current, Consumer<LocalDate> done);
        /** The "next rings" list: the host shows it in a sheet and asks the pager for ten more lines at a time. */
        void showRings(ChoiceSheets.Pager rings);
        /** Whether the app shows the Hebrew calendar first (its עברי/לועזי choice): the table follows it. */
        boolean hebrewFirst();
        /** The user turned "no notification on Shabbat and holidays" off: the host asks first and calls {@code allow} on a yes. */
        void confirmShabbat(Runnable allow);
        void save(ZmanReminder r, ZmanOffset offset);
        void delete(ZmanReminder r);
        /** The user asked to leave; the host asks about discarding when {@code dirty}, then calls {@link #leaveNow}. */
        void leave(boolean dirty);
    }

    private static final String[] DAY_LETTER = {"א", "ב", "ג", "ד", "ה", "ו", "ש"};
    private static final int SEARCH_DAYS = 16;

    private final TextView summaryTitle, summaryDays, summaryNext, zmanValue, dayValue, noteCount;
    private final EditText noteField;
    private final View zmanRow, dateRow, shabbatCard, nextRow, nextChev;
    private final OffsetPicker picker;
    private final OptionRow onceRow, everyRow, weekdaysRow, customRow;
    private final LinearLayout dayBox;
    private final FillChip[] dayChips = new FillChip[7];
    private final SwitchRow shabbatRow;
    private Callbacks cb;
    private GeoLocation place;
    private int candleMinutes;
    private ZmanReminder original;
    // the working copy
    private String key;
    private ZmanOffset offset;
    private boolean shabbat, once, customDays;
    private String note = "";
    private LocalDate day; // the day of a one-time reminder (null until "once" needs it)
    private int days;

    public ZmanReminderForm(Context c) {
        super(c);

        // summary
        LinearLayout sum = Widgets.card(c, 16);
        sum.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 16), Ui.dpi(c, 16), Ui.dpi(c, 16));
        summaryTitle = Widgets.text(c, 22, Colors.WHITE, Widgets.bold());
        summaryTitle.setLineSpacing(0, 1.1f);
        sum.addView(summaryTitle);
        summaryDays = Widgets.text(c, 15, Colors.MUTED, Typeface.DEFAULT);
        summaryDays.setPadding(0, Ui.dpi(c, 4), 0, 0);
        sum.addView(summaryDays);
        summaryNext = Widgets.text(c, 15, Colors.ACCENT, Widgets.bold());
        summaryNext.setAccessibilityLiveRegion(ACCESSIBILITY_LIVE_REGION_POLITE); // TalkBack says when the line changes (the red one explains why)
        LinearLayout nextBox = Widgets.row(c);
        nextBox.setMinimumHeight(Ui.dpi(c, 48));
        nextBox.setBackground(Ui.ripple(c, 0x00000000, 12));
        nextBox.addView(summaryNext, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        nextChev = Widgets.icon(c, R.drawable.ic_chev_left, Colors.ACCENT, 24);
        nextBox.addView(nextChev);
        nextBox.setOnClickListener(v -> { if (cb != null && nextBox.isClickable()) cb.showRings(rings()); });
        nextRow = nextBox;
        sum.addView(nextBox);
        body.addView(sum);
        Widgets.gap(c, body, 16);

        // when
        body.addView(sectionHeading("מתי"));
        LinearLayout when = Widgets.card(c, 16);
        zmanValue = Widgets.text(c, 16, Colors.ACCENT, Widgets.bold());
        zmanRow = valueRow(R.drawable.ic_times, "הזמן", zmanValue, () -> { if (cb != null) cb.pickZman(key, this::setZman); });
        when.addView(zmanRow);
        when.addView(Widgets.divider(c));
        picker = new OffsetPicker(c);
        picker.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 12), Ui.dpi(c, 16), Ui.dpi(c, 14));
        picker.setOnChange(o -> { offset = o; sync(true); });
        when.addView(picker);
        body.addView(when);
        Widgets.gap(c, body, 8);

        // note: what the notification says instead of the time
        TextView noteHeading = sectionHeading("כותרת (לא חובה)");
        body.addView(noteHeading);
        noteField = new EditText(c);
        noteField.setId(View.generateViewId());
        noteHeading.setLabelFor(noteField.getId()); // TalkBack reads the label and then what is typed
        noteField.setTextColor(Colors.WHITE);
        noteField.setHintTextColor(0xFF8A93A3);
        noteField.setTextSize(17);
        noteField.setSingleLine(true);
        noteField.setImeOptions(EditorInfo.IME_ACTION_DONE);
        noteField.setTextDirection(View.TEXT_DIRECTION_RTL);
        noteField.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        noteField.setFilters(new InputFilter[] {new InputFilter.LengthFilter(ZmanReminder.MAX_NOTE)});
        noteField.setPadding(Ui.dpi(c, 16), 0, Ui.dpi(c, 16), 0);
        GradientDrawable box = Ui.round(c, Colors.CARD, 16);
        box.setStroke(Ui.dpi(c, 2), 0xFF6B7280);
        noteField.setBackground(box);
        noteField.setOnEditorActionListener((v, action, e) -> {
            if (action != EditorInfo.IME_ACTION_DONE) return false;
            InputMethodManager im = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (im != null) im.hideSoftInputFromWindow(v.getWindowToken(), 0);
            v.clearFocus();
            return true;
        });
        noteField.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c2) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int c2) { }
            @Override public void afterTextChanged(Editable s) {
                note = s.toString();
                noteCount.setText(note.length() + "/" + ZmanReminder.MAX_NOTE);
                if (original != null) sayNote(working(), false); // the summary follows each letter, without the slide and without searching for the next ring again
            }
        });
        body.addView(noteField, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)));
        LinearLayout noteHelp = Widgets.row(c);
        noteHelp.setPadding(Ui.dpi(c, 4), Ui.dpi(c, 6), Ui.dpi(c, 4), 0);
        TextView noteHint = Widgets.text(c, 13, Colors.MUTED, Typeface.DEFAULT);
        noteHint.setText("מה יופיע בהתראה. אם נשאר ריק, יופיע זמן התזכורת.");
        noteHelp.addView(noteHint, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        noteCount = Widgets.text(c, 13, Colors.MUTED, Typeface.DEFAULT);
        noteCount.setText("0/" + ZmanReminder.MAX_NOTE);
        noteHelp.addView(noteCount);
        body.addView(noteHelp);
        Widgets.gap(c, body, 8);

        // repeat: the options, and under the one that needs it, its own detail (the chips, the day)
        body.addView(sectionHeading("חזרה"));
        LinearLayout repeat = Widgets.card(c, 16);
        repeat.setPadding(0, Ui.dpi(c, 8), 0, Ui.dpi(c, 8));
        everyRow = Widgets.inset(new OptionRow(c, "כל יום", "", false, () -> pickDays(ZmanReminder.EVERY_DAY)));
        weekdaysRow = Widgets.inset(new OptionRow(c, "ימים א׳–ה׳", "", false, () -> pickDays(ZmanReminder.WEEKDAYS)));
        customRow = Widgets.inset(new OptionRow(c, "בחירת ימים", "", false, () -> { once = false; customDays = true; sync(true); }));
        onceRow = Widgets.inset(new OptionRow(c, "פעם אחת", "ואז התזכורת נמחקת", false, () -> { once = true; customDays = false; sync(true); }));
        repeat.addView(everyRow);
        repeat.addView(weekdaysRow);
        repeat.addView(customRow);
        dayBox = Widgets.row(c);
        dayBox.setPadding(Ui.dpi(c, 12), Ui.dpi(c, 8), Ui.dpi(c, 12), Ui.dpi(c, 12));
        for (int i = 0; i < 7; i++) {
            final int bit = 1 << i;
            dayChips[i] = new FillChip(c, DAY_LETTER[i], 17, 48, "יום " + DAY_LETTER[i]);
            dayChips[i].setOnClickListener(v -> { days ^= bit; sync(true); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dpi(c, 48), 1);
            lp.setMargins(Ui.dpi(c, 3), 0, Ui.dpi(c, 3), 0);
            dayBox.addView(dayChips[i], lp);
        }
        repeat.addView(dayBox, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        repeat.addView(onceRow);
        dayValue = Widgets.text(c, 16, Colors.ACCENT, Widgets.bold());
        dateRow = valueRow(R.drawable.ic_events, "יום", dayValue, () -> { if (cb != null) cb.pickDay(key, day, this::setDay); });
        repeat.addView(dateRow);
        body.addView(repeat);
        Widgets.gap(c, body, 16);

        // Shabbat
        LinearLayout sh = Widgets.card(c, 16);
        shabbatCard = sh;
        shabbatRow = new SwitchRow(c, "לא להתריע בשבת ובחג", "", true, this::toggleShabbat);
        sh.addView(shabbatRow);
        body.addView(sh);
    }

    @Override void delete() { if (cb != null && original != null && original.id > 0) cb.delete(original); }

    @Override void save() { if (cb != null && saveBtn.isEnabled()) cb.save(working(), offset); }

    public void setCallbacks(Callbacks c) { cb = c; }

    /** Open for a new reminder ({@code r.id <= 0}, prefilled) or an existing one. */
    public void open(ZmanReminder r, GeoLocation place, int candleMinutes, ZmanOffset start) {
        original = r;
        this.place = place;
        this.candleMinutes = candleMinutes;
        ringsFound = null; // a different reminder, or the same one opened again: search afresh
        key = r.key; shabbat = r.shabbat; once = r.once; days = r.days;
        day = r.dated() ? LocalDate.ofEpochDay(r.date) : null;
        offset = start;
        note = r.note;
        noteField.setText(note);
        customDays = !once && days != ZmanReminder.EVERY_DAY && days != ZmanReminder.WEEKDAYS;
        heading.setText(r.id > 0 ? "עריכת תזכורת לפי זמני היום" : "תזכורת לפי זמני היום");
        deleteBtn.setVisibility(r.id > 0 ? VISIBLE : GONE);
        sync(false);
    }

    private boolean candles() { return key.equals(ZmanimRows.CANDLES); }

    /** A different time. Candle lighting is fixed by the calendar, so it has no weekdays and no Shabbat choice; leaving it starts again from "every day". */
    public void setZman(String k) {
        boolean was = candles();
        key = k;
        if (candles() != was) { days = ZmanReminder.EVERY_DAY; customDays = false; shabbat = candles(); }
        sync(true);
    }

    public void setDay(LocalDate d) { day = d; sync(true); }

    /** Not notifying on Shabbat and holidays is the safe default; allowing it needs a second, explicit yes. */
    private void toggleShabbat() {
        if (shabbat) { shabbat = false; sync(true); }
        else if (cb != null) cb.confirmShabbat(() -> { shabbat = true; sync(true); });
    }

    private void pickDays(int mask) { once = false; days = mask; customDays = false; sync(true); }

    private Rings ringsFound;

    /** The list of next rings for what is on the form now (not yet saved), ten at a time. What was searched is kept while the form stays the same, so opening the list again, or showing more, does not search again. */
    private ChoiceSheets.Pager rings() {
        ZmanReminder w = working();
        boolean hebrewFirst = cb != null && cb.hebrewFirst();
        String key = w.key + "|" + w.minutes + "|" + w.after + "|" + w.days + "|" + w.shabbat + "|" + w.once + "|" + w.date + "|" + hebrewFirst;
        if (ringsFound == null || !ringsFound.key.equals(key)) ringsFound = new Rings(key, w, hebrewFirst);
        Rings found = ringsFound;
        int[] shown = {0}; // every opening starts at the top again
        return n -> { List<ChoiceSheets.Line> got = found.slice(shown[0], n); shown[0] += got.size(); return got; };
    }

    /** The rings found so far for one state of the form, each found from the one before, up to ten years ahead. */
    private final class Rings {
        final String key;
        private final ZmanReminder w;
        private final boolean hebrewFirst;
        private final GeoLocation place = ZmanReminderForm.this.place; // its own copy: the search runs on a worker thread, the form may be opened for another place meanwhile
        private final int candleMinutes = ZmanReminderForm.this.candleMinutes;
        private final java.time.ZoneId zone = place.getZoneId();
        private final List<ChoiceSheets.Line> found = new ArrayList<>();
        private long last = Today.millis();
        private final long until = java.time.Instant.ofEpochMilli(last).atZone(zone).plusYears(10).toInstant().toEpochMilli();
        private String hebBefore, gregBefore; // the years of the row before, to know where a new one starts

        Rings(String key, ZmanReminder w, boolean hebrewFirst) { this.key = key; this.w = w; this.hebrewFirst = hebrewFirst; }

        /** Up to {@code n} rows from row {@code from} on (fewer when there are no more), searching only for what is not found yet. Locked: the list may be reopened while a search is still running. */
        synchronized List<ChoiceSheets.Line> slice(int from, int n) {
            while (found.size() < from + n) {
                List<ChoiceSheets.Line> got = search(from + n - found.size());
                if (got.isEmpty()) break;
                found.addAll(got);
            }
            return new ArrayList<>(found.subList(Math.min(from, found.size()), Math.min(from + n, found.size())));
        }

        private List<ChoiceSheets.Line> search(int n) {
            List<ChoiceSheets.Line> lines = new ArrayList<>();
            for (long at : ZmanReminderTimes.upcoming(w, last, n, until, place, candleMinutes)) {
                String[] p = ZmanReminderText.whenParts(at, zone);
                LocalDate civil = java.time.Instant.ofEpochMilli(at).atZone(zone).toLocalDate();
                LocalDate jewish = ZmanReminderTimes.afterSunset(at, civil, place) ? civil.plusDays(1) : civil; // the Hebrew day begins at sunset
                String greg = p[1] + " ב" + p[2], hebrew = MonthModel.hebrewDayMonth(jewish), hy = MonthModel.hebrewYear(jewish);
                String gy = String.valueOf(civil.getYear());
                lines.add(new ChoiceSheets.Line(p[0].replace("יום ", ""), hebrewFirst ? hebrew : greg, hebrewFirst ? greg : hebrew, p[3],
                        p[0] + ", " + greg + " " + gy + ", " + hebrew + " " + hy + ", בשעה " + p[3], hy, gy,
                        hebBefore != null && !hy.equals(hebBefore), gregBefore != null && !gy.equals(gregBefore)));
                hebBefore = hy;
                gregBefore = gy;
                last = at;
            }
            return lines;
        }
    }

    private ZmanReminder draft(boolean oneTime, long date, boolean onShabbat) { return original.with(key, offset.ringAfter(), offset.ringMinutes(), days, onShabbat, oneTime, date).withNote(note); }

    private ZmanReminder draft(boolean oneTime, long date) { return draft(oneTime, date, shabbat); }

    private ZmanReminder working() { return draft(once, once && day != null ? day.toEpochDay() : 0); }

    /** Whether this time (with the chosen offset) still lies ahead on {@code d}. */
    private boolean ahead(LocalDate d) { return place != null && ZmanReminderTimes.at(draft(false, 0), d, place, candleMinutes) > Today.millis(); }

    /** The first day the time still lies ahead (for candle lighting: the next evening that has it). */
    private LocalDate firstDay() {
        LocalDate d = Today.date();
        for (int i = 0; i < SEARCH_DAYS; i++) if (ahead(d.plusDays(i))) return d.plusDays(i);
        return d;
    }

    public boolean dirty() {
        ZmanReminder w = working();
        if (original.id <= 0) return true;
        return !w.key.equals(original.key) || w.minutes != original.minutes || (w.minutes != 0 && w.after != original.after)
                || !w.note.equals(original.note) || w.days != original.days || w.shabbat != original.shabbat || w.once != original.once || w.date != original.date;
    }

    @Override public void requestLeave() { if (cb != null) cb.leave(dirty()); }

    // ---------- keeping the views in step ----------
    private void sync(boolean animate) {
        boolean candles = candles();
        if (once && (day == null || !ahead(day))) day = firstDay(); // a one-time reminder is always on a day it can still ring
        ZmanReminder w = working();
        long next = place == null ? -1 : ZmanReminderTimes.next(w, Today.millis(), place, candleMinutes);
        String none = once ? "הרגע הזה כבר עבר או לא קיים ביום שנבחר" : "אין תזכורת קרובה: בימים שנבחרו הזמן הזה לא מגיע";
        if (next < 0 && !once && !candles && !shabbat && place != null
                && ZmanReminderTimes.next(draft(false, 0, true), Today.millis(), place, candleMinutes) >= 0) { // the switch alone keeps it silent
            none = "הזמן שבחרת חל רק בשבת או בחג, וההתראה מושתקת בהם. כבו את \"לא להתריע בשבת ובחג\" או הוסיפו יום.";
        }
        sayNote(w, animate);
        summaryNext.setTextColor(next < 0 ? Widgets.ERROR : Colors.ACCENT);
        String line = next < 0 ? none : "הבאה: " + ZmanReminderText.when(next, place.getZoneId());
        set(summaryNext, line, animate);
        boolean list = next >= 0 && !once; // a one-time reminder has nothing after its one ring
        nextChev.setVisibility(list ? VISIBLE : GONE);
        nextRow.setClickable(list);
        nextRow.setContentDescription(list ? line + ", לחצו לרשימת התזכורות הבאות" : null);
        saveBtn.setEnabled(next >= 0); // a reminder that can never ring is not worth saving
        saveBtn.setAlpha(next >= 0 ? 1f : 0.4f);
        set(zmanValue, ZmanReminderText.zmanName(key), animate);
        zmanRow.setContentDescription("הזמן, " + zmanValue.getText() + ", לחצו כדי לבחור זמן אחר");
        picker.set(offset, animate);

        everyRow.setText(candles ? "כל ערב שבת וחג" : "כל יום", "");
        everyRow.select(!once && !customDays && days == ZmanReminder.EVERY_DAY, animate);
        weekdaysRow.select(!once && !customDays && days == ZmanReminder.WEEKDAYS, animate);
        customRow.select(!once && customDays, animate);
        onceRow.select(once, animate);
        show(weekdaysRow, !candles, animate);
        show(customRow, !candles, animate);
        show(dayBox, !once && customDays && !candles, animate);
        for (int i = 0; i < 7; i++) dayChips[i].set((days >> i & 1) != 0, animate);
        show(dateRow, once, animate);
        if (day != null) {
            set(dayValue, ZmanReminderText.dayWord(day), animate);
            dateRow.setContentDescription("יום, " + dayValue.getText() + ", לחצו כדי לבחור יום אחר");
        }

        show(shabbatCard, !once && !candles, animate);
        shabbatRow.set(!shabbat, shabbat ? "כבוי: התזכורת תופעל גם בשבת ובחגים"
                : "אין התראה משקיעת ערב שבת או חג ועד צאת השבת או החג. התראה שלפני השקיעה או אחרי צאת הכוכבים תופעל כרגיל", animate);
    }

    /** The summary lines and the hint of the note field: the note when there is one, else the timing text. */
    private void sayNote(ZmanReminder w, boolean animate) {
        set(summaryTitle, ZmanReminderText.title(w), animate);
        set(summaryDays, ZmanReminderText.detail(w), animate);
        noteField.setHint(ZmanReminderText.summary(w)); // what shows when the note is left empty
    }

    private static void set(TextView t, String s, boolean animate) { if (animate) Motion.swap(t, s); else t.setText(s); }

    private static void show(View v, boolean on, boolean animate) {
        if (animate) Motion.reveal(v, on); else v.setVisibility(on ? VISIBLE : GONE);
    }

    // ---------- building ----------
    private TextView sectionHeading(String t) {
        TextView h = Widgets.text(ctx, 14, Colors.ACCENT, Widgets.bold());
        h.setText(t);
        Ui.heading(h);
        h.setPadding(Ui.dpi(ctx, 4), Ui.dpi(ctx, 8), Ui.dpi(ctx, 4), Ui.dpi(ctx, 8));
        return h;
    }

    /** A row of a card: icon, label, the chosen value and a chevron; tapping it picks another. */
    private View valueRow(int icon, String label, TextView value, Runnable pick) {
        View r = Widgets.linkRow(ctx, icon, label, null, pick, value, Widgets.chevron(ctx));
        r.setPadding(Ui.dpi(ctx, 16), 0, Ui.dpi(ctx, 16), 0);
        return r;
    }
}
