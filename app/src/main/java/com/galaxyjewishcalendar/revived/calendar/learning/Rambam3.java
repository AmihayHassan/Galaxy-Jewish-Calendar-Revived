package com.galaxyjewishcalendar.revived.calendar.learning;

import java.time.LocalDate;

/** Rambam, three chapters a day (hebcal: rambam3Base.js). */
public final class Rambam3 implements Calc {
    /** Index of "חמץ ומצה" in the sections: its chapters 8 and 9 are read on one day. */
    private static final int JOINED = 20;
    private static final int DAYS = Rambam.units(JOINED) / 3;

    @Override
    public String of(LocalDate day) {
        int d = Rambam.dayOf(day, DAYS);
        return d < 0 ? null : Rambam.text(3 * d, 3, JOINED);
    }
}
