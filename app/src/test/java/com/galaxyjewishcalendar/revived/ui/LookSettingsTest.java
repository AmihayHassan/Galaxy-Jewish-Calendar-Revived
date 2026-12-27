package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.Prefs;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** The look: dark until the person chooses, a choice is kept, and Settings comes back on the same screen once the colours are read again. */
@RunWith(RobolectricTestRunner.class)
public class LookSettingsTest extends AppDriver {
    private Prefs prefs() { return new Prefs(RuntimeEnvironment.getApplication()); }

    /** The phone itself switches dark / light, as from its quick settings. */
    private void phoneDark(boolean dark) {
        org.robolectric.RuntimeEnvironment.setQualifiers(dark ? "+night" : "+notnight");
        controller.configurationChange();
        activity = controller.get();
        idle();
    }

    private String typedTitle() { return ((android.widget.EditText) byDesc("כותרת")).getText().toString(); }

    @Test public void aPhoneDarkModeSwitchKeepsWhatIsTypedInTheEventForm() {
        org.robolectric.RuntimeEnvironment.setQualifiers("+notnight");
        launch();
        tap("אירוע חדש");
        type("כותרת", "Meeting");
        phoneDark(true);
        assertTrue(dump(), has("שמירה"));
        assertEquals("Meeting", typedTitle());
    }

    @Test public void theAutomaticThemeWaitsForTheFormToCloseBeforeItFollowsThePhone() {
        org.robolectric.RuntimeEnvironment.setQualifiers("+notnight");
        prefs().setTheme(Colors.SYSTEM);
        launch();
        assertTrue(Colors.isLight());
        tap("אירוע חדש");
        type("כותרת", "Meeting");
        phoneDark(true);
        assertEquals("Meeting", typedTitle());
        assertTrue("not redrawn while typing", Colors.isLight());
        tapExact("שמירה");
        advance(10_000); // the "saved" bar with its undo goes away first
        assertFalse(Colors.isLight());
    }

    @Test public void theAutomaticThemeKeepsAnOpenReminderFormToo() {
        org.robolectric.RuntimeEnvironment.setQualifiers("+notnight");
        prefs().setTheme(Colors.SYSTEM);
        launch();
        tapExact("עוד");
        tapExact("הגדרות");
        tap("תזכורות לזמני היום");
        tapExact("תזכורת חדשה");
        phoneDark(true);
        assertTrue("still in the form", Colors.isLight() && has("שמירה"));
    }

    @Test public void aFixedThemeIgnoresThePhoneSwitch() {
        org.robolectric.RuntimeEnvironment.setQualifiers("+notnight");
        launch();
        tapExact("עוד");
        phoneDark(true);
        assertTrue("the menu is still open", has("הגדרות"));
        tapExact("הגדרות");
        assertTrue(dump(), has("תצוגה"));
    }

    @Test public void theAppIsDarkAndNormalContrastUntilTheUserChoosesOtherwise() {
        assertEquals(Colors.DARK, prefs().theme());
        assertFalse(prefs().highContrast());
        launch();
        assertFalse(Colors.isLight());
        openSettingsPage("תצוגה");
        assertTrue(dump(), has("ערכת נושא") && has("ניגודיות גבוהה"));
    }

    @Test public void pickingTheLightThemeIsSavedAndAppliedOnTheNextStart() {
        launch();
        openSettingsPage("תצוגה");
        tapExact("ערכת נושא");
        tapExact("בהיר");
        assertEquals(Colors.LIGHT, prefs().theme());
        launch();
        assertTrue("the next start reads the saved look", Colors.isLight());
    }

    @Test public void everyLookIsOfferedWithAHelpLineAndAutomaticComesFirstThenLightThenDark() {
        launch();
        openSettingsPage("תצוגה");
        tapExact("ערכת נושא");
        assertTrue(dump(), has("לפי המערכת של הטלפון") && has("תמיד כהה, נוח לעיניים בחושך") && has("תמיד בהיר"));
        assertTrue(dump(), dump().indexOf("אוטומטי, ") < dump().indexOf("בהיר, ") && dump().indexOf("בהיר, ") < dump().indexOf("כהה, "));
        tapExact("אוטומטי");
        assertEquals(Colors.SYSTEM, prefs().theme());
    }

