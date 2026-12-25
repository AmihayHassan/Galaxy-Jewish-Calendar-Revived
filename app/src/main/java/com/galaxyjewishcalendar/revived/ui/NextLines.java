package com.galaxyjewishcalendar.revived.ui;

import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/** Makes the rows of a "next ..." list ({@link ChoiceSheets#pages}) one after the other: a row knows it begins a new year (Hebrew or Gregorian) from the row before it. */
final class NextLines {
    private final boolean hebrewFirst;
    private String hebBefore, gregBefore;

    NextLines(boolean hebrewFirst) { this.hebrewFirst = hebrewFirst; }

    /** The row for the moment {@code at}; {@code jewish} is the day it counts for in the Hebrew calendar (after sunset that is the next day). */
    ChoiceSheets.Line next(long at, ZoneId zone, LocalDate jewish) {
        String[] p = ZmanReminderText.whenParts(at, zone);
        String greg = p[1] + " ב" + p[2], hebrew = MonthModel.hebrewDayMonth(jewish), hy = MonthModel.hebrewYear(jewish);
        String gy = String.valueOf(Instant.ofEpochMilli(at).atZone(zone).getYear());
        ChoiceSheets.Line line = new ChoiceSheets.Line(p[0].replace("יום ", ""), hebrewFirst ? hebrew : greg, hebrewFirst ? greg : hebrew, p[3],
                p[0] + ", " + greg + " " + gy + ", " + hebrew + " " + hy + ", בשעה " + p[3], hy, gy,
                hebBefore != null && !hy.equals(hebBefore), gregBefore != null && !gy.equals(gregBefore));
        hebBefore = hy;
        gregBefore = gy;
        return line;
    }
}
