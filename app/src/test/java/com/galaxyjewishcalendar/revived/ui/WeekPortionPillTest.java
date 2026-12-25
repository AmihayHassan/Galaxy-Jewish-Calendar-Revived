package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.animation.ValueAnimator;
import android.view.View;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.Today;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** The week's Torah portion, a pill at the top of the home card: on from the day the app opens, never on a festival week, one line, not a button. */
@RunWith(RobolectricTestRunner.class)
public class WeekPortionPillTest extends AppDriver {
    private HomeScreen home() {
        for (View v : screen()) if (v instanceof HomeScreen) return (HomeScreen) v;
        throw new AssertionError("no home screen");
    }

    private SlideLabel pill() {
        for (View v : all(home())) if (v instanceof SlideLabel && ((SlideLabel) v).text().startsWith("שבוע פרשת")) return (SlideLabel) v;
        return null;
    }

    private static java.util.List<View> all(View root) {
        java.util.List<View> out = new java.util.ArrayList<>();
        walk(root, out);
        return out;
    }

    @Test public void theAppOpensOnTheComingShabbatsPortion() {
        Today.use(Clock.fixed(Instant.parse("2026-12-20T09:00:00Z"), ZoneId.of("Asia/Jerusalem")));
        launch();
        SlideLabel pill = pill();
        assertNotNull(pill);
        assertTrue(pill.isShown());
        assertEquals("שבוע פרשת ויחי", pill.text());
    }

    @Test public void aWeekWithoutAPortionHasNoPillAndTheNextWeekBringsItBack() {
        launch();
        home().goTo(LocalDate.of(2026, 10, 3)); // Shabbat chol hamoed Sukkot
        assertTrue("the festival week's pill is gone", pill() == null || !pill().isShown());
        home().goTo(LocalDate.of(2026, 10, 7));
        assertTrue(pill().isShown());
        assertEquals("שבוע פרשת בראשית · שבת מברכים", pill().text());
    }

    @Test public void theTextChangesBetweenWeeksAndStaysOneLine() {
        launch();
        home().goTo(LocalDate.of(2027, 3, 2));
        assertEquals("שבוע פרשת ויקהל · שבת שקלים · שבת מברכים", pill().text());
        for (View v : all(pill())) if (v instanceof TextView) assertEquals("one line, never wrapped", 1, ((TextView) v).getMaxLines());
    }

    @Test public void movingToAnotherMonthSlidesThePillTextToo() throws Exception {
        ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 1f); // motion on
        launch();
        SlideLabel pill = pill();
        String before = pill.text();
        assertTrue("the pill has a size to slide in: " + pill.getWidth(), pill.getWidth() > 0);
        need("חודש קדימה", false, 0).performClick(); // no idle: the slide has only just started
        assertFalse("the portion changed with the month", before.equals(pill.text()));
        assertEquals("the old text is still sliding out beside the new one", 2, pill.getChildCount());
    }

    @Test public void thePillTakesNoHeightFromTheCard() {
        launch();
        SwipeCard card = null;
        for (View v : all(home())) if (v instanceof SwipeCard) card = (SwipeCard) v;
        int withPill = card.getHeight();
        assertTrue(pill().isShown());
        home().goTo(LocalDate.of(2026, 10, 3)); // no pill that week
        idle();
        assertEquals("the card is as tall with the pill as without", withPill, card.getHeight());
    }

    @Test public void aTallerPillKeepsOffTheCardsFirstLine() { // what a large font does: the pill gets taller, and the card's top padding must follow it
        launch();
        SwipeCard card = null;
        for (View v : all(home())) if (v instanceof SwipeCard) card = (SwipeCard) v;
        SlideLabel pill = pill();
        pill.setMinimumHeight(Ui.dpi(activity, 60));
        ((View) pill.getParent()).requestLayout();
        idle();
        assertTrue("the pill ends at " + pill.getBottom() + " but the card's content starts at " + (card.getTop() + card.getPaddingTop()), pill.getBottom() <= card.getTop() + card.getPaddingTop());
    }

    @Test public void thePillRisesFromTheCardEdgeAndSinksBackIn() throws Exception {
        ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 1f); // motion on
        launch();
        SlideLabel pill = pill();
        home().goTo(LocalDate.of(2026, 10, 3)); // no pill that week
        idle();
        assertFalse(pill.isShown());
        home().goTo(LocalDate.of(2026, 12, 20));
        assertEquals("rising: it starts inside the card edge", 0f, pill.rise(), 0f);
        idle();
        assertEquals("in place", 1f, pill.rise(), 0f);
        assertEquals(1f, pill.getChildAt(0).getAlpha(), 0f);
        assertEquals(0f, pill.getChildAt(0).getTranslationY(), 0f);
    }

    @Test public void thePillIsNotAButton() {
        launch();
        assertFalse(pill().isClickable());
    }
}
