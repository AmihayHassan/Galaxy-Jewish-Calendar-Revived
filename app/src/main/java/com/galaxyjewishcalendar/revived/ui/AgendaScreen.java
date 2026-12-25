package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.text.SpannableString;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.galaxyjewishcalendar.revived.events.Agenda;
import com.galaxyjewishcalendar.revived.events.Event;
import java.time.LocalDate;
import java.util.List;
import java.util.function.BiConsumer;

/**
 * "סדר יום וחיפוש": the coming days that have a holiday or an event, and a search of events, holidays and weekly portions. A full
 * page, because it has a field to type in. Tapping a day goes to it in the calendar.
 */
public final class AgendaScreen extends LinearLayout {
    private static final String[] SCOPES = {"הכול", "אירועים", "חגים", "פרשיות"}; // in the order of Agenda.Scope
    private static final String[] NOT_IN = {"", "לא נמצא באירועים", "לא נמצא בחגים", "לא נמצא בפרשיות"};

    private final Context ctx;
    private final LinearLayout column;
    private final EditText search;
    private final ImageView clear;
    private final Segmented scopes;
    private final TextView caption; // one view, so TalkBack reads its new text as the search changes
    private final TextView more;
    private final ScrollView scroll;
    private Runnable onBack;
    private BiConsumer<LocalDate, Boolean> onDay;
    private Agenda agenda; // null while the page was never opened
    private LocalDate day; // the day the list was built on
    private boolean hebrew;
    private final YearStrip years;
    private String hebYear, gregYear; // of the row last added
    private boolean past; // the "עברו" title is written
    private int shown; // the dates on the page

