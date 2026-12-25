package com.galaxyjewishcalendar.revived.calendar.learning;

import com.galaxyjewishcalendar.revived.calendar.Letters;
import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.time.LocalDate;

/**
 * Tehillim by the day of the Hebrew month: the book in 30 portions. A 29-day month reads the 29th and 30th together.
 * The portions are the table in @hebcal/learning (psalmsBase.js), kept as the psalm each day starts at.
 */
public final class TehillimCalc implements Calc {
    /** The first psalm of day 1..30; Psalm 119 is split in two (days 25 and 26, below). */
    private static final int[] FROM = {1, 10, 18, 23, 29, 35, 39, 44, 49, 55, 60, 66, 69, 72, 77, 79, 83, 88, 90, 97, 104, 106, 108, 113, 119, 119, 120, 135, 140, 145, 151};

    @Override public String of(LocalDate day) {
        JewishDate h = new JewishDate(day);
        int d = h.getJewishDayOfMonth();
        if (d == 25) return "תהילים קי״ט, פסוקים א׳–צ״ו";
        if (d == 26) return "תהילים קי״ט, פסוקים צ״ז–קע״ו";
        int to = d == 29 && h.getDaysInJewishMonth() == 29 ? 150 : FROM[d] - 1;
        return "תהילים " + Letters.range(FROM[d - 1], to);
    }
}
