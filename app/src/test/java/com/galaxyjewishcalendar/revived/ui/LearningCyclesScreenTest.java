package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** The page where the daily-learning cycles are chosen: collapsed groups with a count, switches inside, and the way back. */
@RunWith(RobolectricTestRunner.class)
public class LearningCyclesScreenTest extends AppDriver {
    private void fromSettings() {
        tapExact("עוד");
        idle();
        tap("הגדרות");
        idle();
        tap("מסלולי לימוד");
        idle();
    }

    @Test public void theSettingsRowShowsWhatIsChosenAndOpensThePage() {
        allCyclesOn();
        launch();
        tapExact("עוד");
        idle();
        tap("הגדרות");
        idle();
        assertTrue(dump(), has("מסלולי לימוד, בחירת הלימוד היומי"));
        assertFalse("the 15 switches are no longer in the settings" + "\n" + dump(), has("ירושלמי יומי (וילנא)"));
        tap("מסלולי לימוד");
        idle();
        assertTrue(dump(), has("בחרו אילו מסלולים יופיעו"));
    }

    @Test public void groupsStartClosedAndOpenOnTap() {
        allCyclesOn();
        launch();
        fromSettings();
        assertFalse("closed: no switch is shown" + "\n" + dump(), has("ירושלמי יומי (וילנא)"));
        assertTrue(dump(), has("גמרא, בבלי, ירושלמי, עמוד יומי, 4 מתוך 4 פעילים, מכווץ"));
        tap("גמרא, ");
        idle();
        assertTrue(dump(), has("ירושלמי יומי (וילנא)"));
        assertTrue(dump(), has("מורחב"));
        assertFalse("another group stays closed" + "\n" + dump(), has("חפץ חיים, פעיל"));
    }

    @Test public void theCountFollowsTheSwitches() {
        allCyclesOn();
        launch();
        fromSettings();
        tap("מוסר וחסידות, ");
        idle();
        tapExact("חפץ חיים");
        idle();
        assertTrue(dump(), has("מוסר וחסידות, חפץ חיים, שמירת הלשון, תניא, 2 מתוך 3 פעילים, מורחב"));
        tapExact("שמירת הלשון");
        tapExact("תניא יומי");
        idle();
        assertTrue(dump(), has("0 מתוך 3 פעילים"));
    }

    @Test public void theLastRowOfAGroupTurnsItAllOffThenAllOn() {
        allCyclesOn();
        launch();
        fromSettings();
        tap("מוסר וחסידות, ");
        tapExact("שמירת הלשון"); // 2 of 3 on: a mixed group
        assertTrue(dump(), has("כיבוי הכול במוסר וחסידות, 2 מתוך 3 פעילים"));
        tap("כיבוי הכול במוסר וחסידות");
        assertTrue(dump(), has("הפעלת הכול במוסר וחסידות, 0 מתוך 3 פעילים"));
        assertTrue(dump(), has("מוסר וחסידות, חפץ חיים, שמירת הלשון, תניא, 0 מתוך 3 פעילים"));
        assertTrue("the other groups are untouched\n" + dump(), has("גמרא, בבלי, ירושלמי, עמוד יומי, 4 מתוך 4 פעילים"));
        tap("הפעלת הכול במוסר וחסידות");
        assertTrue(dump(), has("כיבוי הכול במוסר וחסידות, 3 מתוך 3 פעילים"));
    }

    @Test public void turningEveryGroupOffWithTheirRowsLeavesTheCardEmpty() {
        allCyclesOn();
        launch();
        fromSettings();
        for (String g : new String[] {"גמרא", "משנה", "תנ״ך ותהילים", "רמב״ם והלכה", "מוסר וחסידות"}) {
            tap(g + ", ");
            tap("כיבוי הכול ב" + g);
        }
        assertTrue(dump(), has("לא נבחר אף מסלול"));
    }

    @Test public void allOffSaysSoAndKeepsTheCardEmpty() {
        allCyclesOn();
        launch();
        fromSettings();
        for (String g : new String[] {"גמרא, ", "משנה, ", "תנ״ך ותהילים, ", "רמב״ם והלכה, ", "מוסר וחסידות, "}) tap(g);
        for (com.galaxyjewishcalendar.revived.calendar.DailyLearning.Cycle c : com.galaxyjewishcalendar.revived.calendar.DailyLearning.Cycle.values()) tapExact(c.label);
        assertTrue(dump(), has("לא נבחר אף מסלול"));
    }

    /** What is saved as OFF (the tests start from all cycles on). */
    private java.util.Set<String> saved() {
        java.util.Set<String> off = new java.util.HashSet<>();
        for (com.galaxyjewishcalendar.revived.calendar.DailyLearning.Cycle c : com.galaxyjewishcalendar.revived.calendar.DailyLearning.Cycle.values()) off.add(c.id);
        off.removeAll(new com.galaxyjewishcalendar.revived.Prefs(org.robolectric.RuntimeEnvironment.getApplication()).learningShown());
        return off;
    }

