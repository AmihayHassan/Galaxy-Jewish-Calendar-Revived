package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** Where a sideways swipe works: the calendar moves months, the bottom card moves days, the event row pages through events. */
@RunWith(RobolectricTestRunner.class)
public class SwipeTest extends AppDriver {
    private HomeScreen home;
    private SwipeCard card;

    private static void walk(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) walk(((ViewGroup) v).getChildAt(i), out);
    }

    private <T extends View> T first(Class<T> type, View in) {
        List<View> all = new ArrayList<>();
        walk(in, all);
        for (View v : all) if (type.isInstance(v) && v.isShown()) return type.cast(v);
        return null;
    }

    private View row() {
        List<View> all = new ArrayList<>();
        walk(card, all);
        for (View v : all) if (v.getParent() == card && v.isClickable() && v.getVisibility() == View.VISIBLE && desc(v).contains("האירועים")) return v;
        return null;
    }

    @Before public void start() {
        launch();
        home = first(HomeScreen.class, activity.getWindow().getDecorView());
        card = first(SwipeCard.class, home);
        assertTrue(home != null && card != null);
    }

    private void newEvent(String title) {
        tap("אירוע חדש");
        type("כותרת", title);
        tapExact("שמירה");
    }

    /** Finger drag inside the card, at height y; right = forward. */
    private void swipeCard(float y, boolean right) {
        float w = card.getWidth();
        drag(card, right ? w * 0.2f : w * 0.8f, y, right ? w * 0.8f : w * 0.2f, y, 6, 200);
    }

    private float dateY() { return 24 * activity.getResources().getDisplayMetrics().density; }

    @Test public void swipingTheCardMovesOneDayForwardOrBack() {
        LocalDate d = home.selectedDate();
        swipeCard(dateY(), true);
        assertEquals("finger right = next day", d.plusDays(1), home.selectedDate());
        swipeCard(dateY(), false);
        swipeCard(dateY(), false);
        assertEquals("finger left = previous day", d.minusDays(1), home.selectedDate());
    }

    @Test public void swipeThatStartsOnTheCardDoesNotMoveTheMonth() {
        LocalDate d = home.selectedDate();
        int[] c = new int[2], h = new int[2];
        card.getLocationInWindow(c);
        home.getLocationInWindow(h);
        float x = c[0] - h[0] + card.getWidth() * 0.2f, y = c[1] - h[1] + dateY();
        drag(home, x, y, x + card.getWidth() * 0.6f, y, 6, 200); // through the whole screen, as a finger would
        assertEquals("one day, not a month", d.plusDays(1), home.selectedDate());
    }

    @Test public void severalEventsArePagedBySwipingTheRow() {
        newEvent("E2Eaaa");
        newEvent("E2Ebbb");
        View row = row();
        assertTrue("event row with paging\n" + dump(), row != null);
        boolean first = desc(row).startsWith("אירוע 1 מתוך 2");
        float y = row.getTop() + row.getHeight() / 2f;
        LocalDate d = home.selectedDate();
        swipeCard(y, first); // forward when on the first, back when on the last
        assertEquals("the day did not change", d, home.selectedDate());
        assertTrue("moved to the other event: " + desc(row()), desc(row()).startsWith(first ? "אירוע 2 מתוך 2" : "אירוע 1 מתוך 2"));
        swipeCard(y, first); // already at the end: stays
        assertTrue("stops at the end: " + desc(row()), desc(row()).startsWith(first ? "אירוע 2 מתוך 2" : "אירוע 1 מתוך 2"));
        swipeCard(y, !first);
        assertTrue("and back: " + desc(row()), desc(row()).startsWith(first ? "אירוע 1 מתוך 2" : "אירוע 2 מתוך 2"));
    }

    @Test public void aSingleEventRowSwipesTheDayLikeTheRestOfTheCard() {
        newEvent("E2Eone");
        View row = row();
        assertTrue(row != null);
        LocalDate d = home.selectedDate();
        swipeCard(row.getTop() + row.getHeight() / 2f, true);
        assertEquals(d.plusDays(1), home.selectedDate());
    }

    @Test public void swipeOnTheTitleAreaDoesNotMoveTheMonth() {
        LocalDate d = home.selectedDate();
        float y = 12 * activity.getResources().getDisplayMetrics().density; // the title row above the weekday letters
        float w = home.getWidth();
        drag(home, w * 0.2f, y, w * 0.8f, y, 6, 200);
        assertEquals("nothing moved", d, home.selectedDate());
    }

    @Test public void tappingTheEventRowStillOpensTheDay() {
        newEvent("E2Etap");
        tap("האירוע הבא: E2Etap");
        assertTrue("day list opened\n" + dump(), has("היום הקודם"));
    }
}
