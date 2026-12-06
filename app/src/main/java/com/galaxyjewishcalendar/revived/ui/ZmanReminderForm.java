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
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import java.util.function.Consumer;

/**
 * New / edit screen of one time-of-day reminder: which time, before / at / after and how many minutes, which days, Shabbat. It is drawn
 * once; every change then updates the same views, so the control, the lines and the cards can all move.
 */
public final class ZmanReminderForm extends LinearLayout {
    public interface Callbacks {
        /** The times of {@code day} to choose from. */
        void pickZman(String currentKey, LocalDate day, Consumer<String> done);
        void pickDay(LocalDate current, Consumer<LocalDate> done);
        void save(ZmanReminder r, ZmanOffset offset);
        void delete(ZmanReminder r);
        /** The user asked to leave; the host asks about discarding when {@code dirty}, then calls {@link #leaveNow}. */
        void leave(boolean dirty);
    }

    // Saturday is always there: with Shabbat not allowed it means the evening after Shabbat ends
    private static final String[] DAY_LETTER = {"א", "ב", "ג", "ד", "ה", "ו", "ש"};

    private final Context ctx;
    private final TextView heading, deleteBtn, summaryTitle, summaryDays, summaryNext, zmanValue, dayValue;
    private final View zmanRow, dayRow;
    private final OffsetPicker picker;
    private final OptionRow onceRow, everyRow, weekdaysRow, customRow;
    private final LinearLayout dayBox;
    private final FillChip[] dayChips = new FillChip[7];
    private final SwitchRow shabbatRow;
    private final TextView saveBtn;
    private Callbacks cb;
    private Runnable onLeft;
    private GeoLocation place;
    private int candleMinutes;
    private ZmanReminder original;
    // the working copy
    private String key;
    private ZmanOffset offset;
    private boolean shabbat, once, customDays;
    private LocalDate day; // the day whose times are offered, and the day of a one-time reminder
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
        zmanRow = valueRow(R.drawable.ic_times, "הזמן", zmanValue, () -> { if (cb != null) cb.pickZman(key, day, this::setZman); });
        when.addView(zmanRow);
        when.addView(Widgets.divider(c));
        dayValue = Widgets.text(c, 16, Colors.ACCENT, Widgets.bold());
        dayRow = valueRow(R.drawable.ic_events, "יום", dayValue, () -> { if (cb != null) cb.pickDay(day, this::setDay); });
        when.addView(dayRow);
        when.addView(Widgets.divider(c));
        picker = new OffsetPicker(c);
        picker.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 12), Ui.dpi(c, 16), Ui.dpi(c, 14));
        picker.setOnChange(o -> { offset = o; sync(true); });
        when.addView(picker);
        body.addView(when);
        Widgets.gap(c, body, 8);

        // days
        body.addView(sectionHeading("חזרה"));
        LinearLayout daysCard = card();
        daysCard.setPadding(Ui.dpi(c, 8), Ui.dpi(c, 8), Ui.dpi(c, 8), Ui.dpi(c, 8));
        onceRow = new OptionRow(c, "פעם אחת", "", false, () -> { once = true; customDays = false; sync(true); });
        everyRow = new OptionRow(c, "כל יום", "", false, () -> pickDays(ZmanReminder.EVERY_DAY));
        weekdaysRow = new OptionRow(c, "ימים א׳–ה׳", "", false, () -> pickDays(ZmanReminder.WEEKDAYS));
        customRow = new OptionRow(c, "בחירת ימים", "", false, () -> { once = false; customDays = true; sync(true); });
        for (OptionRow r : new OptionRow[] {onceRow, everyRow, weekdaysRow, customRow}) daysCard.addView(r);
        dayBox = Widgets.row(c);
        dayBox.setPadding(Ui.dpi(c, 8), Ui.dpi(c, 12), Ui.dpi(c, 8), Ui.dpi(c, 16));
        for (int i = 0; i < 7; i++) {
            final int bit = 1 << i;
            dayChips[i] = new FillChip(c, DAY_LETTER[i], 17, 48, "יום " + DAY_LETTER[i]);
            dayChips[i].setOnClickListener(v -> { days ^= bit; sync(true); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dpi(c, 48), 1);
            lp.setMargins(Ui.dpi(c, 3), 0, Ui.dpi(c, 3), 0);
            dayBox.addView(dayChips[i], lp);
        }
        daysCard.addView(dayBox, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        body.addView(daysCard);
        Widgets.gap(c, body, 16);

        // Shabbat
        LinearLayout sh = card();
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
        day = r.dated() ? LocalDate.ofEpochDay(r.date) : Today.date();
        offset = start;
        customDays = !once && days != ZmanReminder.EVERY_DAY && days != ZmanReminder.WEEKDAYS;
        heading.setText(r.id > 0 ? "עריכת תזכורת" : "תזכורת חדשה");
        deleteBtn.setVisibility(r.id > 0 ? VISIBLE : GONE);
        sync(false);
    }

    public void setZman(String k) { key = k; sync(true); }

    public void setDay(LocalDate d) { day = d; sync(true); }

    private void pickDays(int mask) { once = false; days = mask; customDays = false; sync(true); }

    private ZmanReminder working() { return original.with(key, offset.ringAfter(), offset.ringMinutes(), days, shabbat, once, once ? day.toEpochDay() : 0); }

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
        ZmanReminder w = working();
        long next = place == null ? -1 : ZmanReminderTimes.next(w, System.currentTimeMillis(), place, candleMinutes);
        String none = once ? "הרגע הזה כבר עבר או לא קיים ביום שנבחר" : "אין הפעלה קרובה: בימים שנבחרו הזמן הזה לא מגיע";
        String nextText = next < 0 ? none : "הקרובה: " + ZmanReminderText.when(next, place.getTimeZone().toZoneId());
        set(summaryTitle, ZmanReminderText.summary(w), animate);
        set(summaryDays, ZmanReminderText.days(w), animate);
        summaryNext.setTextColor(next < 0 ? Widgets.ERROR : Colors.ACCENT);
        set(summaryNext, nextText, animate);
        saveBtn.setEnabled(!once || next >= 0); // a one-time reminder that can never ring is not worth saving
        saveBtn.setAlpha(saveBtn.isEnabled() ? 1f : 0.4f);
        set(zmanValue, ZmanReminderText.zmanName(key), animate);
        zmanRow.setContentDescription("הזמן, " + zmanValue.getText() + ", לחצו כדי לבחור זמן אחר");
        set(dayValue, ZmanReminderText.dayWord(day), animate);
        dayRow.setContentDescription("יום, " + dayValue.getText() + ", לחצו כדי לבחור יום אחר");
        onceRow.setText("פעם אחת", day.equals(Today.date()) ? "רק היום, ואז התזכורת נמחקת" : "רק ב" + ZmanReminderText.shortDay(day) + ", ואז התזכורת נמחקת");
        picker.set(offset, animate);

        onceRow.select(once, animate);
        everyRow.select(!once && !customDays && days == ZmanReminder.EVERY_DAY, animate);
        weekdaysRow.select(!once && !customDays && days == ZmanReminder.WEEKDAYS, animate);
        customRow.select(!once && customDays, animate);
        for (int i = 0; i < 7; i++) dayChips[i].set((days >> i & 1) != 0, animate);
        if (animate) Motion.reveal(dayBox, !once && customDays); else dayBox.setVisibility(!once && customDays ? VISIBLE : GONE);

        shabbatRow.set(shabbat, shabbat ? "התזכורת תופעל גם בשבת ובחגים"
                : "כבוי: התזכורת לא תופעל משקיעת יום שישי ועד צאת השבת, וגם לא בחגים. זמן שלפני השקיעה בערב שבת כן יופעל", animate);
    }

    private static void set(TextView t, String s, boolean animate) { if (animate) Motion.swap(t, s); else t.setText(s); }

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
        l.setBackground(Ui.round(ctx, Colors.CARD, 20));
        return l;
    }

    /** A row of the "when" card: icon, label, the chosen value and a chevron; tapping it picks another. */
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
