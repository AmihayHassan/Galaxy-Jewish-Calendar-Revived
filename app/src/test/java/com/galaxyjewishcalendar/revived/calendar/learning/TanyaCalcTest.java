package com.galaxyjewishcalendar.revived.calendar.learning;

import static org.junit.Assert.assertEquals;

import java.time.LocalDate;
import org.junit.Test;

public class TanyaCalcTest {
    private final Calc calc = new TanyaCalc();

    @Test public void matchesHebcalEveryDay() throws Exception {
        LearningOracle.assertMatches("tanya", calc);
    }

    @Test public void readableDays() {
        assertEquals("לקוטי אמרים, שער הספר", calc.of(LocalDate.of(2025, 12, 9))); // 19 Kislev 5786: the cycle begins
        assertEquals("קונטרס אחרון סימן ט׳", calc.of(LocalDate.of(2025, 12, 8))); // 18 Kislev 5786: the cycle ends
    }
}