    @Test public void aFreshInstallHasEveryCycleOff() {
        launch();
        fromSettings();
        assertTrue(dump(), has("לא נבחר אף מסלול"));
        assertTrue(dump(), has("גמרא, בבלי, ירושלמי, עמוד יומי, 0 מתוך 4 פעילים"));
        assertTrue(dump(), has("מוסר וחסידות, חפץ חיים, שמירת הלשון, תניא, 0 מתוך 3 פעילים"));
    }

    @Test public void clearAllTurnsEveryCycleOffAndThenHasNothingLeftToDo() {
        allCyclesOn();
        launch();
        fromSettings();
        tapExact("ניקוי כל המסלולים");
        idle();
        assertTrue(dump(), has("לא נבחר אף מסלול"));
        assertTrue(dump(), has("גמרא, בבלי, ירושלמי, עמוד יומי, 0 מתוך 4 פעילים"));
        assertTrue(dump(), has("מוסר וחסידות, חפץ חיים, שמירת הלשון, תניא, 0 מתוך 3 פעילים"));
        assertFalse("the button is off when nothing is on" + "\n" + dump(), need("ניקוי כל המסלולים", false, 0).isEnabled());
        assertTrue("nothing is saved before שמירה", saved().isEmpty());
    }

    @Test public void saveKeepsTheChoiceAndClosesThePage() {
        allCyclesOn();
        launch();
        fromSettings();
        tap("מוסר וחסידות, ");
        tapExact("חפץ חיים");
        assertTrue("the switch alone saves nothing" + "\n" + dump(), saved().isEmpty());
        tapExact("שמירה");
        idle();
        assertTrue(dump(), has("מסלולי לימוד, "));
        assertEquals(java.util.Collections.singleton("chofetz_chaim"), saved());
        tap("מסלולי לימוד");
        idle();
        assertTrue("the page shows what was saved" + "\n" + dump(), has("מוסר וחסידות, חפץ חיים, שמירת הלשון, תניא, 2 מתוך 3 פעילים"));
    }

    @Test public void leavingWithAChangeAsksAndKeepingTheDraftStaysOnThePage() {
        allCyclesOn();
        launch();
        fromSettings();
        tap("מוסר וחסידות, ");
        tapExact("חפץ חיים");
        back();
        idle();
        assertTrue(dump(), has("לצאת בלי לשמור?"));
        assertTrue(dump(), has("השינויים לא יישמרו."));
        tapExact("להמשיך לערוך");
        idle();
        assertTrue("still on the page, draft kept" + "\n" + dump(), has("מוסר וחסידות, חפץ חיים, שמירת הלשון, תניא, 2 מתוך 3 פעילים"));
        assertTrue(saved().isEmpty());
    }

    @Test public void leavingWithoutSavingThrowsTheChangeAway() {
        allCyclesOn();
        launch();
        fromSettings();
        tap("מוסר וחסידות, ");
        tapExact("חפץ חיים");
        back();
        idle();
        tapExact("לצאת בלי לשמור");
        idle();
        assertTrue("back on the settings" + "\n" + dump(), has("מסלולי לימוד, "));
        assertTrue(saved().isEmpty());
        tap("מסלולי לימוד");
        idle();
        assertTrue("the draft was dropped" + "\n" + dump(), has("מוסר וחסידות, חפץ חיים, שמירת הלשון, תניא, 3 מתוך 3 פעילים"));
    }

    @Test public void leavingAfterTurningASwitchBackAsksNothing() {
        allCyclesOn();
        launch();
        fromSettings();
        tap("מוסר וחסידות, ");
        tapExact("חפץ חיים");
        tapExact("חפץ חיים"); // off and on again: the draft equals what is saved
        back();
        idle();
        assertFalse(dump(), has("לצאת בלי לשמור?"));
        assertTrue(dump(), has("מסלולי לימוד, "));
    }

    @Test public void backFromTheGearReturnsToTheCardOnTheSameDay() {
        allCyclesOn();
        launch();
        tapExact("עוד");
        idle();
        tap("לימוד יומי");
        idle();
        tap("היום הבא");
        idle();
        assertTrue(dump(), has("דף יומי בבלי: ערכין כ״ט"));
        tap("בחירת מסלולי לימוד");
        idle();
        back();
        assertTrue("same day, not the settings\n" + dump(), has("דף יומי בבלי: ערכין כ״ט"));
        assertFalse(dump(), has("הגדרות"));
    }

    @Test public void backFromTheSettingsRowReturnsToTheSettings() {
        allCyclesOn();
        launch();
        fromSettings();
        back();
        assertTrue(dump(), has("מסלולי לימוד, "));
    }
}
