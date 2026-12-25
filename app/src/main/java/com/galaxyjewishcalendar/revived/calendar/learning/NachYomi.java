package com.galaxyjewishcalendar.revived.calendar.learning;

import java.time.LocalDate;

/** Nach Yomi: one chapter of Nevi'im and Ketuvim a day since 1 November 2007, 742 days, then again. */
public final class NachYomi implements Calc {
    private static final LocalDate START = LocalDate.of(2007, 11, 1);
    /** Chapter counts from @hebcal/learning tanakhNumChap.json.js (BSD-2-Clause), the books after the Torah. */
    private static final Books NACH = new Books(n -> n[0],
        "יהושע,24",
        "שופטים,21",
        "שמואל א׳,31",
        "שמואל ב׳,24",
        "מלכים א׳,22",
        "מלכים ב׳,25",
        "ישעיהו,66",
        "ירמיהו,52",
        "יחזקאל,48",
        "הושע,14",
        "יואל,4",
        "עמוס,9",
        "עובדיה,1",
        "יונה,4",
        "מיכה,7",
        "נחום,3",
        "חבקוק,3",
        "צפניה,3",
        "חגי,2",
        "זכריה,14",
        "מלאכי,3",
        "תהלים,150",
        "משלי,31",
        "איוב,42",
        "שיר השירים,8",
        "רות,4",
        "איכה,5",
        "קהלת,12",
        "אסתר,10",
        "דניאל,12",
        "עזרא,10",
        "נחמיה,13",
        "דברי הימים א׳,29",
        "דברי הימים ב׳,36"    );

    @Override public String of(LocalDate day) {
        int p = Books.place(START, day, NACH.chapterCount());
        return p < 0 ? null : NACH.chapter(p);
    }
}
