package com.galaxyjewishcalendar.revived;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;

/** The one place that asks the clock for the date, the time of day and the moment, so a test can say what "now" is (see {@link #use}). */
public final class Today {
    private Today() { }

    private static Clock clock; // null = the real clock, asked for the phone's zone each time (a zone chosen once would stay behind after a trip)

    private static Clock now() { return clock != null ? clock : Clock.systemDefaultZone(); }

    public static LocalDate date() { return LocalDate.now(now()); }

    public static LocalTime time() { return LocalTime.now(now()); }

    public static long millis() { return now().millis(); }

    /** The zone {@link #date} and {@link #time} are in: the phone's own, or the test clock's. */
    public static java.time.ZoneId zone() { return now().getZone(); }

    /** Tests only: a fixed or moving clock. Pass {@code null} to go back to the real one. */
    public static void use(Clock c) { clock = c; }
}
