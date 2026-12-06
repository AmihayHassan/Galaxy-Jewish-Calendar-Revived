package com.galaxyjewishcalendar.revived;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;

/** The one place that asks the clock for the date and the time of day, so a test can say what "now" is (see {@link #use}). */
public final class Today {
    private Today() { }

    private static Clock clock = Clock.systemDefaultZone();

    public static LocalDate date() { return LocalDate.now(clock); }

    public static LocalTime time() { return LocalTime.now(clock); }

    public static long millis() { return clock.millis(); }

    /** Tests only: a fixed or moving clock. Pass {@code null} to go back to the real one. */
    public static void use(Clock c) { clock = c != null ? c : Clock.systemDefaultZone(); }
}
