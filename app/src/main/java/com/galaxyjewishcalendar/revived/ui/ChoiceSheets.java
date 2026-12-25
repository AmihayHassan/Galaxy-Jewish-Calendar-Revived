package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** Simple sheets built on {@link Sheet}: a list of radio options, and a confirm sheet with a main and a second button. */
public final class ChoiceSheets {
    private final Context ctx;
    private final Sheet sheet;

    public ChoiceSheets(Context c, Sheet sheet) { ctx = c; this.sheet = sheet; }

    /** One entry of an option list: a choice, or a group (a title with a badge that opens its own choices). */
    public static final class Item {
        final String title, help, badge;
        final int value;
        final List<Item> children;
        private int[] dots;

        private Item(String title, String help, String badge, int value, List<Item> children) {
            this.title = title; this.help = help; this.badge = badge; this.value = value; this.children = children;
        }

        public static Item choice(int value, String title, String help) { return new Item(title, help, "", value, null); }

        /** With the palette's dots under the help line: see {@link Colors#sample}. */
        public Item dots(int[] colors) { dots = colors; return this; }

        public static Item group(String title, String badge, List<Item> children) { return new Item(title, "", badge, -1, children); }

        boolean has(int v) {
            if (children == null) return value == v;
            for (Item c : children) if (c.has(v)) return true;
            return false;
        }
    }

    public interface OnChoice { void picked(int value); }

    public void options(String title, List<Item> items, int selected, OnChoice onChoice) {
        LinearLayout b = sheet.body();
        b.removeAllViews();
        TextView t = Widgets.text(ctx, Type.HEADING, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
        t.setText(title);
        Ui.heading(t);
        t.setPadding(0, Ui.dpi(ctx, 6), 0, Ui.dpi(ctx, 8));
        b.addView(t);
        View[] chosen = {null};
        addItems(b, items, selected, onChoice, chosen);
        if (chosen[0] != null) sheet.bringIntoView(chosen[0]); // a long list opens with the current choice in sight
        sheet.show();
    }

    private void addItems(LinearLayout into, List<Item> items, int selected, OnChoice onChoice, View[] chosen) {
        for (Item it : items) {
            if (it.children != null) {
                LinearLayout h = Widgets.row(ctx);
                h.setMinimumHeight(Ui.dpi(ctx, 52));
                h.setPadding(Ui.dpi(ctx, 4), Ui.dpi(ctx, 4), Ui.dpi(ctx, 4), Ui.dpi(ctx, 4));
                TextView badge = Widgets.text(ctx, Type.SMALL, Colors.ON_SURFACE, Typeface.DEFAULT);
                badge.setText(it.badge);
                badge.setGravity(Gravity.CENTER);
                badge.setMinWidth(Ui.dpi(ctx, 30));
                badge.setMinHeight(Ui.dpi(ctx, 22));
                badge.setPadding(Ui.dpi(ctx, 6), 0, Ui.dpi(ctx, 6), 0);
                badge.setBackground(Widgets.ring(ctx, Colors.SURFACE_CONTAINER_HIGH, Colors.OUTLINE, 11));
                badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                h.addView(badge);
                TextView name = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Widgets.bold());
                name.setText(it.title);
                name.setPadding(0, 0, Ui.dpi(ctx, 8), 0); // right = start (the screen is always right to left; setPaddingRelative came out mirrored)
                name.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                h.addView(name, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
                android.widget.ImageView chevron = Collapsible.chevron(ctx);
                h.addView(chevron);
                LinearLayout details = Widgets.column(ctx);
                addItems(details, it.children, selected, onChoice, chosen);
                Collapsible group = new Collapsible(ctx, h, chevron, details, open -> it.title + (open ? ", מורחב" : ", מכווץ"));
                if (it.has(selected)) group.set(true, false); // the group that holds the current choice opens by itself
                into.addView(h);
                into.addView(details);
            } else {
                final int v = it.value;
                OptionRow row = Widgets.inset(new OptionRow(ctx, it.title, it.help, v == selected, () -> { sheet.dismiss(); onChoice.picked(v); }), 0);
                if (it.dots != null) row.dots(it.dots);
                if (v == selected) chosen[0] = row;
                into.addView(row);
            }
        }
    }

    /** Plain list of labels. */
    public void options(String title, String[] labels, int selected, OnChoice onChoice) {
        List<Item> items = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) items.add(Item.choice(i, labels[i], ""));
        options(title, items, selected, onChoice);
    }

