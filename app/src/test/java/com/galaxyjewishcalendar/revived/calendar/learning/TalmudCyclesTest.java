package com.galaxyjewishcalendar.revived.calendar.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import com.galaxyjewishcalendar.revived.calendar.DailyLearning;
import com.galaxyjewishcalendar.revived.calendar.Letters;
import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.time.DayOfWeek;
import java.time.LocalDate;
import org.junit.Test;

public final class TalmudCyclesTest {
    @Test
    public void bavliMatchesTheSource() throws Exception {
        LearningOracle.assertMatches("bavli", new BavliCalc());
    }

    @Test
    public void yerushalmiMatchesTheSource() throws Exception {
        LearningOracle.assertMatches("yerushalmi", new YerushalmiCalc());
    }

    @Test
    public void readableDays() {
        assertEquals("ערכין כ״ד", new BavliCalc().of(LocalDate.of(2026, 12, 11)));
        assertEquals("סנהדרין נ״ג", new YerushalmiCalc().of(LocalDate.of(2026, 12, 11)));
        assertNull(new YerushalmiCalc().of(LocalDate.of(2027, 10, 11)));
    }

    /** The two Bavli lengths: 2702 days with Shekalim at 13 dapim until 23 Jun 1975, 2711 with 22 from the next day. */
    @Test
    public void theBavliChangedLengthIn1975() {
        BavliCalc bavli = new BavliCalc();
        assertEquals("ברכות ב׳", bavli.of(LocalDate.of(1923, 9, 11)));
        assertEquals("נדה ע״ג", bavli.of(LocalDate.of(1975, 6, 23)));
        assertEquals("ברכות ב׳", bavli.of(LocalDate.of(1975, 6, 24)));
        assertEquals("שקלים י״ג", bavli.of(LocalDate.of(1924, 12, 8)));
        assertEquals("יומא ב׳", bavli.of(LocalDate.of(1924, 12, 9))); // old cycle: Shekalim ends at 13
        assertEquals("שקלים כ״ב", bavli.of(LocalDate.of(1976, 9, 29)));
        assertEquals("יומא ב׳", bavli.of(LocalDate.of(1976, 9, 30))); // new cycle: Shekalim ends at 22
    }

    /** Kinnim, Tamid and Midos are numbered on from Meilah (23, 26 and 34), not from daf 2. */
    @Test
    public void kinnimTamidAndMidosGoOnFromMeilah() {
        BavliCalc bavli = new BavliCalc();
        assertEquals("קינים כ״ג", bavli.of(LocalDate.of(1982, 8, 30)));
        assertEquals("תמיד כ״ו", bavli.of(LocalDate.of(1982, 9, 2)));
        assertEquals("מדות ל״ד", bavli.of(LocalDate.of(1982, 9, 10)));
        assertEquals("נדה ע״ג", bavli.of(LocalDate.of(1982, 11, 24)));
    }

    /** Beyond the 2400 the test source stops at, the Vilna Yerushalmi keeps one daf a day except Yom Kippur and Tisha B'Av. */
    @Test
    public void theYerushalmiGoesOnAfter2400() {
        YerushalmiCalc yerushalmi = new YerushalmiCalc();
        int tractate = 0, daf = 0; // where the reading must be: found on the first day, then stepped by one
        boolean found = false;
        for (LocalDate day = LocalDate.of(2400, 1, 1); day.isBefore(LocalDate.of(2500, 1, 1)); day = day.plusDays(1)) {
            String got = yerushalmi.of(day);
            JewishDate h = new JewishDate(day);
            boolean noDaf = (h.getJewishMonth() == JewishDate.TISHREI && h.getJewishDayOfMonth() == 10)
                    || (h.getJewishMonth() == JewishDate.AV && ((h.getJewishDayOfMonth() == 9 && day.getDayOfWeek() != DayOfWeek.SATURDAY)
                        || (h.getJewishDayOfMonth() == 10 && day.getDayOfWeek() == DayOfWeek.SUNDAY)));
            if (noDaf) {
                assertNull(day.toString(), got);
                continue;
            }
            if (!found) { // find today's place from its text, once
                for (int t = 0; !found && t < Shas.YERUSHALMI.length; t++)
                    for (int d = 0; !found && d < Shas.YERUSHALMI_DAPIM[t]; d++)
                        if ((Shas.YERUSHALMI[t] + " " + Letters.number(d + 1)).equals(got)) { tractate = t; daf = d; found = true; }
                assertEquals(true, found);
            }
            assertEquals(day.toString(), Shas.YERUSHALMI[tractate] + " " + Letters.number(daf + 1), got);
            if (++daf == Shas.YERUSHALMI_DAPIM[tractate]) { daf = 0; tractate = (tractate + 1) % Shas.YERUSHALMI.length; }
        }
    }

    /** Nothing stops at 2400: far ahead, a cycle repeats itself after its length (2711 days for the Bavli). */
    @Test
    public void theBavliKeepsGoingForever() {
        LocalDate far = LocalDate.of(2900, 3, 1);
        assertEquals(new BavliCalc().of(far), new BavliCalc().of(far.plusDays(2711)));
        assertNotNull(new YerushalmiCalc().of(far));
    }

    /** Nothing before the first day (11 Sep 1923, 2 Feb 1980), a reading on it. */
    @Test
    public void theFirstDayIsTheGuard() {
        assertNull(new BavliCalc().of(BavliCalc.START.minusDays(1)));
        assertNotNull(new BavliCalc().of(BavliCalc.START));
        assertNull(new YerushalmiCalc().of(YerushalmiCalc.START.minusDays(1)));
        assertNotNull(new YerushalmiCalc().of(YerushalmiCalc.START));
    }

    @Test
    public void noCycleThrowsLongBeforeItBegan() {
        for (DailyLearning.Cycle c : DailyLearning.Cycle.values()) {
            DailyLearning.of(c, LocalDate.of(1900, 1, 1));
            DailyLearning.of(c, LocalDate.of(1950, 1, 1));
        }
    }
}
