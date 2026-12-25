package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.LocalTime;
import java.util.Locale;
import com.galaxyjewishcalendar.revived.Today;
import java.util.function.IntConsumer;

/** Time picker sheet: drag/fling wheels, quick buttons and typed fields (with entry rules). Minutes since midnight in and out. */
public final class TimeSheet {
    private final Context ctx;
    private final Sheet sheet;
    private int h, m;
    private int shownH, shownM; // what the wheels show, to tell which way a change moved them
    private IntConsumer onPick;
    private EditText hourField, minField;
    private TextView heading; // the title; it also speaks the chosen time, so a screen reader hears one clean value after every change
    private String title;
    private Wheel hourWheel, minWheel;
    private boolean syncing; // guard: programmatic setText must not trigger the typing rules
    private int min, max; // the minutes of the day that may be chosen; all of them unless the caller narrows it
    private TextView range;
    private boolean snapped; // a value was moved inside the limits

    public TimeSheet(Context c, Sheet sheet) { ctx = c; this.sheet = sheet; }

    public void show(String title, int minutes, IntConsumer onPick) { show(title, minutes, 0, 1439, "", onPick); }

    /** The same, but nothing before {@code min} or after {@code max} can be chosen; {@code why} says so under the title. */
    public void show(String title, int minutes, int min, int max, String why, IntConsumer onPick) {
        this.min = min;
        this.max = max;
        minutes = Math.max(min, Math.min(max, minutes));
        h = minutes / 60;
        m = minutes % 60;
        this.onPick = onPick;
        shownH = h;
        shownM = m;
        build(title);
        range.setText(why);
        sync();
        sheet.show();
    }

    private static String two(int v) { return String.format(Locale.US, "%02d", v); }

    private boolean limited() { return min > 0 || max < 1439; }

    private boolean allowed(int minutes) { return minutes >= min && minutes <= max; }

    private void set(int minutes) {
        int t = limited() ? Math.max(min, Math.min(max, minutes)) : ((minutes % 1440) + 1440) % 1440; // limited: no way round midnight
        h = t / 60;
        m = t % 60;
        sync();
    }

    /** Pushes h and m into every view, in place (never rebuilds: that would kill a touch gesture). */
    private void sync() {
        if (!allowed(h * 60 + m)) { // typed, or an hour step onto the edge hour: the nearest time that may be chosen
            int t = Math.max(min, Math.min(max, h * 60 + m));
            h = t / 60;
            m = t % 60;
            snapped = true;
            Motion.nudge(range);
        }
        heading.setContentDescription(title + " " + two(h) + ":" + two(m));
        String[] hs = new String[5], ms = new String[5];
        for (int i = 0; i < 5; i++) {
            int hv = h + i - 2, mv = ((m + i - 2) % 60 + 60) % 60;
            hs[i] = limited() && (hv < min / 60 || hv > max / 60) ? "" : two((hv % 24 + 24) % 24);
            ms[i] = limited() && !allowed(h * 60 + mv) ? "" : two(mv); // what cannot be chosen is not offered
        }
        hourWheel.setLabels(hs, way(shownH, h, 24)); // a jump (a quick button, a typed value) glides the wheels the shorter way round
        minWheel.setLabels(ms, way(shownM, m, 60));
        shownH = h;
        shownM = m;
        syncing = true;
        if (!hourField.getText().toString().equals(two(h))) hourField.setText(two(h));
        if (!minField.getText().toString().equals(two(m))) minField.setText(two(m));
        syncing = false;
    }

    /** +1 / -1 / 0: which way a value on a clock of {@code n} steps moved, going the short way round. */
    static int way(int from, int to, int n) { return Integer.signum((to - from + n + n / 2) % n - n / 2); }

