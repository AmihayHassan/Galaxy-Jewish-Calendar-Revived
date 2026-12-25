package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.events.Event;
import com.galaxyjewishcalendar.revived.events.EventStore;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** Events of one day in a bottom sheet: arrows to the previous/next day, the list (tap = edit, bin = delete with undo), new event. */
public final class DayEventsSheet {
    public interface Callbacks {
        void newEvent(LocalDate day);
        void edit(Event e, LocalDate day);
        void delete(Event e);
        void deleteAll(List<Event> events, LocalDate day);
        /** "שבת" or "חג" when the alert of {@code e} stays silent on {@code day}, else "". */
        String silence(Event e, LocalDate day);
    }

    private final Context ctx;
    private final Sheet sheet;
    private final EventStore store;
    private final Callbacks cb;
    private LocalDate day;
    private DayHeader head;
    private LinearLayout area, deleteAll;
    private View todayBtn;
    private boolean empty; // the list shows the "no events" picture
    private boolean drawn; // the card has been drawn once, so a change of the list can move

    public DayEventsSheet(Context c, Sheet sheet, EventStore store, Callbacks cb) {
        ctx = c;
        this.sheet = sheet;
        this.store = store;
        this.cb = cb;
    }

    public void show(LocalDate d) {
        day = d;
        empty = false; // build() draws the list afresh
        drawn = false;
        build();
        sheet.show();
    }

    /** The list again (an event was added, changed or deleted): the card stays and only the list changes in place, but only if the day list is what the sheet shows right now (not a menu or picker that came after it). */
    public void refresh() { if (sheet.isShowing(this)) fill(0); }

