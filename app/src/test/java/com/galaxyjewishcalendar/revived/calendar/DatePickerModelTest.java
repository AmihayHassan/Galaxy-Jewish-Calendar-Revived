package com.galaxyjewishcalendar.revived.calendar;

import static org.junit.Assert.assertEquals;

import com.galaxyjewishcalendar.revived.calendar.DatePickerModel.Unit;
import com.galaxyjewishcalendar.revived.calendar.MonthModel.Mode;
import java.time.LocalDate;
import org.junit.Test;

public class DatePickerModelTest {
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
}