    private void build(String title) {
        LinearLayout b = sheet.body();
        b.removeAllViews();
        LinearLayout head = Widgets.row(ctx);
        this.title = title;
        heading = Widgets.text(ctx, Type.HEADING, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
        heading.setText(title);
        Ui.heading(heading);
        heading.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        head.addView(heading, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        b.addView(head);
        range = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        if (limited()) b.addView(range);
        Widgets.gap(ctx, b, 14);

        LinearLayout cols = new LinearLayout(ctx);
        cols.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); // time reads left to right
        hourWheel = new Wheel(ctx, "שעות", d -> {
            if (limited() && (h + d < min / 60 || h + d > max / 60)) return false;
            h = ((h + d) % 24 + 24) % 24;
            sync();
            return true;
        });
        minWheel = new Wheel(ctx, "דקות", d -> { // minutes wrap without carrying into the hour
            int next = ((m + d) % 60 + 60) % 60;
            if (!allowed(h * 60 + next)) return false;
            m = next;
            sync();
            return true;
        });
        cols.addView(hourWheel, Widgets.weight(ctx, 1, -1, 4));
        cols.addView(minWheel, Widgets.weight(ctx, 1, -1, 4));
        b.addView(Widgets.wheelBand(ctx, cols));
        Widgets.gap(ctx, b, 14);

        LinearLayout quick = Widgets.row(ctx);
        quick.addView(quickButton("עכשיו", () -> { LocalTime n = Today.time(); set(n.getHour() * 60 + n.getMinute()); }), Widgets.weight(ctx, 1, 48, 4));
        quick.addView(quickButton("+15 דק׳", () -> set(h * 60 + m + 15)), Widgets.weight(ctx, 1, 48, 4));
        quick.addView(quickButton("+שעה", () -> set(h * 60 + m + 60)), Widgets.weight(ctx, 1, 48, 4));
        b.addView(quick);
        Widgets.gap(ctx, b, 14);

        TextView tl = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_DIM, Typeface.DEFAULT);
        tl.setText("הקלדת שעה");
        b.addView(tl);
        Widgets.gap(ctx, b, 6);
        LinearLayout typed = Widgets.row(ctx);
        typed.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        typed.setGravity(Gravity.CENTER);
        hourField = field("שעה", true);
        minField = field("דקות", false);
        typed.addView(hourField, new LinearLayout.LayoutParams(Ui.dpi(ctx, 96), Ui.dpi(ctx, 56)));
        TextView colon = Widgets.text(ctx, Type.LARGE, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
        colon.setText(":");
        colon.setPadding(Ui.dpi(ctx, 8), 0, Ui.dpi(ctx, 8), 0);
        typed.addView(colon);
        typed.addView(minField, new LinearLayout.LayoutParams(Ui.dpi(ctx, 96), Ui.dpi(ctx, 56)));
        b.addView(typed);
        Widgets.gap(ctx, b, 18);

        LinearLayout actions = Widgets.row(ctx);
        TextView cancel = Widgets.outline(ctx, "ביטול", Colors.ON_SURFACE, 52);
        cancel.setOnClickListener(v -> sheet.dismiss());
        actions.addView(cancel, Widgets.weight(ctx, 1, 52, 5));
        TextView ok = Widgets.primary(ctx, "אישור", 52);
        ok.setOnClickListener(v -> {
            snapped = false;
            commit(true);
            commit(false);
            if (snapped) return; // the typed time was moved: show it, don't take it behind the user's back
            int r = h * 60 + m;
            sheet.dismiss();
            onPick.accept(r);
        });
        actions.addView(ok, Widgets.weight(ctx, 1, 52, 5));
        b.addView(actions);
    }

    private TextView quickButton(String label, Runnable r) {
        TextView t = Widgets.outline(ctx, label, Colors.ON_SURFACE, 48);
        t.setTextSize(Type.BODY);
        t.setOnClickListener(v -> r.run());
        return t;
    }

    private EditText field(String description, boolean hour) {
        final int max = hour ? 23 : 59;
        EditText e = new EditText(ctx);
        e.setContentDescription(description);
        e.setTextSize(Type.LARGE);
        e.setTypeface(Typeface.DEFAULT_BOLD);
        e.setTextColor(Colors.ON_SURFACE);
        e.setGravity(Gravity.CENTER);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        e.setSelectAllOnFocus(true);
        e.setBackground(Widgets.ring(ctx, Colors.SURFACE, Colors.OUTLINE, 14));
        e.setOnClickListener(v -> e.selectAll()); // a second tap would otherwise park the cursor and block typing
        e.setFilters(new InputFilter[] { (src, s, en, dest, ds, de) -> {
            if (src.length() == 0) return null; // deletion
            if (hour && ":".contentEquals(src)) { minField.post(minField::requestFocus); return ""; }
            String base = dest.subSequence(0, ds).toString() + dest.subSequence(de, dest.length());
            String r = base.length() == ds ? TimeTyping.insert(base, src, max) : null;
            if (r == null) Motion.nudge(e);
            return r == null ? "" : r.substring(ds);
        } });
        e.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void afterTextChanged(Editable s) {
                if (syncing || s.length() != 2) return;
                if (hour) h = Integer.parseInt(s.toString()); else m = Integer.parseInt(s.toString());
                sync();
                if (hour) minField.post(minField::requestFocus);
            }
        });
        e.setOnFocusChangeListener((v, has) -> { if (!has) commit(hour); });
        e.setOnEditorActionListener((v, a, ev) -> { commit(hour); return false; });
        if (!hour) {
            e.setOnKeyListener((v, code, ev) -> {
                if (code == KeyEvent.KEYCODE_DEL && ev.getAction() == KeyEvent.ACTION_DOWN && e.length() == 0) {
                    hourField.requestFocus();
                    return true;
                }
                return false;
            });
        }
        return e;
    }

    /** Takes a field's text (single digit gets padded, empty or invalid keeps the old value) and shows the result everywhere. */
    private void commit(boolean hour) {
        EditText f = hour ? hourField : minField;
        int max = hour ? 23 : 59;
        try {
            int v = Integer.parseInt(f.getText().toString().trim());
            if (v <= max) { if (hour) h = v; else m = v; }
        } catch (NumberFormatException ignored) { /* empty: restore below */ }
        syncing = true;
        f.setText(two(hour ? h : m));
        syncing = false;
        sync();
    }
}
