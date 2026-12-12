package com.galaxyjewishcalendar.revived.calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.time.LocalDate;
import java.util.List;
import org.junit.Test;

/** The times card's extra lines. Molad and portion values were checked against @hebcal/core (Molad, Sedra with il=true). */
public class DayDetailsTest {
    @Test public void moladInWords() {
        assertEquals("יום חמישי, 7 בינואר 2027, 23:55 ו־5 חלקים", DayDetails.molad(new JewishDate(5787, JewishDate.SHEVAT, 1)));
        assertTrue(DayDetails.molad(new JewishDate(5787, JewishDate.NISSAN, 1)).matches("יום שלישי, .*, 14:07 ו־8 חלקים"));
        assertTrue(DayDetails.molad(new JewishDate(5788, JewishDate.TISHREI, 1)).matches("יום חמישי, .*, 18:31 ו־14 חלקים"));
        assertTrue(DayDetails.molad(new JewishDate(5850, JewishDate.KISLEV, 1)).matches("יום חמישי, .*, 6:26 ו־8 חלקים"));
    }

    @Test public void theMoladIsTheComingMonthsExceptOnItsFirstDay() {
        assertEquals(JewishDate.SHEVAT, DayDetails.moladMonth(LocalDate.of(2026, 12, 15)).getJewishMonth()); // 5 Tevet: Shevat's is next
        assertEquals(JewishDate.TEVES, DayDetails.moladMonth(LocalDate.of(2026, 12, 11)).getJewishMonth());  // 1 Tevet: today's month
        assertEquals(JewishDate.TEVES, DayDetails.moladMonth(LocalDate.of(2026, 12, 10)).getJewishMonth());  // 30 Kislev, the first day of Rosh Chodesh
        List<DayDetails.Line> lines = DayDetails.of(LocalDate.of(2026, 12, 15));
        assertEquals("מולד חודש שבט", lines.get(lines.size() - 1).label);
    }

    @Test public void thePortionOfThisOrTheComingShabbat() {
        assertEquals("מקץ", DayDetails.parasha(LocalDate.of(2026, 12, 12)));   // Shabbat Chanukah
        assertEquals("מקץ", DayDetails.parasha(LocalDate.of(2026, 12, 9)));    // a Wednesday: the coming Shabbat's
        assertEquals("שמות · שבת מברכים", DayDetails.parasha(LocalDate.of(2027, 1, 2))); // Shevat begins on 9 January
        assertEquals("בהעלתך", DayDetails.parasha(LocalDate.of(2028, 6, 10)));
        assertEquals("צו · שבת פרה", DayDetails.parasha(LocalDate.of(2027, 3, 27)));
        assertNull(DayDetails.parasha(LocalDate.of(2026, 10, 3)));             // Shemini Atzeret on Shabbat: the festival has its own reading
    }

    @Test public void omerCount() {
        assertNull(DayDetails.omer(LocalDate.of(2027, 4, 22)));                // the first day of Pesach: counting starts that night
        assertEquals("א׳ בעומר", DayDetails.omer(LocalDate.of(2027, 4, 23)));
        assertEquals("ז׳ בעומר, שהם שבוע אחד", DayDetails.omer(LocalDate.of(2027, 4, 29)));
        assertEquals("ח׳ בעומר, שהם שבוע אחד ויום אחד", DayDetails.omer(LocalDate.of(2027, 4, 30)));
        assertEquals("ט״ז בעומר, שהם שני שבועות ושני ימים", DayDetails.omer(LocalDate.of(2027, 5, 8)));
        assertEquals("ל״ג בעומר, שהם ארבעה שבועות וחמישה ימים", DayDetails.omer(LocalDate.of(2027, 5, 25)));
        assertEquals("מ״ט בעומר, שהם שבעה שבועות", DayDetails.omer(LocalDate.of(2027, 6, 10)));
        assertNull(DayDetails.omer(LocalDate.of(2027, 6, 11)));                // Shavuot
    }
}
