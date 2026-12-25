package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.galaxyjewishcalendar.revived.calendar.Omer;
import com.galaxyjewishcalendar.revived.events.RingWarning;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;
import com.galaxyjewishcalendar.revived.zmanim.RestTimes;
import com.galaxyjewishcalendar.revived.zmanim.ZmanReminderTimes;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;

/**
 * The Omer card: one day's count, its weeks and week strip, and the two reminders to count. Lives in the times card's {@link Sheet}: in place of the
 * times (with a way back), or on its own (from the home card's wheat and from a reminder's notification).
 */
public final class OmerScreen {
    /** What the card needs of the reminders. */
    public interface Reminders {
        ZmanReminder omer(long id);
        void open(ZmanReminder r);
        void toggle(ZmanReminder r, boolean on);
        /** "Already counted" for the count of this epoch day; 0 takes it back. */
        void counted(long day);
        /** Why the Omer reminders may not ring on time, or null. */
        RingWarning omerWarning();
        void fix(RingWarning w);
    }

    private final Context ctx;
    private final Sheet sheet;
    private Reminders reminders;
    private LocalDate day;
    private GeoLocation where;
    private int candleMinutes;
    private Runnable back; // to the times of day; null when the card was opened on its own
    private final java.util.Map<Long, TextView> shown = new java.util.HashMap<>(); // each reminder's state line as last drawn, so a change eases
    private CountedRow countedShown; // the "already counted" line as last drawn, to move on from
    private Boolean countedMark; // the frame on the wheat as last drawn (null: not yet)

    public OmerScreen(Context c, Sheet sheet) {
        ctx = c;
        this.sheet = sheet;
    }

    public void setReminders(Reminders r) { reminders = r; }

    /** {@code back}: how to return to the times of day, or null. */
    public void show(LocalDate day, GeoLocation where, int candleMinutes, Runnable back) {
        this.day = day;
        this.where = where;
        this.candleMinutes = candleMinutes;
        this.back = back;
        shown.clear();
        countedShown = null;
        countedMark = null;
        TextView title = build();
        sheet.scrollBodyTo(0);
        sheet.show();
        title.postDelayed(() -> title.performAccessibilityAction(AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null), Motion.duration(ctx, Motion.SHEET_OPEN)); // once it has arrived
    }

    /** A reminder changed (or the notification permission did): drawn again, in place. */
    public void refresh() { if (sheet.isShowing(this)) build(); }

    /** The back key: true when it returned to the times of day. */
    public boolean back() {
        if (!sheet.isShowing(this) || back == null) return false;
        back.run();
        return true;
    }

    /** The wheat on its square: the picture of the Omer in a row. */
    static ImageView wheat(Context c) {
        ImageView wheat = new ImageView(c);
        wheat.setImageResource(R.drawable.ic_wheat);
        wheat.setColorFilter(Colors.OMER);
        wheat.setScaleType(ImageView.ScaleType.CENTER);
        wheat.setBackground(Ui.round(c, Colors.PRIMARY_CONTAINER, 10)); // as the place card's pin
        wheat.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        wheat.setLayoutParams(new LinearLayout.LayoutParams(Ui.dpi(c, 40), Ui.dpi(c, 40)));
        return wheat;
    }

    /** It grows in and settles back, to be noticed (the owner's one bounce; the rest of the app moves without overshoot). */
    private static void pop(View v) {
        v.setScaleX(0.6f);
        v.setScaleY(0.6f);
        v.animate().scaleX(1).scaleY(1).setDuration(Motion.POP).setInterpolator(new OvershootInterpolator(3.5f)).start();
    }

