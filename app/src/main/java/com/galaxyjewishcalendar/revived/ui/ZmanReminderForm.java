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
import com.galaxyjewishcalendar.revived.events.Event;
import com.galaxyjewishcalendar.revived.events.ZmanOffset;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;
import com.galaxyjewishcalendar.revived.zmanim.RestTimes;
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
        /** {@code id}: the reminder's, as an Omer reminder has its own few times to choose from. */
        void pickZman(long id, String currentKey, Consumer<String> done);
        /** The sheet of how it repeats (the host shows {@code items}, with {@code selected} marked, and calls {@code done} with the value picked). */
        void pickRepeat(List<ChoiceSheets.Item> items, int selected, java.util.function.IntConsumer done);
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

    private static final int SEARCH_DAYS = 16;

    private final TextView summaryTitle, zmanValue, dayValue, noteCount, noteHeading, noteHint;
    private final EditText noteField;
    private final View zmanRow, offsetLine, dateRow, shabbatCard;
    private int[] window; // the hours a fixed-hour Omer reminder may have, found when first needed
    private int[] room; // the minutes before / after {@code roomKey} the make-up may have
    private String roomKey;
    private final OffsetPicker picker;
    private final RepeatBlock repeat;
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

        // heading: the reminder in one sentence (the repeat card has its own days and the next ring)
        summaryTitle = Widgets.text(c, Type.XLARGE, Colors.ON_SURFACE, Widgets.bold());
        summaryTitle.setLineSpacing(0, 1.1f);
        summaryTitle.setPadding(Ui.dpi(c, 4), Ui.dpi(c, 4), Ui.dpi(c, 4), 0);
        body.addView(summaryTitle);
        Widgets.gap(c, body, 16);

        // when
        LinearLayout when = Widgets.card(c, 20);
        when.setPadding(0, Ui.dpi(c, 6), 0, 0); // the highlight of the first row keeps clear of the card's edge
        zmanValue = Widgets.text(c, Type.TITLE, Colors.PRIMARY, Widgets.bold());
        zmanRow = valueRow(R.drawable.ic_times, "הזמן", zmanValue, () -> { if (cb != null) cb.pickZman(original.id, key, this::setZman); });
        when.addView(zmanRow);
        offsetLine = Widgets.divider(c);
        when.addView(offsetLine);
        picker = new OffsetPicker(c);
        picker.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 12), Ui.dpi(c, 16), Ui.dpi(c, 14));
        picker.setOnChange(o -> { offset = o; sync(true); });
        when.addView(picker);
        body.addView(when);
        Widgets.gap(c, body, 8);

        // note: what the notification says instead of the time
        noteHeading = sectionHeading("");
        body.addView(noteHeading);
        noteField = new EditText(c);
        noteField.setId(View.generateViewId());
        noteHeading.setLabelFor(noteField.getId()); // TalkBack reads the label and then what is typed
        noteField.setTextColor(Colors.ON_SURFACE);
        noteField.setHintTextColor(Colors.OUTLINE);
        noteField.setTextSize(Type.TITLE);
        noteField.setSingleLine(true);
        noteField.setImeOptions(EditorInfo.IME_ACTION_DONE);
        noteField.setTextDirection(View.TEXT_DIRECTION_RTL);
        noteField.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        noteField.setFilters(new InputFilter[] {new InputFilter.LengthFilter(ZmanReminder.MAX_NOTE)});
        noteField.setPadding(Ui.dpi(c, 16), 0, Ui.dpi(c, 16), 0);
        GradientDrawable box = Ui.round(c, Colors.SURFACE_CONTAINER, 16);
        box.setStroke(Ui.dpi(c, 2), Colors.OUTLINE);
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
        noteHint = Widgets.text(c, Type.SMALL, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        noteHelp.addView(noteHint, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        noteCount = Widgets.text(c, Type.SMALL, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        noteCount.setText("0/" + ZmanReminder.MAX_NOTE);
        noteHelp.addView(noteCount);
        body.addView(noteHelp);
        Widgets.gap(c, body, 16);

        // repeat: the same block as the event's; for "once" the day goes under its row
        LinearLayout repeatCard = RepeatBlock.card(c);
        repeat = new RepeatBlock(c, () -> { if (cb != null) cb.pickRepeat(repeatItems(), repeatId(), this::pickRepeatId); }, bit -> { days ^= bit; sync(true); },
                () -> { if (cb != null) cb.showRings(rings()); });
        dayValue = Widgets.text(c, Type.TITLE, Colors.PRIMARY, Widgets.bold());
        dateRow = Widgets.bleed(Widgets.linkRow(c, R.drawable.ic_date, "תאריך", null, () -> { if (cb != null) cb.pickDay(key, day, this::setDay); }, dayValue, Widgets.chevron(c)), 10);
        repeat.addBeforeMore(dateRow);
        repeatCard.addView(repeat);
        body.addView(repeatCard);
        Widgets.gap(c, body, 16);

        // Shabbat
        LinearLayout sh = Widgets.card(c, 20);
        shabbatCard = sh;
        shabbatRow = new SwitchRow(c, ZmanReminderText.SHABBAT_TITLE, "", true, this::toggleShabbat);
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
        window = null;
        roomKey = null;
        ringsFound = null; // a different reminder, or the same one opened again: search afresh
        key = r.key; shabbat = r.shabbat; once = r.once; days = r.days;
        day = r.dated() ? LocalDate.ofEpochDay(r.date) : null;
        offset = start;
        note = r.note;
        noteField.setText(note);
        customDays = !once && days != ZmanReminder.EVERY_DAY && days != ZmanReminder.WEEKDAYS;
        boolean omer = r.omer(); // the built-in pair: no delete, a set repeat, the name stays and the note only adds to it
        heading.setText(omer ? "תזכורת לספירת העומר" : r.id > 0 ? "עריכת תזכורת לפי זמני היום" : "תזכורת לפי זמני היום");
        deleteBtn.setVisibility(r.id > 0 && !omer ? VISIBLE : GONE);
        saveBtn.setText(omer && !r.on ? "שמירה והפעלה" : "שמירה");
        noteHeading.setText(omer ? "תוספת לכותרת (לא חובה)" : "כותרת (לא חובה)");
        noteHint.setText(omer ? "הכותרת תמיד מתחילה ב״ספירת העומר״." : "אם נשאר ריק, יופיע זמן התזכורת.");
        repeat.fixed(omer);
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

    private static final int EVERY = 0, WEEKDAYS = 1, CUSTOM = 2, ONCE = 3; // the values of the repeat sheet

    private int repeatId() { return once ? ONCE : customDays ? CUSTOM : days == ZmanReminder.EVERY_DAY ? EVERY : WEEKDAYS; }

    private List<ChoiceSheets.Item> repeatItems() {
        List<ChoiceSheets.Item> items = new ArrayList<>();
        items.add(ChoiceSheets.Item.choice(EVERY, candles() ? "כל ערב שבת וחג" : "כל יום", ""));
        if (!candles()) { // candle lighting is fixed by the calendar: no weekdays to choose
            items.add(ChoiceSheets.Item.choice(WEEKDAYS, Event.WEEKDAYS_LABEL, Event.WEEKDAYS_HELP));
            items.add(ChoiceSheets.Item.choice(CUSTOM, Event.REPEAT_LABEL[Event.Repeat.DAYS.ordinal()], Event.DAYS_HELP));
        }
        items.add(ChoiceSheets.Item.choice(ONCE, "פעם אחת", "ואז התזכורת נמחקת"));
        return items;
    }

    private void pickRepeatId(int id) {
        once = id == ONCE;
        customDays = id == CUSTOM;
        if (id == EVERY) days = ZmanReminder.EVERY_DAY;
        else if (id == WEEKDAYS) days = ZmanReminder.WEEKDAYS;
        sync(true);
    }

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
        private final GeoLocation place = ZmanReminderForm.this.place; // its own copy: the search runs on a worker thread, the form may be opened for another place meanwhile
        private final int candleMinutes = ZmanReminderForm.this.candleMinutes;
        private final java.time.ZoneId zone = place.getZoneId();
        private final List<ChoiceSheets.Line> found = new ArrayList<>();
        private long last = Today.millis();
        private final long until = java.time.Instant.ofEpochMilli(last).atZone(zone).plusYears(10).toInstant().toEpochMilli();
        private final NextLines rows;

        Rings(String key, ZmanReminder w, boolean hebrewFirst) { this.key = key; this.w = w; rows = new NextLines(hebrewFirst); }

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
                LocalDate civil = java.time.Instant.ofEpochMilli(at).atZone(zone).toLocalDate();
                lines.add(rows.next(at, zone, RestTimes.afterSunset(at, civil, place) ? civil.plusDays(1) : civil)); // the Hebrew day begins at sunset
                last = at;
            }
            return lines;
        }
    }

    private ZmanReminder draft(boolean oneTime, long date, boolean onShabbat) { return original.with(key, offset.ringAfter(), ZmanReminder.clock(key) >= 0 ? 0 : offset.ringMinutes(), days, onShabbat, oneTime, date).withNote(note); }

    private ZmanReminder draft(boolean oneTime, long date) { return draft(oneTime, date, shabbat); }

    private ZmanReminder working() { return draft(once, once ? (day != null ? day.toEpochDay() : 0) : original.omer() ? original.date : 0); } // (the Omer one keeps its "already counted" day)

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
        // the make-up by a time of day only has the minutes that stay in daylight
        boolean makeUp = original.id == ZmanReminder.OMER_MORNING && ZmanReminder.clock(key) < 0 && place != null;
        if (makeUp && !key.equals(roomKey)) {
            room = ZmanReminderTimes.offsetRoom(draft(false, 0), Today.date(), place, candleMinutes);
            roomKey = key;
        }
        boolean noBefore = original.id == ZmanReminder.OMER_EVENING || (makeUp && room[0] == 0);
        if (noBefore && !offset.exact && !offset.after) offset = offset.withAfter(true);
        int most = makeUp && !offset.exact ? room[offset.after ? 1 : 0] : ZmanReminder.MAX_MINUTES;
        ZmanReminder w = working();
        long next = place == null ? -1 : ZmanReminderTimes.next(w, Today.millis(), place, candleMinutes);
        String none = once ? "הרגע הזה כבר עבר או לא קיים ביום שנבחר" : days == 0 ? "בחרו לפחות יום אחד" : "התזכורת לא תופעל בימים שנבחרו";
        if (next < 0 && !once && !candles && !shabbat && place != null
                && ZmanReminderTimes.next(draft(false, 0, true), Today.millis(), place, candleMinutes) >= 0) { // the switch alone keeps it silent
            none = "הזמן שבחרת חל רק בשבת או בחג, וההתראה מושתקת בהם. כבו את \"לא להתריע בשבת ובחג\" או הוסיפו יום.";
        }
        sayNote(w, animate);
        if (next >= 0 && offset.ringMinutes() > most && ZmanReminder.clock(key) < 0) { // the line under the minutes says the most
            next = -1;
            none = "בחרו פחות דקות";
        }
        if (next >= 0 && w.id == ZmanReminder.OMER_MORNING && !ZmanReminderTimes.byDaylight(next, place)) { // at night there is nothing to make up
            next = -1;
            none = "בחרו זמן בין הנץ החמה לשקיעה";
        }
        int clock = ZmanReminder.clock(key);
        if (next >= 0 && clock >= 0) {
            if (window == null) window = ZmanReminderTimes.clockWindow(w.id, Today.date(), place);
            if (window != null && (clock < window[0] || clock > window[1])) {
                next = -1;
                none = ZmanReminderText.clockLine(w.id, window);
            }
        }
        String line = next < 0 ? none : "הבאה: " + nextWhen(next);
        boolean list = next >= 0 && !once; // a one-time reminder has nothing after its one ring
        repeat.next(line, next < 0 ? Colors.ERROR : Colors.PRIMARY, list, list ? line + ", לחצו לרשימת התזכורות הבאות" : null, animate);
        saveBtn.setEnabled(next >= 0); // a reminder that can never ring is not worth saving
        saveBtn.setAlpha(next >= 0 ? 1f : 0.4f);
        set(zmanValue, ZmanReminderText.zmanName(key), animate);
        zmanRow.setContentDescription("הזמן, " + zmanValue.getText() + ", לחצו כדי לבחור זמן אחר");
        picker.setNoBefore(noBefore);
        picker.set(offset, animate);
        picker.limit(most, most < ZmanReminder.MAX_MINUTES ? ZmanReminderText.roomLine(offset.after, most) : null);
        show(offsetLine, clock < 0, animate);
        show(picker, clock < 0, animate);

        String repeatName = original.omer() ? ZmanReminderText.omerAll(w) : once ? "פעם אחת" : customDays ? Event.REPEAT_LABEL[Event.Repeat.DAYS.ordinal()] : days == ZmanReminder.EVERY_DAY ? (candles ? "כל ערב שבת וחג" : "כל יום") : Event.WEEKDAYS_LABEL;
        repeat.set(repeatName, customDays, days, once ? "" : w.omer() ? ZmanReminderText.omerShabbat(w) : ZmanReminderText.days(w), !w.omer() && !shabbat && days == ZmanReminder.EVERY_DAY ? ", מלבד שבת וחג" : "", animate);
        show(dateRow, once, animate);
        if (day != null) {
            set(dayValue, ZmanReminderText.dayWord(day), animate);
            dateRow.setContentDescription("יום, " + dayValue.getText() + ", לחצו כדי לבחור יום אחר");
        }

        show(shabbatCard, !once && !candles, animate);
        shabbatRow.set(!shabbat, ZmanReminderText.shabbatHelp(!shabbat), animate);
    }

    /** "יום שני, 7 בדצמבר, 17:03"; after sunset on a Saturday it is already the evening after Shabbat. */
    private String nextWhen(long at) {
        java.time.ZoneId zone = place.getZoneId();
        LocalDate civil = java.time.Instant.ofEpochMilli(at).atZone(zone).toLocalDate();
        return ZmanReminderText.when(at, zone, civil.getDayOfWeek() == java.time.DayOfWeek.SATURDAY && RestTimes.afterSunset(at, civil, place));
    }

    /** The summary sentence and the hint of the note field: the note when there is one, else the timing text. */
    private void sayNote(ZmanReminder w, boolean animate) {
        set(summaryTitle, ZmanReminderText.title(w), animate);
        noteField.setHint(w.omer() ? "" : ZmanReminderText.summary(w)); // what shows when the note is left empty
    }

    // ---------- building ----------
    private TextView sectionHeading(String t) {
        TextView h = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_VARIANT, Widgets.bold());
        h.setText(t);
        Ui.heading(h);
        h.setPadding(Ui.dpi(ctx, 4), Ui.dpi(ctx, 8), Ui.dpi(ctx, 4), Ui.dpi(ctx, 8));
        return h;
    }

    /** A row of a card: icon, label, the chosen value and a chevron; tapping it picks another. */
    private View valueRow(int icon, String label, TextView value, Runnable pick) {
        return Widgets.linkRow(ctx, icon, label, null, pick, value, Widgets.chevron(ctx));
    }
}
