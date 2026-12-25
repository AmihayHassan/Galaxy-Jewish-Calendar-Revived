package com.galaxyjewishcalendar.revived.calendar.learning;

import com.galaxyjewishcalendar.revived.calendar.Letters;
import java.time.LocalDate;

/**
 * Daf Yomi Bavli, one daf a day since 11 Sep 1923, worked out the way hebcal does (a port of Bob Newell's public-domain
 * daf.el): the first seven cycles took 2702 days, with Shekalim at 13 dapim; since 24 Jun 1975 they take 2711, with
 * Shekalim at 22.
 */
public final class BavliCalc implements Calc {
    static final LocalDate START = LocalDate.of(1923, 9, 11);
    private static final LocalDate NEW_START = LocalDate.of(1975, 6, 24);

    private static final int SHEKALIM = 4;
    private static final int[] OLD_LAST = Shas.BAVLI_LAST.clone();
    static { OLD_LAST[SHEKALIM] = 13; }
    // A tractate of N dapim takes N-1 days, since it starts at daf 2.
    private static final int OLD_LENGTH = Books.sum(OLD_LAST) - OLD_LAST.length, NEW_LENGTH = Books.sum(Shas.BAVLI_LAST) - Shas.BAVLI_LAST.length;
    // Kinnim, Tamid and Midos are printed after Meilah, so their dapim go on from it: Kinnim 23, Tamid 26, Midos 34.
    private static final int KINNIM = 36;
    private static final int[] DAF_SHIFT = {21, 24, 32};

    @Override
    public String of(LocalDate day) {
        boolean current = !day.isBefore(NEW_START);
        int[] last = current ? Shas.BAVLI_LAST : OLD_LAST;
        int n = Books.place(current ? NEW_START : START, day, current ? NEW_LENGTH : OLD_LENGTH);
        if (n < 0) return null;
        int[] at = Books.walk(n, i -> last[i] - 1);
        int k = at[0] - KINNIM; // 0..2 for Kinnim, Tamid, Midos
        int shift = k >= 0 && k < DAF_SHIFT.length ? DAF_SHIFT[k] : 0;
        return Shas.BAVLI[at[0]] + " " + Letters.number(2 + at[1] + shift);
    }
}