    /**
     * One row of the table: the weekday, the date in the calendar the user reads first with the other calendar's date under it, the time,
     * the whole of it as one sentence for TalkBack, and the two years the row falls in (shown in the strip above while the row is on top);
     * {@code hebStarts} / {@code gregStarts} say that the row is the first of a new Hebrew / Gregorian year, which gets a small title in the list.
     */
    public static final class Line {
        final String weekday, date, otherDate, time, said, hebYear, gregYear;
        final boolean hebStarts, gregStarts;

        public Line(String weekday, String date, String otherDate, String time, String said, String hebYear, String gregYear, boolean hebStarts, boolean gregStarts) {
            this.weekday = weekday; this.date = date; this.otherDate = otherDate; this.time = time; this.said = said;
            this.hebYear = hebYear; this.gregYear = gregYear; this.hebStarts = hebStarts; this.gregStarts = gregStarts;
        }
    }

    /** Gives the next {@code n} lines of a growing list: fewer (or none) when there are no more. It may take a while, so it is asked on a worker thread. */
    public interface Pager { List<Line> next(int n); }

    // one worker keeps the pager's steps in order; tests swap it for one that runs at once
    static java.util.concurrent.Executor worker = java.util.concurrent.Executors.newSingleThreadExecutor(r -> { Thread t = new Thread(r, "rings"); t.setDaemon(true); return t; });
    private static final long SPIN_AFTER = 150, SPIN_MIN = 400;

