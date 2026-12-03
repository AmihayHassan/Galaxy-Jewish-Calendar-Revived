package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.LocalTime;
import java.util.Locale;
import java.util.function.IntConsumer;

/** Time picker sheet: hour and minute columns (tap a neighbour), quick buttons, typed fields. Minutes since midnight in and out. */
public final class TimeSheet {
    private final Context ctx;
    private final Sheet sheet;
    private int h, m;
    private String title;
    private IntConsumer onPick;
    private EditText hourField, minField;
    private boolean refreshing;

    public TimeSheet(Context c, Sheet sheet) { ctx = c; this.sheet = sheet; }

    public void show(String title, int minutes, IntConsumer onPick) {
        this.title = title;
        h = minutes / 60;
        m = minutes % 60;
        this.onPick = onPick;
        refresh();
        sheet.show();
    }

    private static String two(int v) { return String.format(Locale.US, "%02d", v); }

    private void add(int minutes) {
        int t = ((h * 60 + m + minutes) % 1440 + 1440) % 1440;
        h = t / 60;
        m = t % 60;
        refresh();
    }

    private void refresh() {
        refreshing = true;
        LinearLayout b = sheet.body();
        b.removeAllViews();
        LinearLayout head = Widgets.row(ctx);
        TextView t = Widgets.text(ctx, 20, Colors.WHITE, android.graphics.Typeface.DEFAULT_BOLD);
        t.setText(title);
        t.setAccessibilityHeading(true);
        head.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView big = Widgets.text(ctx, 20, Colors.ACCENT, android.graphics.Typeface.DEFAULT_BOLD);
        big.setText(two(h) + ":" + two(m));
        big.setTextDirection(View.TEXT_DIRECTION_LTR);
        big.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        head.addView(big);
        b.addView(head);
        Widgets.gap(ctx, b, 14);

        LinearLayout cols = new LinearLayout(ctx);
        cols.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); // time reads left to right
        String[] hs = new String[5], ms = new String[5];
        for (int i = 0; i < 5; i++) {
            hs[i] = two(((h + i - 2) % 24 + 24) % 24);
            ms[i] = two(((m + i - 2) % 60 + 60) % 60);
        }
        cols.addView(Widgets.wheelColumn(ctx, hs, 24, o -> { h = ((h + o) % 24 + 24) % 24; refresh(); }), Widgets.weight(ctx, 1, -1, 4));
        cols.addView(Widgets.wheelColumn(ctx, ms, 24, o -> { m = ((m + o) % 60 + 60) % 60; refresh(); }), Widgets.weight(ctx, 1, -1, 4));
        b.addView(Widgets.wheelBand(ctx, cols));
        Widgets.gap(ctx, b, 14);

        LinearLayout quick = Widgets.row(ctx);
        quick.addView(quickButton("עכשיו", () -> { LocalTime n = LocalTime.now(); h = n.getHour(); m = n.getMinute(); refresh(); }), Widgets.weight(ctx, 1, 48, 4));
        quick.addView(quickButton("+15 דק׳", () -> add(15)), Widgets.weight(ctx, 1, 48, 4));
        quick.addView(quickButton("+שעה", () -> add(60)), Widgets.weight(ctx, 1, 48, 4));
        b.addView(quick);
        Widgets.gap(ctx, b, 14);

        TextView tl = Widgets.text(ctx, 14, Colors.DISABLED_TEXT, android.graphics.Typeface.DEFAULT);
        tl.setText("הקלדת שעה");
        b.addView(tl);
        Widgets.gap(ctx, b, 6);
        LinearLayout typed = Widgets.row(ctx);
        typed.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        typed.setGravity(Gravity.CENTER);
        hourField = field("שעה", two(h));
        minField = field("דקות", two(m));
        typed.addView(hourField, new LinearLayout.LayoutParams(Ui.dpi(ctx, 96), Ui.dpi(ctx, 56)));
        TextView colon = Widgets.text(ctx, 22, Colors.WHITE, android.graphics.Typeface.DEFAULT_BOLD);
        colon.setText(":");
        colon.setPadding(Ui.dpi(ctx, 8), 0, Ui.dpi(ctx, 8), 0);
        typed.addView(colon);
        typed.addView(minField, new LinearLayout.LayoutParams(Ui.dpi(ctx, 96), Ui.dpi(ctx, 56)));
        b.addView(typed);
        Widgets.gap(ctx, b, 18);

        LinearLayout actions = Widgets.row(ctx);
        TextView cancel = Widgets.outline(ctx, "ביטול", Colors.WHITE, 52);
        cancel.setOnClickListener(v -> sheet.dismiss());
        actions.addView(cancel, Widgets.weight(ctx, 1, 52, 5));
        TextView ok = Widgets.primary(ctx, "אישור", 52);
        ok.setOnClickListener(v -> { applyTyped(); int r = h * 60 + m; sheet.dismiss(); onPick.accept(r); });
        actions.addView(ok, Widgets.weight(ctx, 1, 52, 5));
        b.addView(actions);
        refreshing = false;
    }

    private TextView quickButton(String label, Runnable r) {
        TextView t = Widgets.outline(ctx, label, Colors.WHITE, 48);
        t.setTextSize(15);
        t.setOnClickListener(v -> r.run());
        return t;
    }

    private EditText field(String description, String value) {
        EditText e = new EditText(ctx);
        e.setText(value);
        e.setContentDescription(description);
        e.setTextSize(22);
        e.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        e.setTextColor(Colors.WHITE);
        e.setGravity(Gravity.CENTER);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        e.setBackground(Widgets.ring(ctx, Colors.BG, 0xFF6B7280, 14));
        e.setOnEditorActionListener((v, a, ev) -> { applyTyped(); return false; });
        e.setOnFocusChangeListener((v, has) -> { if (!has && !refreshing) applyTyped(); });
        return e;
    }

    private void applyTyped() {
        if (hourField == null) return;
        boolean changed = false;
        try {
            int nh = Integer.parseInt(hourField.getText().toString().trim());
            if (nh >= 0 && nh <= 23 && nh != h) { h = nh; changed = true; }
        } catch (NumberFormatException ignored) { /* keep the old hour */ }
        try {
            int nm = Integer.parseInt(minField.getText().toString().trim());
            if (nm >= 0 && nm <= 59 && nm != m) { m = nm; changed = true; }
        } catch (NumberFormatException ignored) { /* keep the old minutes */ }
        if (changed) refresh();
    }
}
