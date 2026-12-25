package com.galaxyjewishcalendar.revived.calendar.learning;

import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.time.LocalDate;

import static com.galaxyjewishcalendar.revived.calendar.learning.Book.chapters;
import static com.galaxyjewishcalendar.revived.calendar.learning.Book.flat;
import static com.galaxyjewishcalendar.revived.calendar.learning.Book.upTo;

/**
 * Chofetz Chaim Yomi: the book read in about four months, three times a year. The numbers are hebcal's
 * (chofetzChaimBase.js of @hebcal/learning, BSD-2-Clause): the seifim in each kelal, and how many each day reads.
 * Cycle began 1 Tishrei 5634.
 */
public final class ChofetzChaim implements Calc {
    private static final int[] HAKDAMAH = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 33, 34, 29, 30, 31, 32}; // 29-32 are read after 33-34

    private static final Book BOOK = new Book(
            flat("הקדמה,", "קטע", "קטעים", HAKDAMAH),
            flat("פתיחה,", "קטע", "קטעים", upTo(11)),
            flat("פתיחה,", "לאוין", "לאוין", upTo(17)),
            flat("פתיחה,", "עשין", "עשין", upTo(14)),
            flat("פתיחה, ארורין", null, null, 1),
            chapters("הלכות לשון הרע", "כלל", "", "סעיף", "סעיפים", 9, 13, 8, 12, 8, 12, 14, 14, 6, 17),
            chapters("הלכות רכילות", "כלל", "", "סעיף", "סעיפים", 11, 4, 4, 3, 7, 10, 5, 5, 15),
            flat("הלכות רכילות,", "ציורים", "ציורים", upTo(11)));

    /** Units read each day of a leap year; a common year joins the rows in COMMON into days. */
    private static final String ROWS = "466653447222322222222222122232222212222222222111122222222222221122221222122222112222112121222222133221222212111213222231212212222";
    private static final int[] COMMON = {47, 49, 64, 69, 79, 85, 89, 106, 108, 124};

    // the two restarts (from 1 Shvat / 1 Sivan, about) read row 6 with row 5: the Hakdamah's last two days become one
    private static final YearSchedule YEAR = new YearSchedule(BOOK, new JewishDate(5634, JewishDate.TISHREI, 1).getLocalDate(), ROWS, COMMON).restarts(3, 6).foldLosesEnd();

    @Override public String of(LocalDate day) { return YEAR.of(day); }
}
