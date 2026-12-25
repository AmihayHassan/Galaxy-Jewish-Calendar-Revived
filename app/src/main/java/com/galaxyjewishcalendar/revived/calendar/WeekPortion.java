package com.galaxyjewishcalendar.revived.calendar;

import com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter;
import com.kosherjava.zmanim.hebrewcalendar.JewishCalendar;
import java.time.DayOfWeek;
import java.time.LocalDate;

/** The Torah portion of a day's week, as the home card's pill says it. All of it comes from KosherJava; this only picks the Shabbat and words it. */
public final class WeekPortion {
    private WeekPortion() {}

    /**
     * "ויחי" for the Shabbat of {@code day}'s week (the coming Saturday, or the day itself on a Saturday), read as in Israel (the app keeps one day
     * of yom tov), then "· שבת שקלים" on a special Shabbat and "· שבת מברכים" before a new month. Null when that Shabbat is a festival with its own
     * reading: the holiday line already names it.
     */
    public static String of(LocalDate day) {
        LocalDate shabbat = day.plusDays((DayOfWeek.SATURDAY.getValue() - day.getDayOfWeek().getValue() + 7) % 7);
        JewishCalendar jc = new JewishCalendar(shabbat);
        jc.setInIsrael(true);
        if (jc.getParshah() == JewishCalendar.Parshah.NONE) return null;
        HebrewDateFormatter f = new HebrewDateFormatter();
        f.setHebrewFormat(true);
        StringBuilder s = new StringBuilder(f.formatParshah(jc));
        if (jc.getSpecialShabbos() != JewishCalendar.Parshah.NONE) s.append(" · שבת ").append(f.formatSpecialParshah(jc));
        if (jc.isShabbosMevorchim()) s.append(" · שבת מברכים");
        return s.toString();
    }
}
