package com.galaxyjewishcalendar.revived.calendar.learning;

import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.time.LocalDate;

/**
 * A reading fixed to the Hebrew date: a date gets the same reading every year, on one track for leap years and one for
 * common years. The reading is cut into rows, one per day of a leap year (a row is a number of units of the {@link Book});
 * the common year joins some rows into one day. A short Cheshvan or Kislev reads its missing 30th day with the 29th.
 * Same shape as hebcal's chofetzChaimBase.js and shemiratHaLashonBase.js (BSD-2-Clause, @hebcal/learning).
 */
final class YearSchedule {
    private final Book book;
    private final LocalDate start;
    private final int[] size, first; // units in each row; the unit each row starts at
    private final int[] commonMerges;
    private int repeats = 1, laterMerge = -1;
    private String note;
    private boolean foldLosesEnd;

    /**
     * @param sizes one char per row: its units as a digit; '/' (one less than '0') is a row that steps the next row back
     *        one unit (see {@link #footnote})
     * @param commonMerges the rows that share their day with the one before it in a common year
     */
    YearSchedule(Book book, LocalDate start, String sizes, int... commonMerges) {
        this.book = book; this.start = start; this.commonMerges = commonMerges;
        size = new int[sizes.length()];
        first = new int[size.length];
        for (int r = 0, at = 0; r < size.length; r++) {
            first[r] = at;
            at += size[r] = sizes.charAt(r) - '0';
        }
    }

    /** The whole reading fits in a year {@code times} times (the Chofetz Chaim restarts twice); from the second, row {@code merged} shares a day with the one before it. */
    YearSchedule restarts(int times, int merged) { repeats = times; laterMerge = merged; return this; }

    /** The '/' row is read alone, as this text: hebcal puts a footnote between two stretches. */
    YearSchedule footnote(String text) { note = text; return this; }

    /**
     * A short Cheshvan or Kislev's 29th keeps only its first unit when the 30th is a single unit, in a common year: that is
     * what hebcal gives (its row for the 30th has no end, and the 29th takes it).
     */
    YearSchedule foldLosesEnd() { foldLosesEnd = true; return this; }

    /** The reading of that day, or null before the cycle began. */
    String of(LocalDate day) {
        if (day.isBefore(start)) return null;
        JewishDate h = new JewishDate(day);
        boolean leap = h.isJewishLeapYear();
        int cheshvan = h.isCheshvanLong() ? 30 : 29, kislev = h.isKislevShort() ? 29 : 30;
        int real = h.getDaysSinceStartOfJewishYear() - 1;
        int n = real + (real >= 30 + cheshvan ? 30 - cheshvan : 0) + (real >= 30 + cheshvan + kislev ? 30 - kislev : 0); // as if both months had 30 days
        int m = h.getJewishMonth();
        boolean folded = h.getJewishDayOfMonth() == 29 && (m == JewishDate.CHESHVAN && cheshvan == 29 || m == JewishDate.KISLEV && kislev == 29);
        int last = folded ? n + 1 : n;
        int from = -1, to = -1, second = -1; // second: the row the folded 30th starts at
        for (int i = 0, d = -1; i < repeats * size.length; i++) {
            int r = i % size.length;
            if (r == 0 || !(!leap && contains(commonMerges, r) || i >= size.length && r == laterMerge)) d++;
            if (d >= n && d <= last) {
                if (from < 0) from = r;
                if (d > n && second < 0) second = r;
                to = r;
            }
        }
        if (size[from] < 0) return note;
        int end = first[to] + size[to] - 1;
        if (foldLosesEnd && !leap && folded && end == first[second]) end = first[from];
        return book.text(first[from], end);
    }

    private static boolean contains(int[] v, int x) {
        for (int y : v) if (y == x) return true;
        return false;
    }
}
