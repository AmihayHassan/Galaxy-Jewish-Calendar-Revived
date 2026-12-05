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
import com.galaxyjewishcalendar.revived.calendar.HolidayInfo;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.galaxyjewishcalendar.revived.events.Event;
import com.galaxyjewishcalendar.revived.events.EventStore;
import java.time.LocalDate;
import java.util.List;

/** Events of one day in a bottom sheet: arrows to the previous/next day, the list (tap = edit, bin = delete with undo), new event. */
public final class DayEventsSheet {
    public interface Callbacks {
        void newEvent(LocalDate day);
        void edit(Event e, LocalDate day);
        void delete(Event e);
        void deleteAll(List<Event> events, LocalDate day);
    }

    private final Context ctx;
    private final Sheet sheet;
    private final EventStore store;
    private final Callbacks cb;
    private LocalDate day;

    public DayEventsSheet(Context c, Sheet sheet, EventStore store, Callbacks cb) {
        ctx = c;
        this.sheet = sheet;
        this.store = store;
        this.cb = cb;
    }

    public void show(LocalDate d) {
        day = d;
        refresh();
        sheet.show();
    }

    /** Redraw, but only if the day list is what the sheet shows right now (not a menu or picker that came after it). */
    public void refreshIfOpen() { if (sheet.isShowing(this)) refresh(); }

    public void refresh() { refresh(0); }

