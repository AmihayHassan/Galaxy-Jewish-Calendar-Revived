package com.galaxyjewishcalendar.revived.calendar.learning;

import com.galaxyjewishcalendar.revived.calendar.Letters;
import java.time.LocalDate;

/** Dirshu Amud Yomi: one amud of the Bavli a day from 16 Oct 2023, each tractate counted from its 2a, then round again. */
public final class AmudCalc implements Calc {
    private static final LocalDate START = LocalDate.of(2023, 10, 16);

    // Amudim per tractate in Bavli order, from hebcal's amudim.json (@hebcal/learning, BSD-2-Clause): twice the dapim, or one less/more where the last daf is cut.
    private static final int[] AMUDIM = {
        125, 312, 207, 240, 42, 173, 110, 78, 67, 59, 61, 55, 51, 242, 222, 180, 130, 96, 178, 162,
        236, 235, 350, 224, 46, 96, 150, 25, 238, 217, 281, 119, 65, 65, 54, 41, 6, 17, 8, 143};

    private static final int LENGTH = Books.sum(AMUDIM);

    @Override public String of(LocalDate day) {
        int n = Books.place(START, day, LENGTH);
        if (n < 0) return null;
        int[] at = Books.walk(n, i -> AMUDIM[i]);
        return Shas.BAVLI[at[0]] + " " + Letters.number(2 + at[1] / 2) + " ע״" + (at[1] % 2 == 0 ? "א" : "ב");
    }
}
