package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.galaxyjewishcalendar.revived.events.ZmanReminderStore;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** The time-of-day reminders as the user meets them: settings row, list, edit screen. */
@RunWith(RobolectricTestRunner.class)
public class ZmanReminderFlowTest extends AppDriver {
    private List<ZmanReminder> saved() { return new ZmanReminderStore(RuntimeEnvironment.getApplication()).all(); }

    private void openList() {
        launch();
        tapExact("עוד");
        tapExact("הגדרות");
        tap("תזכורות לזמני היום");
    }

    @Test public void settingsRowOpensAnEmptyListWithTheNewButton() {
        openList();
        assertTrue(dump(), has("אין תזכורות"));
        assertTrue(hasExact("תזכורת חדשה"));
    }

    @Test public void aNewReminderIsFivePastTzeitEveryDayAndSavesInOneTap() {
        openList();
        tapExact("תזכורת חדשה");
        assertTrue(dump(), has("5 דקות אחרי צאת הכוכבים"));
        assertTrue("Shabbat is off unless asked", has("מלבד שבת וחג"));
        tapExact("שמירה");
        assertTrue(dump(), has("הקרובה:"));
        assertEquals(1, saved().size());
        ZmanReminder r = saved().get(0);
        assertEquals("tzeit", r.key);
        assertTrue(r.after && r.on && !r.shabbat);
        assertEquals(5, r.minutes);
        assertEquals(ZmanReminder.EVERY_DAY, r.days);
    }

    @Test public void minutesAndSideCanBeChanged() {
        openList();
        tapExact("תזכורת חדשה");
        tap("הוספת דקה");
        tap("הוספת דקה");
        tapExact("לפני");
        assertTrue(dump(), has("7 דקות לפני צאת הכוכבים"));
        tapExact("שמירה");
        ZmanReminder r = saved().get(0);
        assertEquals(7, r.minutes);
        assertFalse(r.after);
    }

    @Test public void pickingSpecificDaysHidesSaturdayUntilShabbatIsAllowed() {
        openList();
        tapExact("תזכורת חדשה");
        tapExact("בחירת ימים");
        assertFalse("no Saturday chip while Shabbat is off", hasExact("ש׳"));
        tap("גם בשבת וחג");
        assertTrue("Saturday chip appears with Shabbat", hasExact("ש׳"));
        tapExact("שמירה");
        assertTrue(saved().get(0).shabbat);
    }

    @Test public void aSimpleOneTimeNotificationIsOneTapAway() {
        openList();
        tapExact("תזכורת חדשה");
        tapExact("פעם אחת");
        assertTrue(dump(), has("פעם אחת"));
        assertFalse("no day chips for a single notification", hasExact("א׳"));
        tapExact("שמירה");
        ZmanReminder r = saved().get(0);
        assertTrue(r.once && r.on);
    }

    @Test public void theSwitchTurnsAReminderOffAndOn() {
        openList();
        tapExact("תזכורת חדשה");
        tapExact("שמירה");
        tap("כיבוי: 5 דקות אחרי צאת הכוכבים");
        assertFalse(saved().get(0).on);
        assertTrue(dump(), has("כבויה"));
        tap("הפעלה: 5 דקות אחרי צאת הכוכבים");
        assertTrue(saved().get(0).on);
    }

    @Test public void deleteAsksFirstAndThenRemoves() {
        openList();
        tapExact("תזכורת חדשה");
        tapExact("שמירה");
        tap("5 דקות אחרי צאת הכוכבים, כל יום");
        tapExact("מחק");
        assertTrue(dump(), has("למחוק את התזכורת?"));
        tapExact("ביטול");
        assertEquals("cancel keeps it", 1, saved().size());
        tapExact("מחק");
        tapExact("מחק"); // the sheet's own button (the screens under a sheet are hidden from the driver)
        assertEquals(0, saved().size());
    }

    @Test public void theBellOnATimeRowStartsAReminderForThatTime() {
        launch();
        tapExact("זמני היום");
        tap("תזכורת לשקיעה");
        assertTrue(dump(), has("5 דקות אחרי שקיעה"));
        tapExact("שמירה");
        assertEquals("shkia", saved().get(0).key);
        assertTrue("the list is behind the form", has("הקרובה:"));
        back();
        tapExact("זמני היום");
        assertTrue("that row's bell now says a reminder exists", has("יש תזכורת לשקיעה"));
    }

    @Test public void theBellInTheCardHeaderOpensTheList() {
        launch();
        tapExact("זמני היום");
        tap("תזכורות לזמני היום");
        assertTrue(dump(), has("אין תזכורות"));
    }

    @Test public void leavingAnEditedNewReminderAsksBeforeDiscarding() {
        openList();
        tapExact("תזכורת חדשה");
        tapExact("סגירה");
        assertTrue(dump(), has("לצאת בלי לשמור?"));
        tapExact("לצאת בלי לשמור");
        assertEquals(0, saved().size());
    }
}
