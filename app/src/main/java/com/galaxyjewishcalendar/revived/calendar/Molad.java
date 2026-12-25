package com.galaxyjewishcalendar.revived.calendar;

import com.kosherjava.zmanim.hebrewcalendar.JewishCalendar;
import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.time.LocalDate;

/**
 * The molad (the exact time of the new moon) of the coming month, shown on the days it is announced: on Shabbat Mevarchim and on the day of the molad.
 * The figure comes from KosherJava, in Jerusalem mean time as printed luachs give it; nothing is converted.
 */
public final class Molad {
    private Molad() {}

    private static JewishDate molad(JewishDate month) { return new JewishDate(month.getJewishYear(), month.getJewishMonth(), 1).getMolad(); }

    /** What the times card shows: two lines, and the same said for TalkBack. */
    public static final class Lines {
        public final String title, when, spoken;

        Lines(String title, String when, String spoken) {
            this.title = title;
            this.when = when;
            this.spoken = spoken;
        }
    }

    private static final char NBSP = '\u00A0', MAQAF = '\u05BE', JOINER = '\u2060';
    private static final String[] SAID = {"", "חלק אחד", "שני חלקים", "שלושה חלקים", "ארבעה חלקים", "חמישה חלקים", "שישה חלקים", "שבעה חלקים", "שמונה חלקים",
            "תשעה חלקים", "עשרה חלקים", "אחד עשר חלקים", "שנים עשר חלקים", "שלושה עשר חלקים", "ארבעה עשר חלקים", "חמישה עשר חלקים", "שישה עשר חלקים", "שבעה עשר חלקים"};

    /**
     * The lines for {@code day}, or null on the other days. They show on Shabbat Mevarchim (where the molad is announced) and on the
     * civil day of the molad itself (the Thursday in the example of Shvat 5787); the molad is the coming month's, or this month's on a day that is its own.
     */
    public static Lines of(LocalDate day) {
        JewishCalendar today = new JewishCalendar(day);
        JewishDate next = (JewishDate) today.clone();
        next.plusDays(today.getDaysInJewishMonth() - today.getJewishDayOfMonth() + 1); // the first of the coming month
        boolean announced = today.isShabbosMevorchim();
        JewishDate m = molad(next);
        JewishDate month = next;
        if (!announced && !m.getLocalDate().equals(day)) {
            month = new JewishDate(today.getJewishYear(), today.getJewishMonth(), 1);
            m = molad(month);
            if (!m.getLocalDate().equals(day)) return null;
        }
        LocalDate d = m.getLocalDate(); // KosherJava counts the Hebrew day from the evening; this is the civil date of the molad
        int h = m.getMoladHours(), min = m.getMoladMinutes(), ch = m.getMoladChalakim();
        String clock = h + ":" + (min < 10 ? "0" : "") + min;
        String title = "מולד חודש " + HolidayInfo.monthName(month);
        String date = MonthModel.dayName(d) + ", " + d.getDayOfMonth() + NBSP + MonthModel.gregorianMonth(d);
        String parts = ch == 0 ? "" : ch == 1 ? NBSP + "וחלק" + NBSP + "אחד" : NBSP + "ו" + MAQAF + JOINER + ch + NBSP + "חלקים"; // the joiner keeps "ו־5" from breaking
        String said = title + ": " + date.replace(NBSP, ' ') + ", בשעה " + h + " ו" + min + " דקות" + (ch == 0 ? "" : " ו" + SAID[ch]);
        return new Lines(title, date + " · " + clock + parts, said);
    }
}
