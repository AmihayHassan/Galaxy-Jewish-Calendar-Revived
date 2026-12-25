package com.galaxyjewishcalendar.revived.ui;

import com.galaxyjewishcalendar.revived.Today;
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
    private LocalDate other() { LocalDate d = Today.date(); return d.getDayOfMonth() < 27 ? d.plusDays(2) : d.minusDays(2); } // two days away: an event made just before midnight runs one hour into the next day

    private View rowView(String start) {
        List<View> all = new ArrayList<>();
        walk(activity.getWindow().getDecorView(), all);
        for (View v : all) if (desc(v).startsWith(start)) return v;
        return null;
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
        float shift = Motion.CARD_SHIFT_DP * density();
        pick(other());
        assertEquals("not instant: still shown", View.VISIBLE, row.getVisibility());
        assertEquals("starts in place", 0f, row.getTranslationX(), 0.5f);
        advance(500);
        assertEquals("hidden at the end", View.INVISIBLE, row.getVisibility());
        pick(Today.date());
        assertEquals("slides back in: shown", View.VISIBLE, row.getVisibility());
        float back = other().isAfter(Today.date()) ? shift : -shift; // coming back to an earlier day: from the right
        assertEquals("starts beside its place, on the side of the earlier/later day", back, row.getTranslationX(), 0.5f);
        assertEquals("starts clear", 0f, row.getAlpha(), 0.001f);
        advance(500);
        assertEquals(0f, row.getTranslationX(), 0.001f);
        assertEquals(1f, row.getAlpha(), 0.001f);
    }

    @Test public void tappingDaysWithEventsDoesNotMoveTheRow() {
        View row = rowView("האירוע הבא");
        row.setTranslationX(0);
        pick(Today.date()); // same day again
        assertEquals(0f, row.getTranslationX(), 0.001f);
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

    @Test public void pickedDayFadesInAndTheOldOneFadesOut() {
        CellView old = (CellView) need(AppFlowTest.cellLabel(Today.date()), false, 0);
        CellView next = (CellView) need(AppFlowTest.cellLabel(other()), false, 0);
        assertEquals(1f, old.selection(), 0.001f);
        assertEquals(0f, next.selection(), 0.001f);
        pick(other());
        assertEquals("new day starts clear: not instant", 0f, next.selection(), 0.001f);
        assertEquals("old day starts fully selected: not instant", 1f, old.selection(), 0.001f);
        advance(400);
        assertEquals(1f, next.selection(), 0.001f);
        assertEquals(0f, old.selection(), 0.001f);
    }

    @Test public void messageBarSlidesInAndOutAndSurvivesAQuickSecondMessage() {
        Snack snack = new Snack(activity);
        ((ViewGroup) activity.getWindow().getDecorView()).addView(snack);
        View bar = snack.getChildAt(0);
        snack.show("one", null);
        assertEquals("starts below its place", Motion.SNACK_SHIFT_DP * density(), bar.getTranslationY(), 0.5f);
        assertEquals(0f, bar.getAlpha(), 0.001f);
        advance(400);
        assertEquals(0f, bar.getTranslationY(), 0.001f);
        assertEquals(1f, bar.getAlpha(), 0.001f);
        need("סגור הודעה").performClick(); // close: starts the slide out
        assertEquals("not instant", View.VISIBLE, snack.getVisibility());
        snack.show("two", null); // a new message while the old one is leaving must stay
        advance(1000);
        assertEquals(View.VISIBLE, snack.getVisibility());
        assertEquals(1f, bar.getAlpha(), 0.001f);
        advance(3500);
        assertEquals("gone after its time", View.GONE, snack.getVisibility());
    }

    @Test public void buttonsDipWhilePressedAndSpringBack() {
        View plus = need("אירוע חדש", true, 0);
        long t = android.os.SystemClock.uptimeMillis();
        dispatch(plus, android.view.MotionEvent.ACTION_DOWN, t, t, 5, 5);
        assertEquals("not instant", 1f, plus.getScaleX(), 0.001f);
        advance(300);
        assertEquals(Motion.PRESS_SCALE, plus.getScaleX(), 0.001f);
        dispatch(plus, android.view.MotionEvent.ACTION_CANCEL, t, t + 300, 5, 5); // finger slides off: still springs back
        advance(300);
        assertEquals(1f, plus.getScaleX(), 0.001f);
        assertEquals(1f, plus.getScaleY(), 0.001f);
    }

    @Test public void aTapFasterThanOneFrameDoesNotLeaveTheButtonShrunk() {
        View plus = need("אירוע חדש", true, 0);
        long t = android.os.SystemClock.uptimeMillis();
        dispatch(plus, android.view.MotionEvent.ACTION_DOWN, t, t, 5, 5);
        dispatch(plus, android.view.MotionEvent.ACTION_UP, t, t, 5, 5); // a screen reader's double tap, or adb: no frame in between
        advance(500);
        assertEquals(1f, plus.getScaleX(), 0.001f);
    }

    private float density() { return activity.getResources().getDisplayMetrics().density; }
}
