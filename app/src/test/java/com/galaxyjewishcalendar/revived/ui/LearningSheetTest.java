package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.calendar.DailyLearning;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** The daily-learning card: opened from the menu on the chosen day, moved day by day, and the cycles picked in the settings. */
@RunWith(RobolectricTestRunner.class)
public class LearningSheetTest extends AppDriver {
    private void openCard() {
        tapExact("עוד");
        idle();
        tap("לימוד יומי");
        idle();
    }

    @Test public void theMenuOpensTheDaysLearning() {
        allCyclesOn();
        allCyclesOn();
        launch(); // the test clock stands on 15 December 2026, 5 Tevet 5787
        openCard();
        assertTrue(dump(), hasExact("דף יומי בבלי: ערכין כ״ח"));
        assertTrue(dump(), hasExact("חפץ חיים: הלכות רכילות כלל ב׳ סעיפים א׳–ב׳"));
        assertTrue(dump(), has("טבת"));
        for (DailyLearning.Cycle c : DailyLearning.Cycle.values()) assertTrue("every cycle is on to start with: " + c.label, has(c.label + ": "));
    }

    @Test public void theArrowsMoveTheDay() {
        allCyclesOn();
        launch();
        openCard();
        tapExact("היום הבא");
        idle();
        assertTrue(dump(), hasExact("דף יומי בבלי: ערכין כ״ט"));
        tapExact("היום הקודם");
        tapExact("היום הקודם");
        idle();
        assertTrue(dump(), hasExact("דף יומי בבלי: ערכין כ״ז"));
    }

    @Test public void theTodayPillIsThereOnlyAwayFromTodayAndComesBack() {
        allCyclesOn();
        launch();
        openCard();
        assertFalse("on today there is nothing to go back to", has("חזרה להיום"));
        tapExact("היום הבא");
        idle();
        assertTrue(dump(), hasExact("דף יומי בבלי: ערכין כ״ט"));
        tapExact("חזרה להיום");
        idle();
        assertTrue(dump(), hasExact("דף יומי בבלי: ערכין כ״ח"));
        assertFalse("and the pill is gone again", has("חזרה להיום"));
    }

    @Test public void atTwiceTheFontTheTitleGivesWayAndThePillAndGearKeepTheirSize() {
        org.robolectric.RuntimeEnvironment.setFontScale(2.0f); // fake text has no width here, so the rule is checked in the layout, not in pixels
        allCyclesOn();
        launch();
        openCard();
        tapExact("היום הבא");
        idle();
        android.widget.LinearLayout.LayoutParams title = (android.widget.LinearLayout.LayoutParams) findAll("לימוד יומי", true).get(0).getLayoutParams();
        assertTrue("the title takes what is left, so the pill and the gear are never pushed out", title.weight == 1f);
        for (String label : new String[] {"חזרה להיום", "בחירת מסלולי לימוד"}) assertTrue(label, findAll(label, true).get(0).getWidth() > 0);
    }

    @Test public void backClosesTheCard() {
        allCyclesOn();
        launch();
        openCard();
        assertTrue(has("דף יומי בבלי: "));
        back();
        assertFalse(has("דף יומי בבלי: "));
    }

    @Test public void aCycleTurnedOffOnTheCyclesPageIsGoneFromTheCard() {
        allCyclesOn();
        launch();
        openCard();
        tap("בחירת מסלולי לימוד"); // the gear
        idle();
        assertTrue(dump(), has("בחרו אילו מסלולים יופיעו"));
        tap("גמרא, "); // the group opens ...
        idle();
        tapExact("דף יומי בבלי"); // ... and its switch turns the cycle off
        idle();
        tapExact("שמירה"); // nothing is kept before this
        assertFalse(dump(), has("דף יומי בבלי: "));
        assertTrue("back is the card again" + "\n" + dump(), has("משנה יומית: "));
    }

    @Test public void aFreshInstallShowsAnEmptyCardThatLeadsToTheCyclesPage() {
        launch(); // nothing is chosen in a fresh install
        openCard();
        assertTrue(dump(), has("לא נבחרו מסלולי לימוד"));
        tap("בחירת מסלולי לימוד");
        idle();
        assertTrue(dump(), has("לא נבחר אף מסלול"));
    }
}
