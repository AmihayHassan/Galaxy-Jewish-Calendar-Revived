package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.Prefs;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.calendar.DailyLearning;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * The daily-learning card: one day's portion in each study cycle the user keeps (all of them to start with). Arrows or a
 * sideways swipe go to the previous or next day; the gear opens the settings, where the cycles are chosen. A card, because
 * it is only read.
 */
public final class LearningSheet {
    private final Context ctx;
    private final Sheet sheet;
    private final Prefs prefs;
    private Runnable onChoose;
    private LocalDate day;
    // what a day change rewrites in place; built once per show()
    private DayHeader head;
    private View todayBtn;
    private final List<Row> rows = new ArrayList<>();

    public LearningSheet(Context c, Sheet sheet, Prefs prefs) {
        ctx = c;
        this.sheet = sheet;
        this.prefs = prefs;
    }

    /** What the gear (and the button on an empty card) does: open the page where the cycles are picked. */
    public void setOnChoose(Runnable r) { onChoose = r; }

    /** The day the card shows now (it moves with the arrows). */
    public LocalDate day() { return day; }

    public void show(LocalDate d) {
        day = d;
        build();
        sheet.show();
    }

    /** The cycles the user keeps, in their order. */
    private List<DailyLearning.Cycle> chosen() {
        Set<String> shown = prefs.learningShown();
        List<DailyLearning.Cycle> out = new ArrayList<>();
        for (DailyLearning.Cycle c : DailyLearning.Cycle.values()) if (shown.contains(c.id)) out.add(c);
        return out;
    }

    /** Lays the card out for {@link #day}; a day change afterwards only rewrites the text in it ({@link #fill}). */
    private void build() {
        int h0 = sheet.heightNow();
        LinearLayout b = sheet.body();
        sheet.headerBar(titleBar());
        sheet.showCloseButton();
        sheet.claim(this);
        sheet.setOnSwipe(d -> step(d));
        b.removeAllViews();
        rows.clear();

        head = new DayHeader(ctx, this::step);
        b.addView(head.view);
        Widgets.gap(ctx, b, 12);

        List<DailyLearning.Cycle> cycles = chosen();
        if (cycles.isEmpty()) {
            TextView t = Widgets.text(ctx, Type.TITLE, Colors.ON_SURFACE, Widgets.bold());
            t.setText("לא נבחרו מסלולי לימוד");
            t.setGravity(Gravity.CENTER);
            b.addView(t);
            Widgets.gap(ctx, b, 4);
            TextView s = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
            s.setText("אפשר לבחור אילו מסלולים יוצגו כאן");
            s.setGravity(Gravity.CENTER);
            b.addView(s);
            Widgets.gap(ctx, b, 16);
            TextView choose = Widgets.outline(ctx, "בחירת מסלולי לימוד", Colors.PRIMARY, 48);
            choose.setOnClickListener(v -> choose());
            b.addView(choose, Widgets.fill(ctx, 48));
        } else {
            LinearLayout card = Widgets.column(ctx);
            card.setBackground(Ui.round(ctx, Colors.SURFACE_CONTAINER_HIGH, 12));
            for (DailyLearning.Cycle c : cycles) {
                if (card.getChildCount() > 0) card.addView(Widgets.divider(ctx, Colors.EDGE));
                Row r = new Row(c);
                rows.add(r);
                card.addView(r.view);
            }
            b.addView(card, new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        }
        fill(0);
        sheet.resizeFrom(h0);
    }

    /**
     * Writes {@link #day} into the card. {@code dir} 0: as it is built, nothing moves; +1 / -1: the day moved on / back, and each
     * line changes where it stands, its new text arriving from the side it came from, while the title, the cycle names and
     * the arrows stay put; a row or the holiday line that gets taller or shorter glides, and the card follows.
     */
    private void fill(int dir) {
        head.show(day, dir);
        DayHeader.syncToday(todayBtn, day, dir);
        for (Row r : rows) r.show(dir);
    }

    /** A day without a portion: Yom Kippur and Tisha B'Av in the Yerushalmi, or a date before the cycle began. */
    private String none(DailyLearning.Cycle c) {
        return c == DailyLearning.Cycle.YERUSHALMI && DailyLearning.of(c, day.plusDays(1)) != null && DailyLearning.of(c, day.minusDays(1)) != null
                ? "אין דף היום" : "אין לימוד בתאריך זה";
    }

    private void step(int d) { move(day.plusDays(d)); }

    private void goToday() { move(Today.date()); }

    private void move(LocalDate to) {
        int d = Integer.signum(to.compareTo(day));
        day = to;
        fill(d);
    }

    private void choose() {
        sheet.dismiss();
        if (onChoose != null) onChoose.run();
    }

    /** The fixed title: the same bar as every card, with the gear that leads to the choice of cycles. */
    private View titleBar() {
        todayBtn = Widgets.todayPill(ctx, 48, this::goToday);
        TopBar bar = TopBar.dayCard(ctx, sheet, "לימוד יומי");
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        pp.setMarginEnd(Ui.dpi(ctx, 4));
        bar.addView(todayBtn, pp); // next to the button at the end (the title stays in the middle of the card, so the pill cannot stand between them)
        ImageView g = Widgets.symbol(ctx, R.drawable.ic_checklist, Colors.PRIMARY, 48, 32); // the same size as the close button beside it
        g.setBackground(Ui.ripple(ctx, 0x00000000, 24));
        g.setClickable(true);
        g.setContentDescription("בחירת מסלולי לימוד");
        g.setOnClickListener(v -> choose());
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Ui.dpi(ctx, 48), Ui.dpi(ctx, 48));
        bar.addView(g, lp); // as far in from the edge as the X is at the other end
        return bar;
    }

