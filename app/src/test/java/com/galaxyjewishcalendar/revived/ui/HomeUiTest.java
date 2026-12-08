package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import com.galaxyjewishcalendar.revived.MainActivity;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;

/** The real app on the JVM (no phone): launch, month swipe and wheel drag. Animations are off, so every change is instant. */
@RunWith(RobolectricTestRunner.class)
public class HomeUiTest {
    private Activity activity;

    @Before public void setUp() throws Exception {
        ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 0f); // Motion then changes state at once
        activity = Robolectric.buildActivity(MainActivity.class).setup().get();
    }

    private static View find(View v, java.util.function.Predicate<View> p) {
        if (p.test(v)) return v;
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) { View r = find(g.getChildAt(i), p); if (r != null) return r; }
        }
        return null;
    }

    private View root() { return activity.getWindow().getDecorView(); }

    private static void drag(View v, float x0, float y0, float x1, float y1, int steps, long ms) {
        long t0 = SystemClock.uptimeMillis();
        v.dispatchTouchEvent(MotionEvent.obtain(t0, t0, MotionEvent.ACTION_DOWN, x0, y0, 0));
        for (int i = 1; i <= steps; i++) {
            long t = t0 + ms * i / steps;
            v.dispatchTouchEvent(MotionEvent.obtain(t0, t, MotionEvent.ACTION_MOVE, x0 + (x1 - x0) * i / steps, y0 + (y1 - y0) * i / steps, 0));
        }
        v.dispatchTouchEvent(MotionEvent.obtain(t0, t0 + ms, MotionEvent.ACTION_UP, x1, y1, 0));
    }

    @Test public void launchShowsHome() {
        assertNotNull(find(root(), v -> "זמני היום".contentEquals(v.getContentDescription() == null ? "" : v.getContentDescription())));
    }

    @Test public void swipeMovesTheMonth() {
        HomeScreen home = (HomeScreen) find(root(), v -> v instanceof HomeScreen);
        assertNotNull(home);
        assertTrue("home screen was not laid out", home.getWidth() > 0);
        java.time.LocalDate before = home.selectedDate();
        float w = home.getWidth();
        View cell = find(home, v -> v instanceof CellView && v.isShown()); // start the drag on a day cell, like a finger would
        assertNotNull(cell);
        int[] c = new int[2], h = new int[2];
        cell.getLocationInWindow(c);
        home.getLocationInWindow(h);
        float x = c[0] - h[0] + cell.getWidth() / 2f, y = c[1] - h[1] + cell.getHeight() / 2f;
        drag(home, x, y, x + w * 0.5f, y, 6, 200); // finger right
        long days = ChronoUnit.DAYS.between(before, home.selectedDate());
        assertTrue("selected day moved by " + days + " days", days >= 25 && days <= 35);
    }

    private static String cellsOf(List<com.galaxyjewishcalendar.revived.calendar.MonthModel.Cell> cells) {
        StringBuilder b = new StringBuilder();
        for (com.galaxyjewishcalendar.revived.calendar.MonthModel.Cell c : cells)
            b.append(c.date).append('|').append(c.main).append('|').append(c.sub).append('|').append(c.label).append('|').append(c.kind).append('|').append(c.selected).append('\n');
        return b.toString();
    }

    private static void collect(View v, List<com.galaxyjewishcalendar.revived.calendar.MonthModel.Cell> out) {
        if (v instanceof CellView && v.isShown() && ((CellView) v).cell() != null) out.add(((CellView) v).cell());
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) collect(((ViewGroup) v).getChildAt(i), out);
    }

    /** The month shown after a swipe is the one built ahead in the background: it must equal a month built on the spot, in both directions, whether or not the background build had finished. */
    @Test public void monthShownAfterSwipeEqualsAFreshBuild() throws Exception {
        HomeScreen home = (HomeScreen) find(root(), v -> v instanceof HomeScreen);
        View cell = find(home, v -> v instanceof CellView && v.isShown());
        int[] c = new int[2], h = new int[2];
        cell.getLocationInWindow(c);
        home.getLocationInWindow(h);
        float x = c[0] - h[0] + cell.getWidth() / 2f, y = c[1] - h[1] + cell.getHeight() / 2f, w = home.getWidth();
        for (int i = 0; i < 6; i++) {
            if (i % 2 == 1) Thread.sleep(300); // every other swipe finds the month already built
            org.robolectric.shadows.ShadowLooper.idleMainLooper(1, java.util.concurrent.TimeUnit.SECONDS); // the next gesture starts later than the last
            float dir = i < 3 ? 1 : -1;
            java.time.LocalDate was = home.selectedDate();
            drag(home, x, y, x + dir * w * 0.5f, y, 6, 200);
            assertTrue("swipe " + i + " moved a month", Math.abs(ChronoUnit.DAYS.between(was, home.selectedDate())) >= 25);
            com.galaxyjewishcalendar.revived.calendar.MonthModel.Mode mode = home.mode();
            com.galaxyjewishcalendar.revived.calendar.MonthModel fresh = com.galaxyjewishcalendar.revived.calendar.MonthModel.build(mode,
                    com.galaxyjewishcalendar.revived.calendar.MonthModel.monthStart(mode, home.selectedDate()), home.selectedDate(), com.galaxyjewishcalendar.revived.Today.date());
            List<com.galaxyjewishcalendar.revived.calendar.MonthModel.Cell> shown = new ArrayList<>();
            collect(home, shown);
            assertEquals("swipe " + i, cellsOf(fresh.cells), cellsOf(shown));
        }
    }

    @Test public void wheelDragStepsAndStopsAtTheEnd() {
        List<Integer> steps = new ArrayList<>();
        boolean[] atEnd = {false};
        android.widget.FrameLayout parent = new android.widget.FrameLayout(activity);
        Wheel wheel = new Wheel(activity, "שעות", d -> { steps.add(d); return !atEnd[0]; });
        parent.addView(wheel);
        wheel.measure(View.MeasureSpec.makeMeasureSpec(300, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(1000, View.MeasureSpec.AT_MOST));
        wheel.layout(0, 0, wheel.getMeasuredWidth(), wheel.getMeasuredHeight());
        float row = wheel.getMeasuredHeight() / 5f;
        drag(wheel, 100, row * 2, 100, row * 2 + row * 3.2f, 8, 600); // slow drag down about 3 rows = 3 steps back
        assertEquals(List.of(-1, -1, -1), steps);
        steps.clear();
        atEnd[0] = true;
        long t0 = SystemClock.uptimeMillis();
        wheel.dispatchTouchEvent(MotionEvent.obtain(t0, t0, MotionEvent.ACTION_DOWN, 100, row * 2, 0));
        for (int i = 1; i <= 6; i++) wheel.dispatchTouchEvent(MotionEvent.obtain(t0, t0 + 60 * i, MotionEvent.ACTION_MOVE, 100, row * 2 + row * 0.25f * i, 0));
        assertTrue("wheel should stretch at the end of its range", wheel.getTranslationY() > 0);
        assertTrue("stretch stays small", wheel.getTranslationY() < row);
        wheel.dispatchTouchEvent(MotionEvent.obtain(t0, t0 + 400, MotionEvent.ACTION_UP, 100, row * 3.5f, 0));
        assertEquals("wheel springs back", 0f, wheel.getTranslationY(), 0.01f);
    }
}
