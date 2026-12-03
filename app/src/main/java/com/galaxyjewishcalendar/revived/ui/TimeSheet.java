package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.text.Editable;
import android.text.InputFilter;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.LocalTime;
import java.util.Locale;
import java.util.function.IntConsumer;

/** Time picker sheet: drag/fling wheels, quick buttons and typed fields (with entry rules). Minutes since midnight in and out. */
public final class TimeSheet {
    private final Context ctx;
    private final Sheet sheet;
    private int h, m;
    private IntConsumer onPick;
    private EditText hourField, minField;
    private TextView big;
    private Wheel hourWheel, minWheel;
    private boolean syncing; // guard: programmatic setText must not trigger the typing rules

    public TimeSheet(Context c, Sheet sheet) { ctx = c; this.sheet = sheet; }

    public void show(String title, int minutes, IntConsumer onPick) {
        h = minutes / 60;
        m = minutes % 60;
        this.onPick = onPick;
        build(title);
        sync();
        sheet.show();
    }

    private static String two(int v) { return String.format(Locale.US, "%02d", v); }

    private void set(int minutes) {
        int t = ((minutes % 1440) + 1440) % 1440;
        h = t / 60;
        m = t % 60;
        sync();
    }

    /** Pushes h and m into every view, in place (never rebuilds: that would kill a touch gesture). */
    private void sync() {
        big.setText(two(h) + ":" + two(m));
        String[] hs = new String[5], ms = new String[5];
        for (int i = 0; i < 5; i++) {
            hs[i] = two(((h + i - 2) % 24 + 24) % 24);
            ms[i] = two(((m + i - 2) % 60 + 60) % 60);
        }
        hourWheel.setLabels(hs);
        minWheel.setLabels(ms);
        syncing = true;
        if (!hourField.getText().toString().equals(two(h))) hourField.setText(two(h));
        if (!minField.getText().toString().equals(two(m))) minField.setText(two(m));
        syncing = false;
    }

