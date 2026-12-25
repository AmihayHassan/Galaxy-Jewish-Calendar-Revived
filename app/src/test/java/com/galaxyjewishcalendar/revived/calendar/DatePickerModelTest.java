package com.galaxyjewishcalendar.revived.calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.calendar.DatePickerModel.Unit;
import com.galaxyjewishcalendar.revived.calendar.MonthModel.Mode;
import java.time.LocalDate;
import org.junit.Test;

public class DatePickerModelTest {
    @Test public void anEndDateStopsAtItsStartAndShowsNothingEarlier() {
        LocalDate start = LocalDate.of(2026, 12, 17);
        DatePickerModel m = new DatePickerModel(Mode.GREGORIAN, LocalDate.of(2027, 12, 10));
        m.setMin(start);
        m.setYear(2026); // 10 December 2026 is before the start: it lands on the start day, it is not refused
        assertEquals(start, m.date());
        m.setDay(16);
        assertEquals("a day before the start stays on the start", start, m.date());
        m.setMonthIndex(10);
        assertEquals("so does a month that ends before it", start, m.date());
        assertFalse("the 16th is in the past", m.dayVisible(16));
        assertTrue(m.dayVisible(17));
        assertFalse("November has no day on or after the start", m.monthVisible(10));
        assertTrue(m.monthVisible(11));
        assertFalse(m.yearVisible(2025));
        assertTrue(m.yearVisible(2026));
        DatePickerModel h = new DatePickerModel(Mode.HEBREW, LocalDate.of(2027, 12, 10));
        h.setMin(start);
        h.setYear(h.year() - 1);
        assertEquals("the same in the Hebrew calendar", start, h.date());
        assertFalse(h.yearVisible(h.year() - 1));
    }

    @Test public void parseNumbers() {
        assertEquals(15, DatePickerModel.parseNumber("טו"));
        assertEquals(15, DatePickerModel.parseNumber("ט״ו"));
        assertEquals(786, DatePickerModel.parseNumber("תשפ״ו"));
        assertEquals(2026, DatePickerModel.parseNumber("2026"));
        assertEquals(0, DatePickerModel.parseNumber("abc"));
    }

    @Test public void gregorianMonthAndYearClamp() {
        DatePickerModel m = new DatePickerModel(Mode.GREGORIAN, LocalDate.of(2026, 1, 31));
        m.setMonthIndex(1);
        assertEquals(LocalDate.of(2026, 2, 28), m.date());
        m.setDate(LocalDate.of(2024, 2, 29));
        m.setYear(2025);
        assertEquals(LocalDate.of(2025, 2, 28), m.date());
    }

    @Test public void hebrewMonthListHasTwelveOrThirteen() {
        DatePickerModel m = new DatePickerModel(Mode.HEBREW, LocalDate.of(2026, 3, 1)); // 5786 (not leap)
        assertEquals(12, m.monthNames().size());
        assertEquals("תשרי", m.monthNames().get(0));
        m.setDate(LocalDate.of(2024, 3, 1)); // 5784 (leap)
        assertEquals(13, m.monthNames().size());
    }

    @Test public void hebrewYearChangeKeepsMonthName() {
        DatePickerModel m = new DatePickerModel(Mode.HEBREW, LocalDate.of(2024, 3, 1)); // Adar I 5784
        String name = m.monthNames().get(m.monthIndex());
        m.setYear(5786); // no Adar I there (5786 is not leap): falls back to a month of that year
        assertEquals(5786, m.year());
        m.setYear(5787);
        assertEquals(5787, m.year());
        m.setDate(LocalDate.of(2026, 9, 12)); // 1 Tishrei 5787
        m.setYear(5788);
        assertEquals("תשרי", m.monthNames().get(m.monthIndex()));
        assertEquals(1, m.day());
        assertEquals(name.isEmpty(), false);
    }

    @Test public void adarIIKeepsAdarWhenTheYearIsPlain() {
        DatePickerModel m = new DatePickerModel(Mode.HEBREW, LocalDate.of(2024, 3, 11)); // 1 Adar II 5784
        m.setYear(5785);
        assertEquals("אדר", m.monthNames().get(m.monthIndex()));
        m.setDate(LocalDate.of(2024, 3, 11));
        m.jump(Unit.YEAR, 1);
        assertEquals("the year jump too", "אדר", m.monthNames().get(m.monthIndex()));
    }