    /** Lays the card out once: the title bar, the day header, the list, the buttons. A day change afterwards only changes the list ({@link #fill}). */
    private void build() {
        int h0 = sheet.heightNow(); // the panel slides from this height to the new one
        LinearLayout b = sheet.body();
        todayBtn = Widgets.todayPill(ctx, 48, this::goToday);
        TopBar bar = TopBar.dayCard(ctx, sheet, "אירועי היום");
        bar.atEnd(todayBtn); // no buttons at the end here, so the pill takes the edge instead of floating in the middle of an empty bar
        sheet.headerBar(bar);
        sheet.showCloseButton();
        sheet.claim(this);
        sheet.setOnSwipe(this::step); // swipe the sheet for the next / previous day, like the arrows
        b.removeAllViews();

        head = new DayHeader(ctx, this::step);
        b.addView(head.view);
        Widgets.gap(ctx, b, 12);

        // the list area is never shorter than the "no events" picture, so a day with one event and a day with none are the same height
        area = Widgets.column(ctx);
        area.setMinimumHeight(Ui.dpi(ctx, 118));
        b.addView(area, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        Widgets.gap(ctx, b, 16);
        TextView add = Widgets.primary(ctx, "אירוע חדש", 52);
        add.setOnClickListener(v -> cb.newEvent(day));
        b.addView(add, Widgets.fill(ctx, 52));
        // the "delete all" button has its own box (with its gap above), so it can grow in and fold away
        deleteAll = Widgets.column(ctx);
        deleteAll.setPadding(0, Ui.dpi(ctx, 16), 0, 0);
        TextView all = Widgets.outline(ctx, "מחק את כל האירועים", Colors.DANGER, 48);
        all.setTextSize(Type.BODY);
        all.setOnClickListener(v -> { List<Event> now = store.on(day); if (now.size() > 1) cb.deleteAll(now, day); }); // it stays tappable while it folds away
        deleteAll.addView(all, Widgets.fill(ctx, 48));
        deleteAll.setVisibility(store.on(day).size() > 1 ? View.VISIBLE : View.GONE); // as fill() will want it, so opening the card does not animate it
        b.addView(deleteAll, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        fill(0);
        sheet.resizeFrom(h0);
    }

    /**
     * Writes {@link #day} into the card. {@code dir} 0: as it is (the first look, or an event changed), nothing slides; +1 / -1: the day
     * moved on / back, so the header changes where it stands and the old list slides away while the new one arrives, and the card glides
     * to the new height.
     */
    private void fill(int dir) {
        head.show(day, dir);
        DayHeader.syncToday(todayBtn, day, dir);
        List<Event> events = store.on(day);
        boolean was = empty;
        boolean same = was && events.isEmpty(); // two days without events: the same picture, so it stays put and only the header changes
        empty = events.isEmpty();
        if (same) return;
        if (dir == 0 && drawn && !was && !empty && foldDeleted(events)) { // an event of several deleted: its row folds away and the card follows
            Motion.reveal(deleteAll, events.size() > 1);
            return;
        }
        int slide = dir != 0 ? dir : drawn && was != empty ? (empty ? -1 : 1) : 0; // the last event deleted (or brought back) slides away (or in) like a day change does
        drawn = true;
        android.graphics.Bitmap before = slide != 0 ? Motion.snapshot(area) : null;
        Motion.glide(area, () -> list(events));
        if (before != null) Motion.crossSlide(area, before, slide);
        Motion.reveal(deleteAll, events.size() > 1);
    }

    /** If {@code events} are the rows shown with some taken out, folds those rows away (the others stay) and says so; otherwise false and nothing changes. */
    private boolean foldDeleted(List<Event> events) {
        java.util.Set<Long> keep = new java.util.HashSet<>();
        for (Event e : events) keep.add(e.id);
        List<View> gone = new ArrayList<>();
        int shown = 0;
        for (int i = 1; i < area.getChildCount(); i++) { // child 0 is the count
            View row = area.getChildAt(i);
            if (!(row.getTag() instanceof Long) || row.getVisibility() != View.VISIBLE) continue;
            shown++;
            if (!keep.contains((Long) row.getTag())) gone.add(row);
        }
        if (gone.isEmpty() || shown - gone.size() != events.size()) return false;
        for (View row : gone) Motion.reveal(row, false);
        Motion.swap((TextView) area.getChildAt(0), events.size() == 1 ? "אירוע אחד" : events.size() + " אירועים");
        return true;
    }

    private void list(List<Event> events) {
        area.removeAllViews();
        if (events.isEmpty()) {
            LinearLayout empty = Widgets.column(ctx);
            empty.setGravity(Gravity.CENTER_HORIZONTAL);
            empty.setPadding(0, Ui.dpi(ctx, 6), 0, Ui.dpi(ctx, 4));
            ImageView ic = new ImageView(ctx);
            ic.setImageResource(R.drawable.ic_calendar_big);
            ic.setColorFilter(Colors.ON_SURFACE_DIM); // the drawable is white: untinted it vanished on the light circle
            ic.setScaleType(ImageView.ScaleType.CENTER);
            ic.setBackground(Ui.round(ctx, Colors.SURFACE_CONTAINER_HIGH, 28));
            empty.addView(ic, new LinearLayout.LayoutParams(Ui.dpi(ctx, 56), Ui.dpi(ctx, 56)));
            Widgets.gap(ctx, empty, 8);
            TextView t = Widgets.text(ctx, Type.TITLE, Colors.ON_SURFACE, Widgets.bold());
            t.setText("אין אירועים ביום זה");
            t.setGravity(Gravity.CENTER);
            empty.addView(t);
            TextView s = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
            s.setText("אפשר להוסיף אירוע");
            s.setGravity(Gravity.CENTER);
            empty.addView(s);
            area.addView(empty, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        } else {
            TextView count = Widgets.text(ctx, Type.SMALL, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
            count.setText(events.size() == 1 ? "אירוע אחד" : events.size() + " אירועים");
            count.setPadding(Ui.dpi(ctx, 4), 0, 0, Ui.dpi(ctx, 8));
            area.addView(count);
            for (Event e : events) area.addView(eventRow(e));
        }
    }

    private void step(int d) { move(day.plusDays(d)); }

    private void goToday() { move(Today.date()); }

    private void move(LocalDate to) {
        int d = Integer.signum(to.compareTo(day));
        day = to;
        fill(d);
    }

    private View eventRow(Event e) {
        LinearLayout wrap = Widgets.row(ctx);
        wrap.setTag(e.id); // foldDeleted finds the row by it
        wrap.setPadding(0, 0, 0, Ui.dpi(ctx, 8));
        LinearLayout card = Widgets.row(ctx);
        card.setMinimumHeight(Ui.dpi(ctx, 68));
        card.setPadding(Ui.dpi(ctx, 14), Ui.dpi(ctx, 10), Ui.dpi(ctx, 14), Ui.dpi(ctx, 10));
        card.setBackground(Ui.ripple(ctx, Colors.SURFACE_CONTAINER_HIGH, 16));
        card.setClickable(true);
        String title = e.title.isEmpty() ? "ללא כותרת" : e.title;
        String rep = e.repeat == Event.Repeat.ONCE ? "" : repeatText(e);
        String rem = e.reminder == 0 ? "" : "תזכורת " + Event.REMINDER_LABEL[e.reminder];
        String quiet = cb.silence(e, day);
        if (!quiet.isEmpty()) quiet = "ללא התראה: " + quiet;
        card.setContentDescription(title + ", " + Event.hhmm(e.startMin) + " עד " + Event.hhmm(e.endMin) + (rep.isEmpty() ? "" : ", " + rep) + (rem.isEmpty() ? "" : ", " + rem) + (quiet.isEmpty() ? "" : ", " + quiet) + ". לחיצה לעריכה");
        card.setOnClickListener(v -> cb.edit(e, day));
        View bar = new View(ctx);
        bar.setBackground(Ui.round(ctx, Colors.PRIMARY, 2));
        card.addView(bar, new LinearLayout.LayoutParams(Ui.dpi(ctx, 4), LinearLayout.LayoutParams.MATCH_PARENT));
        LinearLayout times = Widgets.column(ctx);
        times.setGravity(Gravity.CENTER_HORIZONTAL);
        times.setMinimumWidth(Ui.dpi(ctx, 52));
        times.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        TextView st = Widgets.text(ctx, Type.HEADING, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
        st.setText(Event.hhmm(e.startMin));
        st.setFontFeatureSettings("tnum");
        TextView et = Widgets.text(ctx, Type.SMALL, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
        et.setText(Event.hhmm(e.endMin));
        et.setFontFeatureSettings("tnum");
        times.addView(st);
        times.addView(et);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tp.setMarginStart(Ui.dpi(ctx, 12));
        card.addView(times, tp);
        LinearLayout texts = Widgets.column(ctx);
        TextView tt = Widgets.text(ctx, Type.TITLE, Colors.ON_SURFACE, Widgets.bold());
        tt.setText(title);
        tt.setMaxLines(3);
        tt.setEllipsize(android.text.TextUtils.TruncateAt.END);
        texts.addView(tt);
        for (String line : new String[] {rep.isEmpty() ? rem : rem.isEmpty() ? rep : rep + " · " + rem, quiet}) { // the silence has its own line
            if (line.isEmpty()) continue;
            TextView mt = Widgets.text(ctx, Type.SMALL, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
            mt.setText(line);
            texts.addView(mt);
        }
        LinearLayout.LayoutParams xp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        xp.setMarginStart(Ui.dpi(ctx, 12));
        card.addView(texts, xp);
        wrap.addView(card, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        ImageView del = Widgets.symbol(ctx, R.drawable.ic_trash, Colors.DANGER, 56, 32);
        del.setBackground(Widgets.ring(ctx, Colors.SURFACE_CONTAINER_HIGH, Colors.OUTLINE, 16));
        del.setContentDescription("מחק את " + title);
        del.setClickable(true);
        del.setOnClickListener(v -> cb.delete(e));
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(Ui.dpi(ctx, 56), LinearLayout.LayoutParams.MATCH_PARENT);
        dp.setMarginStart(Ui.dpi(ctx, 8));
        wrap.addView(del, dp);
        return wrap;
    }

    private static String repeatText(Event e) {
        switch (e.repeat) {
            case DAILY: return "חוזר מדי יום";
            case DAYS: return "חוזר ב" + ZmanReminderText.dayList(e.days);
            case WEEKLY: return "חוזר מדי שבוע";
            case GREG_MONTHLY: return "חוזר מדי חודש (לוח לועזי)";
            case HEB_MONTHLY: return "חוזר מדי חודש (לוח עברי)";
            case GREG_YEARLY: return "חוזר מדי שנה (לוח לועזי)";
            default: return "חוזר מדי שנה (לוח עברי)";
        }
    }
}