    private void build(String title) {
        LinearLayout b = sheet.body();
        b.removeAllViews();
        LinearLayout head = Widgets.row(ctx);
        TextView t = Widgets.text(ctx, 20, Colors.WHITE, Typeface.DEFAULT_BOLD);
        t.setText(title);
        Ui.heading(t);
        head.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        big = Widgets.text(ctx, 20, Colors.ACCENT, Typeface.DEFAULT_BOLD);
        big.setTextDirection(View.TEXT_DIRECTION_LTR);
        big.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        head.addView(big);
        b.addView(head);
        Widgets.gap(ctx, b, 14);

        LinearLayout cols = new LinearLayout(ctx);
        cols.setLayoutDirection(View.LAYOUT_DIRECTION_LTR); // time reads left to right
        hourWheel = new Wheel(ctx, "שעות", d -> { h = ((h + d) % 24 + 24) % 24; sync(); });
        minWheel = new Wheel(ctx, "דקות", d -> { m = ((m + d) % 60 + 60) % 60; sync(); }); // minutes wrap without carrying into the hour
        cols.addView(hourWheel, Widgets.weight(ctx, 1, -1, 4));
        cols.addView(minWheel, Widgets.weight(ctx, 1, -1, 4));
        b.addView(Widgets.wheelBand(ctx, cols));
        Widgets.gap(ctx, b, 14);

        LinearLayout quick = Widgets.row(ctx);
        quick.addView(quickButton("עכשיו", () -> { LocalTime n = LocalTime.now(); set(n.getHour() * 60 + n.getMinute()); }), Widgets.weight(ctx, 1, 48, 4));
        quick.addView(quickButton("+15 דק׳", () -> set(h * 60 + m + 15)), Widgets.weight(ctx, 1, 48, 4));
        quick.addView(quickButton("+שעה", () -> set(h * 60 + m + 60)), Widgets.weight(ctx, 1, 48, 4));
        b.addView(quick);
        Widgets.gap(ctx, b, 14);

        TextView tl = Widgets.text(ctx, 14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
        tl.setText("הקלדת שעה");
        b.addView(tl);
        Widgets.gap(ctx, b, 6);
        LinearLayout typed = Widgets.row(ctx);
        typed.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        typed.setGravity(Gravity.CENTER);
        hourField = field("שעה", true);
        minField = field("דקות", false);
        typed.addView(hourField, new LinearLayout.LayoutParams(Ui.dpi(ctx, 96), Ui.dpi(ctx, 56)));
        TextView colon = Widgets.text(ctx, 22, Colors.WHITE, Typeface.DEFAULT_BOLD);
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
        ok.setOnClickListener(v -> { commit(true); commit(false); int r = h * 60 + m; sheet.dismiss(); onPick.accept(r); });
        actions.addView(ok, Widgets.weight(ctx, 1, 52, 5));
        b.addView(actions);
    }

    private TextView quickButton(String label, Runnable r) {
        TextView t = Widgets.outline(ctx, label, Colors.WHITE, 48);
        t.setTextSize(15);
        t.setOnClickListener(v -> r.run());
        return t;
    }

    private EditText field(String description, boolean hour) {
        final int max = hour ? 23 : 59;
        EditText e = new EditText(ctx);
        e.setContentDescription(description);
        e.setTextSize(22);
        e.setTypeface(Typeface.DEFAULT_BOLD);
        e.setTextColor(Colors.WHITE);
        e.setGravity(Gravity.CENTER);
        e.setSingleLine(true);
        e.setInputType(InputType.TYPE_CLASS_NUMBER);
        e.setImeOptions(EditorInfo.IME_ACTION_DONE);
        e.setSelectAllOnFocus(true);
        e.setBackground(Widgets.ring(ctx, Colors.BG, 0xFF6B7280, 14));
        e.setOnClickListener(v -> e.selectAll()); // a second tap would otherwise park the cursor and block typing
        e.setFilters(new InputFilter[] { (src, s, en, dest, ds, de) -> {
            if (src.length() == 0) return null; // deletion
            if (hour && ":".contentEquals(src)) { minField.post(minField::requestFocus); return ""; }
            String base = dest.subSequence(0, ds).toString() + dest.subSequence(de, dest.length());
            String r = base.length() == ds ? TimeTyping.insert(base, src, max) : null;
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

    /** Five-row wheel: drag (40 dp per step, down = previous value) with a short fling, tap a neighbour, or TalkBack scroll actions. */
    private static final class Wheel extends LinearLayout {
        private static final int ROWS = 5;
        private final TextView[] rows = new TextView[ROWS];
        private final IntConsumer onStep;
        private final String name;
        private final int stepPx, slop;
        private VelocityTracker tracker;
        private float downY, lastY, acc;
        private boolean dragging;
        private int flingLeft, flingTotal, flingDir;
        private final Runnable fling = new Runnable() {
            @Override public void run() {
                if (flingLeft <= 0) return;
                onStep.accept(flingDir);
                flingLeft--;
                if (flingLeft > 0) postDelayed(this, 25 + 20L * (flingTotal - flingLeft) / flingTotal); // slows from 25 to ~45 ms
            }
        };

        Wheel(Context c, String name, IntConsumer onStep) {
            super(c);
            this.name = name;
            this.onStep = onStep;
            stepPx = Ui.dpi(c, 40);
            slop = ViewConfiguration.get(c).getScaledTouchSlop();
            setOrientation(VERTICAL);
            setContentDescription(name);
            for (int i = 0; i < ROWS; i++) {
                int off = i - 2;
                TextView t = Widgets.text(c, off == 0 ? 24 : 19, off == 0 ? Colors.WHITE : Math.abs(off) == 1 ? Colors.GRAY : 0xFF8A93A3,
                        off == 0 ? Typeface.DEFAULT_BOLD : Widgets.medium());
                t.setGravity(Gravity.CENTER);
                t.setSingleLine(true);
                t.setFontFeatureSettings("tnum");
                t.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
                rows[i] = t;
                addView(t, new LayoutParams(LayoutParams.MATCH_PARENT, stepPx));
            }
        }

        void setLabels(String[] labels) {
            for (int i = 0; i < ROWS; i++) rows[i].setText(labels[i]);
            setContentDescription(name + " " + labels[2]);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    removeCallbacks(fling);
                    flingLeft = 0;
                    downY = lastY = e.getY();
                    acc = 0;
                    dragging = false;
                    release();
                    tracker = VelocityTracker.obtain();
                    tracker.addMovement(e);
                    getParent().requestDisallowInterceptTouchEvent(true);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if (tracker == null) return true;
                    tracker.addMovement(e);
                    if (!dragging && Math.abs(e.getY() - downY) > slop) dragging = true;
                    if (!dragging) return true;
                    acc += e.getY() - lastY;
                    lastY = e.getY();
                    while (acc >= stepPx) { acc -= stepPx; onStep.accept(-1); }
                    while (acc <= -stepPx) { acc += stepPx; onStep.accept(1); }
                    return true;
                case MotionEvent.ACTION_UP:
                    if (tracker == null) return true;
                    if (dragging) {
                        tracker.addMovement(e);
                        tracker.computeCurrentVelocity(1000);
                        float v = tracker.getYVelocity();
                        flingTotal = flingLeft = Math.min(15, (int) (Math.abs(v) / (stepPx * 6)));
                        flingDir = v > 0 ? -1 : 1;
                        if (flingLeft > 0) postDelayed(fling, 25);
                    } else {
                        int off = (int) (downY / stepPx) - 2;
                        for (int i = 0; i < Math.abs(off); i++) onStep.accept(off < 0 ? -1 : 1);
                    }
                    release();
                    return true;
                case MotionEvent.ACTION_CANCEL:
                    release();
                    return true;
                default:
                    return true;
            }
        }

        private void release() {
            if (tracker != null) { tracker.recycle(); tracker = null; }
        }

        @Override protected void onDetachedFromWindow() {
            removeCallbacks(fling);
            super.onDetachedFromWindow();
        }

        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(info);
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_FORWARD);
            info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SCROLL_BACKWARD);
        }

        @Override public boolean performAccessibilityAction(int action, android.os.Bundle args) {
            if (action == AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) { onStep.accept(1); return true; }
            if (action == AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD) { onStep.accept(-1); return true; }
            return super.performAccessibilityAction(action, args);
        }
    }
}
