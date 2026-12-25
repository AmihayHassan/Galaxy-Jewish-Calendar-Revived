package com.galaxyjewishcalendar.revived.calendar.learning;

import java.time.LocalDate;

/** Perek Yomi: one chapter of Mishna a day since 9 February 2002, the whole Mishna in 525 days, then again. */
public final class PerekYomi implements Calc {
    private static final LocalDate START = LocalDate.of(2002, 2, 9);

    @Override public String of(LocalDate day) {
        int p = Books.place(START, day, Books.MISHNA.chapterCount());
        return p < 0 ? null : Books.MISHNA.chapter(p);
    }
}
