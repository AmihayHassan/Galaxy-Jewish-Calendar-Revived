package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.Prefs;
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
        launch(); // the test clock stands on 15 December 2026, 5 Tevet 5787
        openCard();
        assertTrue(dump(), hasExact("דף יומי בבלי: ערכין כ״ח"));
        assertTrue(dump(), hasExact("חפץ חיים: הלכות רכילות כלל ב׳ סעיפים א׳–ב׳"));
        assertTrue(dump(), has("טבת"));
        for (DailyLearning.Cycle c : DailyLearning.Cycle.values()) assertTrue("every cycle is on to start with: " + c.label, has(c.label + ": "));
    }

    @Test public void theArrowsMoveTheDay() {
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

    @Test public void backClosesTheCard() {
        launch();
        openCard();
        assertTrue(has("דף יומי בבלי: "));
        back();
        assertFalse(has("דף יומי בבלי: "));
    }

    @Test public void aCycleTurnedOffInTheSettingsIsGoneFromTheCard() {
        launch();
        tapExact("עוד");
        idle();
        tap("הגדרות");
        idle();
        assertTrue(dump(), has("מסלולים שיוצגו"));
        tapExact("דף יומי בבלי");
        idle();
        back();
        openCard();
        assertFalse(dump(), has("דף יומי בבלי: "));
        assertTrue(dump(), has("משנה יומית: "));
    }

    @Test public void withNothingChosenTheCardSaysSoAndLeadsToTheSettings() {
        launch();
        Prefs p = new Prefs(activity);
        for (DailyLearning.Cycle c : DailyLearning.Cycle.values()) p.setLearningShown(c.id, false);
        openCard();
        assertTrue(dump(), has("לא נבחרו מסלולי לימוד"));
        tap("בחירת מסלולי לימוד");
        idle();
        assertTrue(dump(), has("מסלולים שיוצגו"));
    }
}
