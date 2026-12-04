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