    @Test public void jumpsMatchMonthModel() {
        DatePickerModel m = new DatePickerModel(Mode.HEBREW, LocalDate.of(2026, 5, 10));
        LocalDate before = m.date();
        m.jump(Unit.WEEK, 1);
        assertEquals(before.plusDays(7), m.date());
        m.jump(Unit.WEEK, -1);
        m.jump(Unit.MONTH, 1);
        assertEquals(MonthModel.landOn(Mode.HEBREW, MonthModel.shiftMonth(Mode.HEBREW, MonthModel.monthStart(Mode.HEBREW, before), 1), before), m.date());
    }

    @Test public void typedDayAndYear() {
        DatePickerModel m = new DatePickerModel(Mode.HEBREW, LocalDate.of(2026, 5, 10));
        m.typedYear("תשפ״ח");
        assertEquals(5788, m.year());
        m.typedDay("ל״א"); // out of range: ignored
        m.typedDay("טו");
        assertEquals(15, m.day());
        m.setMode(Mode.GREGORIAN);
        m.typedYear("2030");
        assertEquals(2030, m.date().getYear());
    }

    @Test public void typingGuardRefusesImpossibleDays() {
        DatePickerModel feb = new DatePickerModel(Mode.GREGORIAN, LocalDate.of(2027, 2, 10)); // 28 days
        assertTrue(feb.allowsDay("") && feb.allowsDay("2") && feb.allowsDay("28"));
        assertFalse("30 February", feb.allowsDay("30"));
        assertFalse("29 February in a common year", feb.allowsDay("29"));
        assertFalse("too large", feb.allowsDay("32"));
        assertFalse("zero", feb.allowsDay("0"));
        assertFalse("three digits", feb.allowsDay("101"));
        assertFalse("letters in the Gregorian calendar", feb.allowsDay("ל"));
        assertTrue("29 February in a leap year", new DatePickerModel(Mode.GREGORIAN, LocalDate.of(2028, 2, 1)).allowsDay("29"));
        DatePickerModel heb = new DatePickerModel(Mode.HEBREW, LocalDate.of(2026, 5, 10));
        assertTrue(heb.allowsDay("טו") && heb.allowsDay("ט״ו") && heb.allowsDay("15"));
        assertFalse("no 31st in a Hebrew month", heb.allowsDay("לא"));
        assertFalse("mixed", heb.allowsDay("ט5"));
    }

    @Test public void typingGuardKeepsYearsInRange() {
        DatePickerModel g = new DatePickerModel(Mode.GREGORIAN, LocalDate.of(2026, 5, 10));
        assertTrue(g.allowsYear("") && g.allowsYear("2") && g.allowsYear("20") && g.allowsYear("202") && g.allowsYear("2026") && g.allowsYear("1900"));
        assertFalse(g.allowsYear("3"));
        assertFalse("past the range", g.allowsYear("2201"));
        assertFalse("five digits", g.allowsYear("20260"));
        assertFalse("before the range", g.allowsYear("1899"));
        DatePickerModel h = new DatePickerModel(Mode.HEBREW, LocalDate.of(2026, 5, 10));
        assertTrue(h.allowsYear("5786") && h.allowsYear("786") && h.allowsYear("תשפ״ו") && h.allowsYear("57"));
        assertFalse(h.allowsYear("6101"));
        assertTrue("786-style short years", h.allowsYear("9"));
        assertFalse(h.allowsYear("2"));
    }

    @Test public void nothingBefore1900() {
        DatePickerModel g = new DatePickerModel(Mode.GREGORIAN, LocalDate.of(1900, 3, 15));
        g.jump(Unit.YEAR, -1);
        assertEquals(LocalDate.of(1900, 3, 15), g.date());
        g.setYear(1899);
        assertEquals(LocalDate.of(1900, 3, 15), g.date());
        g.setDate(LocalDate.of(1900, 1, 3));
        g.jump(Unit.WEEK, -1);
        assertEquals("a week back would be 1899", LocalDate.of(1900, 1, 3), g.date());
        g.jump(Unit.DAY, -1);
        g.jump(Unit.DAY, -1);
        assertEquals(LocalDate.of(1900, 1, 1), g.date());
        g.jump(Unit.DAY, -1);
        assertEquals(LocalDate.of(1900, 1, 1), g.date());
        g.setMonthIndex(0);
        g.setDay(1);
        assertEquals(LocalDate.of(1900, 1, 1), g.date());
        DatePickerModel h = new DatePickerModel(Mode.HEBREW, LocalDate.of(1900, 1, 5));
        h.jump(Unit.MONTH, -1);
        assertEquals("a month back is before 1900", LocalDate.of(1900, 1, 5), h.date());
        assertFalse(h.allowsYear("5659"));
        assertTrue(h.allowsYear("5660") && h.allowsYear("660"));
    }
}
