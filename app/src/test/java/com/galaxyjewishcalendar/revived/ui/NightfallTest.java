package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.events.Event;
import com.galaxyjewishcalendar.revived.events.EventStore;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/**
 * The Hebrew date turns when the stars come out, the Gregorian one at midnight. Sunday 30 May 2027 is 23 Iyar (day 38 of the Omer) by day and
 * 24 Iyar (day 39) by night; in Jerusalem the stars come out at about 20:00. Events stay on their own civil day.
 */
@RunWith(RobolectricTestRunner.class)
public class NightfallTest extends AppDriver {
    private static final LocalDate SUNDAY = LocalDate.of(2027, 5, 30), MONDAY = SUNDAY.plusDays(1);
    private static final String BY_DAY = "כ״ג באייר תשפ״ז", BY_NIGHT = "כ״ד באייר תשפ״ז", EVENING = "יום ראשון בלילה · 30 במאי 2027";

    private static void clockAt(String utc) { Today.use(Clock.fixed(Instant.parse(utc), ZoneId.of("Asia/Jerusalem"))); }

    private HomeScreen home() {
        for (View v : screen()) if (v instanceof HomeScreen) return (HomeScreen) v;
        throw new AssertionError("no home");
    }

    private boolean says(String text) { return has(text); }

    @Test public void atNightfallTheHebrewModeMarksTheNextDayAndTheCardSaysWhichEvening() {
        clockAt("2027-05-30T16:30:00Z"); // 19:30: after sunset, before the stars
        launch();
        assertEquals(SUNDAY, home().selectedDate());
        assertTrue(dump(), says(BY_DAY) && says("יום ראשון · 30 במאי 2027"));

        clockAt("2027-05-30T17:30:00Z"); // 20:30
        advance(2 * 3600000L); // the screen left open turns by itself
        assertEquals(MONDAY, home().selectedDate());
        assertTrue(home().isSelectedToday());
        assertTrue(dump(), says(BY_NIGHT) && says(EVENING));
        assertEquals("the times of day stay the clock's", SUNDAY, home().civilDate());

        home().goTo(SUNDAY); // the day itself, picked: nothing of the night about it
        idle();
        assertTrue(dump(), says(BY_DAY) && says("יום ראשון · 30 במאי 2027"));
    }

    @Test public void theGregorianModeKeepsTheClocksDayMarkedButTellsTheNewHebrewDate() {
        clockAt("2027-05-30T17:30:00Z");
        launch();
        tapExact("לועזי");
        idle();
        assertEquals(SUNDAY, home().selectedDate());
        assertTrue(dump(), says(BY_NIGHT) && says(EVENING));
        tapExact("עברי");
        idle();
        assertEquals("the selection moves with the mark", MONDAY, home().selectedDate());
    }

    @Test public void theEveningsBeforeAndAfterShabbatHaveTheirNames() {
        clockAt("2027-05-28T17:30:00Z");
        launch();
        assertTrue(dump(), says("ליל שבת · 28 במאי 2027"));
        activity.finish();
        clockAt("2027-05-29T17:30:00Z");
        launch();
        assertTrue(dump(), says("מוצאי שבת · 29 במאי 2027"));
    }

    @Test public void tonightsEventsLeadTheRowAndStayOnTheirOwnDay() {
        EventStore s = new EventStore(RuntimeEnvironment.getApplication());
        s.insert(new Event(0, "passed", SUNDAY, 600, SUNDAY, 660, Event.Repeat.ONCE, 0));
        s.insert(new Event(0, "tonight", SUNDAY, 1260, SUNDAY, 1320, Event.Repeat.ONCE, 0));
        s.insert(new Event(0, "monday", MONDAY, 540, MONDAY, 600, Event.Repeat.ONCE, 0));
        clockAt("2027-05-30T17:30:00Z");
        launch();
        assertTrue(dump(), says("tonight") && says("21:00") && !says("passed"));
        assertEquals("tapping it opens its own day", SUNDAY, home().eventDay());
    }

    @Test public void theEventRowStartsOverWhenTheClocksDayMovesUnderTheSameMarkedDay() {
        EventStore s = new EventStore(RuntimeEnvironment.getApplication());
        s.insert(new Event(0, "early", MONDAY, 480, MONDAY, 540, Event.Repeat.ONCE, 0));
        s.insert(new Event(0, "later", MONDAY, 960, MONDAY, 1020, Event.Repeat.ONCE, 0));
        clockAt("2027-05-30T18:00:00Z"); // Sunday 21:00: Monday is marked
        launch();
        assertTrue(dump(), says("early") && says("מחר 08:00"));
        clockAt("2027-05-31T11:00:00Z"); // Monday 14:00, the same process
        home().refreshToday();
        idle();
        assertTrue("what is next by now\n" + dump(), says("later") && !says("early"));
    }

    @Test public void theOmerCardSaysTonightWithTheNewCount() {
        clockAt("2027-05-30T17:30:00Z");
        launch();
        List<View> all = new ArrayList<>();
        walk(home(), all);
        for (View v : all) if (v instanceof OmerBadge) v.performClick();
        idle();
        assertTrue(dump(), says("ליל " + BY_NIGHT) && hasExact("היום") && says("תשעה ושלושים יום לעומר"));
    }
}
