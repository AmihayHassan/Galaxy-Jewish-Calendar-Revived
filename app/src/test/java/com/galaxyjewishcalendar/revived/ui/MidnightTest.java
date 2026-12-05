package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.View;
import com.galaxyjewishcalendar.revived.Today;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** The app left open over midnight: when it comes back, "today" is the new day, but a day the user picked on purpose stays. */
@RunWith(RobolectricTestRunner.class)
public class MidnightTest extends AppDriver {
    private static final ZoneId ZONE = ZoneId.of("Asia/Jerusalem");

    private static void clockAt(String instant) { Today.use(Clock.fixed(Instant.parse(instant), ZONE)); }

    @After public void realClock() { Today.use(null); }

    private HomeScreen home() {
        for (View v : screen()) if (v instanceof HomeScreen) return (HomeScreen) v;
        throw new AssertionError("no home screen");
    }

    @Test public void todayMovesOnWhenTheDayChangesWhileAway() {
        clockAt("2026-12-05T21:50:00Z"); // 23:50 in Jerusalem
        launch();
        assertEquals(LocalDate.of(2026, 12, 5), home().selectedDate());
        assertTrue(home().isSelectedToday());

        clockAt("2026-12-05T22:10:00Z"); // 00:10 the next day
        home().refreshToday();

        assertEquals("the selection that was today follows the new today", LocalDate.of(2026, 12, 6), home().selectedDate());
        assertTrue(home().isSelectedToday());
    }

    @Test public void aDayPickedOnPurposeStaysPutOverMidnight() {
        clockAt("2026-12-05T21:50:00Z");
        launch();
        home().goTo(LocalDate.of(2026, 12, 20));

        clockAt("2026-12-05T22:10:00Z");
        home().refreshToday();

        assertEquals(LocalDate.of(2026, 12, 20), home().selectedDate());
        assertFalse(home().isSelectedToday());
    }
}