    private TextView build() {
        LinearLayout body = sheet.body();
        body.removeAllViews();
        TopBar bar;
        if (back == null) bar = TopBar.dayCard(ctx, sheet, "ספירת העומר");
        else { // back at the start, where the way in came from; close at the end
            bar = new TopBar(ctx, R.drawable.ic_back, "חזרה לזמני היום", back, false);
            bar.setTitle("ספירת העומר");
            bar.setLayoutParams(TopBar.cardSize(ctx));
            ImageView x = Widgets.symbol(ctx, R.drawable.ic_close, Colors.ON_SURFACE, 48, 32);
            x.setBackground(Ui.ripple(ctx, 0x00000000, 24));
            x.setClickable(true);
            x.setContentDescription("סגירה");
            x.setOnClickListener(v -> sheet.dismiss());
            bar.addView(x, new LinearLayout.LayoutParams(Ui.dpi(ctx, 48), Ui.dpi(ctx, 48)));
        }
        sheet.headerBar(bar);
        sheet.showCloseButton();

        int n = Omer.day(day);
        LocalDate now = Today.date(), hebrewNow = RestTimes.hebrewDay(Today.millis(), now, where);
        boolean current = day.equals(hebrewNow); // only this day's count is said as "היום …", by night too
        if (ctx.getResources().getConfiguration().fontScale < 1.5f) { // no room for it at a big font
            boolean counted = current && reminders != null && reminders.omer(ZmanReminder.OMER_MORNING).date == day.toEpochDay(); // said "already counted"
            ImageView wheat = wheat(ctx);
            GoldFrame box = new GoldFrame(ctx, wheat); // room for the frame, counted or not, so nothing moves
            box.set(counted, countedMark != null && countedMark != counted);
            if (counted) {
                wheat.setContentDescription("ספרתי");
                wheat.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
                if (Boolean.FALSE.equals(countedMark) && Motion.enabled(ctx)) pop(box); // marked just now, on screen
            }
            countedMark = counted;
            LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(Ui.dpi(ctx, GoldFrame.SIZE), Ui.dpi(ctx, GoldFrame.SIZE));
            wp.gravity = Gravity.CENTER_HORIZONTAL;
            wp.topMargin = Ui.dpi(ctx, -8); // the frame's spare room (for the glow and the stars) overlaps its neighbors
            wp.bottomMargin = Ui.dpi(ctx, -12);
            body.addView(box, wp);
        }
        String date = MonthModel.hebrewFull(day);
        centered(body, !current ? MonthModel.dayName(day) + " · " + date : day.equals(now) ? date : "ליל " + date, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT, 0);
        LinearLayout said = Widgets.column(ctx); // the sentence of the count: TalkBack reads it in one go
        body.addView(said);
        if (n > 0 && current) centered(said, "היום", Type.TITLE, Colors.ON_SURFACE, Widgets.bold(), 8);
        centered(said, n > 0 ? Omer.titleWords(n) : "הספירה מתחילה בליל ט״ז בניסן", n > 0 ? Type.XLARGE : Type.TITLE, Colors.ON_SURFACE, Widgets.bold(), n > 0 && current ? 0 : 8);
        if (n > 0 && !Omer.weeks(n).isEmpty()) centered(said, Omer.weeks(n), Type.TITLE, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT, 4);
        if (n > 0 && current) {
            said.setFocusable(true);
            said.setContentDescription(Omer.spoken(n));
        }
        if (n > 0) {
            OmerStrip strip = new OmerStrip(ctx);
            strip.set(n);
            LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            sp.gravity = Gravity.CENTER_HORIZONTAL;
            sp.topMargin = Ui.dpi(ctx, 16);
            body.addView(strip, sp);
        }
        View line = new View(ctx);
        line.setBackgroundColor(Colors.EDGE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dpi(ctx, 1));
        lp.setMargins(0, Ui.dpi(ctx, 24), 0, Ui.dpi(ctx, 16));
        body.addView(line, lp);
        if (reminders != null) {
            RingWarning w = reminders.omerWarning();
            if (w != null) body.addView(ReminderViews.banner(ctx, w, () -> reminders.fix(w)));
            row(body, ZmanReminder.OMER_EVENING);
            row(body, ZmanReminder.OMER_MORNING);
            if (current && n > 0) alreadyCounted(body);
        }
        sheet.claim(this);
        return (TextView) bar.title();
    }

    private void row(LinearLayout body, long id) {
        ZmanReminder r = reminders.omer(id);
        boolean quiet = id == ZmanReminder.OMER_MORNING && r.date == day.toEpochDay() && morningStillToRing(r); // marked: not this time
        View row = ReminderViews.row(ctx, r, ZmanReminderText.omerName(r), quiet ? ReminderViews.QUIET : ZmanReminderText.summary(r), where, candleMinutes, shown, Colors.SURFACE_CONTAINER_HIGH, null,
                () -> reminders.open(r), () -> reminders.toggle(r, !r.on));
        body.addView(row);
        Widgets.gap(ctx, body, 12);
    }

    private boolean morningStillToRing(ZmanReminder morning) {
        return ZmanReminderTimes.ringsOn(morning.withSkip(0), day, Today.millis(), where, candleMinutes);
    }

    /** Under the reminders, on today's count: mark it as counted (the morning reminder then skips it), or take that back. */
    private void alreadyCounted(LinearLayout body) {
        CountedRow before = countedShown;
        countedShown = null;
        ZmanReminder morning = reminders.omer(ZmanReminder.OMER_MORNING);
        boolean rings = morningStillToRing(morning);
        boolean counted = morning.date == day.toEpochDay();
        CountedRow now = new CountedRow(ctx, counted, () -> {
            reminders.counted(counted ? 0 : day.toEpochDay());
            sheet.announceForAccessibility(counted ? rings ? "תזכורת ההשלמה תצלצל כרגיל" : "הסימון בוטל"
                    : rings ? com.galaxyjewishcalendar.revived.events.ReminderReceiver.SILENCED : com.galaxyjewishcalendar.revived.events.ReminderReceiver.MARKED);
        });
        body.addView(now);
        Widgets.gap(ctx, body, 12);
        countedShown = now;
        if (before != null && before.counted != counted && Motion.enabled(ctx)) now.morph(before);
    }

    private void centered(LinearLayout body, String text, float size, int color, Typeface face, int top) {
        TextView t = Widgets.text(ctx, size, color, face);
        t.setText(text);
        t.setGravity(Gravity.CENTER_HORIZONTAL);
        t.setPadding(0, Ui.dpi(ctx, top), 0, 0);
        body.addView(t);
    }
}
