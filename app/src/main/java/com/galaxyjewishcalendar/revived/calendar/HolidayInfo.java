package com.galaxyjewishcalendar.revived.calendar;

import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Holidays and special days of one date, as shown in the month cell and the bottom card (Israel calendar: one day of yom tov).
 * Port of the holiday rules of the final design mockup, checked against its output in the unit test.
 */
public final class HolidayInfo {
    public static final String HOLIDAY = "hol", FAST = "fast", ERUV = "erev", ROSH_CHODESH = "rc", NONE = "";

    public final List<String> names;
    /** Colour class of the day: "hol", "fast", "erev", "rc" or "" when the day has no name. */
    public final String kind;
    /** The colour class of each name, in the order of {@link #names}. */
    public final List<String> kinds;

    private HolidayInfo(List<String> names, List<String> kinds, String kind) {
        this.names = Collections.unmodifiableList(names);
        this.kinds = Collections.unmodifiableList(kinds);
        this.kind = kind;
    }

    private static final String[] MONTH = new String[14];
    static {
        MONTH[JewishDate.NISSAN] = "ניסן";
        MONTH[JewishDate.IYAR] = "אייר";
        MONTH[JewishDate.SIVAN] = "סיוון";
        MONTH[JewishDate.TAMMUZ] = "תמוז";
        MONTH[JewishDate.AV] = "אב";
        MONTH[JewishDate.ELUL] = "אלול";
        MONTH[JewishDate.TISHREI] = "תשרי";
        MONTH[JewishDate.CHESHVAN] = "חשוון";
        MONTH[JewishDate.KISLEV] = "כסלו";
        MONTH[JewishDate.TEVES] = "טבת";
        MONTH[JewishDate.SHEVAT] = "שבט";
        MONTH[JewishDate.ADAR] = "אדר";
        MONTH[JewishDate.ADAR_II] = "אדר ב׳";
    }

    /** Hebrew name of the month of this date (Adar I only exists in leap years). */
    public static String monthName(JewishDate d) {
        if (d.getJewishMonth() == JewishDate.ADAR && d.isJewishLeapYear()) return "אדר א׳";
        return MONTH[d.getJewishMonth()];
    }

    /** Info for a Gregorian date (month 1-12). */
    public static HolidayInfo of(int year, int month, int day) {
        JewishDate h = new JewishDate();
        h.setGregorianDate(java.time.LocalDate.of(year, month, day));
        return of(h);
    }

