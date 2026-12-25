package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class OmerStripTest {
    @Test public void theCurrentWeekOpensIntoDaysAndTheOthersStayBars() {
        assertEquals("day 1: today is the first dot of week 1", "tffffffOOOOOO", OmerStrip.pattern(1));
        assertEquals("day 33: four weeks done, the fifth open at its fifth day", "FFFFppppt" + "ff" + "OO", OmerStrip.pattern(33));
        assertEquals("day 6: the last dot of the first week is still to come", "pppppt" + "f" + "OOOOOO", OmerStrip.pattern(6));
        assertEquals("day 8: the first week is a bar, the second opens", "Ftffffff" + "OOOOO", OmerStrip.pattern(8));
        assertEquals("day 48: the last week, one day to go", "FFFFFF" + "pppppt" + "f", OmerStrip.pattern(48));
    }

    @Test public void aWholeWeekIsOneFilledBarWithNoDots() {
        assertEquals("day 7", "FOOOOOO", OmerStrip.pattern(7));
        assertEquals("day 14", "FFOOOOO", OmerStrip.pattern(14));
        assertEquals("day 49: all seven weeks done", "FFFFFFF", OmerStrip.pattern(49));
    }

    @Test public void everyDayHasSevenWeeksAndAnOpenWeekOnlyInTheMiddleOfOne() {
        for (int n = 1; n <= 49; n++) {
            String p = OmerStrip.pattern(n);
            int dots = 0, bars = 0, today = 0;
            for (char c : p.toCharArray()) { if (c == 'F' || c == 'O') bars++; else dots++; if (c == 't') today++; }
            boolean whole = n % 7 == 0;
            assertEquals("day " + n, whole ? 7 : 6, bars);
            assertEquals("day " + n, whole ? 0 : 7, dots);
            assertEquals("day " + n + (whole ? ": no today dot" : ": exactly one today"), whole ? 0 : 1, today);
            assertEquals("day " + n + ": finished weeks", n / 7, p.chars().filter(c -> c == 'F').count());
        }
    }
}
