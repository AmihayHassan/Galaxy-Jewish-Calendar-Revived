package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;
import com.galaxyjewishcalendar.revived.zmanim.ZmanReminderTimes;
import com.kosherjava.zmanim.util.GeoLocation;
import java.util.function.Consumer;

/** New / edit screen of one time-of-day reminder: which time, before or after and how many minutes, which days, Shabbat. */
public final class ZmanReminderForm extends LinearLayout {
    public interface Callbacks {
        void pickZman(String currentKey, Consumer<String> done);
        void save(ZmanReminder r);
        void delete(ZmanReminder r);
        /** The user asked to leave; the host asks about discarding when {@code dirty}, then calls {@link #leaveNow}. */
        void leave(boolean dirty);
    }

    private static final int[] QUICK = {5, 10, 15, 30, 60};
    private static final String[] DAY_LETTER = {"א׳", "ב׳", "ג׳", "ד׳", "ה׳", "ו׳", "ש׳"};
    private static final int CUSTOM = -1;

    private final Context ctx;
    private final TextView heading, deleteBtn;
    private final LinearLayout body;
    private Callbacks cb;
    private Runnable onLeft;
    private GeoLocation place;
    private ZmanReminder original;
    // the working copy
    private String key;
    private boolean after, shabbat, once;
    private long date; // the day a one-time reminder is for (epoch day), 0 = the next time the time comes
    private int minutes, days;
    private boolean customDays;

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
        body = Widgets.column(c);
        body.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 16), Ui.dpi(c, 16), Ui.dpi(c, 8));
        scroll.addView(body, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        LinearLayout foot = Widgets.column(c);
        foot.setBackgroundColor(Colors.BG);
        foot.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 12), Ui.dpi(c, 16), Ui.dpi(c, 20));
        TextView save = Widgets.primary(c, "שמירה", 56);
        save.setTextSize(17);
        save.setOnClickListener(v -> { if (cb != null) cb.save(working()); });
        foot.addView(save, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)));
        addView(foot, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    public void setCallbacks(Callbacks c) { cb = c; }

    public void setOnLeft(Runnable r) { onLeft = r; }

    /** Open for a new reminder ({@code r.id <= 0}, prefilled) or an existing one. */
    public void open(ZmanReminder r, GeoLocation place) {
        original = r;
        this.place = place;
        key = r.key; after = r.after; minutes = r.minutes; shabbat = r.shabbat; once = r.once; date = r.date;
        days = r.days;
        customDays = !once && days != ZmanReminder.EVERY_DAY && days != ZmanReminder.WEEKDAYS;
        heading.setText(r.id > 0 ? "עריכת תזכורת" : "תזכורת חדשה");
        deleteBtn.setVisibility(r.id > 0 ? VISIBLE : GONE);
        render();
    }

    public void setZman(String k) { key = k; render(); }

    private ZmanReminder working() { return original.with(key, after, minutes, effectiveDays(), shabbat, once, once ? date : 0); }

    /** In a hand-picked set Saturday only counts when Shabbat is allowed (its chip is hidden otherwise). "Every day" keeps Saturday: its evening, after Shabbat, still fires. */
    private int effectiveDays() { return customDays && !shabbat ? days & 0x3F : days; }

    public boolean dirty() {
        ZmanReminder w = working();
        if (original.id <= 0) return true;
        return !w.key.equals(original.key) || w.after != original.after || w.minutes != original.minutes || w.days != original.days || w.shabbat != original.shabbat || w.once != original.once || w.date != original.date;
    }

    public void requestLeave() { if (cb != null) cb.leave(dirty()); }

    public void leaveNow() { if (onLeft != null) onLeft.run(); }

    // ---------- drawing ----------
    private void render() {
        body.removeAllViews();
        ZmanReminder w = working();
        // summary
        LinearLayout sum = card();
        sum.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 16), Ui.dpi(ctx, 16), Ui.dpi(ctx, 16));
        TextView s = Widgets.text(ctx, 22, Colors.WHITE, Widgets.bold());
        s.setText(ZmanReminderText.summary(w));
        s.setLineSpacing(0, 1.1f);
        sum.addView(s);
        TextView d = Widgets.text(ctx, 15, Colors.MUTED, Typeface.DEFAULT);
        d.setText(ZmanReminderText.days(w));
        d.setPadding(0, Ui.dpi(ctx, 4), 0, 0);
        sum.addView(d);
        long next = place == null ? -1 : ZmanReminderTimes.next(w, System.currentTimeMillis(), place);
        TextView n = Widgets.text(ctx, 15, next < 0 ? Widgets.ERROR : Colors.ACCENT, Widgets.bold());
        n.setText(next < 0 ? "אין הפעלה קרובה: בימים שנבחרו הזמן הזה לא מגיע" : "הקרובה: " + ZmanReminderText.when(next, place.getTimeZone().toZoneId()));
        n.setPadding(0, Ui.dpi(ctx, 8), 0, 0);
        sum.addView(n);
        body.addView(sum);
        Widgets.gap(ctx, body, 16);

        // when
        heading("מתי");
        LinearLayout when = card();
        when.addView(zmanLine());
        when.addView(Widgets.divider(ctx));
        LinearLayout sideRow = Widgets.row(ctx);
        sideRow.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 12), Ui.dpi(ctx, 16), Ui.dpi(ctx, 12));
        Segmented side = new Segmented(ctx, new String[] {"לפני", "אחרי"}, 44);
        side.select(after ? 1 : 0, false);
        side.setOnPick(i -> { after = i == 1; render(); });
        sideRow.addView(side, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        when.addView(sideRow);
        when.addView(Widgets.divider(ctx));
        when.addView(stepper());
        body.addView(when);
        Widgets.gap(ctx, body, 8);

        // days
        heading("חזרה");
        LinearLayout daysCard = card();
        daysCard.setPadding(Ui.dpi(ctx, 8), Ui.dpi(ctx, 8), Ui.dpi(ctx, 8), Ui.dpi(ctx, 8));
        daysCard.addView(Widgets.optionRow(ctx, date > 0 ? "פעם אחת · " + ZmanReminderText.shortDay(java.time.LocalDate.ofEpochDay(date)) : "פעם אחת", date > 0 ? "רק ביום הזה, ואז התזכורת נמחקת" : "בפעם הבאה שהזמן מגיע, ואז התזכורת נמחקת", once, () -> { once = true; customDays = false; render(); }));
        daysCard.addView(Widgets.optionRow(ctx, "כל יום", "", !once && !customDays && days == ZmanReminder.EVERY_DAY, () -> { once = false; days = ZmanReminder.EVERY_DAY; customDays = false; render(); }));
        daysCard.addView(Widgets.optionRow(ctx, "ימים א׳–ה׳", "", !once && !customDays && days == ZmanReminder.WEEKDAYS, () -> { once = false; days = ZmanReminder.WEEKDAYS; customDays = false; render(); }));
        daysCard.addView(Widgets.optionRow(ctx, "בחירת ימים", "", !once && customDays, () -> { once = false; customDays = true; render(); }));
        if (!once && customDays) daysCard.addView(dayChips());
        body.addView(daysCard);
        Widgets.gap(ctx, body, 16);

        // Shabbat
        LinearLayout sh = card();
        sh.addView(Widgets.switchRow(ctx, "גם בשבת וחג", shabbat
                ? "התזכורת תופעל גם בשבת ובחגים"
                : "כבוי: התזכורת לא תופעל משקיעת יום שישי ועד צאת השבת, וגם לא בחגים. זמן שלפני השקיעה בערב שבת כן יופעל", shabbat, () -> { shabbat = !shabbat; render(); }));
        body.addView(sh);
    }

    private void heading(String t) {
        TextView h = Widgets.text(ctx, 14, Colors.ACCENT, Widgets.bold());
        h.setText(t);
        Ui.heading(h);
        h.setPadding(Ui.dpi(ctx, 4), Ui.dpi(ctx, 8), Ui.dpi(ctx, 4), Ui.dpi(ctx, 8));
        body.addView(h);
    }

    private LinearLayout card() {
        LinearLayout l = Widgets.column(ctx);
        l.setBackground(Ui.round(ctx, Colors.CARD, 20));
        return l;
    }

    private View zmanLine() {
        LinearLayout r = Widgets.row(ctx);
        r.setMinimumHeight(Ui.dpi(ctx, 64));
        r.setPadding(Ui.dpi(ctx, 16), 0, Ui.dpi(ctx, 16), 0);
        r.setClickable(true);
        r.setBackground(Ui.ripple(ctx, 0x00000000, 12));
        r.setOnClickListener(v -> { if (cb != null) cb.pickZman(key, this::setZman); });
        r.addView(Widgets.icon(ctx, R.drawable.ic_times, Colors.ACCENT, 24));
        TextView l = Widgets.text(ctx, 16, Colors.WHITE, Widgets.bold());
        l.setText("הזמן");
        l.setPadding(0, 0, Ui.dpi(ctx, 12), 0);
        r.addView(l, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        TextView v = Widgets.text(ctx, 16, Colors.ACCENT, Widgets.bold());
        v.setText(ZmanReminderText.zmanName(key));
        r.addView(v);
        ImageView chev = Widgets.icon(ctx, R.drawable.ic_chev_left, Colors.DISABLED_TEXT, 28);
        r.addView(chev);
        r.setContentDescription("הזמן, " + ZmanReminderText.zmanName(key) + ", לחצו כדי לבחור זמן אחר");
        return r;
    }

    /** Minutes: round minus and plus buttons around the number, with quick values under it. */
    private View stepper() {
        LinearLayout col = Widgets.column(ctx);
        col.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 12), Ui.dpi(ctx, 16), Ui.dpi(ctx, 14));
        LinearLayout row = Widgets.row(ctx);
        row.setGravity(Gravity.CENTER);
        row.addView(stepButton("−", "הפחתת דקה", -1));
        LinearLayout num = Widgets.column(ctx); // the number with its word under it, centred between the buttons
        num.setGravity(Gravity.CENTER);
        TextView n = Widgets.text(ctx, 28, Colors.WHITE, Widgets.bold());
        n.setText(String.valueOf(minutes));
        n.setGravity(Gravity.CENTER);
        TextView word = Widgets.text(ctx, 14, Colors.MUTED, Typeface.DEFAULT);
        word.setText("דקות");
        word.setGravity(Gravity.CENTER);
        num.addView(n, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        num.addView(word, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        num.setContentDescription(minutes + " דקות");
        row.addView(num, new LinearLayout.LayoutParams(Ui.dpi(ctx, 96), LayoutParams.WRAP_CONTENT));
        row.addView(stepButton("+", "הוספת דקה", 1));
        col.addView(row);
        Widgets.gap(ctx, col, 10);
        LinearLayout chips = Widgets.row(ctx);
        for (int m : QUICK) {
            TextView c = Widgets.text(ctx, 15, m == minutes ? Colors.ON_ACCENT : Colors.WHITE, Widgets.bold());
            c.setText(String.valueOf(m));
            c.setGravity(Gravity.CENTER);
            c.setBackground(m == minutes ? Ui.ripple(ctx, Colors.ACCENT, 22) : Widgets.ring(ctx, 0x00000000, Widgets.EDGE, 22));
            c.setClickable(true);
            c.setContentDescription(m + " דקות");
            c.setOnClickListener(v -> { minutes = m; render(); });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dpi(ctx, 44), 1);
            lp.setMargins(Ui.dpi(ctx, 3), 0, Ui.dpi(ctx, 3), 0);
            chips.addView(c, lp);
        }
        col.addView(chips);
        return col;
    }

    private View stepButton(String sign, String description, int delta) {
        TextView b = Widgets.text(ctx, 24, Colors.WHITE, Widgets.bold());
        b.setText(sign);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Widgets.ring(ctx, Colors.BAR, Widgets.EDGE, 24));
        b.setContentDescription(description);
        b.setClickable(true);
        b.setOnClickListener(v -> { minutes = Math.max(0, Math.min(ZmanReminder.MAX_MINUTES, minutes + delta)); render(); });
        b.setLayoutParams(new LinearLayout.LayoutParams(Ui.dpi(ctx, 48), Ui.dpi(ctx, 48)));
        return b;
    }

    /** One round button per weekday; Saturday's only exists when Shabbat is allowed. */
    private View dayChips() {
        LinearLayout row = Widgets.row(ctx);
        row.setPadding(Ui.dpi(ctx, 8), Ui.dpi(ctx, 12), Ui.dpi(ctx, 8), Ui.dpi(ctx, 16));
        for (int i = 0; i < (shabbat ? 7 : 6); i++) {
            final int bit = 1 << i;
            boolean on = (days & bit) != 0;
            TextView c = Widgets.text(ctx, 17, on ? Colors.ON_ACCENT : Colors.WHITE, Widgets.bold());
            c.setText(DAY_LETTER[i]);
            c.setGravity(Gravity.CENTER);
            c.setBackground(on ? Ui.ripple(ctx, Colors.ACCENT, 24) : Widgets.ring(ctx, 0x00000000, Widgets.EDGE, 24));
            c.setClickable(true);
            c.setContentDescription("יום " + DAY_LETTER[i]);
            c.setOnClickListener(v -> { days ^= bit; render(); });
            c.setAccessibilityDelegate(new View.AccessibilityDelegate() {
                @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                    super.onInitializeAccessibilityNodeInfo(host, info);
                    info.setCheckable(true);
                    info.setChecked(on);
                }
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dpi(ctx, 48), 1);
            lp.setMargins(Ui.dpi(ctx, 4), 0, Ui.dpi(ctx, 4), 0);
            row.addView(c, lp);
        }
        return row;
    }
}
