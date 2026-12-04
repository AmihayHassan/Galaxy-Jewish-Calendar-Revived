package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/**
 * The slide and fade effects. Robolectric runs a view animation to its end inside any idle call, so the middle cannot be sampled:
 * each test checks how the effect starts (before idling), that it is not instant, and how it ends.
 */
@RunWith(RobolectricTestRunner.class)
public class AnimationTest extends AppDriver {
    private LocalDate other() { LocalDate d = LocalDate.now(); return d.getDayOfMonth() < 28 ? d.plusDays(1) : d.minusDays(1); }

    private View rowView(String start) {
        List<View> all = new ArrayList<>();
        walk(activity.getWindow().getDecorView(), all);
        for (View v : all) if (desc(v).startsWith(start)) return v;
        return null;
    }

    private static void walk(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) walk(((ViewGroup) v).getChildAt(i), out);
    }

    private void pick(LocalDate d) { need(AppFlowTest.cellLabel(d), false, 0).performClick(); } // no idle: the effect has only just started

    @Before public void start() throws Exception {
        launch(); // events are made with animations off, like the other tests
        tap("אירוע חדש");
        type("כותרת", "E2Eslide");
        tapExact("שמירה");
        assertTrue(has("האירוע הבא: E2Eslide"));
        ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 1f); // from here on the real animations
    }

    @Test public void eventRowSlidesOutWhenTheNewDayHasNoEventsAndBackIn() {
        View row = rowView("האירוע הבא");
        float shift = Motion.ROW_SHIFT_DP * density();
        pick(other());
        assertEquals("not instant: still shown", View.VISIBLE, row.getVisibility());
        assertEquals("starts in place", 0f, row.getTranslationY(), 0.5f);
        advance(500);
        assertEquals("hidden at the end", View.INVISIBLE, row.getVisibility());
        pick(LocalDate.now());
        assertEquals("slides back in: shown", View.VISIBLE, row.getVisibility());
        assertEquals("starts below its place", shift, row.getTranslationY(), 0.5f);
        assertEquals("starts clear", 0f, row.getAlpha(), 0.001f);
        advance(500);
        assertEquals(0f, row.getTranslationY(), 0.001f);
        assertEquals(1f, row.getAlpha(), 0.001f);
    }

    @Test public void tappingDaysWithEventsDoesNotMoveTheRow() {
        View row = rowView("האירוע הבא");
        row.setTranslationY(0);
        pick(LocalDate.now()); // same day again
        assertEquals(0f, row.getTranslationY(), 0.001f);
        assertEquals(1f, row.getAlpha(), 0.001f);
    }

    @Test public void aMonthSwipeChangesTheRowAtOnce() {
        View row = rowView("האירוע הבא");
        ViewGroup home = (ViewGroup) row.getParent().getParent();
        while (!(home instanceof HomeScreen)) home = (ViewGroup) home.getParent();
        List<View> all = new ArrayList<>();
        walk(home, all);
        View cell = null;
        for (View v : all) if (v instanceof CellView && v.isShown()) { cell = v; break; }
        int[] c = new int[2], h = new int[2];
        cell.getLocationInWindow(c);
        home.getLocationInWindow(h);
        float x = c[0] - h[0] + cell.getWidth() / 2f, y = c[1] - h[1] + cell.getHeight() / 2f;
        drag(home, x, y, x + home.getWidth() * 0.5f, y, 6, 200); // one finger-drag: swipe to another month, which has no events
        assertEquals("no slide for a swipe: hidden at once", View.INVISIBLE, row.getVisibility());
    }

    private float density() { return activity.getResources().getDisplayMetrics().density; }
}
