package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.events.ZmanOffset;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;
import com.galaxyjewishcalendar.revived.zmanim.ZmanReminderTimes;
import com.galaxyjewishcalendar.revived.zmanim.ZmanimRows;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.function.Consumer;

/**
 * New / edit screen of one time-of-day reminder. It reads top to bottom as the decisions are made, and each choice only changes what is
 * below it: the time, before / at / after, then how it repeats (a day only for "once", chips only for chosen days), then the Shabbat
 * switch. It is drawn once; every change updates the same views, so the control, the lines and the cards can all move.
 */
public final class ZmanReminderForm extends LinearLayout {
    public interface Callbacks {
        void pickZman(String currentKey, Consumer<String> done);
        /** The day of a one-time reminder of this time (for candle lighting only the evenings that have it). */
        void pickDay(String key, LocalDate current, Consumer<LocalDate> done);
        void save(ZmanReminder r, ZmanOffset offset);
        void delete(ZmanReminder r);
        /** The user asked to leave; the host asks about discarding when {@code dirty}, then calls {@link #leaveNow}. */
        void leave(boolean dirty);
    }

    private static final String[] DAY_LETTER = {"א", "ב", "ג", "ד", "ה", "ו", "ש"};
    private static final int SATURDAY = 1 << 6, SEARCH_DAYS = 16;
    // with the switch off, Saturday only means something for the times after Shabbat ends
    private static final List<String> NIGHT = Arrays.asList("tzeit", "tzeitRt", "chatzotNight");

    private final Context ctx;
    private final TextView heading, deleteBtn, summaryTitle, summaryDays, summaryNext, zmanValue, dayValue, saveBtn;
    private final View zmanRow, dateRow, shabbatCard;
    private final OffsetPicker picker;
    private final OptionRow onceRow, everyRow, weekdaysRow, customRow;
    private final LinearLayout dayBox;
    private final FillChip[] dayChips = new FillChip[7];
    private final SwitchRow shabbatRow;
    private Callbacks cb;
    private Runnable onLeft;
    private GeoLocation place;
    private int candleMinutes;
    private ZmanReminder original;
    // the working copy
    private String key;
    private ZmanOffset offset;
    private boolean shabbat, once, customDays;
    private LocalDate day; // the day of a one-time reminder (null until "once" needs it)
    private int days;

    public ZmanReminderForm(Context c) {
        super(c);
        ctx = c;
        setOrientation(VERTICAL);
        setBackgroundColor(Colors.BG);
        TopBar bar = new TopBar(c, R.drawable.ic_close, "סגירה", this::requestLeave, true);
        heading = bar.title();
        addView(bar, TopBar.size(c));
        deleteBtn = Widgets.text(c, 16, Widgets.DANGER, Widgets.bold());
        deleteBtn.setText("מחק");
        deleteBtn.setGravity(Gravity.CENTER);
        deleteBtn.setPadding(Ui.dpi(c, 14), 0, Ui.dpi(c, 14), 0);
        deleteBtn.setBackground(Ui.ripple(c, 0x00000000, 24));
        deleteBtn.setClickable(true);
        deleteBtn.setOnClickListener(v -> { if (cb != null && original != null && original.id > 0) cb.delete(original); });
        bar.addView(deleteBtn, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, Ui.dpi(c, 48)));

