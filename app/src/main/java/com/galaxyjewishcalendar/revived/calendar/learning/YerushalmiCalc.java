package com.galaxyjewishcalendar.revived.calendar.learning;

import com.galaxyjewishcalendar.revived.calendar.Letters;
import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Yerushalmi Yomi, Vilna edition, since 2 Feb 1980, worked out the way hebcal does: one daf a day, none on Yom Kippur
 * and Tisha B'Av, then round again (about 4 years and 3 months).
 */
public final class YerushalmiCalc implements Calc {
    static final LocalDate START = LocalDate.of(1980, 2, 2);
    private static final int LENGTH = Books.sum(Shas.YERUSHALMI_DAPIM);

    private static final long SKIPPED_BEFORE_START = skippedBefore(START);

    @Override
    public String of(LocalDate day) {
        if (day.isBefore(START)) return null;
        int year = year(day);
        LocalDate yomKippur = yomKippur(year), tishaBav = tishaBav(year);
        if (day.equals(yomKippur) || day.equals(tishaBav)) return null;
        long read = ChronoUnit.DAYS.between(START, day) - (skippedBefore(day, year, yomKippur, tishaBav) - SKIPPED_BEFORE_START);
        int[] at = Books.walk((int) (read % LENGTH), i -> Shas.YERUSHALMI_DAPIM[i]);
        return Shas.YERUSHALMI[at[0]] + " " + Letters.number(at[1] + 1);
    }

    private static long skippedBefore(LocalDate day) {
        int year = year(day);
        return skippedBefore(day, year, yomKippur(year), tishaBav(year));
    }

    /** The no-daf days before this one, counted from a fixed origin that cancels when two counts are subtracted. */
    private static long skippedBefore(LocalDate day, int year, LocalDate yomKippur, LocalDate tishaBav) {
        // every year has one of each, so all those of earlier years lie before it
        return 2L * year + (yomKippur.isBefore(day) ? 1 : 0) + (tishaBav.isBefore(day) ? 1 : 0);
    }

    private static int year(LocalDate day) { return new JewishDate(day).getJewishYear(); }

    private static LocalDate yomKippur(int year) { return new JewishDate(year, JewishDate.TISHREI, 10).getLocalDate(); }

    /** 9 Av, or the 10th when the 9th is Shabbat. */
    private static LocalDate tishaBav(int year) {
        LocalDate av9 = new JewishDate(year, JewishDate.AV, 9).getLocalDate();
        return av9.getDayOfWeek() == DayOfWeek.SATURDAY ? av9.plusDays(1) : av9;
    }
}
