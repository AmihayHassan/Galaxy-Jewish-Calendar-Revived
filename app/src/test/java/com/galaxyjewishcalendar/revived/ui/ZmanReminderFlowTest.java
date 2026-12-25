package com.galaxyjewishcalendar.revived.ui;

import android.view.View;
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
        assertTrue(dump(), has("עדיין אין תזכורות משלכם"));
        assertTrue(hasExact("תזכורת חדשה"));
    }

    @Test public void aNewReminderIsFivePastTzeitEveryDayAndSavesInOneTap() {
        openList();
        tapExact("תזכורת חדשה");
        assertTrue(dump(), has("5 דקות אחרי צאת הכוכבים"));
        assertTrue("Shabbat is off unless asked", has("מלבד שבת וחג"));
        tapExact("שמירה");
        assertTrue(dump(), has("הבאה:"));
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

    private boolean checked(String label) {
        for (View v : findAll(label, true)) { // the same words also appear in the summary above
            android.view.ViewParent p = v.getParent();
            while (p != null && !(p instanceof OptionRow)) p = p.getParent();
            if (p != null) return ((View) p).createAccessibilityNodeInfo().isChecked();
        }
        throw new AssertionError(label);
    }

    /** The repeat row opens its sheet; one of the choices is tapped. */
    private void repeatTo(String choice) {
        tapExact("חזרה");
        tapExact(choice);
    }

    @Test public void onlyOneRepeatChoiceIsSelectedAtATime() {
        openList();
        tapExact("תזכורת חדשה");
        tapExact("חזרה");
        assertTrue(checked("כל יום"));
        tapExact("ימים א–ה");
        tapExact("חזרה");
        assertTrue(checked("ימים א–ה"));
        assertFalse("weekdays is not also every day", checked("כל יום"));
    }

    @Test public void pickingSpecificDaysAlwaysOffersSaturday() {
        openList();
        tapExact("תזכורת חדשה");
        assertFalse("the day chips are folded away until asked for", hasExact("ש"));
        repeatTo("בחירת ימים");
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
        repeatTo("פעם אחת");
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
        assertFalse("no day to choose while it repeats", hasExact("תאריך"));
        repeatTo("פעם אחת");
        assertTrue(dump(), hasExact("תאריך") && hasExact("היום"));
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
        assertTrue("it has a real moment on that Friday", has("הבאה:"));
        assertFalse(dump(), has("לא להתריע בשבת ובחג"));
        tap("הזמן, ");
        assertTrue(dump(), has("הדלקת נרות") && has("כניסת שבת") && has(ZmanReminderText.shortDay(friday)));
        tapExact("הדלקת נרות");
        tapExact("חזרה");
        assertFalse("no weekdays to choose for it", hasExact("בחירת ימים") || hasExact("ימים א–ה"));
    }

    private void onlyDays(String... letters) {
        repeatTo("בחירת ימים");
        for (String d : new String[] {"א", "ב", "ג", "ד", "ה", "ו", "ש"}) if (!java.util.Arrays.asList(letters).contains(d)) tapExact(d);
    }

    @Test public void whenTheSwitchAloneKeepsItSilentTheRedLineSaysSo() {
        openList();
        tapExact("תזכורת חדשה");
        onlyDays("ו"); // Friday night: already Shabbat
        assertTrue(dump(), has("הזמן שבחרת חל רק בשבת או בחג"));
        tap("לא להתריע בשבת ובחג");
        tapExact("להתריע גם בשבת");
        assertFalse(dump(), has("הזמן שבחרת חל רק בשבת או בחג"));
        assertTrue(has("הבאה:"));
    }

    @Test public void saturdayOnlyAtSunriseGetsTheSameLine() {
        openList();
        tapExact("תזכורת חדשה");
        tap("הזמן, ");
        tap("הנץ החמה");
        onlyDays("ש");
        assertTrue(dump(), has("הזמן שבחרת חל רק בשבת או בחג"));
    }

    @Test public void noDaysAtAllKeepsTheGeneralLine() {
        openList();
        tapExact("תזכורת חדשה");
        onlyDays();
        assertTrue(dump(), has("בחרו לפחות יום אחד") && !has("חל רק בשבת"));
    }

    private android.widget.EditText noteField() {
        for (android.view.View v : screen()) if (v instanceof android.widget.EditText) return (android.widget.EditText) v;
        throw new AssertionError(dump());
    }

    @Test public void withoutANoteTheTimingTextIsEverywhereAndTheFieldShowsItAsTheHint() {
        openList();
        tapExact("תזכורת חדשה");
        assertTrue(has("אם נשאר ריק, יופיע זמן התזכורת"));
        assertTrue(dump(), has("כותרת (לא חובה)") && has("0/60"));
        assertEquals("the empty field offers the default text", ZmanReminderText.summary(new ZmanReminder(0, "tzeit", true, 5, ZmanReminder.EVERY_DAY, false, true)), noteField().getHint().toString());
        tapExact("שמירה");
        assertEquals("", saved().get(0).note);
        assertTrue(dump(), has("דקות אחרי צאת הכוכבים") && !has("אחרי צאת הכוכבים · "));
    }

    @Test public void aNoteReplacesTheTimingTextInTheSummaryAndTheListAndIsKept() {
        openList();
        tapExact("תזכורת חדשה");
        noteField().setText("  להדליק נרות  ");
        idle();
        assertTrue(dump(), hasExact("להדליק נרות") && has("15/60"));
        tapExact("שמירה");
        assertEquals("trimmed and kept", "להדליק נרות", saved().get(0).note);
        assertTrue(dump(), hasExact("להדליק נרות") && has("צאת הכוכבים · כל יום"));
    }

    @Test public void theNoteStopsAtSixtyLetters() {
        openList();
        tapExact("תזכורת חדשה");
        noteField().setText("א".repeat(80));
        idle();
        assertEquals(60, noteField().getText().length());
    }

    @Test public void typingANoteMakesLeavingAskFirst() {
        new ZmanReminderStore(RuntimeEnvironment.getApplication()).save(new ZmanReminder(0, "tzeit", true, 5, ZmanReminder.EVERY_DAY, false, true));
        openList();
        tap("5 דקות אחרי צאת הכוכבים");
        tapExact("סגירה");
        assertFalse("nothing changed: it just closes", has("לצאת בלי לשמור"));
        tap("5 דקות אחרי צאת הכוכבים");
        noteField().setText("משהו");
        idle();
        tapExact("סגירה");
        assertTrue(dump(), has("לצאת בלי לשמור"));
    }

    private static final java.util.concurrent.Executor REAL_WORKER = ChoiceSheets.worker;

    @org.junit.Before public void ringsAtOnce() { ChoiceSheets.worker = Runnable::run; }

    @After public void ringsOnTheirThread() { ChoiceSheets.worker = REAL_WORKER; }

    /** The rows of the table of rings: each one is read as a whole sentence ("…, בשעה 16:52"). */
    private long ringLines() { return screen().stream().filter(v -> desc(v).contains("בשעה")).count(); }

    @Test public void theNextRingIsAButtonThatOpensTenAndShowsMoreTenAtATime() {
        openList();
        tapExact("תזכורת חדשה");
        assertTrue(dump(), has("לחצו לרשימת התזכורות הבאות"));
        tap("לחצו לרשימת התזכורות הבאות");
        assertTrue(dump(), has("התזכורות הבאות") && has("לפי המקום השמור והבחירות הנוכחיות"));
        assertEquals(10, ringLines());
        tapExact("להציג עוד");
        assertEquals(20, ringLines());
    }

    @Test public void theTableSaysWhichYearAndGivesTheHebrewDateOfEachRow() {
        openList();
        tapExact("תזכורת חדשה");
        tap("לחצו לרשימת התזכורות הבאות");
        assertTrue(dump(), hasExact(String.valueOf(Today.date().getYear()))); // the first heading names both years, each by its own calendar
        String row = screen().stream().map(v -> desc(v)).filter(d -> d.startsWith("הבאה: ") && d.contains("בשעה")).findFirst().get();
        assertTrue(row, row.matches(".*, \\d+ ב[^,]+ \\d{4}, .+ ת[^,]+, בשעה \\d+:\\d\\d")); // the Gregorian date with its year, the Hebrew one with its year, then the time
    }

    @Test public void theFirstRowIsTheNextOneAndTheRestAreAligned() {
        openList();
        tapExact("תזכורת חדשה");
        tap("לחצו לרשימת התזכורות הבאות");
        assertTrue(dump(), has("הבאה: "));
        assertEquals("only the first row is framed as the nearest", 1, screen().stream().filter(v -> desc(v).startsWith("הבאה: ") && desc(v).contains("בשעה")).count());
    }

    @Test public void aSlowShowMoreShowsASpinnerAfterAMomentAndKeepsItBriefly() {
        java.util.List<Runnable> jobs = new java.util.ArrayList<>();
        openList();
        tapExact("תזכורת חדשה");
        tap("לחצו לרשימת התזכורות הבאות");
        ChoiceSheets.worker = jobs::add; // the answer takes as long as we say
        tapExact("להציג עוד");
        advance(100);
        assertFalse("a short wait shows nothing", has("טוען…"));
        advance(100);
        assertTrue("the wait is felt: a spinner and a word", has("טוען…"));
        jobs.get(0).run();
        idle();
        assertEquals("the answer is in but the spinner stays a moment so it does not flash", 10, ringLines());
        advance(500);
        assertEquals(20, ringLines());
        assertFalse(has("טוען…"));
    }

    @Test public void aQuickShowMoreNeverShowsTheSpinner() {
        openList();
        tapExact("תזכורת חדשה");
        tap("לחצו לרשימת התזכורות הבאות");
        tapExact("להציג עוד");
        idle();
        assertFalse(has("טוען…"));
        assertEquals(20, ringLines());
    }

    @Test public void thereIsNoListWhenNothingRingsOrForAOneTimeReminder() {
        openList();
        tapExact("תזכורת חדשה");
        onlyDays("ו");
        assertFalse("red line: nothing to list", has("לחצו לרשימת התזכורות הבאות"));
        repeatTo("פעם אחת");
        assertFalse("a one-time reminder has only one ring", has("לחצו לרשימת התזכורות הבאות"));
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
        assertTrue(dump(), has("תזכורת לפי זמני היום") && has("בזמן שקיעה"));
        tapExact("שמירה");
        assertEquals("shkia", saved().get(0).key);
        assertEquals("on the time, not minutes away", 0, saved().get(0).minutes);
        assertTrue("the list shows what was set", has("הבאה:"));
    }

    @Test public void theHeaderBellOpensTheListOverTheTimesAndBackReturnsToThem() {
        launch();
        tapExact("זמני היום");
        tap("תזכורות לזמני היום");
        assertTrue(dump(), has("עדיין אין תזכורות משלכם"));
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