        ScrollView scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout body = Widgets.column(c);
        body.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 16), Ui.dpi(c, 16), Ui.dpi(c, 8));
        scroll.addView(body, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        // summary
        LinearLayout sum = card();
        sum.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 16), Ui.dpi(c, 16), Ui.dpi(c, 16));
        summaryTitle = Widgets.text(c, 22, Colors.WHITE, Widgets.bold());
        summaryTitle.setLineSpacing(0, 1.1f);
        sum.addView(summaryTitle);
        summaryDays = Widgets.text(c, 15, Colors.MUTED, Typeface.DEFAULT);
        summaryDays.setPadding(0, Ui.dpi(c, 4), 0, 0);
        sum.addView(summaryDays);
        summaryNext = Widgets.text(c, 15, Colors.ACCENT, Widgets.bold());
        summaryNext.setPadding(0, Ui.dpi(c, 8), 0, 0);
        sum.addView(summaryNext);
        body.addView(sum);
        Widgets.gap(c, body, 16);

        // when
        body.addView(sectionHeading("מתי"));
        LinearLayout when = card();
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

        // repeat: the options, and under the one that needs it, its own detail (the chips, the day)
        body.addView(sectionHeading("חזרה"));
        LinearLayout repeat = card();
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
        LinearLayout sh = card();
        shabbatCard = sh;
        shabbatRow = new SwitchRow(c, "גם בשבת וחג", "", false, () -> { shabbat = !shabbat; sync(true); });
        sh.addView(shabbatRow);
        body.addView(sh);

        LinearLayout foot = Widgets.column(c);
        foot.setBackgroundColor(Colors.BG);
        foot.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 12), Ui.dpi(c, 16), Ui.dpi(c, 20));
        saveBtn = Widgets.primary(c, "שמירה", 56);
        saveBtn.setTextSize(17);
        saveBtn.setOnClickListener(v -> { if (cb != null && saveBtn.isEnabled()) cb.save(working(), offset); });
        foot.addView(saveBtn, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)));
        addView(foot, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    public void setCallbacks(Callbacks c) { cb = c; }

    public void setOnLeft(Runnable r) { onLeft = r; }

    /** Open for a new reminder ({@code r.id <= 0}, prefilled) or an existing one. */
    public void open(ZmanReminder r, GeoLocation place, int candleMinutes, ZmanOffset start) {
        original = r;
        this.place = place;
        this.candleMinutes = candleMinutes;
        key = r.key; shabbat = r.shabbat; once = r.once; days = r.days;
        day = r.dated() ? LocalDate.ofEpochDay(r.date) : null;
        offset = start;
        customDays = !once && days != ZmanReminder.EVERY_DAY && days != ZmanReminder.WEEKDAYS;
        heading.setText(r.id > 0 ? "עריכת תזכורת לזמני היום" : "תזכורת חדשה לזמני היום");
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

    private void pickDays(int mask) { once = false; days = mask; customDays = false; sync(true); }

    private ZmanReminder draft(boolean oneTime, long date) { return original.with(key, offset.ringAfter(), offset.ringMinutes(), days, shabbat, oneTime, date); }

    private ZmanReminder working() { return draft(once, once && day != null ? day.toEpochDay() : 0); }

    /** Whether this time (with the chosen offset) still lies ahead on {@code d}. */
    private boolean ahead(LocalDate d) { return place != null && ZmanReminderTimes.at(draft(false, 0), d, place, candleMinutes) > System.currentTimeMillis(); }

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
                || w.days != original.days || w.shabbat != original.shabbat || w.once != original.once || w.date != original.date;
    }

    public void requestLeave() { if (cb != null) cb.leave(dirty()); }

    public void leaveNow() { if (onLeft != null) onLeft.run(); }

    // ---------- keeping the views in step ----------
    private void sync(boolean animate) {
        boolean candles = candles(), saturdayMeans = shabbat || NIGHT.contains(key);
        if (customDays && !saturdayMeans) days &= ~SATURDAY;
        if (once && (day == null || !ahead(day))) day = firstDay(); // a one-time reminder is always on a day it can still ring
        ZmanReminder w = working();
        long next = place == null ? -1 : ZmanReminderTimes.next(w, System.currentTimeMillis(), place, candleMinutes);
        String none = once ? "הרגע הזה כבר עבר או לא קיים ביום שנבחר" : "אין הפעלה קרובה: בימים שנבחרו הזמן הזה לא מגיע";
        set(summaryTitle, ZmanReminderText.summary(w), animate);
        set(summaryDays, ZmanReminderText.days(w), animate);
        summaryNext.setTextColor(next < 0 ? Widgets.ERROR : Colors.ACCENT);
        set(summaryNext, next < 0 ? none : "הקרובה: " + ZmanReminderText.when(next, place.getTimeZone().toZoneId()), animate);
        saveBtn.setEnabled(next >= 0); // a reminder that can never ring is not worth saving
        saveBtn.setAlpha(next >= 0 ? 1f : 0.4f);
        set(zmanValue, ZmanReminderText.zmanName(key), animate);
        zmanRow.setContentDescription("הזמן, " + zmanValue.getText() + ", לחצו כדי לבחור זמן אחר");
        picker.set(offset, animate);

        everyRow.setText(candles ? "כל ערב שבת וחג" : "כל יום", "");
        everyRow.select(!once && !customDays, animate);
        weekdaysRow.select(!once && !customDays && days == ZmanReminder.WEEKDAYS, animate);
        customRow.select(!once && customDays, animate);
        onceRow.select(once, animate);
        show(weekdaysRow, !candles, animate);
        show(customRow, !candles, animate);
        show(dayBox, !once && customDays && !candles, animate);
        for (int i = 0; i < 7; i++) dayChips[i].set((days >> i & 1) != 0, animate);
        showSaturday(saturdayMeans, animate);
        show(dateRow, once, animate);
        if (day != null) {
            set(dayValue, ZmanReminderText.dayWord(day), animate);
            dateRow.setContentDescription("יום, " + dayValue.getText() + ", לחצו כדי לבחור יום אחר");
        }

        show(shabbatCard, !once && !candles, animate);
        shabbatRow.set(shabbat, shabbat ? "התזכורת תופעל גם בשבת ובחגים"
                : "כבוי: התזכורת לא תופעל משקיעת יום שישי ועד צאת השבת, וגם לא בחגים. זמן שלפני השקיעה בערב שבת כן יופעל", animate);
    }

    private static void set(TextView t, String s, boolean animate) { if (animate) Motion.swap(t, s); else t.setText(s); }

    private static void show(View v, boolean on, boolean animate) {
        if (animate) Motion.reveal(v, on); else v.setVisibility(on ? VISIBLE : GONE);
    }

    /** The Saturday chip is only there when it can mean something. */
    private void showSaturday(boolean on, boolean animate) {
        FillChip sat = dayChips[6];
        if ((sat.getVisibility() == VISIBLE) == on) return;
        sat.setVisibility(on ? VISIBLE : GONE);
        if (on && animate && Motion.enabled(ctx)) {
            sat.setAlpha(0f);
            sat.animate().alpha(1f).setDuration(Motion.CONTROL).setInterpolator(Motion.FAST_OUT_SLOW_IN).start();
        }
    }

    // ---------- building ----------
    private TextView sectionHeading(String t) {
        TextView h = Widgets.text(ctx, 14, Colors.ACCENT, Widgets.bold());
        h.setText(t);
        Ui.heading(h);
        h.setPadding(Ui.dpi(ctx, 4), Ui.dpi(ctx, 8), Ui.dpi(ctx, 4), Ui.dpi(ctx, 8));
        return h;
    }

    private LinearLayout card() {
        LinearLayout l = Widgets.column(ctx);
        l.setBackground(Ui.round(ctx, Colors.CARD, 16));
        return l;
    }

    /** A row of a card: icon, label, the chosen value and a chevron; tapping it picks another. */
    private View valueRow(int icon, String label, TextView value, Runnable pick) {
        LinearLayout r = Widgets.row(ctx);
        r.setMinimumHeight(Ui.dpi(ctx, 64));
        r.setPadding(Ui.dpi(ctx, 16), 0, Ui.dpi(ctx, 16), 0);
        r.setClickable(true);
        r.setBackground(Ui.ripple(ctx, 0x00000000, 12));
        r.setOnClickListener(v -> pick.run());
        r.addView(Widgets.icon(ctx, icon, Colors.ACCENT, 24));
        TextView l = Widgets.text(ctx, 16, Colors.WHITE, Widgets.bold());
        l.setText(label);
        l.setPadding(0, 0, Ui.dpi(ctx, 12), 0);
        r.addView(l, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        r.addView(value);
        r.addView(Widgets.icon(ctx, R.drawable.ic_chev_left, Colors.DISABLED_TEXT, 28));
        return r;
    }
}
