package com.galaxyjewishcalendar.revived.calendar.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.time.LocalDate;
import org.junit.Test;

public class ShemiratHalashonTest {
    private final Calc calc = new ShemiratHalashon();

    @Test public void matchesTheSourceEveryDayFrom1900To2400() throws Exception {
        LearningOracle.assertMatches("shemirat_halashon", calc);
    }

    @Test public void readsTheDayFromTheHebrewDate() {
        assertEquals("חלק א׳, שער התבונה, פרק ו׳, קטעים ז׳–ח׳", calc.of(LocalDate.of(1990, 1, 1)));
        assertEquals("חלק א׳, שער התבונה, פרק י״ג, קטעים י״א–י״ג", calc.of(LocalDate.of(1991, 1, 24)));
    }

    @Test public void hasNothingBeforeTheCycleBegan() {
        assertNull(calc.of(LocalDate.of(1876, 2, 15)));
    }
}
