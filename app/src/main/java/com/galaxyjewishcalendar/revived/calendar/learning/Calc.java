package com.galaxyjewishcalendar.revived.calendar.learning;

import java.time.LocalDate;

/** One study cycle, worked out from a few facts about its books instead of read from a table of every day. */
public interface Calc {
    /** The day's portion in Hebrew, or null when the cycle has none that day (before it began, or a skipped day). */
    String of(LocalDate day);
}
