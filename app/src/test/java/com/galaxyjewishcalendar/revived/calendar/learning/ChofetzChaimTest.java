package com.galaxyjewishcalendar.revived.calendar.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.time.LocalDate;
import org.junit.Test;

public class ChofetzChaimTest {
    private final Calc calc = new ChofetzChaim();

    @Test public void matchesTheSourceEveryDayFrom1900To2400() throws Exception {
        LearningOracle.assertMatches("chofetz_chaim", calc);
    }

    @Test public void readsTheDayFromTheHebrewDate() {
        assertEquals("הלכות רכילות כלל ה׳ סעיפים ג׳–ד׳", calc.of(LocalDate.of(1990, 1, 1)));
        assertEquals("פתיחה, לאוין א׳–ב׳", calc.of(LocalDate.of(1991, 1, 24)));
    }

    @Test public void hasNothingBeforeTheCycleBegan() {
        assertNull(calc.of(LocalDate.of(1873, 9, 21)));
    }
}
