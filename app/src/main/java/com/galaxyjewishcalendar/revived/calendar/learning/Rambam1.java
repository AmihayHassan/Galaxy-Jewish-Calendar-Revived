package com.galaxyjewishcalendar.revived.calendar.learning;

import java.time.LocalDate;

/** Rambam Yomi, one chapter a day (hebcal: rambam1Base.js). */
public final class Rambam1 implements Calc {
    /** Index of "סדר התפילה" in the sections: its chapters 4 and 5 are read on one day. */
    private static final int JOINED = 15;
    private static final int DAYS = Rambam.units(JOINED);

    @Override
    public String of(LocalDate day) {
        int d = Rambam.dayOf(day, DAYS);
        return d < 0 ? null : Rambam.text(d, 1, JOINED);
    }
}
