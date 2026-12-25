package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.events.Event;
import com.galaxyjewishcalendar.revived.events.EventStore;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** Small faults found in the review before 2.0.0. Sunday 30 May 2027, 20:30 in Jerusalem: the stars are out. */
@RunWith(RobolectricTestRunner.class)
public class ReviewFixesTest extends AppDriver {
    private static final LocalDate SUNDAY = LocalDate.of(2027, 5, 30);

    @Before public void clock() { Today.use(Clock.fixed(Instant.parse("2027-05-30T17:30:00Z"), ZoneId.of("Asia/Jerusalem"))); }

    private static void stored(Event e) {
        try (EventStore s = new EventStore(RuntimeEnvironment.getApplication())) { s.insert(e); }
    }

    @Test public void aRepeatThatRunsPastMidnightIsStillOnTheCardThatEvening() {
        LocalDate first = SUNDAY.minusWeeks(1);
        stored(new Event(0, "night shift", first, 22 * 60, first.plusDays(1), 2 * 60, Event.Repeat.WEEKLY, 0));
        launch();
        assertTrue(dump(), has("night shift"));
    }

    @Test public void changingOnlyTheWeekdaysAsksBeforeLeaving() {
        Event e = new Event(0, "gym", SUNDAY, 23 * 60, SUNDAY, 23 * 60 + 30, Event.Repeat.DAYS, 0);
        e.days = 1 | 1 << 2;
        stored(e);
        launch();
        tap("gym");
        tap("gym");
        tapExact("יום ד");
        idle();
        back();
        assertTrue(dump(), has("לבטל שינויים?"));
    }

    @Test public void theEndDatePickerDoesNotOfferATodayBeforeTheStart() {
        launch();
        for (android.view.View v : screen()) if (v instanceof HomeScreen) ((HomeScreen) v).goTo(SUNDAY.plusDays(10));
        idle();
        tap("אירוע חדש");
        tap("תאריך סיום");
        idle();
        assertTrue(dump(), has("אישור"));
        assertFalse(dump(), has("בחירת התאריך של היום"));
    }
}
