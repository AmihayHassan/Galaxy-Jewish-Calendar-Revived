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
import android.widget.ScrollView;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.events.Agenda;
import com.galaxyjewishcalendar.revived.calendar.HolidayInfo;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.galaxyjewishcalendar.revived.events.Event;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * "סדר יום": the coming weeks as a list, one block per day that has a holiday or an event, from the day chosen in the calendar;
 * and a search field that finds events by their title. A full page, because it has a field to type in. Tapping a day (or a
 * found event) goes to that day in the calendar.
 */
public final class AgendaScreen extends LinearLayout {
    private final Context ctx;
    private final LinearLayout column;
    private final EditText search;
    private final ScrollView scroll;
    private Supplier<List<Event>> events = java.util.Collections::emptyList;
    private Consumer<LocalDate> onDay;
    private Runnable onBack;
    private LocalDate from;

    public AgendaScreen(Context c) {
        super(c);
        ctx = c;
        setOrientation(VERTICAL);
        setBackgroundColor(Colors.BG);
        setClickable(true); // touches never reach the calendar under the page

        TopBar bar = new TopBar(c, R.drawable.ic_chev_right, "חזרה", () -> { if (onBack != null) onBack.run(); }, true);
        bar.setTitle("סדר יום");
        addView(bar, TopBar.size(c));

        LinearLayout top = Widgets.column(c);
        top.setPadding(Ui.dpi(c, 12), Ui.dpi(c, 12), Ui.dpi(c, 12), Ui.dpi(c, 4));
        search = new EditText(c);
        search.setHint("חיפוש באירועים");
        search.setHintTextColor(0xFF8A93A3);
        search.setTextColor(Colors.WHITE);
        search.setTextSize(18);
        search.setSingleLine(true);
        search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        search.setPadding(Ui.dpi(c, 16), 0, Ui.dpi(c, 16), 0);
        search.setContentDescription("חיפוש באירועים");
        GradientDrawable g = Ui.round(c, Colors.CARD, 16);
        g.setStroke(Ui.dpi(c, 2), 0xFF6B7280);
        search.setBackground(g);
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int n) { }
            @Override public void afterTextChanged(Editable s) { build(); }
        });
        search.setOnEditorActionListener((v, action, e) -> { hideKeyboard(); return true; });
        top.addView(search, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)));
        addView(top);

        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        column = Widgets.column(c);
        column.setPadding(Ui.dpi(c, 12), Ui.dpi(c, 8), Ui.dpi(c, 12), Ui.dpi(c, 32));
        scroll.addView(column, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
    }

    public void setOnBack(Runnable r) { onBack = r; }

    /** What tapping a day or a found event does: go to that day. */
    public void setOnDay(Consumer<LocalDate> c) { onDay = c; }

    /** Where the events come from (read each time the list is built). */
    public void setEvents(Supplier<List<Event>> s) { events = s; }

    /** Open on the coming weeks from {@code day}, with an empty search. */
    public void show(LocalDate day) {
        from = day;
        search.setText("");
        build();
        scroll.scrollTo(0, 0);
    }

    public void hideKeyboard() {
        InputMethodManager im = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.clearFocus();
    }

    private void build() {
        if (from == null) return;
        column.removeAllViews();
        String q = search.getText().toString();
        if (!q.trim().isEmpty()) { found(q); return; }
        List<Agenda.Day> days = Agenda.coming(from, Agenda.DAYS, events.get());
        caption(days.isEmpty() ? "אין חגים ואירועים ב־" + Agenda.DAYS + " הימים הקרובים" : "חגים ואירועים ב־" + Agenda.DAYS + " הימים הקרובים");
        for (Agenda.Day d : days) column.addView(dayBlock(d));
    }

    private void found(String q) {
        List<Agenda.Hit> hits = Agenda.search(q, events.get(), com.galaxyjewishcalendar.revived.Today.date());
        caption(hits.isEmpty() ? "לא נמצאו אירועים" : hits.size() == 1 ? "נמצא אירוע אחד" : "נמצאו " + hits.size() + " אירועים");
        for (Agenda.Hit h : hits) {
            String when = h.date == null ? "" : (h.past ? "היה ב" : "") + MonthModel.dayName(h.date) + " · " + MonthModel.hebrewDayMonth(h.date) + " · " + MonthModel.gregorianFull(h.date);
            column.addView(block(h.event.title.isEmpty() ? "ללא כותרת" : h.event.title, when + (h.date == null ? "" : ", " + Event.hhmm(h.event.startMin)), null, h.date));
        }
    }

    private void caption(String s) {
        TextView t = Widgets.text(ctx, 14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
        t.setText(s);
        t.setPadding(Ui.dpi(ctx, 4), 0, Ui.dpi(ctx, 4), Ui.dpi(ctx, 6));
        t.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE); // the count is read out as the search changes
        column.addView(t);
    }

    private View dayBlock(Agenda.Day d) {
        StringBuilder lines = new StringBuilder();
        for (Event e : d.events) {
            if (lines.length() > 0) lines.append('\n');
            lines.append(Event.hhmm(e.startMin)).append("  ").append(e.title.isEmpty() ? "ללא כותרת" : e.title);
        }
        String head = MonthModel.dayName(d.date) + " · " + MonthModel.hebrewDayMonth(d.date);
        return block(head, MonthModel.gregorianFull(d.date), d.info, d.date, lines.toString());
    }

    private View block(String title, String sub, HolidayInfo info, LocalDate date) { return block(title, sub, info, date, ""); }

    /** One rounded block: a title, a grey line, holiday names in their colour, event lines; tapping it goes to {@code date}. */
    private View block(String title, String sub, HolidayInfo info, LocalDate date, String eventLines) {
        LinearLayout b = Widgets.column(ctx);
        b.setBackground(Ui.ripple(ctx, Colors.CARD, 16));
        b.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 12), Ui.dpi(ctx, 16), Ui.dpi(ctx, 14));
        b.setMinimumHeight(Ui.dpi(ctx, 56));
        StringBuilder said = new StringBuilder(title);
        TextView t = Widgets.text(ctx, 17, Colors.WHITE, Widgets.bold());
        t.setText(title);
        b.addView(t);
        if (!sub.isEmpty()) {
            TextView s = Widgets.text(ctx, 14, Colors.MUTED, Typeface.DEFAULT);
            s.setText(sub);
            b.addView(s);
            said.append(", ").append(sub);
        }
        if (info != null && !info.names.isEmpty()) {
            TextView n = Widgets.text(ctx, 15, Colors.kindTint(info.kind), Widgets.bold());
            n.setText(String.join(" · ", info.names));
            n.setPadding(0, Ui.dpi(ctx, 6), 0, 0);
            b.addView(n);
            said.append(". ").append(String.join(", ", info.names));
        }
        if (!eventLines.isEmpty()) {
            TextView ev = Widgets.text(ctx, 16, Colors.WHITE, Typeface.DEFAULT);
            ev.setText(eventLines);
            ev.setTextDirection(View.TEXT_DIRECTION_RTL);
            ev.setLineSpacing(0, 1.15f);
            ev.setPadding(0, Ui.dpi(ctx, 6), 0, 0);
            b.addView(ev);
            said.append(". ").append(eventLines.replace('\n', ','));
        }
        for (int i = 0; i < b.getChildCount(); i++) b.getChildAt(i).setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        b.setContentDescription(said.toString());
        if (date != null) {
            b.setClickable(true);
            b.setOnClickListener(v -> { hideKeyboard(); if (onDay != null) onDay.accept(date); });
        }
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dpi(ctx, 8);
        b.setLayoutParams(lp);
        b.setGravity(Gravity.START);
        return b;
    }
}
