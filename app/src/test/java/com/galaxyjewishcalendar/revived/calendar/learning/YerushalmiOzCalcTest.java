package com.galaxyjewishcalendar.revived.calendar.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.time.LocalDate;
import org.junit.Test;

public class YerushalmiOzCalcTest {
    private final YerushalmiOzCalc calc = new YerushalmiOzCalc();

    @Test public void matchesTheTable() throws Exception {
        LearningOracle.assertMatches("yerushalmi_oz", calc);
    }

    @Test public void startsAtBerachot1OnTheFirstDay() {
        assertNull(calc.of(LocalDate.of(2022, 11, 13)));
        assertEquals("ברכות א׳", calc.of(LocalDate.of(2022, 11, 14)));
        assertEquals("ברכות ב׳", calc.of(LocalDate.of(2022, 11, 15)));
    }
}
