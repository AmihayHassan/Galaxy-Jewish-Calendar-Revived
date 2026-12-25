package com.galaxyjewishcalendar.revived.calendar.learning;

import static org.junit.Assert.assertEquals;

import java.time.LocalDate;
import org.junit.Test;

public class TehillimCalcTest {
    private final Calc calc = new TehillimCalc();

    @Test public void matchesHebcalEveryDay() throws Exception {
        LearningOracle.assertMatches("tehillim", calc);
    }

    @Test public void readableDays() {
        assertEquals("תהילים א׳–ט׳", calc.of(LocalDate.of(2025, 9, 23))); // 1 Tishrei 5786
        assertEquals("תהילים קי״ט, פסוקים א׳–צ״ו", calc.of(LocalDate.of(2025, 10, 17))); // 25 Tishrei
        assertEquals("תהילים ק״מ–ק״נ", calc.of(LocalDate.of(2025, 11, 20))); // 29 Cheshvan 5786, a 29-day month
    }
}