    /** One cycle in the shared card: its name above, the day's portion below (see {@link Portion}); one TalkBack stop with both. */
    private final class Row {
        final DailyLearning.Cycle cycle;
        final LinearLayout view = Widgets.column(ctx);
        final Portion portion;

        Row(DailyLearning.Cycle c) {
            cycle = c;
            view.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 14), Ui.dpi(ctx, 16), Ui.dpi(ctx, 14));
            view.setMinimumHeight(Ui.dpi(ctx, 56));
            view.setFocusable(true);
            TextView l = Widgets.text(ctx, Type.BODY, Colors.PRIMARY, Widgets.bold());
            l.setText(c.label);
            l.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            view.addView(l);
            portion = new Portion(ctx, text());
            portion.setPadding(0, Ui.dpi(ctx, 4), 0, 0);
            portion.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            view.addView(portion);
        }

        private String text() {
            String t = DailyLearning.of(cycle, day);
            return t != null ? t : none(cycle);
        }

        void show(int dir) {
            String t = text();
            view.setContentDescription(cycle.label + ": " + t);
            if (dir == 0) portion.set(t, 0); else Motion.glide(view, () -> portion.set(t, dir)); // the row grows or shrinks with its text
        }
    }

    /**
     * A day's portion, never cut: one item per line (the items of a portion are joined with "; "), the title size when every item fits on its
     * line, otherwise the body size, and an item that is still too long wraps.
     */
    static final class Portion extends TextView {
        private String text;
        private float sp;

        Portion(Context c, String text) {
            super(c);
            this.text = text;
            setTextColor(Colors.ON_SURFACE);
            setTypeface(Typeface.DEFAULT);
            setSize(Type.TITLE);
            setText(lines());
        }

        /** Another day's text, in place ({@code dir} as in {@link Motion#swap(TextView, CharSequence, int)}; 0: at once). */
        void set(String t, int dir) {
            if (t.equals(text)) return;
            text = t;
            if (dir == 0) setText(lines()); else Motion.swap(this, lines(), dir);
        }

        private String lines() { return text.replace("; ", "\n"); }

        private void setSize(float size) {
            sp = size;
            setTextSize(android.util.TypedValue.COMPLEX_UNIT_SP, size);
        }

        private boolean fits(float size, int room) {
            android.text.TextPaint p = new android.text.TextPaint(getPaint());
            p.setTextSize(android.util.TypedValue.applyDimension(android.util.TypedValue.COMPLEX_UNIT_SP, size, getResources().getDisplayMetrics()));
            for (String item : text.split("; ")) if (p.measureText(item) > room) return false;
            return true;
        }

        @Override protected void onMeasure(int widthSpec, int heightSpec) {
            int room = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
            if (room > 0) { // before the width is known, whatever is there stays
                float want = fits(Type.TITLE, room) ? Type.TITLE : Type.BODY;
                if (sp != want) setSize(want);
                if (!lines().contentEquals(getText())) setText(lines());
                setLineSpacing(text.contains("; ") ? Ui.dpi(getContext(), 3) : 0, 1f); // each item reads as one unit
            }
            super.onMeasure(widthSpec, heightSpec);
        }
    }
}