    public static HolidayInfo of(JewishDate h) {
        final int d = h.getJewishDayOfMonth(), m = h.getJewishMonth(), y = h.getJewishYear();
        final int dow = h.getDayOfWeek() - 1; // 0 = Sunday
        final String mo = monthName(h);
        final List<String> names = new ArrayList<>();
        final List<String> kinds = new ArrayList<>();
        final String[] kind = {NONE};

        class Adder {
            void add(String n, String k) {
                names.add(n);
                kinds.add(k);
                if (k.equals(HOLIDAY) || (k.equals(FAST) && !kind[0].equals(HOLIDAY))
                        || ((k.equals(ROSH_CHODESH) || k.equals(ERUV)) && kind[0].isEmpty())) kind[0] = k;
            }

            // weekday of day `base` of this month
            int baseDow(int base) { return (((dow - (d - base)) % 7) + 7) % 7; }
        }
        Adder a = new Adder();

        if (m == JewishDate.TISHREI) {
            if (d == 1) a.add("ראש השנה א׳", HOLIDAY);
            if (d == 2) a.add("ראש השנה ב׳", HOLIDAY);
            if (d == (a.baseDow(3) == 6 ? 4 : 3)) a.add("צום גדליה", FAST);
            if (d == 9) a.add("ערב יום כיפור", FAST);
            if (d == 10) a.add("יום כיפור", FAST);
            if (d == 15) a.add("סוכות", HOLIDAY);
            if (d > 15 && d < 21) a.add("חול המועד סוכות", HOLIDAY);
            if (d == 21) a.add("הושענא רבה", HOLIDAY);
            if (d == 22) a.add("שמיני עצרת ושמחת תורה", HOLIDAY);
            if (d == 23) a.add("אסרו חג", HOLIDAY);
        }
        // Official days are marked when their law says, moved off Shabbat and its neighbours (weekday 0 = Sunday, 5 = Friday).
        if (m == JewishDate.CHESHVAN && y >= 5777 && d == (a.baseDow(7) == 5 ? 5 : 7)) a.add("יום העלייה", HOLIDAY); // Aliyah Day Law 2016
        if (m == JewishDate.CHESHVAN && y >= 5769 && d == (a.baseDow(29) == 6 ? 27 : 29)) a.add("סיגד", HOLIDAY); // Sigd Law 2008: Shabbat only
        if (m == JewishDate.KISLEV && d == 24) a.add("ערב חנוכה", ERUV);
        if (m == JewishDate.KISLEV && d >= 25) a.add(Letters.number(d - 24) + " חנוכה", HOLIDAY);
        if (m == JewishDate.TEVES) {
            JewishDate kislev = (JewishDate) h.clone();
            kislev.setJewishDate(y, JewishDate.KISLEV, 1);
            int idx = kislev.getDaysInJewishMonth() - 24 + d; // Kislev has 29 or 30 days
            if (idx <= 8) a.add(Letters.number(idx) + " חנוכה", HOLIDAY);
            if (d == 10) a.add("עשרה בטבת", FAST);
        }
        if (m == JewishDate.SHEVAT && d == 15) a.add("ט״ו בשבט", HOLIDAY);
        if (mo.equals("אדר") || mo.equals("אדר ב׳")) {
            if (d == (a.baseDow(13) == 6 ? 11 : 13)) a.add("תענית אסתר", FAST);
            if (d == 14) a.add("פורים", HOLIDAY);
            if (d == 15) a.add("שושן פורים", HOLIDAY);
        }
        if (mo.equals("אדר א׳")) {
            if (d == 14) a.add("פורים קטן", HOLIDAY);
            if (d == 15) a.add("שושן פורים קטן", HOLIDAY);
        }
        if (m == JewishDate.NISSAN) {
            if (d == 14) a.add("ערב פסח", HOLIDAY);
            if (d == 15) a.add("פסח", HOLIDAY);
            if (d > 15 && d < 21) a.add("חול המועד פסח", HOLIDAY);
            if (d == 21) a.add("שביעי של פסח", HOLIDAY);
            int shoah = a.baseDow(27) == 5 ? 26 : a.baseDow(27) == 0 ? 28 : 27;
            if (d == shoah && y >= 5711) a.add("יום השואה", FAST); // state observance since 1951
        }
        if (m == JewishDate.IYAR) {
            // Friday or Shabbat: earlier, to Thursday. Monday (since 2004): to Tuesday, so the memorial day does not start as Shabbat ends.
            int fifth = a.baseDow(5), independence = y < 5709 ? 5 : fifth == 5 ? 4 : fifth == 6 ? 3 : fifth == 1 && y >= 5764 ? 6 : 5;
            if (d == independence - 1 && y >= 5711) a.add("יום הזיכרון", FAST); // separate day since 1951
            if (d == independence && y >= 5708) a.add("יום העצמאות", HOLIDAY); // since the 1948 declaration
            if (d == 18) a.add("ל״ג לעומר", HOLIDAY);
            if (d == 28 && y >= 5728) a.add("יום ירושלים", HOLIDAY); // first observed 1968
        }
        if (m == JewishDate.SIVAN && d == 6) a.add("שבועות", HOLIDAY);
        if (m == JewishDate.TAMMUZ && d == (a.baseDow(17) == 6 ? 18 : 17)) a.add("שבעה עשר בתמוז", FAST);
        if (m == JewishDate.AV) {
            if (d == (a.baseDow(9) == 6 ? 10 : 9)) a.add("תשעה באב", FAST);
            if (d == 15) a.add("ט״ו באב", HOLIDAY);
        }
        if (d == 1 && m != JewishDate.TISHREI) a.add("ראש חודש " + mo, ROSH_CHODESH);
        if (d == 30) {
            JewishDate next = (JewishDate) h.clone();
            next.plusDays(1);
            a.add("ראש חודש " + monthName(next), ROSH_CHODESH);
        }
        return new HolidayInfo(names, kinds, kind[0]);
    }
}
