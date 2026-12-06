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

    private static final LocalDate PINNED_TODAY = LocalDate.of(2026, 12, 22);

    /** 22 December 2026, 11:00 in Jerusalem: the dawn has passed, the evening is ahead. */
    private void pinned() {
        Today.use(Clock.fixed(Instant.parse("2026-12-22T09:00:00Z"), ZoneId.of("Asia/Jerusalem")));
        launch();
    }

    @After public void realClock() { Today.use(null); }

    @Test public void tappingATimeOpensItsOptionsOneAtATime() {
        pinned();
        tapExact("זמני היום");
        tap("שקיעה, ");
        assertTrue(dump(), hasExact("כל יום"));
        assertTrue(has("אפשרויות נוספות"));
        assertFalse("nothing is saved by looking", has("נקבעה תזכורת"));
        tap("צאת הכוכבים, ");
        assertEquals("the first one closed when the second opened", 1, findAll("כל יום", true).size());
    }

    @Test public void everyDayIsOneTapAndUndoTakesItBack() {
        pinned();
        tapExact("זמני היום");
        tap("שקיעה, ");
        tapExact("כל יום");
        assertTrue("the times stay on screen, with the news in a snack", has("חישוב לפי שיטת אור החיים") && has("נקבעה תזכורת"));
        assertTrue("and the row says what it has now", has("תזכורת: 5 דקות אחרי"));
        ZmanReminder r = saved().get(0);
        assertTrue("shkia".equals(r.key) && !r.once && r.date == 0 && r.on && r.after && r.minutes == 5 && r.days == ZmanReminder.EVERY_DAY);
        tapExact("ביטול");
        assertEquals(0, saved().size());
        assertFalse(has("תזכורת: 5 דקות אחרי"));
    }

    @Test public void onceBelongsToTheDayOnShowNotToTheNextTime() {
        pinned();
        LocalDate day = PINNED_TODAY.plusDays(4);
        tap(AppFlowTest.cellLabel(day));
        tapExact("זמני היום");
        tap("שקיעה, ");
        tap("פעם אחת · " + ZmanReminderText.shortDay(day) + ", "); // the button also says the clock time it will ring at
        ZmanReminder r = saved().get(0);
        assertTrue(r.once && r.on && r.dated());
        assertEquals(day.toEpochDay(), r.date);
        assertTrue(dump(), has("תזכורת: 5 דקות אחרי · " + ZmanReminderText.days(r)));
    }

    @Test public void theLastOffsetIsRememberedAndAnyOfTheChipsSetsIt() {
        pinned();
        tapExact("זמני היום");
        tap("שקיעה, ");
        tapExact("לפני");
        tapExact("15");
        tapExact("כל יום");
        ZmanReminder r = saved().get(0);
        assertTrue(!r.after && r.minutes == 15);
        tap("צאת הכוכבים, ");
        assertTrue("the next quick reminder starts from the last choice", has("15 דקות לפני") || hasExact("15"));
        tapExact("כל יום");
        ZmanReminder second = saved().get(1);
        assertTrue(!second.after && second.minutes == 15);
    }

    @Test public void theMiddleOptionRingsExactlyAtTheTimeAndTheMinutesGoAway() {
        pinned();
        tapExact("זמני היום");
        tap("שקיעה, ");
        assertTrue(hasExact("30"));
        tapExact("בזמן");
        assertFalse("no minutes to choose: the chips collapse", hasExact("30"));
        tapExact("לפני");
        assertTrue("and come back", hasExact("30"));
        tapExact("בזמן");
        tapExact("כל יום");
        assertEquals(0, saved().get(0).minutes);
        assertTrue(dump(), has("תזכורת: בדיוק בזמן · כל יום"));
    }

    @Test public void theReminderLineFollowsEveryChoiceWhileTheOptionsAreOpen() {
        pinned();
        tapExact("זמני היום");
        tap("שקיעה, ");
        assertTrue(dump(), has("תזכורת: 5 דקות אחרי"));
        tapExact("לפני");
        tapExact("15");
        assertTrue(dump(), has("תזכורת: 15 דקות לפני"));
        tapExact("בזמן");
        assertTrue(dump(), has("תזכורת: בדיוק בזמן"));
        tap("שקיעה, "); // closed again without saving: the line goes
        assertFalse(dump(), has("תזכורת: "));
        assertEquals(0, saved().size());
    }

    @Test public void theOnceButtonShowsTheClockTimeAndFollowsTheChoice() {
        pinned();
        tapExact("זמני היום");
        tap("שקיעה, ");
        String before = ((android.widget.TextView) need("פעם אחת · היום, ", false, 0)).getText().toString();
        tapExact("בזמן");
        String exact = ((android.widget.TextView) need("פעם אחת · היום, ", false, 0)).getText().toString();
        assertTrue(before + " vs " + exact, !before.equals(exact) && exact.matches(".*\\d\\d:\\d\\d"));
    }

    @Test public void aMomentThatHasPassedCannotBeOnce() {
        pinned();
        tapExact("זמני היום");
        tap("עלות השחר, "); // 05:xx, and it is 11:00
        assertTrue(dump(), has("הזמן כבר עבר"));
        tap("הזמן כבר עבר");
        assertEquals(0, saved().size());
        assertTrue("every day is still possible", hasExact("כל יום"));
    }

    @Test public void moreOptionsOpensTheFormOverTheTimesAndSavingReturnsThere() {
        pinned();
        tapExact("זמני היום");
        tap("שקיעה, ");
        tapExact("אפשרויות נוספות");
        assertTrue(dump(), has("5 דקות אחרי שקיעה"));
        tapExact("שמירה");
        assertEquals("shkia", saved().get(0).key);
        assertTrue("back on the times, not on the list", has("חישוב לפי שיטת אור החיים") && !has("הקרובה:"));
    }

    @Test public void theFormFromMoreOffersTheShownDayAsTheOnceDay() {
        pinned();
        LocalDate day = PINNED_TODAY.plusDays(2);
        tap(AppFlowTest.cellLabel(day));
        tapExact("זמני היום");
        tap("שקיעה, ");
        tapExact("אפשרויות נוספות");
        tapExact("פעם אחת · " + ZmanReminderText.shortDay(day));
        tapExact("שמירה");
        assertEquals(day.toEpochDay(), saved().get(0).date);
    }

    @Test public void leavingTheFormFromTheTimesReturnsToTheTimes() {
        pinned();
        tapExact("זמני היום");
        tap("שקיעה, ");
        tapExact("אפשרויות נוספות");
        tapExact("סגירה");
        tapExact("לצאת בלי לשמור");
        assertTrue(dump(), has("חישוב לפי שיטת אור החיים"));
        assertEquals(0, saved().size());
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
