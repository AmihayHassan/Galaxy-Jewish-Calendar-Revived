package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.galaxyjewishcalendar.revived.events.ZmanReminderStore;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.After;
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

    @Test public void pickingSpecificDaysAlwaysOffersSaturday() {
        openList();
        tapExact("תזכורת חדשה");
        assertFalse("the day chips are folded away until asked for", hasExact("ש"));
        tapExact("בחירת ימים");
        assertTrue("Saturday is a day like the others", hasExact("ש"));
        tap("לא להתריע בשבת ובחג");
        assertTrue("allowing it asks first", has("להתריע גם בשבת ובחג?"));
        tapExact("להישאר בלי התראה בשבת");
        tapExact("שמירה");
        assertFalse("the answer no keeps Shabbat quiet", saved().get(0).shabbat);
        tapExact("תזכורת חדשה");
        tap("לא להתריע בשבת ובחג");
        tapExact("להתריע גם בשבת");
        tapExact("שמירה");
        assertTrue(saved().get(1).shabbat);
    }

    @Test public void aSimpleOneTimeNotificationIsOneTapAway() {
        listPinned(); // a fixed clock: once cannot be saved when its moment has already gone
        tapExact("תזכורת חדשה");
        tapExact("פעם אחת");
        assertTrue(dump(), has("פעם אחת"));
        assertFalse("no day chips for a single notification", hasExact("א"));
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

    private static final LocalDate PINNED_TODAY = LocalDate.of(2026, 12, 22);

    /** 22 December 2026, 11:00 in Jerusalem: the dawn has passed, the evening is ahead. */
    private void pinned() {
        Today.use(Clock.fixed(Instant.parse("2026-12-22T09:00:00Z"), ZoneId.of("Asia/Jerusalem")));
        launch();
    }

    @After public void realClock() { Today.use(null); }

    private void listPinned() {
        pinned();
        tapExact("עוד");
        tapExact("הגדרות");
        tap("תזכורות לזמני היום");
    }

    @Test public void theTimesCardHasNoReminderControlsExceptTheBell() {
        pinned();
        tapExact("זמני היום");
        tap("שקיעה, ");
        assertFalse(dump(), has("אפשרויות נוספות") || has("כל יום"));
        assertTrue(has("תזכורות לזמני היום"));
    }

    @Test public void theMinutesCollapseOnExactlyAtTheTimeAndAreRememberedForNext() {
        openList();
        tapExact("תזכורת חדשה");
        tap("הוספת דקה");
        tap("הוספת דקה");
        tapExact("בזמן");
        assertFalse("no minutes to choose: they collapse completely", has("הוספת דקה"));
        tapExact("לפני");
        assertTrue("and come back unchanged", has("7 דקות לפני צאת הכוכבים"));
        tapExact("בזמן");
        tapExact("שמירה");
        assertEquals(0, saved().get(0).minutes);
        tapExact("תזכורת חדשה");
        tapExact("לפני");
        assertTrue("the next one starts from the last choice, minutes included", has("7 דקות לפני צאת הכוכבים"));
    }

    @Test public void theDayAppearsOnlyForOnceAndDefaultsToToday() {
        listPinned();
        tapExact("תזכורת חדשה");
        assertFalse("no day to choose while it repeats", hasExact("יום"));
        tapExact("פעם אחת");
        assertTrue(dump(), hasExact("יום") && hasExact("היום"));
        tapExact("שמירה");
        ZmanReminder r = saved().get(0);
        assertTrue(r.once && r.dated());
        assertEquals(PINNED_TODAY.toEpochDay(), r.date);
    }

    @Test public void candleLightingHasNoWeekdaysAndNoShabbatChoice() {
        Today.use(Clock.fixed(Instant.parse("2026-12-22T09:00:00Z"), ZoneId.of("Asia/Jerusalem")));
        LocalDate friday = LocalDate.of(2026, 12, 25);
        new ZmanReminderStore(RuntimeEnvironment.getApplication()).save(new ZmanReminder(0, "candles", false, 10, ZmanReminder.EVERY_DAY, false, true, true, friday.toEpochDay()));
        launch();
        tapExact("עוד");
        tapExact("הגדרות");
        tap("תזכורות לזמני היום");
        tap("הדלקת נרות");
        assertTrue("it has a real moment on that Friday", has("הקרובה:"));
        assertFalse(dump(), hasExact("בחירת ימים") || hasExact("ימים א׳–ה׳") || has("לא להתריע בשבת ובחג"));
        tap("הזמן, ");
        assertTrue(dump(), has("הדלקת נרות") && has("כניסת שבת") && has(ZmanReminderText.shortDay(friday)));
    }

    @Test public void allSevenDaysAreThereWhateverTheTime() {
        pinned();
        new ZmanReminderStore(RuntimeEnvironment.getApplication()).save(new ZmanReminder(0, "netz", true, 5, 0x03, false, true));
        tapExact("עוד");
        tapExact("הגדרות");
        tap("תזכורות לזמני היום");
        tap("5 דקות אחרי הנץ החמה");
        assertTrue(dump(), hasExact("ש") && hasExact("א"));
    }

    @Test public void aLongPressOnATimeStartsAReminderForIt() {
        pinned();
        tapExact("זמני היום");
        assertTrue(need("שקיעה, ").performLongClick());
        idle();
        assertTrue(dump(), has("תזכורת חדשה לזמני היום") && has("בזמן שקיעה"));
        tapExact("שמירה");
        assertEquals("shkia", saved().get(0).key);
        assertEquals("on the time, not minutes away", 0, saved().get(0).minutes);
        assertTrue("the list shows what was set", has("הקרובה:"));
    }

    @Test public void theHeaderBellOpensTheListOverTheTimesAndBackReturnsToThem() {
        launch();
        tapExact("זמני היום");
        tap("תזכורות לזמני היום");
        assertTrue(dump(), has("אין תזכורות"));
        back();
        assertTrue("the times were never closed", has("חישוב לפי שיטת אור החיים"));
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
