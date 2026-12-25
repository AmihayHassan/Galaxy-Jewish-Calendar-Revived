package com.galaxyjewishcalendar.revived.calendar.learning;

import com.galaxyjewishcalendar.revived.calendar.Letters;
import java.time.LocalDate;

/** Yerushalmi Yomi in the Oz VeHadar (Schottenstein) edition: one daf a day from 14 Nov 2022, every day, then round again. */
public final class YerushalmiOzCalc implements Calc {
    private static final LocalDate START = LocalDate.of(2022, 11, 14);

    // This edition's tractate order (indexes into the Vilna order in Shas.YERUSHALMI) and dapim, from the `schottenstein` list in hebcal's yerushalmiBase.js (@hebcal/learning, BSD-2-Clause).
    private static final int[] ORDER = {
        0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 19, 16, 17, 14, 15, 18,
        20, 21, 22, 23, 24, 26, 27, 25, 28, 29, 30, 31, 32, 35, 33, 36, 34, 37, 38};
    private static final int[] DAPIM = {
        94, 73, 77, 84, 87, 107, 46, 59, 49, 42, 26, 113, 71, 86, 61, 57, 33, 49, 27, 31,
        41, 28, 23, 88, 77, 42, 53, 52, 53, 53, 40, 35, 39, 75, 49, 34, 11, 18, 11};

    private static final int LENGTH = Books.sum(DAPIM);

    @Override public String of(LocalDate day) {
        int n = Books.place(START, day, LENGTH);
        if (n < 0) return null;
        int[] at = Books.walk(n, i -> DAPIM[i]);
        return Shas.YERUSHALMI[ORDER[at[0]]] + " " + Letters.number(at[1] + 1);
    }
}
