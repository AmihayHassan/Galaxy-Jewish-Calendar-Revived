package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Intent;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.MainActivity;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.update.UpdateCheck;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.After;
import org.junit.Before;
import org.robolectric.Robolectric;
import org.robolectric.android.controller.ActivityController;

/**
 * Drives the real app on the JVM the way the phone harness (tools/e2e) does: finds views the way a screen reader sees them
 * (top layer only), by text or content description, and taps, types and drags. Animations are off, so every change is instant.
 */
public abstract class AppDriver {
    protected ActivityController<MainActivity> controller;
    protected Activity activity;

    private java.util.TimeZone phoneZone;

    @Before public void animationsOff() throws Exception {
        phoneZone = java.util.TimeZone.getDefault();
        java.util.TimeZone.setDefault(java.util.TimeZone.getTimeZone("Asia/Jerusalem")); // the tests live in Israel, wherever they run
        ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 0f); // Motion then changes state at once
        UpdateCheck.offline = true; // no real request to GitHub from a test
        Today.use(Clock.fixed(Instant.parse("2026-12-15T09:00:00Z"), ZoneId.of("Asia/Jerusalem"))); // mid-month, so no test depends on the real date
    }

    @After public void realClock() { Today.use(null); UpdateCheck.offline = false; java.util.TimeZone.setDefault(phoneZone); Colors.apply(Colors.DARK, false, true); }

    /** Nothing is on in a fresh install; most learning tests start from all 15 cycles on. */
    protected void allCyclesOn() {
        java.util.Set<String> all = new java.util.HashSet<>();
        for (com.galaxyjewishcalendar.revived.calendar.DailyLearning.Cycle c : com.galaxyjewishcalendar.revived.calendar.DailyLearning.Cycle.values()) all.add(c.id);
        new com.galaxyjewishcalendar.revived.Prefs(org.robolectric.RuntimeEnvironment.getApplication()).setLearningShown(all);
    }

    protected void launch() { launch(new Intent()); }

    protected void launch(Intent intent) {
        controller = Robolectric.buildActivity(MainActivity.class, intent).setup();
        activity = controller.get();
        idle();
    }

    /** Close and reopen the app (a restart keeps the saved data). */
    protected void restart() {
        controller.pause().stop().destroy();
        launch();
    }

    protected void idle() { shadowOf(Looper.getMainLooper()).idle(); }

    /** Moves the clock forward and runs what became due (a message bar going away on its own, for instance). */
    protected void advance(long ms) { shadowOf(Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(ms)); }

    // ---------- finding ----------
    protected List<View> screen() {
        List<View> out = new ArrayList<>();
        collect(activity.getWindow().getDecorView(), out);
        out.removeIf(v -> !v.isShown());
        return out;
    }

    private static void collect(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) {
            ArrayList<View> kids = new ArrayList<>();
            ((ViewGroup) v).addChildrenForAccessibility(kids);
            for (View k : kids) collect(k, out);
        }
    }

    /** {@code v} and everything inside it, in drawing order (all() lists only what is shown). */
    protected static void walk(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) walk(((ViewGroup) v).getChildAt(i), out);
    }

    protected static String text(View v) { return v instanceof TextView && ((TextView) v).getText() != null ? ((TextView) v).getText().toString() : ""; }

    protected static String desc(View v) { return v.getContentDescription() == null ? "" : v.getContentDescription().toString(); }

    private static boolean matches(View v, String label, boolean exact) {
        String t = text(v), d = desc(v);
        return exact ? t.equals(label) || d.equals(label) : t.contains(label) || d.contains(label);
    }

    protected List<View> findAll(String label, boolean exact) {
        List<View> r = new ArrayList<>();
        for (View v : screen()) if (matches(v, label, exact)) r.add(v);
        return r;
    }

    protected boolean has(String label) { return !findAll(label, false).isEmpty(); }

    protected boolean hasExact(String label) { return !findAll(label, true).isEmpty(); }

    protected View need(String label) { return need(label, false, 0); }

    protected View need(String label, boolean exact, int index) {
        List<View> r = findAll(label, exact);
        assertNotNull("not on screen: " + label + "\n" + dump(), r.size() > index ? r.get(index) : null);
        return r.get(index);
    }

    /** The view with exactly this content description (a typed field or a wheel, say). */
    protected View byDesc(String d) {
        for (View v : screen()) if (desc(v).equals(d)) return v;
        throw new AssertionError("no view described " + d + "\n" + dump());
    }

    protected String dump() {
        StringBuilder b = new StringBuilder();
        for (View v : screen()) if (!text(v).isEmpty() || !desc(v).isEmpty()) b.append(v.getClass().getSimpleName()).append(" text='").append(text(v)).append("' desc='").append(desc(v)).append("'\n");
        return b.toString();
    }

    // ---------- acting ----------
    protected void tap(String label) { tap(label, false, 0); }

    protected void tapExact(String label) { tap(label, true, 0); }

    /** A row of the settings list, reached the way a person does: the menu, then Settings. */
    protected void tapInSettings(String label) {
        tapExact("עוד");
        tapExact("הגדרות");
        tap(label);
    }

    /** A row of the events screen in Settings (export, import): the menu, Settings, "ייבוא וייצוא אירועים", then the row. */
    protected void tapInEvents(String label) {
        tapInSettings("גיבוי ושחזור אירועים");
        tap(label);
    }

    /** One of the Settings screens (display, Shabbat, updates): the menu, Settings, then its row in the list. */
    protected void openSettingsPage(String title) {
        tapInSettings(title);
        idle();
    }

    /** Taps the index-th match that can be clicked (a heading with the same words is skipped, like a finger would). */
    protected void tap(String label, boolean exact, int index) {
        List<View> hits = new ArrayList<>();
        List<View> found = findAll(label, exact);
        for (View v : found) if (v.isClickable()) hits.add(v); // the button itself first, then a label inside a clickable row
        for (View v : found) if (!v.isClickable() && clickable(v) != null && !(v.getParent() instanceof android.widget.ScrollView)) hits.add(v);
        assertTrue("nothing to tap: " + label + (char) 10 + dump(), hits.size() > index);
        tapView(hits.get(index));
    }

    private static View clickable(View v) {
        for (View c = v; c != null; c = c.getParent() instanceof View ? (View) c.getParent() : null) if (c.isClickable()) return c;
        return null;
    }

    protected void tapView(View v) {
        System.out.println("  tap " + (text(v).isEmpty() ? desc(v) : text(v)).replace((char) 10, ' ')); // shown with -PtestLog
        View c = clickable(v);
        assertNotNull("nothing clickable at " + text(v) + desc(v), c);
        c.performClick();
        idle();
    }

    /** Types like a keyboard: replaces the selection (a field that selects all on tap is overwritten). */
    protected void type(String field, String s) {
        EditText e = (EditText) byDesc(field);
        e.requestFocus();
        for (char ch : s.toCharArray()) {
            android.text.Editable t = e.getText();
            int a = e.getSelectionStart(), b = e.getSelectionEnd();
            if (a < 0) a = b = t.length();
            int at = Math.min(a, b);
            t.replace(at, Math.max(a, b), String.valueOf(ch));
            if (e.getText() == t && at + 1 <= t.length()) android.text.Selection.setSelection(t, at + 1); // like a keyboard: cursor after the typed letter
            idle();
        }
    }

    /** Types into whichever field has the focus now (the app may have moved it on its own). */
    protected void typeFocused(String s) {
        for (View f : screen()) if (f instanceof EditText && f.isFocused()) { type(desc(f), s); return; }
        throw new AssertionError("no field has the focus" + (char) 10 + dump());
    }

    /** A touch on a field: it takes the focus, then the click (a time field selects all its text). */
    protected void tapField(String d) { View f = byDesc(d); f.requestFocus(); tapView(f); }

    protected String fieldText(String d) { return text(byDesc(d)); }

    protected void back() { activity.onBackPressed(); idle(); }

    protected void dispatch(View v, int action, long t0, long t, float x, float y) {
        v.dispatchTouchEvent(MotionEvent.obtain(t0, t, action, x, y, 0));
    }

    /** A finger drag inside {@code v} (coordinates are the view's own). */
    protected void drag(View v, float x0, float y0, float x1, float y1, int steps, long ms) {
        long t0 = SystemClock.uptimeMillis();
        dispatch(v, MotionEvent.ACTION_DOWN, t0, t0, x0, y0);
        for (int i = 1; i <= steps; i++) dispatch(v, MotionEvent.ACTION_MOVE, t0, t0 + ms * i / steps, x0 + (x1 - x0) * i / steps, y0 + (y1 - y0) * i / steps);
        dispatch(v, MotionEvent.ACTION_UP, t0, t0 + ms, x1, y1);
        idle();
    }
}