    /**
     * A table of dates under a title and a muted note. The first page shows at once; the button asks for {@code page} more on a worker
     * thread and shows a spinner when that takes longer than a moment (a still "טוען…" when animations are off).
     */
    public void pages(String title, String note, Pager pager, int page, String moreLabel, String endLabel) {
        LinearLayout b = sheet.body();
        sheet.showCloseButton(); // a long list is scrolled far from the top, where pulling down would close it
        b.removeAllViews();
        LinearLayout top = Widgets.column(ctx); // title, note and the years strip stay put while the rows scroll
        top.setPadding(Ui.dpi(ctx, 20), Ui.dpi(ctx, 4), Ui.dpi(ctx, 20), 0);
        TextView t = Widgets.text(ctx, Type.HEADING, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
        t.setText(title);
        Ui.heading(t);
        t.setPadding(0, Ui.dpi(ctx, 6), 0, Ui.dpi(ctx, 2));
        top.addView(t);
        TextView n = Widgets.text(ctx, Type.SMALL, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        n.setText(note);
        n.setPadding(0, 0, 0, Ui.dpi(ctx, 8));
        top.addView(n);
        strip = new YearStrip(ctx, Type.SMALL, 20, 20, 20); // in line with the dividers
        top.addView(strip);
        sheet.header().addView(top);
        LinearLayout table = Widgets.column(ctx);
        sheet.onScroll(() -> strip.show(table, sheet.scrollY()));
        b.addView(table);
        FrameLayout foot = new FrameLayout(ctx);
        b.addView(foot);
        List<Line> first = pager.next(page);
        add(table, first, false);
        footer(foot, table, pager, page, first.size(), moreLabel, endLabel);
        sheet.show();
    }

    private void footer(FrameLayout foot, LinearLayout table, Pager pager, int page, int got, String moreLabel, String endLabel) {
        foot.removeAllViews();
        if (got < page) {
            TextView end = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
            end.setText(endLabel);
            end.setGravity(Gravity.CENTER);
            end.setMinHeight(Ui.dpi(ctx, 52));
            foot.addView(end, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT));
            return;
        }
        TextView button = Widgets.outline(ctx, moreLabel, Colors.ON_SURFACE, 52);
        foot.addView(button, Widgets.fill(ctx, 52));
        android.widget.ProgressBar spinner = new android.widget.ProgressBar(ctx);
        spinner.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(Colors.ON_SURFACE));
        spinner.setVisibility(View.GONE);
        spinner.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams sp = new FrameLayout.LayoutParams(Ui.dpi(ctx, 20), Ui.dpi(ctx, 20), Gravity.START | Gravity.CENTER_VERTICAL);
        sp.setMargins(Ui.dpi(ctx, 20), 0, Ui.dpi(ctx, 20), 0);
        foot.addView(spinner, sp);
        button.setOnClickListener(v -> {
            if (!button.isEnabled()) return;
            button.setEnabled(false);
            long[] spunAt = {0};
            Runnable spin = () -> {
                spunAt[0] = android.os.SystemClock.uptimeMillis();
                button.setText("טוען…");
                if (Motion.enabled(ctx)) spinner.setVisibility(View.VISIBLE);
            };
            button.postDelayed(spin, SPIN_AFTER); // a quick answer shows nothing at all
            worker.execute(() -> {
                List<Line> lines = pager.next(page);
                button.post(() -> {
                    button.removeCallbacks(spin);
                    long hold = spunAt[0] == 0 ? 0 : Math.max(0, SPIN_MIN - (android.os.SystemClock.uptimeMillis() - spunAt[0])); // once shown, not a flash
                    button.postDelayed(() -> {
                        if (!table.isAttachedToWindow()) return; // the sheet was closed meanwhile
                        int h0 = sheet.heightNow();
                        View[] added = new View[1];
                        Motion.glide(table, () -> { // the table grows by the new rows and the button glides down with them
                            added[0] = add(table, lines, true);
                            footer(foot, table, pager, page, lines.size(), moreLabel, endLabel);
                        });
                        View first = added[0];
                        if (h0 > 0) sheet.resizeFrom(h0);
                        if (first != null) {
                            table.announceForAccessibility(lines.size() < page ? "נוספו " + lines.size() + " תזכורות. " + endLabel : "נוספו " + lines.size() + " תזכורות");
                            first.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS, null);
                        }
                    }, hold);
                });
            });
        });
    }

    /**
     * Appends the rows with a divider between them, the first row of the whole table framed as the nearest one (the table's tag only
     * says whether a row is there yet), and shows the years of the row on top. Returns the first row added.
     */
    private View add(LinearLayout table, List<Line> lines, boolean fade) {
        View first = null;
        for (Line l : lines) {
            boolean nearest = table.getTag() == null;
            table.setTag(Boolean.TRUE);
            if (!nearest) table.addView(l.hebStarts || l.gregStarts ? strip.heading(l.hebStarts ? l.hebYear : null, l.gregStarts ? l.gregYear : null) : divider());
            View row = row(l, nearest);
            View shown = nearest ? framed(ctx, row, "הבאה") : row;
            shown.setTag(YearStrip.row(l.hebYear, l.gregYear));
            if (fade && Motion.enabled(ctx)) { shown.setAlpha(0f); shown.animate().alpha(1f).setDuration(Motion.CONTROL).start(); }
            table.addView(shown);
            if (first == null) first = row;
        }
        strip.show(table, sheet.scrollY());
        return first;
    }

    private YearStrip strip;

    /** The nearest row of a list in a frame with its label cut into the top border, like a LabelFrame: the label sits at the start, over the line. */
    static View framed(Context ctx, View row, String said) {
        FrameLayout f = new FrameLayout(ctx);
        f.setPadding(0, Ui.dpi(ctx, 6), 0, 0);
        GradientDrawable stroke = Ui.round(ctx, 0x00000000, 16);
        stroke.setStroke(Ui.dpi(ctx, 1.5f), Colors.PRIMARY);
        row.setBackground(stroke);
        FrameLayout.LayoutParams rp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        rp.topMargin = Ui.dpi(ctx, 8);
        f.addView(row, rp);
        TextView label = Widgets.text(ctx, Type.SMALL, Colors.PRIMARY, Widgets.bold());
        label.setText(said);
        label.setBackgroundColor(Colors.SURFACE_CONTAINER); // the sheet's own colour, so the label cuts the line
        label.setPadding(Ui.dpi(ctx, 6), 0, Ui.dpi(ctx, 6), 0);
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP | Gravity.START);
        lp.setMarginStart(Ui.dpi(ctx, 20));
        f.addView(label, lp);
        return f;
    }

    private View divider() {
        View d = new View(ctx);
        d.setBackgroundColor(Colors.OUTLINE_VARIANT);
        d.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dpi(ctx, 1));
        lp.setMargins(Ui.dpi(ctx, 20), 0, Ui.dpi(ctx, 20), 0);
        d.setLayoutParams(lp);
        return d;
    }

    /** weekday | date over the other calendar's date | time: fixed columns so the times line up from row to row. */
    private LinearLayout row(Line l, boolean nearest) {
        LinearLayout r = Widgets.row(ctx);
        r.setMinimumHeight(Ui.dpi(ctx, 64));
        r.setPadding(Ui.dpi(ctx, 20), Ui.dpi(ctx, 8), Ui.dpi(ctx, 20), Ui.dpi(ctx, 8));
        r.setFocusable(true);
        r.setContentDescription((nearest ? "הבאה: " : "") + l.said);
        LinearLayout date = Widgets.column(ctx); // the date as it is read first, and under it the other calendar in muted letters
        date.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        date.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        date.addView(cell(l.date, Type.TITLE, Colors.ON_SURFACE, Typeface.create("sans-serif-medium", Typeface.NORMAL), -1));
        TextView other = cell(l.otherDate, Type.SMALL, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT, -1);
        other.setPadding(0, Ui.dpi(ctx, 2), 0, 0);
        date.addView(other);
        TextView time = cell("\u2066" + l.time + "\u2069", Type.HEADING, Colors.PRIMARY, Widgets.bold(), 60); // the isolate keeps 16:52 from turning around
        time.setFontFeatureSettings("tnum");
        r.addView(cell(l.weekday, Type.SMALL, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT, 56));
        r.addView(date, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        r.addView(time);
        return r;
    }

    private TextView cell(String s, int sp, int color, Typeface face, int widthDp) {
        TextView c = Widgets.text(ctx, sp, color, face);
        c.setText(s);
        c.setGravity(Gravity.CENTER_VERTICAL | Gravity.START);
        c.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        if (widthDp >= 0) c.setLayoutParams(new LinearLayout.LayoutParams(Ui.dpi(ctx, widthDp), LinearLayout.LayoutParams.MATCH_PARENT));
        return c;
    }

    /** Like {@link #confirm}, with a view under the title and a third outlined button under the two (all three close the sheet). */
    public void confirm3(String title, View header, String message, String main, Runnable onMain, String second, Runnable onSecond, String third, Runnable onThird) {
        confirm(title, header, message, main, onMain, second, false, onSecond, third, onThird);
    }

    /** Question with explanation; {@code main} is the safe light-blue button, {@code second} the outlined one (red when {@code danger}). */
    public void confirm(String title, String message, String main, Runnable onMain, String second, boolean danger, Runnable onSecond) {
        confirm(title, null, message, main, onMain, second, danger, onSecond, null, null);
    }

    /** The question before an alert is allowed to ring on Shabbat and holidays (the answer "stay silent" just closes it). */
    public void confirmShabbat(Runnable allow) {
        confirm("להתריע גם בשבת ובחג?", "הטלפון שלכם דולק בשבת או ביום טוב? התזכורת תצלצל גם אז.",
                "להישאר בלי התראה בשבת", null, "להתריע גם בשבת", true, allow);
    }

    /** The one confirm sheet: {@code header} (a view under the title) and the muted {@code third} button are left out when null. */
    private void confirm(String title, View header, String message, String main, Runnable onMain, String second, boolean danger, Runnable onSecond, String third, Runnable onThird) {
        LinearLayout b = sheet.body();
        b.removeAllViews();
        TextView t = Widgets.text(ctx, Type.HEADING, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
        t.setText(title);
        Ui.heading(t);
        b.addView(t);
        if (header != null) {
            Widgets.gap(ctx, b, 16);
            b.addView(header);
            Widgets.gap(ctx, b, 16);
            b.addView(message(message));
        } else if (message != null && !message.isEmpty()) {
            Widgets.gap(ctx, b, 14);
            b.addView(message(message));
        }
        Widgets.gap(ctx, b, 18);
        TextView a = Widgets.primary(ctx, main, 52);
        a.setOnClickListener(v -> { sheet.dismiss(); if (onMain != null) onMain.run(); });
        b.addView(a, Widgets.fill(ctx, 52));
        Widgets.gap(ctx, b, 12);
        TextView s = Widgets.outline(ctx, second, danger ? Colors.DANGER : Colors.ON_SURFACE, 52);
        s.setOnClickListener(v -> { sheet.dismiss(); if (onSecond != null) onSecond.run(); });
        b.addView(s, Widgets.fill(ctx, 52));
        if (third != null) {
            Widgets.gap(ctx, b, 12);
            TextView c = Widgets.outline(ctx, third, Colors.ON_SURFACE_VARIANT, 52);
            c.setOnClickListener(v -> { sheet.dismiss(); if (onThird != null) onThird.run(); });
            b.addView(c, Widgets.fill(ctx, 52));
        }
        sheet.show();
    }

    private TextView message(String text) {
        TextView m = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        m.setText(text);
        m.setLineSpacing(0, 1.15f);
        return m;
    }

}