    /** {@code dir} +1 / -1: the day moved forward / back, so the old list slides away that way while the new one arrives from the other side. */
    private void refresh(int dir) {
        int h0 = sheet.heightNow(); // the panel slides from this height to the new one
        LinearLayout b = sheet.body();
        sheet.showCloseButton();
        android.graphics.Bitmap before = dir != 0 && sheet.isShowing() ? Motion.snapshot(b) : null;
        sheet.claim(this);
        sheet.setOnSwipe(d -> { day = day.plusDays(d); refresh(d); }); // swipe the sheet for the next / previous day, like the arrows
        b.removeAllViews();
        List<Event> events = store.on(day);
        HolidayInfo info = HolidayInfo.of(day.getYear(), day.getMonthValue(), day.getDayOfMonth());

        LinearLayout head = Widgets.row(ctx);
        head.addView(arrow(R.drawable.ic_chev_right, "היום הקודם", -1));
        LinearLayout mid = Widgets.column(ctx);
        mid.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView line = Widgets.text(ctx, 19, Colors.WHITE, Typeface.DEFAULT_BOLD);
        line.setText(MonthModel.dayName(day) + " · " + MonthModel.hebrewFull(day));
        line.setGravity(Gravity.CENTER);
        Ui.heading(line);
        line.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        mid.addView(line);
        TextView greg = Widgets.text(ctx, 14, Colors.MUTED, Typeface.DEFAULT);
        greg.setText(MonthModel.gregorianFull(day));
        greg.setGravity(Gravity.CENTER);
        mid.addView(greg);
        if (!info.names.isEmpty()) {
            TextView names = Widgets.text(ctx, 14, Colors.kindTint(info.kind), Widgets.bold());
            names.setText(String.join(" · ", info.names));
            names.setGravity(Gravity.CENTER);
            mid.addView(names);
        }
        head.addView(mid, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        head.addView(arrow(R.drawable.ic_chev_left, "היום הבא", 1));
        b.addView(head);
        Widgets.gap(ctx, b, 12);

        // the list area is never shorter than the "no events" picture, so a day with one event and a day with none are the same height
        LinearLayout area = Widgets.column(ctx);
        area.setMinimumHeight(Ui.dpi(ctx, 118));
        if (events.isEmpty()) {
            LinearLayout empty = Widgets.column(ctx);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(0, Ui.dpi(ctx, 6), 0, Ui.dpi(ctx, 4));
            ImageView ic = new ImageView(ctx);
            ic.setImageResource(R.drawable.ic_calendar_big);
            ic.setScaleType(ImageView.ScaleType.CENTER);
            ic.setBackground(Ui.round(ctx, Colors.BAR, 28));
            empty.addView(ic, new LinearLayout.LayoutParams(Ui.dpi(ctx, 56), Ui.dpi(ctx, 56)));
            Widgets.gap(ctx, empty, 8);
            TextView t = Widgets.text(ctx, 17, Colors.WHITE, Widgets.bold());
            t.setText("אין אירועים ביום זה");
            empty.addView(t);
            TextView s = Widgets.text(ctx, 14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
            s.setText("אפשר להוסיף אירוע");
            empty.addView(s);
            area.addView(empty, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        } else {
            TextView count = Widgets.text(ctx, 13, Colors.DISABLED_TEXT, Typeface.DEFAULT);
            count.setText(events.size() == 1 ? "אירוע אחד" : events.size() + " אירועים");
            count.setPadding(Ui.dpi(ctx, 4), 0, 0, Ui.dpi(ctx, 8));
            area.addView(count);
            for (Event e : events) area.addView(eventRow(e));
        }
        b.addView(area, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        Widgets.gap(ctx, b, 16);
        TextView add = Widgets.primary(ctx, "אירוע חדש", 52);
        add.setOnClickListener(v -> cb.newEvent(day));
        b.addView(add, Widgets.fill(ctx, 52));
        if (events.size() > 1) {
            Widgets.gap(ctx, b, 16);
            TextView all = Widgets.outline(ctx, "מחק את כל האירועים", Widgets.DANGER, 48);
            all.setTextSize(15);
            all.setOnClickListener(v -> cb.deleteAll(events, day));
            b.addView(all, Widgets.fill(ctx, 48));
        }
        sheet.resizeFrom(h0);
        if (before != null) {
            float shift = Ui.dp(ctx, Motion.CARD_SHIFT_DP) * dir;
            Motion.ghost(b, before, shift, f -> {
                for (int i = 0; i < b.getChildCount(); i++) { b.getChildAt(i).setAlpha(f); b.getChildAt(i).setTranslationX(-shift * (1 - f)); }
            });
        }
    }

    private View arrow(int res, String description, int step) {
        ImageView v = Widgets.icon(ctx, res, Colors.WHITE, 48);
        v.setContentDescription(description);
        v.setBackground(Ui.ripple(ctx, 0x00000000, 24));
        v.setClickable(true);
        v.setOnClickListener(x -> { day = day.plusDays(step); refresh(step); });
        return v;
    }

    private View eventRow(Event e) {
        LinearLayout wrap = Widgets.row(ctx);
        wrap.setPadding(0, 0, 0, Ui.dpi(ctx, 8));
        LinearLayout card = Widgets.row(ctx);
        card.setMinimumHeight(Ui.dpi(ctx, 68));
        card.setPadding(Ui.dpi(ctx, 14), Ui.dpi(ctx, 10), Ui.dpi(ctx, 14), Ui.dpi(ctx, 10));
        card.setBackground(Ui.ripple(ctx, Colors.BAR, 16));
        card.setClickable(true);
        String title = e.title.isEmpty() ? "ללא כותרת" : e.title;
        String rep = e.repeat == Event.Repeat.ONCE ? "" : repeatText(e.repeat);
        String rem = e.reminder == 0 ? "" : "תזכורת " + Event.REMINDER_LABEL[e.reminder];
        card.setContentDescription(title + ", " + Event.hhmm(e.startMin) + " עד " + Event.hhmm(e.endMin) + (rep.isEmpty() ? "" : ", " + rep) + (rem.isEmpty() ? "" : ", " + rem) + ". לחיצה לעריכה");
        card.setOnClickListener(v -> cb.edit(e, day));
        View bar = new View(ctx);
        bar.setBackground(Ui.round(ctx, 0xFF8DBBF5, 2));
        card.addView(bar, new LinearLayout.LayoutParams(Ui.dpi(ctx, 4), LinearLayout.LayoutParams.MATCH_PARENT));
        LinearLayout times = Widgets.column(ctx);
        times.setGravity(Gravity.CENTER_HORIZONTAL);
        times.setMinimumWidth(Ui.dpi(ctx, 52));
        times.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        TextView st = Widgets.text(ctx, 18, Colors.WHITE, Typeface.DEFAULT_BOLD);
        st.setText(Event.hhmm(e.startMin));
        st.setFontFeatureSettings("tnum");
        TextView et = Widgets.text(ctx, 13, Colors.DISABLED_TEXT, Typeface.DEFAULT);
        et.setText(Event.hhmm(e.endMin));
        et.setFontFeatureSettings("tnum");
        times.addView(st);
        times.addView(et);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tp.setMarginStart(Ui.dpi(ctx, 12));
        card.addView(times, tp);
        LinearLayout texts = Widgets.column(ctx);
        TextView tt = Widgets.text(ctx, 16, Colors.WHITE, Widgets.bold());
        tt.setText(title);
        tt.setMaxLines(3);
        tt.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(tt);
        String meta = rep.isEmpty() ? rem : rem.isEmpty() ? rep : rep + " · " + rem;
        if (!meta.isEmpty()) {
            TextView mt = Widgets.text(ctx, 13, Colors.DISABLED_TEXT, Typeface.DEFAULT);
            mt.setText(meta);
            texts.addView(mt);
        }
        LinearLayout.LayoutParams xp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        xp.setMarginStart(Ui.dpi(ctx, 12));
        card.addView(texts, xp);
        wrap.addView(card, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        ImageView del = Widgets.icon(ctx, R.drawable.ic_trash, Widgets.DANGER, 56);
        del.setBackground(Widgets.ring(ctx, Colors.BAR, 0xFF3D424D, 16));
        del.setContentDescription("מחק את " + title);
        del.setClickable(true);
        del.setOnClickListener(v -> cb.delete(e));
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(Ui.dpi(ctx, 56), LinearLayout.LayoutParams.MATCH_PARENT);
        dp.setMarginStart(Ui.dpi(ctx, 8));
        wrap.addView(del, dp);
        return wrap;
    }

    private static String repeatText(Event.Repeat r) {
        switch (r) {
            case DAILY: return "חוזר מדי יום";
            case WEEKLY: return "חוזר מדי שבוע";
            case GREG_MONTHLY: return "חוזר מדי חודש (לוח לועזי)";
            case HEB_MONTHLY: return "חוזר מדי חודש (לוח עברי)";
            case GREG_YEARLY: return "חוזר מדי שנה (לוח לועזי)";
            default: return "חוזר מדי שנה (לוח עברי)";
        }
    }
}
