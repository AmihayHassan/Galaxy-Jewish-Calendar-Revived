package com.galaxyjewishcalendar.revived.calendar.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.time.LocalDate;
import org.junit.Test;

public class ArukhHaShulchanCalcTest {
    private final ArukhHaShulchanCalc calc = new ArukhHaShulchanCalc();

    @Test public void matchesHebcalEveryDay() throws Exception {
        LearningOracle.assertMatches("arukh_hashulchan", calc);
    }

    @Test public void firstDayAndNothingBefore() {
        assertEquals("אורח חיים סימן א׳ סעיפים א׳–ח׳", calc.of(LocalDate.of(2020, 5, 29)));
        assertNull(calc.of(LocalDate.of(2020, 5, 28)));
    }

    @Test public void portionAcrossSimanim() {
        assertEquals("אורח חיים סימן א׳ סעיפים ט׳–ט״ז", calc.of(LocalDate.of(2020, 5, 30)));
        assertEquals("אורח חיים סימן ב׳ סעיף ט׳ עד סימן ג׳ סעיף ה׳", calc.of(LocalDate.of(2020, 6, 3)));
    }
}
