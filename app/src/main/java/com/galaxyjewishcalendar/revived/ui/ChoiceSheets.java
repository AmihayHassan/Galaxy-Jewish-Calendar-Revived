package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.util.List;

/** Simple sheets built on {@link Sheet}: a list of radio options, and a confirm sheet with a main and a second button. */
public final class ChoiceSheets {
    private final Context ctx;
    private final Sheet sheet;

    public ChoiceSheets(Context c, Sheet sheet) { ctx = c; this.sheet = sheet; }

    /** One entry of an option list: a header (group title with badge) or a choice. */
    public static final class Item {
        final String title, help, badge;
        final int value;
        final boolean header;

        private Item(String title, String help, String badge, int value, boolean header) {
            this.title = title; this.help = help; this.badge = badge; this.value = value; this.header = header;
        }

        public static Item choice(int value, String title, String help) { return new Item(title, help, "", value, false); }

        public static Item header(String title, String badge) { return new Item(title, "", badge, -1, true); }
    }

    public interface OnChoice { void picked(int value); }

    public void options(String title, List<Item> items, int selected, OnChoice onChoice) {
        LinearLayout b = sheet.body();
        b.removeAllViews();
        TextView t = Widgets.text(ctx, 20, Colors.WHITE, Typeface.DEFAULT_BOLD);
        t.setText(title);
        Ui.heading(t);
        t.setPadding(0, Ui.dpi(ctx, 6), 0, Ui.dpi(ctx, 8));
        b.addView(t);
        for (Item it : items) {
            if (it.header) {
                LinearLayout h = Widgets.row(ctx);
                h.setPadding(Ui.dpi(ctx, 4), Ui.dpi(ctx, 14), Ui.dpi(ctx, 4), Ui.dpi(ctx, 6));
                TextView badge = Widgets.text(ctx, 12, Colors.WHITE, Typeface.DEFAULT);
                badge.setText(it.badge);
                badge.setGravity(Gravity.CENTER);
                badge.setMinWidth(Ui.dpi(ctx, 30));
                badge.setMinHeight(Ui.dpi(ctx, 22));
                badge.setPadding(Ui.dpi(ctx, 6), 0, Ui.dpi(ctx, 6), 0);
                badge.setBackground(Widgets.ring(ctx, 0xFF1C2029, 0xFF6B7280, 11));
                h.addView(badge);
                TextView name = Widgets.text(ctx, 14, Colors.DISABLED_TEXT, Widgets.bold());
                name.setText(it.title);
                name.setPadding(0, 0, Ui.dpi(ctx, 8), 0); // right = start (the screen is always right to left; setPaddingRelative came out mirrored)
                Ui.heading(name);
                h.addView(name);
                b.addView(h);
            } else {
                final int v = it.value;
                b.addView(Widgets.optionRow(ctx, it.title, it.help, v == selected, () -> { sheet.dismiss(); onChoice.picked(v); }));
            }
        }
        sheet.show();
    }

    /** Plain list of labels. */
    public void options(String title, String[] labels, int selected, OnChoice onChoice) {
        List<Item> items = new ArrayList<>();
        for (int i = 0; i < labels.length; i++) items.add(Item.choice(i, labels[i], ""));
        options(title, items, selected, onChoice);
    }

    /** Question with explanation; {@code main} is the safe light-blue button, {@code second} the outlined one (red when {@code danger}). */
    public void confirm(String title, String message, String main, Runnable onMain, String second, boolean danger, Runnable onSecond) {
        LinearLayout b = sheet.body();
        b.removeAllViews();
        TextView t = Widgets.text(ctx, 20, Colors.WHITE, Typeface.DEFAULT_BOLD);
        t.setText(title);
        Ui.heading(t);
        b.addView(t);
        if (message != null && !message.isEmpty()) {
            Widgets.gap(ctx, b, 14);
            TextView m = Widgets.text(ctx, 15, Colors.MUTED, Typeface.DEFAULT);
            m.setText(message);
            m.setLineSpacing(0, 1.15f);
            b.addView(m);
        }
        Widgets.gap(ctx, b, 18);
        TextView a = Widgets.primary(ctx, main, 52);
        a.setOnClickListener(v -> { sheet.dismiss(); if (onMain != null) onMain.run(); });
        b.addView(a, Widgets.fill(ctx, 52));
        Widgets.gap(ctx, b, 12);
        TextView s = Widgets.outline(ctx, second, danger ? Widgets.DANGER : Colors.WHITE, 52);
        s.setOnClickListener(v -> { sheet.dismiss(); if (onSecond != null) onSecond.run(); });
        b.addView(s, Widgets.fill(ctx, 52));
        sheet.show();
    }

}
