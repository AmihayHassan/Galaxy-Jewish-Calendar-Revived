package com.galaxyjewishcalendar.revived.calendar.learning;

import com.galaxyjewishcalendar.revived.calendar.Letters;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.function.IntUnaryOperator;
import java.util.function.ToIntFunction;

/** Books as "name,n,n,..." rows, and the chapter-a-day walk through them (Perek Yomi, Nach Yomi). */
final class Books {
    /** The six orders of the Mishna: a tractate's numbers are the mishnayot of each chapter. Chapter counts from @hebcal/learning mishnayot.json.js (BSD-2-Clause). */
    static final Books MISHNA = new Books(n -> n.length,
        "ברכות,5,8,6,7,5,8,5,8,5",
        "פאה,6,8,8,11,8,11,8,9",
        "דמאי,4,5,6,7,11,12,8",
        "כלאים,9,11,7,9,8,9,8,6,10",
        "שביעית,8,10,10,10,9,6,7,11,9,9",
        "תרומות,10,6,9,13,9,6,7,12,7,12,10",
        "מעשרות,8,8,10,6,8",
        "מעשר שני,7,10,13,12,15",
        "חלה,9,8,10,11",
        "ערלה,9,17,9",
        "ביכורים,11,11,12,5",
        "שבת,11,7,6,2,4,10,4,7,7,6,6,6,7,4,3,8,8,3,6,5,3,6,5,5",
        "עירובין,10,6,9,11,9,10,11,11,4,15",
        "פסחים,7,8,8,9,10,6,13,8,11,9",
        "שקלים,7,5,4,9,6,6,7,8",
        "יומא,8,7,11,6,7,8,5,9",
        "סוכה,11,9,15,10,8",
        "ביצה,10,10,8,7,7",
        "ראש השנה,9,9,8,9",
        "תענית,7,10,9,8",
        "מגילה,11,6,6,10",
        "מועד קטן,10,5,9",
        "חגיגה,8,7,8",
        "יבמות,4,10,10,13,6,6,6,6,6,9,7,6,13,9,10,7",
        "כתובות,10,10,9,12,9,7,10,8,9,6,6,4,11",
        "נדרים,4,5,11,8,6,10,9,7,10,8,12",
        "נזיר,7,10,7,7,7,11,4,2,5",
        "סוטה,9,6,8,5,5,4,8,7,15",
        "גיטין,6,7,8,9,9,7,9,10,10",
        "קידושין,10,10,13,14",
        "בבא קמא,4,6,11,9,7,6,7,7,12,10",
        "בבא מציעא,8,11,12,12,11,8,11,9,13,6",
        "בבא בתרא,6,14,8,9,11,8,4,8,10,8",
        "סנהדרין,6,5,8,5,5,6,11,7,6,6,6",
        "מכות,10,8,16",
        "שבועות,7,5,11,13,5,7,8,6",
        "עדיות,14,10,12,12,7,3,9,7",
        "עבודה זרה,9,7,10,12,12",
        "אבות,18,16,18,22,23,11",
        "הוריות,5,7,8",
        "זבחים,4,5,6,6,8,7,6,12,7,8,8,6,8,10",
        "מנחות,4,5,7,5,9,7,6,7,9,9,9,5,11",
        "חולין,7,10,7,7,5,7,6,6,8,4,2,5",
        "בכורות,7,9,4,10,6,12,7,10,8",
        "ערכין,4,6,5,4,6,5,5,7,8",
        "תמורה,6,3,5,4,6,5,6",
        "כריתות,7,6,10,3,8,9",
        "מעילה,4,9,8,6,5,6",
        "תמיד,4,5,9,3,6,3,4",
        "מדות,9,6,8,7,4",
        "קינים,4,5,6",
        "כלים,9,8,8,4,11,4,6,11,8,8,9,8,8,8,6,8,17,9,10,7,3,10,5,17,9,9,12,10,8,4",
        "אהלות,8,7,7,3,7,7,6,6,16,7,9,8,6,7,10,5,5,10",
        "נגעים,6,5,8,11,5,8,5,10,3,10,12,7,12,13",
        "פרה,4,5,11,4,9,5,12,11,9,6,9,11",
        "טהרות,9,8,8,13,9,10,9,9,9,8",
        "מקוואות,8,10,4,5,6,11,7,5,7,8",
        "נדה,7,7,7,7,9,14,5,4,11,8",
        "מכשירין,6,11,8,10,11,8",
        "זבים,6,4,3,7,12",
        "טבול יום,5,8,6,7",
        "ידים,5,4,5,8",
        "עוקצים,6,10,12"    );

    final String[] name;
    final int[][] n;
    private final ToIntFunction<int[]> chapters;

    /** @param chapters how many chapters a book has, from its numbers */
    Books(ToIntFunction<int[]> chapters, String... rows) {
        this.chapters = chapters;
        name = new String[rows.length];
        n = new int[rows.length][];
        for (int i = 0; i < rows.length; i++) {
            String[] p = rows[i].split(",");
            name[i] = p[0];
            n[i] = new int[p.length - 1];
            for (int j = 1; j < p.length; j++) n[i][j - 1] = Integer.parseInt(p[j]);
        }
    }

    int chapterCount() {
        int sum = 0;
        for (int[] b : n) sum += chapters.applyAsInt(b);
        return sum;
    }

    /** The p-th chapter (from 0) of all the books in a row, such as "ברכות פרק ב׳". */
    String chapter(int p) {
        int[] at = walk(p, b -> chapters.applyAsInt(n[b]));
        return name[at[0]] + " פרק " + Letters.number(at[1] + 1);
    }

    /** Which counted item position p (from 0) falls in, given each item's size: {item, position within it from 0}. */
    static int[] walk(int p, IntUnaryOperator size) {
        int i = 0;
        for (int s; p >= (s = size.applyAsInt(i)); i++) p -= s;
        return new int[] {i, p};
    }

    static int sum(int[] v) {
        int sum = 0;
        for (int x : v) sum += x;
        return sum;
    }

    /** Days since the cycle began, modulo its length: the place in the cycle, or -1 before it began. */
    static int place(LocalDate start, LocalDate day, int length) {
        long d = ChronoUnit.DAYS.between(start, day);
        return d < 0 ? -1 : (int) (d % length);
    }
}
