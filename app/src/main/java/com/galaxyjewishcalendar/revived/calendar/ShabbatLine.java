package com.galaxyjewishcalendar.revived.calendar;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * The one labelled line on the home card: only when Shabbat or a holiday starts (candle time) or ends (stars-out time).
 * Every other day has no line. Yom tov is one day (Israel); a holiday next to Shabbat chains the rest days together.
 */
public final class ShabbatLine {
    private ShabbatLine() {}

    public enum Time { CANDLES, STARS, DAWN, SUNSET }

    public static final class Moment {
        public final String label;
        /** True when the moment is a start (candle lighting, dawn, sunset), false when it is an end (stars out). */
        public final boolean entering;
        /** Which time of the day it is. */
        public final Time at;
        /** The start or end of a fast. */
        public final boolean fast;

        Moment(String label, boolean entering) { this(label, entering ? Time.CANDLES : Time.STARS); }

        Moment(String label, Time at) {
            this.label = label;
            this.fast = label.endsWith("הצום");
            this.at = at;
            this.entering = at != Time.STARS;
        }
    }

    private static final Set<String> YOM_TOV = new HashSet<>(Arrays.asList(
            "ראש השנה א׳", "ראש השנה ב׳", "יום כיפור", "סוכות", "שמיני עצרת ושמחת תורה", "פסח", "שביעי של פסח", "שבועות"));

    private static boolean isSaturday(Calendar c) { return c.get(Calendar.DAY_OF_WEEK) == Calendar.SATURDAY; }

    private static HolidayInfo info(Calendar c) {
        return HolidayInfo.of(c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    private static boolean isRest(Calendar c) {
        if (isSaturday(c)) return true;
        for (String n : info(c).names) if (YOM_TOV.contains(n)) return true;
        return false;
    }

    /** True when this date is Shabbat or yom tov (the day itself; the evening before is the caller's business). */
    public static boolean isRestDay(java.time.LocalDate d) {
        return isRest(new GregorianCalendar(d.getYear(), d.getMonthValue() - 1, d.getDayOfMonth()));
    }

    private static String kindOf(Calendar c) {
        if (isSaturday(c)) return "שבת";
        return info(c).names.contains("יום כיפור") ? "הצום" : "החג";
    }

    /** The moment to show for a Gregorian date (month 1-12), or null when there is none. */
    public static Moment of(int year, int month, int day) {
        Calendar today = new GregorianCalendar(year, month - 1, day);
        Calendar tomorrow = (Calendar) today.clone();
        tomorrow.add(Calendar.DAY_OF_MONTH, 1);
        boolean restToday = isRest(today), restTomorrow = isRest(tomorrow);
        if (!restToday && restTomorrow) return new Moment("כניסת " + kindOf(tomorrow), true);
        if (restToday && !restTomorrow) return new Moment("צאת " + kindOf(today), false);
        return null;
    }

    private static final List<String> FASTS = Arrays.asList("צום גדליה", "עשרה בטבת", "תענית אסתר", "שבעה עשר בתמוז", "תשעה באב");

    private static boolean isFast(Calendar c) {
        for (String n : info(c).names) if (FASTS.contains(n)) return true;
        return false;
    }

    /**
     * Everything to show for a day, in time order: the start of a fast (dawn; the evening before for Tisha B'Av), the Shabbat or holiday
     * moment of {@link #of}, and the end of a fast (stars out). Yom Kippur is a rest day and comes through {@link #of}. A fast on Friday ends
     * before Shabbat, so it has no end line; Tisha B'Av on Sunday starts when Shabbat ends, which that Saturday's own line already says.
     */
    public static List<Moment> day(int year, int month, int day) {
        Calendar today = new GregorianCalendar(year, month - 1, day);
        Calendar tomorrow = (Calendar) today.clone();
        tomorrow.add(Calendar.DAY_OF_MONTH, 1);
        List<Moment> out = new ArrayList<>();
        boolean fast = isFast(today), tishaToday = info(today).names.contains("תשעה באב");
        if (fast && !tishaToday) out.add(new Moment("כניסת הצום", Time.DAWN));
        if (info(tomorrow).names.contains("תשעה באב") && !isSaturday(today)) out.add(new Moment("כניסת הצום", Time.SUNSET));
        Moment rest = of(year, month, day);
        if (rest != null) out.add(rest);
        if (fast && today.get(Calendar.DAY_OF_WEEK) != Calendar.FRIDAY) out.add(new Moment("צאת הצום", Time.STARS));
        return out;
    }
}