    public AgendaScreen(Context c) {
        super(c);
        ctx = c;
        setOrientation(VERTICAL);
        setBackgroundColor(Colors.SURFACE);
        setClickable(true); // touches never reach the calendar under the page
        setFocusableInTouchMode(true); // the field does not take the focus (and the keyboard) on its own

        LinearLayout head = Widgets.column(c);
        head.setBackgroundColor(Colors.BAR);
        TopBar bar = new TopBar(c, R.drawable.ic_back, "חזרה", () -> { if (onBack != null) onBack.run(); }, true);
        bar.setTitle("סדר יום וחיפוש");
        head.addView(bar, TopBar.size(c));
        LinearLayout tools = Widgets.column(c);
        tools.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 8), Ui.dpi(c, 16), Ui.dpi(c, 16));

        LinearLayout box = Widgets.row(c);
        box.setPadding(Ui.dpi(c, 4), 0, Ui.dpi(c, 16), 0); // right = start: the magnifier's side; the clear button brings its own room
        box.addView(Widgets.symbol(c, R.drawable.ic_search, Colors.ON_SURFACE_DIM, 24, 24));
        search = new EditText(c);
        search.setHint("חיפוש חג, פרשה או אירוע");
        search.setHintTextColor(Colors.ON_SURFACE_DIM);
        search.setTextColor(Colors.ON_SURFACE);
        search.setTextSize(Type.TITLE);
        search.setSingleLine(true);
        search.setBackground(null);
        search.setTextDirection(View.TEXT_DIRECTION_RTL);
        search.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        search.setPadding(Ui.dpi(c, 12), 0, Ui.dpi(c, 12), 0);
        box.addView(search, new LayoutParams(0, LayoutParams.MATCH_PARENT, 1));
        clear = Widgets.symbol(c, R.drawable.ic_close, Colors.ON_SURFACE_DIM, 48, 24);
        clear.setContentDescription("ניקוי החיפוש");
        clear.setBackground(Ui.ripple(c, 0x00000000, 24));
        clear.setVisibility(INVISIBLE);
        clear.setOnClickListener(v -> search.setText(""));
        box.addView(clear);
        boxEdge(box, false);
        search.setOnFocusChangeListener((v, has) -> boxEdge(box, has));
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int n) { }
            @Override public void onTextChanged(CharSequence s, int a, int b, int n) { }
            @Override public void afterTextChanged(Editable s) {
                clear.setVisibility(s.length() > 0 ? VISIBLE : INVISIBLE);
                build();
            }
        });
        search.setOnEditorActionListener((v, action, e) -> { hideKeyboard(); return true; });
        tools.addView(box, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)));

        scopes = new Segmented(c, SCOPES, 48);
        scopes.setOnPick(i -> {
            scopes.select(i, true);
            build();
            fade();
        });
        LayoutParams sp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        sp.topMargin = Ui.dpi(c, 12);
        tools.addView(scopes, sp);
        head.addView(tools);
        addView(head);

        caption = Widgets.text(c, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        caption.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        addView(caption);

        years = new YearStrip(c, Type.BODY, 24, 32, 16); // over the dates of the rows: the page's margin and the row's
        addView(years);

        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout body = Widgets.column(c);
        body.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 4), Ui.dpi(c, 16), Ui.dpi(c, 32));
        scroll.addView(body, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        column = Widgets.column(c);
        body.addView(column, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        scroll.setOnScrollChangeListener((v, x, y, ox, oy) -> years.show(column, y));
        column.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or, ob) -> post(() -> years.show(column, scroll.getScrollY()))); // rows added or rebuilt under a scrolled page
        more = Widgets.outline(c, "להציג עוד", Colors.ON_SURFACE, 52); // the words of the lists of next times
        more.setOnClickListener(v -> showMore());
        LayoutParams mp = new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 52));
        mp.topMargin = Ui.dpi(c, 12);
        body.addView(more, mp);
    }

    /** The list of a newly chosen scope comes in softly. */
    private void fade() {
        if (!Motion.enabled(ctx)) return;
        column.setAlpha(0f);
        column.animate().alpha(1f).setDuration(Motion.CONTROL).start();
    }

    private void boxEdge(View box, boolean focused) {
        GradientDrawable g = Ui.round(ctx, Colors.SURFACE_CONTAINER, 16);
        g.setStroke(Ui.dpi(ctx, focused ? 2 : 1), focused ? Colors.PRIMARY : Colors.OUTLINE);
        box.setBackground(g);
    }

    public void setOnBack(Runnable r) { onBack = r; }

    /** What tapping a day does: its date, and whether it has events (then their card opens too). */
    public void setOnDay(BiConsumer<LocalDate, Boolean> c) { onDay = c; }

    /** Opens on everything coming, with an empty search; {@code hebrewMode} is the calendar the home screen shows. */
    public void show(List<Event> events, boolean hebrewMode) {
        agenda = null; // no list is built for the old one while the field is emptied
        search.setText("");
        scopes.select(0, false);
        day = Today.date();
        agenda = new Agenda(day, events);
        hebrew = hebrewMode;
        build();
    }

    /** Back in the app on a later day: the list moves on, the search stays. */
    public void refresh(List<Event> events) {
        if (agenda == null || Today.date().equals(day)) return;
        day = Today.date();
        agenda = new Agenda(day, events);
        build();
    }

    /** Back from a day looked at: the same search, as far down, with the events as they are now. */
    public void reload(List<Event> events) {
        int y = scroll.getScrollY();
        day = Today.date();
        agenda = new Agenda(day, events);
        build(Math.max(shown, Agenda.PAGE));
        scroll.scrollTo(0, y);
    }

    public void hideKeyboard() {
        InputMethodManager im = (InputMethodManager) ctx.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (im != null) im.hideSoftInputFromWindow(search.getWindowToken(), 0);
        search.clearFocus();
    }

    private Agenda.Scope scope() { return Agenda.Scope.values()[scopes.selected()]; }

    private void build() { build(Agenda.PAGE); }

    private void build(int dates) {
        if (agenda == null) return;
        column.removeAllViews();
        scroll.scrollTo(0, 0);
        past = false;
        shown = 0;
        String q = search.getText().toString();
        List<Agenda.Row> rows = agenda.list(q, scope(), dates);
        more.setVisibility(agenda.more() ? VISIBLE : GONE);
        boolean searching = Agenda.isSearch(q);
        boolean none = rows.isEmpty();
        years.setVisibility(none ? GONE : VISIBLE);
        column.setBackground(none ? null : Ui.round(ctx, Colors.SURFACE_CONTAINER, 16));
        column.setPadding(0, none ? 0 : Ui.dpi(ctx, 4), 0, none ? 0 : Ui.dpi(ctx, 4));
        if (none) { nothing(q, scope(), searching); return; }
        int found = 0;
        for (Agenda.Row r : rows) found += r.count();
        say(!searching ? "" : agenda.cut() ? "מוצגים רק " + Agenda.MAX_EVENTS + " האירועים הראשונים"
                : found == 1 ? "נמצאה תוצאה אחת" : "נמצאו " + found + " תוצאות", false);
        add(rows);
    }

    /** Ten more dates under the ones there, which stay where they are. */
    private void showMore() {
        List<Agenda.Row> rows = agenda.list("", scope(), shown + Agenda.PAGE);
        Motion.glide(column, () -> {
            add(rows.subList(shown, rows.size()));
            more.setVisibility(agenda.more() ? VISIBLE : GONE);
        });
    }

    private void add(List<Agenda.Row> rows) {
        for (Agenda.Row r : rows) {
            String hy = MonthModel.hebrewYear(r.date), gy = String.valueOf(r.date.getYear());
            boolean first = column.getChildCount() == 0;
            boolean turn = r.past && !past; // only a search has past rows, and it is added in one go
            if (turn) { column.addView(pastTitle()); past = true; }
            boolean newHeb = !first && !hy.equals(hebYear), newGreg = !first && !gy.equals(gregYear);
            if (newHeb || newGreg) column.addView(years.heading(newHeb ? hy : null, newGreg ? gy : null));
            else if (!first && !turn) column.addView(divider());
            View v = row(r, first && !r.past ? r.date.equals(Today.date()) ? "היום" : "הבא" : null);
            v.setTag(YearStrip.row(hy, gy));
            column.addView(v);
            hebYear = hy;
            gregYear = gy;
            shown++;
        }
        years.show(column, scroll.getScrollY());
    }

    private void nothing(String q, Agenda.Scope scope, boolean searching) {
        boolean elsewhere = searching && scope != Agenda.Scope.ALL && !agenda.list(q, Agenda.Scope.ALL, Agenda.PAGE).isEmpty();
        say(!searching ? "אין אירועים קרובים" : elsewhere ? NOT_IN[scope.ordinal()] : "לא נמצאו תוצאות", true);
        if (!elsewhere) return;
        TextView all = Widgets.outline(ctx, "חיפוש בהכול", Colors.ON_SURFACE, 48);
        all.setPadding(Ui.dpi(ctx, 24), 0, Ui.dpi(ctx, 24), 0);
        all.setOnClickListener(v -> { scopes.select(0, true); build(); });
        LayoutParams p = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        p.gravity = Gravity.CENTER_HORIZONTAL;
        column.addView(all, p);
    }

    /** The line above the list: a small count, or, with no list, the message in the middle. */
    private void say(String s, boolean empty) {
        caption.setTextSize(empty ? Type.TITLE : Type.BODY);
        caption.setGravity(empty ? Gravity.CENTER : Gravity.START);
        caption.setPadding(Ui.dpi(ctx, 32), Ui.dpi(ctx, empty ? 60 : 8), Ui.dpi(ctx, 32), Ui.dpi(ctx, empty ? 4 : 0));
        caption.setText(s);
        caption.setVisibility(s.isEmpty() ? GONE : VISIBLE); // nothing typed: the list speaks for itself
    }

    private View pastTitle() {
        TextView t = Widgets.text(ctx, Type.TITLE, Colors.PRIMARY, Widgets.bold());
        t.setText("עברו");
        t.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 16), Ui.dpi(ctx, 16), 0);
        Ui.heading(t);
        return t;
    }

    private View divider() {
        View d = new View(ctx);
        d.setBackgroundColor(Colors.OUTLINE_VARIANT);
        d.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LayoutParams p = new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(ctx, 1));
        p.setMargins(Ui.dpi(ctx, 16), 0, Ui.dpi(ctx, 16), 0);
        d.setLayoutParams(p);
        return d;
    }

    /** One date: the day at the start, what is on it beside it. The nearest one is framed, with {@code label} on the frame. */
    private View row(Agenda.Row r, String label) {
        LinearLayout b = new LinearLayout(ctx);
        b.setForeground(Ui.ripple(ctx, 0x00000000, 16));
        int side = Ui.dpi(ctx, label == null ? 16 : 10); // the frame's margin makes up the rest
        b.setPadding(side, Ui.dpi(ctx, 10), side, Ui.dpi(ctx, 10));
        b.setMinimumHeight(Ui.dpi(ctx, 64));
        b.setGravity(Gravity.CENTER_VERTICAL);
        StringBuilder said = new StringBuilder(label == null ? "" : label + ", ").append(MonthModel.dayName(r.date))
                .append(", ").append(MonthModel.hebrewFull(r.date)).append(", ").append(MonthModel.gregorianFull(r.date));

        LinearLayout date = Widgets.column(ctx);
        date.addView(text(hebrew ? MonthModel.hebrewDayMonth(r.date) : r.date.getDayOfMonth() + " " + MonthModel.gregorianMonth(r.date),
                Type.TITLE, Colors.ON_SURFACE, Widgets.medium()));
        String weekday = MonthModel.weekdayShort(r.date);
        SpannableString under = new SpannableString(weekday + " · "
                + (hebrew ? r.date.getDayOfMonth() + "." + r.date.getMonthValue() : MonthModel.hebrewDayMonth(r.date)));
        java.time.DayOfWeek w = r.date.getDayOfWeek();
        if (w == java.time.DayOfWeek.FRIDAY || w == java.time.DayOfWeek.SATURDAY)
            under.setSpan(new ForegroundColorSpan(w == java.time.DayOfWeek.FRIDAY ? Colors.FRIDAY : Colors.SATURDAY), 0, weekday.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView second = text("", Type.SMALL, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        second.setText(under);
        date.addView(second);
        b.addView(date, new LayoutParams(Ui.dpi(ctx, 112), LayoutParams.WRAP_CONTENT));

        LinearLayout what = Widgets.column(ctx);
        what.setPadding(0, 0, Ui.dpi(ctx, 12), 0); // right = start (the screen is always right to left)
        for (Agenda.Holiday h : r.holidays) {
            LinearLayout item = item(what);
            item.addView(text(h.name, Type.TITLE, Colors.kindTint(h.kind), Widgets.bold()));
            said.append(". ").append(h.name);
            if (!h.last.equals(r.date)) until(item, said, h.last);
        }
        if (r.portion != null) {
            item(what).addView(text(r.portion, Type.TITLE, Colors.ON_SURFACE, Widgets.medium()));
            said.append(". ").append(r.portion);
        }
        for (Event e : r.events) {
            String title = e.title.isEmpty() ? "ללא כותרת" : e.title;
            LinearLayout item = item(what);
            TextView t = text(title, Type.TITLE, Colors.ON_SURFACE, Typeface.DEFAULT);
            t.setMaxLines(2);
            t.setEllipsize(TextUtils.TruncateAt.END);
            item.addView(t);
            TextView time = text(Event.hhmm(e.startMin), Type.BODY, Colors.PRIMARY, Widgets.bold());
            time.setFontFeatureSettings("tnum");
            item.addView(time);
            said.append(". ").append(Event.hhmm(e.startMin)).append(" ").append(title);
            if (e.repeat == Event.Repeat.ONCE && e.end.isAfter(r.date)) until(item, said, e.end);
        }
        b.addView(what, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));

        date.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        what.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        b.setContentDescription(said.toString());
        b.setClickable(true);
        b.setOnClickListener(v -> { hideKeyboard(); if (onDay != null) onDay.accept(r.date, !r.events.isEmpty()); });
        if (r.past) b.setAlpha(0.85f);
        View shownAs = label == null ? b : ChoiceSheets.framed(ctx, b, label);
        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        if (label != null) lp.setMargins(Ui.dpi(ctx, 6), 0, Ui.dpi(ctx, 6), Ui.dpi(ctx, 4));
        shownAs.setLayoutParams(lp);
        return shownAs;
    }

    /** One holiday, portion or event of a row, a little apart from the one above it. */
    private LinearLayout item(LinearLayout what) {
        LinearLayout item = Widgets.column(ctx);
        LayoutParams p = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        p.topMargin = what.getChildCount() > 0 ? Ui.dpi(ctx, 8) : 0;
        what.addView(item, p);
        return item;
    }

    /** "עד ב׳ בטבת" under something that lasts several days. */
    private void until(LinearLayout what, StringBuilder said, LocalDate last) {
        String s = "עד " + (hebrew ? MonthModel.hebrewDayMonth(last) : last.getDayOfMonth() + " " + MonthModel.gregorianMonth(last));
        what.addView(text(s, Type.SMALL, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT));
        said.append(" ").append(s);
    }

    private TextView text(String s, int size, int color, Typeface face) {
        TextView t = Widgets.text(ctx, size, color, face);
        t.setText(s);
        t.setTextDirection(View.TEXT_DIRECTION_RTL); // a Latin title still sits at the start, on the right
        return t;
    }
}
