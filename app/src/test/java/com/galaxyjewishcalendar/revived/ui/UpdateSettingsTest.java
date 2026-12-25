package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.Prefs;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** The update settings: nothing goes to the network unless the user chooses, and the choice sticks. */
@RunWith(RobolectricTestRunner.class)
public class UpdateSettingsTest extends AppDriver {
    private Prefs prefs() { return new Prefs(RuntimeEnvironment.getApplication()); }

    private void openSettings() {
        launch();
        tapExact("עוד");
        tapExact("הגדרות");
        tapExact("עדכונים");
    }

    @Test public void checkingIsManualUntilTheUserChoosesOtherwise() {
        assertFalse(prefs().updateAuto());
        openSettings();
        assertTrue(dump(), has("בדיקת עדכונים"));
        assertTrue(dump(), has("לחצו כדי לבדוק אם יש עדכון"));
    }

    @Test public void theUpdatesScreenHasOnlyTheUpdateCheck() {
        openSettings();
        assertTrue(dump(), has("בדיקת עדכונים") && has("מתי לבדוק עדכונים?"));
        assertFalse("the project link lives in the credit card of the list\n" + dump(), has("קוד המקור זמין באתר GitHub") || has("גרסה"));
    }

    @Test public void theGithubRowOpensTheProject() {
        launch();
        tapExact("עוד");
        tapExact("הגדרות");
        tapExact("קוד המקור זמין באתר GitHub");
        android.content.Intent opened = org.robolectric.Shadows.shadowOf(activity).getNextStartedActivity();
        assertTrue("nothing was opened", opened != null);
        assertTrue(opened.getDataString(), "https://github.com/AmihayHassan/Galaxy-Jewish-Calendar-Revived".equals(opened.getDataString()));
    }

    @Test public void theAutomaticChoiceIsSavedBothWays() {
        openSettings();
        tapExact("בפתיחת האפליקציה");
        assertTrue(prefs().updateAuto());
        tapExact("ידנית בלבד");
        assertFalse(prefs().updateAuto());
    }
}
