package com.galaxyjewishcalendar.revived.calendar.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.time.LocalDate;
import org.junit.Test;

public class AmudCalcTest {
    private final AmudCalc calc = new AmudCalc();

    @Test public void matchesTheTable() throws Exception {
        LearningOracle.assertMatches("amud", calc);
    }

    @Test public void startsAtBerachot2aOnTheFirstDay() {
        assertNull(calc.of(LocalDate.of(2023, 10, 15)));
        assertEquals("ברכות ב׳ ע״א", calc.of(LocalDate.of(2023, 10, 16)));
        assertEquals("ברכות ב׳ ע״ב", calc.of(LocalDate.of(2023, 10, 17)));
    }
}
