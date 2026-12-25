package com.galaxyjewishcalendar.revived.calendar.learning;

import com.galaxyjewishcalendar.revived.calendar.Letters;
import java.time.LocalDate;

/** Mishna Yomit: two mishnayot a day since 20 May 1947, the whole Mishna in 2096 days, then again. */
public final class MishnaYomi implements Calc {
    private static final LocalDate START = LocalDate.of(1947, 5, 20);
    private static final int[][] N = Books.MISHNA.n;
    private static final int LENGTH = total() / 2;

    private static int total() {
        int sum = 0;
        for (int[] t : N) sum += Books.sum(t);
        return sum;
    }

    /** The i-th mishna of the whole Mishna as {tractate, chapter, mishna}, each counted from 0. */
    private static int[] at(int i) {
        int[] t = Books.walk(i, k -> Books.sum(N[k]));
        int[] c = Books.walk(t[1], k -> N[t[0]][k]);
        return new int[] {t[0], c[0], c[1]};
    }

    private static String chapter(int[] a) { return "פרק " + Letters.number(a[1] + 1); }

    @Override public String of(LocalDate day) {
        int p = Books.place(START, day, LENGTH);
        if (p < 0) return null;
        int[] a = at(2 * p), b = at(2 * p + 1);
        String first = Books.MISHNA.name[a[0]] + " " + chapter(a);
        if (a[0] == b[0] && a[1] == b[1]) return first + ", משניות " + Letters.range(a[2] + 1, b[2] + 1);
        return first + " משנה " + Letters.number(a[2] + 1) + " עד " + (a[0] == b[0] ? "" : Books.MISHNA.name[b[0]] + " ") + chapter(b) + " משנה " + Letters.number(b[2] + 1);
    }
}