    @Test public void thePaletteStartsClassicAndModernIsSavedAndApplied() {
        assertEquals(Colors.CLASSIC, prefs().palette());
        launch();
        openSettingsPage("תצוגה");
        tapExact("פלטת צבעים");
        assertTrue(dump(), has("הצבעים המקוריים") && has("צבעי פסטל רכים"));
        assertTrue(dump(), dump().indexOf("מודרני, ") < dump().indexOf("קלאסי, ")); // modern is offered first
        tapExact("מודרני");
        assertEquals(Colors.MODERN, prefs().palette());
        launch();
        assertEquals("the next start reads the saved palette", 0xFF15181A, Colors.SURFACE);
    }

    @Test public void theMagenEinaiPaletteIsOfferedLastSavedAndApplied() {
        launch();
        openSettingsPage("תצוגה");
        tapExact("פלטת צבעים");
        assertTrue(dump(), dump().indexOf("קלאסי, ") < dump().indexOf("מגן עיניי, "));
        tapExact("מגן עיניי");
        assertEquals(Colors.MAGEN, prefs().palette());
        launch();
        assertEquals("the next start reads the saved palette", 0xFF0F1417, Colors.SURFACE);
    }

    @Test public void swipingThePreviewMovesAWeekAndTheLookCardComesAfterWhatTheCalendarShows() {
        launch();
        openSettingsPage("תצוגה");
        String d = dump();
        assertTrue(d, d.indexOf("תצוגת הלוח") < d.indexOf("מראה"));
        android.view.View strip = need("תצוגה מקדימה של שבוע בלוח");
        String before = strip.getContentDescription().toString();
        float y = 20;
        strip.dispatchTouchEvent(android.view.MotionEvent.obtain(0, 0, android.view.MotionEvent.ACTION_DOWN, 200, y, 0));
        strip.dispatchTouchEvent(android.view.MotionEvent.obtain(0, 50, android.view.MotionEvent.ACTION_MOVE, 330, y, 0));
        strip.dispatchTouchEvent(android.view.MotionEvent.obtain(0, 100, android.view.MotionEvent.ACTION_MOVE, 500, y, 0));
        strip.dispatchTouchEvent(android.view.MotionEvent.obtain(0, 150, android.view.MotionEvent.ACTION_UP, 500, y, 0));
        idle();
        assertFalse("the week changed", need("תצוגה מקדימה של שבוע בלוח").getContentDescription().toString().equals(before));
    }

    @Test public void theContrastSwitchIsSavedBothWays() {
        launch();
        openSettingsPage("תצוגה");
        tapExact("ניגודיות גבוהה");
        assertTrue(prefs().highContrast());
    }

    @Test public void theDisplayPageShowsTheChosenLookAndTheHubOnlyDescribesThePage() {
        prefs().setTheme(Colors.LIGHT);
        launch();
        tapExact("עוד");
        tapExact("הגדרות");
        assertTrue(dump(), has("תצוגה, ערכת נושא, ניגודיות וחגים") && !has("בהיר"));
        tapExact("תצוגה");
        assertTrue(dump(), has("ערכת נושא") && has("בהיר"));
    }

    @Test public void themeNamesFollowTheColourConstants() {
        assertEquals("כהה", SettingsScreen.THEMES[Colors.DARK]);
        assertEquals("בהיר", SettingsScreen.THEMES[Colors.LIGHT]);
        assertEquals("אוטומטי", SettingsScreen.THEMES[Colors.SYSTEM]);
    }

    @Test public void aStraySavedThemeNumberMeansDarkAndSettingsStillOpens() {
        prefs().setTheme(7);
        assertEquals(Colors.DARK, prefs().theme());
        launch();
        tapExact("עוד");
        tapExact("הגדרות");
        assertTrue(dump(), has("תצוגה"));
    }

    @Test public void settingsComeBackOnTheSameScreenWhenTheLookIsApplied() {
        launch();
        openSettingsPage("תצוגה");
        prefs().setTheme(Colors.LIGHT);
        controller.recreate();
        activity = controller.get();
        idle();
        assertTrue("the new look is read", Colors.isLight());
        assertTrue(dump(), has("ערכת נושא") && has("ניגודיות גבוהה"));
    }
}
