package com.galaxyjewishcalendar.revived.calendar.learning;

import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.time.LocalDate;

import static com.galaxyjewishcalendar.revived.calendar.learning.Book.chapters;
import static com.galaxyjewishcalendar.revived.calendar.learning.Book.flat;
import static com.galaxyjewishcalendar.revived.calendar.learning.Book.upTo;

/**
 * Shemirat HaLashon Yomi: the book read once a year, from 1 Tishrei. The numbers are hebcal's
 * (shemiratHaLashonBase.js of @hebcal/learning, BSD-2-Clause): the passages in each chapter, and how many each day reads.
 * Cycle began 21 Shvat 5636.
 */
public final class ShemiratHalashon implements Calc {
    private static final Book BOOK = new Book(
            flat("חלק א׳, הקדמה,", "קטע", "קטעים", upTo(24)),
            chapters("חלק א׳, שער הזכירה,", "פרק", ",", "קטע", "קטעים", 7, 14, 8, 19, 10, 10, 19, 13, 7, 6, 15, 6, 7, 5, 15, 7, 7),
            chapters("חלק א׳, שער התבונה,", "פרק", ",", "קטע", "קטעים", 4, 10, 8, 6, 6, 13, 12, 13, 6, 6, 7, 6, 13, 8, 6, 15, 12),
            chapters("חלק א׳, שער התורה,", "פרק", ",", "קטע", "קטעים", 16, 27, 19, 29, 17, 16, 19, 10, 17, 11),
            chapters("חלק א׳, חתימת הספר,", "פרק", ",", "קטע", "קטעים", 5, 5, 6, 8, 3, 11, 13),
            chapters("חלק ב׳,", "פרק", ",", "קטע", "קטעים", 8, 11, 7, 7, 7, 5, 9, 8, 10, 4, 25, 11, 13, 7, 8, 15, 5, 7, 15, 6, 15, 6, 5, 3, 3, 11, 7, 3, 20, 20),
            chapters("חלק ב׳, חתימת הספר,", "פרק", ",", "קטע", "קטעים", 19, 2, 4, 2));

    /** Passages read each day of a leap year; a common year joins the rows in COMMON into days. */
    private static final String ROWS = "22272113224215312125122223734213423174422411344122132431143123112221343142211121312112111521212312222512523421322231211231112232112221121133122321353112423123132121336115342233114214322453613221332223245222221233113121125241234322414122113233222325121112232142111112221523223231233221523433222142243111112143643332415211121117222222/3142463113122123341621112218531354322132131144111242";
    private static final int[] COMMON = {15, 17, 20, 23, 31, 34, 43, 53, 71, 79, 134, 153, 171, 173, 176, 262, 278, 289, 303, 305, 316, 320, 324, 334, 347, 355, 371, 376, 380, 381};

    private static final YearSchedule YEAR = new YearSchedule(BOOK, new JewishDate(5636, JewishDate.SHEVAT, 21).getLocalDate(), ROWS, COMMON).footnote("חלק ב׳, פרק י״ט, ההערה שבקטע י״א");

    @Override public String of(LocalDate day) { return YEAR.of(day); }
}
