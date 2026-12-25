package com.galaxyjewishcalendar.revived.calendar.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.time.LocalDate;
import org.junit.Test;

public class CalcTest {
    @Test public void mishnaYomi() throws Exception {
        LearningOracle.assertMatches("mishna", new MishnaYomi());
        assertEquals("ברכות פרק א׳, משניות א׳–ב׳", new MishnaYomi().of(LocalDate.of(1947, 5, 20)));
        assertEquals("ברכות פרק א׳ משנה ה׳ עד פרק ב׳ משנה א׳", new MishnaYomi().of(LocalDate.of(1947, 5, 22)));
        assertNull(new MishnaYomi().of(LocalDate.of(1947, 5, 19)));
    }

    @Test public void perekYomi() throws Exception {
        LearningOracle.assertMatches("perek", new PerekYomi());
        assertEquals("ברכות פרק א׳", new PerekYomi().of(LocalDate.of(2002, 2, 9)));
        assertNull(new PerekYomi().of(LocalDate.of(2002, 2, 8)));
    }

    @Test public void nachYomi() throws Exception {
        LearningOracle.assertMatches("nach", new NachYomi());
        assertEquals("יהושע פרק א׳", new NachYomi().of(LocalDate.of(2007, 11, 1)));
        assertEquals("דברי הימים ב׳ פרק ל״ו", new NachYomi().of(LocalDate.of(2007, 11, 1).plusDays(741)));
        assertEquals("יהושע פרק א׳", new NachYomi().of(LocalDate.of(2007, 11, 1).plusDays(742)));
        assertNull(new NachYomi().of(LocalDate.of(2007, 10, 31)));
    }
}
