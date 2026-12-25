package com.galaxyjewishcalendar.revived.calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.time.LocalDate;
import org.junit.Test;

public class MoladTest {
    private static final char NBSP = '\u00A0';

    @Test public void theMoladOfShvat5787IsThursdayNight() {
        // worked out apart from the library: 2d 5h 204p after the first new moon, plus 62,939 months of 29d 12h 793p, Hebrew day 6 hour 5 = Thursday 23:55
        Molad.Lines l = Molad.of(LocalDate.of(2027, 1, 7)); // the day of the molad, a day before the eve of Rosh Chodesh Shvat
        assertNotNull(l);
        assertEquals("מולד חודש שבט", l.title);
        assertEquals("יום חמישי, 7" + NBSP + "בינואר · 23:55" + NBSP + "ו\u05BE\u20605" + NBSP + "חלקים", l.when);
        assertEquals("מולד חודש שבט: יום חמישי, 7 בינואר, בשעה 23 ו55 דקות וחמישה חלקים", l.spoken);
    }

    @Test public void itShowsOnShabbatMevarchimAndOnTheDayOfTheMolad() {
        assertNotNull("Shabbat Mevarchim", Molad.of(LocalDate.of(2027, 1, 2)));
        assertNotNull("the day of the molad (Thursday night 23:55)", Molad.of(LocalDate.of(2027, 1, 7)));
        assertNull("the Friday before Shabbat Mevarchim", Molad.of(LocalDate.of(2027, 1, 1)));
        for (int d = 3; d <= 6; d++) assertNull("Jan " + d, Molad.of(LocalDate.of(2027, 1, d))); // between the Shabbat and the molad
        assertNull("erev Rosh Chodesh", Molad.of(LocalDate.of(2027, 1, 8)));
        assertNull("Rosh Chodesh itself", Molad.of(LocalDate.of(2027, 1, 9)));
        assertNull("a plain Shabbat", Molad.of(LocalDate.of(2026, 12, 26)));
    }

    @Test public void theNextMonthIsNamedAcrossAYearEndAndAdar() {
        assertEquals("Shabbat Mevarchim before Adar II or Adar in 2027", true, anyTitleOn(LocalDate.of(2027, 2, 6)).startsWith("מולד חודש אדר"));
        assertTrue("Tishrei has no Shabbat Mevarchim", Molad.of(LocalDate.of(2026, 9, 5)) == null); // Shabbat 25 Elul, a week before its molad
    }

    @Test public void theMoladOfTishrei5787IsFridayEvening() {
        // worked out apart from the library: Hebrew day 0 (Saturday) hour 2 = Friday 20:59 and 1 chelek; it shows on its own day only
        Molad.Lines l = Molad.of(LocalDate.of(2026, 9, 11));
        assertNotNull(l);
        assertEquals("מולד חודש תשרי", l.title);
        assertEquals("יום שישי, 11" + NBSP + "בספטמבר · 20:59" + NBSP + "וחלק" + NBSP + "אחד", l.when);
    }

    private static String anyTitleOn(LocalDate near) {
        for (int i = -3; i <= 3; i++) {
            Molad.Lines l = Molad.of(near.plusDays(i));
            if (l != null) return l.title;
        }
        return "";
    }
}
