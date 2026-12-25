package com.galaxyjewishcalendar.revived.calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.calendar.MonthModel.Cell;
import com.galaxyjewishcalendar.revived.calendar.MonthModel.Mode;
import java.time.LocalDate;
import org.junit.Test;

public class MonthModelTest {
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 3);

    private static Cell cellOf(MonthModel m, LocalDate d) {
        for (Cell c : m.cells) if (c.date.equals(d)) return c;
        throw new AssertionError("no cell for " + d);
    }

    @Test public void theDaysOfTheOmerCarryTheirNumberAlsoOutsideTheMonth() {
        MonthModel may = MonthModel.build(Mode.GREGORIAN, LocalDate.of(2027, 5, 1), TODAY, TODAY);
        Cell day38 = cellOf(may, LocalDate.of(2027, 5, 30));
        assertEquals(38, day38.omer);
        assertTrue("TalkBack hears the count\n" + day38.description, day38.description.endsWith(", שמונה ושלושים יום לעומר"));
        Cell day3 = cellOf(may, LocalDate.of(2027, 4, 25)); // the grid's first row still shows April
        assertFalse(day3.inMonth);
        assertEquals("a day of another month is counted too", 3, day3.omer);
        MonthModel june = MonthModel.build(Mode.GREGORIAN, LocalDate.of(2027, 6, 1), TODAY, TODAY);
        assertEquals("the last day of the count", 49, cellOf(june, LocalDate.of(2027, 6, 10)).omer);
        assertEquals("Shavuot: counting is over", 0, cellOf(june, LocalDate.of(2027, 6, 11)).omer);
        for (Cell c : MonthModel.build(Mode.GREGORIAN, LocalDate.of(2026, 12, 1), TODAY, TODAY).cells) assertEquals(c.date.toString(), 0, c.omer);
    }

    @Test public void gregorianDecember2026() {
        LocalDate a = MonthModel.monthStart(Mode.GREGORIAN, TODAY);
        assertEquals(LocalDate.of(2026, 12, 1), a);
        MonthModel m = MonthModel.build(Mode.GREGORIAN, a, TODAY, TODAY);
        assertEquals("דצמבר", m.monthTitle);
        assertEquals("2026", m.yearTitle);
        assertEquals(5, m.rows); // 1 Dec 2026 is a Tuesday: 2 leading + 31 = 33 -> 5 rows
        assertEquals(35, m.cells.size());
        Cell c = m.cells.get(2 + 2); // 3 Dec
        assertTrue(c.today && c.selected && c.inMonth);
        assertEquals("3", c.main);
        assertFalse(m.cells.get(0).inMonth);
    }

    @Test public void hebrewMonthIsAlwaysWholeAndStartsOnDayOne() {
        LocalDate a = MonthModel.monthStart(Mode.HEBREW, TODAY);
        MonthModel m = MonthModel.build(Mode.HEBREW, a, TODAY, TODAY);
        assertEquals("כסלו", m.monthTitle);
        assertEquals("תשפ״ז", m.yearTitle);
        int lead = a.getDayOfWeek().getValue() % 7;
        assertEquals("א", m.cells.get(lead).main);
        long inMonth = m.cells.stream().filter(c -> c.inMonth).count();
        assertEquals(MonthModel.monthLength(Mode.HEBREW, a), inMonth);
        assertTrue(m.cells.get(lead).description.contains("כסלו"));
    }

    @Test public void monthNavigationRoundTrips() {
        for (Mode mode : Mode.values()) {
            LocalDate a = MonthModel.monthStart(mode, TODAY);
            for (int i = 0; i < 40; i++) {
                LocalDate next = MonthModel.shiftMonth(mode, a, 1);
                assertEquals(next, MonthModel.monthStart(mode, next)); // lands on a first day
                assertEquals(a, MonthModel.shiftMonth(mode, next, -1));
                a = next;
            }
        }
    }

    @Test public void hebrewYearShiftKeepsTheMonthName() {
        LocalDate kislev = MonthModel.monthStart(Mode.HEBREW, TODAY);
        for (int dir = -1; dir <= 1; dir += 2) {
            LocalDate s = MonthModel.shiftYear(Mode.HEBREW, kislev, dir);
            assertEquals("כסלו", MonthModel.build(Mode.HEBREW, s, s, TODAY).monthTitle);
        }
        // from Adar (non-leap) the next year may have Adar I and II: lands on a valid first day anyway
        LocalDate adar = MonthModel.monthStart(Mode.HEBREW, LocalDate.of(2026, 3, 1));
        LocalDate s = MonthModel.shiftYear(Mode.HEBREW, adar, 1);
        assertEquals(s, MonthModel.monthStart(Mode.HEBREW, s));
    }

    @Test public void landingKeepsTheDayNumberAndClamps() {
        LocalDate jan31 = LocalDate.of(2026, 1, 31);
        LocalDate feb = LocalDate.of(2026, 2, 1);
        assertEquals(LocalDate.of(2026, 2, 28), MonthModel.landOn(Mode.GREGORIAN, feb, jan31));
    }

    @Test public void yearArrowsFromAdarIIGoToAdarInAPlainYear() {
        LocalDate adarII = LocalDate.of(2024, 3, 11); // 1 Adar II 5784 (leap)
        LocalDate next = MonthModel.shiftYear(Mode.HEBREW, adarII, 1);
        assertEquals(LocalDate.of(2025, 3, 1), next); // 1 Adar 5785
        LocalDate back = MonthModel.shiftYear(Mode.HEBREW, LocalDate.of(2027, 3, 10), -1); // 1 Adar II 5787 -> 5786 (plain)
        assertEquals(LocalDate.of(2026, 2, 18), back); // 1 Adar 5786
    }

    @Test public void shortNamesFitTheCell() {
        assertEquals("חנוכה", MonthModel.shortName("ג׳ חנוכה"));
        assertEquals("ערב חנוכה", MonthModel.shortName("ערב חנוכה"));
        assertEquals("ראש חודש", MonthModel.shortName("ראש חודש טבת"));
        assertEquals("שמיני עצרת", MonthModel.shortName("שמיני עצרת ושמחת תורה"));
    }
}
