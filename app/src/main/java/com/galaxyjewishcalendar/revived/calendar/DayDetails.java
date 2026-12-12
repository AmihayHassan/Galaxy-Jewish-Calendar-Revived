package com.galaxyjewishcalendar.revived.calendar;

import com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter;
import com.kosherjava.zmanim.hebrewcalendar.JewishCalendar;
import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * More about one day, for the times card: the week's Torah portion (Israel's reading), the Omer count and the coming molad.
 * Everything comes from KosherJava; this class only chooses what belongs to the day and words it.
 */
public final class DayDetails {
    private DayDetails() {}

    /** One line: what it is ("פרשת השבוע") and what it says. */
    public static final class Line {
        public final String label, text;

        Line(String label, String text) { this.label = label; this.text = text; }

        @Override public String toString() { return label + ": " + text; }
    }

    public static List<Line> of(LocalDate day) {
        List<Line> out = new ArrayList<>();
        String p = parasha(day);
        if (p != null) out.add(new Line("פרשת השבוע", p));
        String o = omer(day);
        if (o != null) out.add(new Line("ספירת העומר", o));
        JewishDate m = moladMonth(day);
        out.add(new Line("מולד חודש " + HolidayInfo.monthName(m), molad(m)));
        return out;
    }

    private static HebrewDateFormatter hebrew() {
        HebrewDateFormatter f = new HebrewDateFormatter();
        f.setHebrewFormat(true);
        return f;
    }

    /**
     * The portion read on this Shabbat, or on the coming one; with the name of a special Shabbat (Shekalim, Zachor, …) and
     * "שבת מברכים" before a new month. Null when that Shabbat is a festival with its own reading (the holiday name says it).
     */
    static String parasha(LocalDate day) {
        LocalDate shabbat = day.plusDays((DayOfWeek.SATURDAY.getValue() - day.getDayOfWeek().getValue() + 7) % 7);
        JewishCalendar jc = new JewishCalendar(shabbat);
        jc.setInIsrael(true); // the app keeps one day of yom tov: the Israeli reading
        if (jc.getParshah() == JewishCalendar.Parshah.NONE) return null;
        HebrewDateFormatter f = hebrew();
        StringBuilder s = new StringBuilder(f.formatParshah(jc));
        if (jc.getSpecialShabbos() != JewishCalendar.Parshah.NONE) s.append(" · שבת ").append(f.formatSpecialParshah(jc));
        if (jc.isShabbosMevorchim()) s.append(" · שבת מברכים");
        return s.toString();
    }

    private static final String[] WEEKS = {"", "שבוע אחד", "שני שבועות", "שלושה שבועות", "ארבעה שבועות", "חמישה שבועות", "שישה שבועות", "שבעה שבועות"};
    private static final String[] DAYS = {"", "יום אחד", "שני ימים", "שלושה ימים", "ארבעה ימים", "חמישה ימים", "שישה ימים"};

    /** "ט״ז בעומר, שהם שני שבועות ושני ימים" from the second day of Pesach to Erev Shavuot; null on other days. */
    static String omer(LocalDate day) {
        int n = new JewishCalendar(day).getDayOfOmer();
        if (n < 1) return null;
        String head = Letters.number(n) + " בעומר";
        if (n < 7) return head;
        int w = n / 7, d = n % 7;
        return head + ", שהם " + WEEKS[w] + (d == 0 ? "" : " ו" + DAYS[d]);
    }

    /** The month whose molad is the one to know about: this month on its first day, otherwise the next one. */
    static JewishDate moladMonth(LocalDate day) {
        JewishDate h = new JewishDate(day);
        if (h.getJewishDayOfMonth() == 1) return h;
        JewishDate next = (JewishDate) h.clone();
        next.plusDays(h.getDaysInJewishMonth() - h.getJewishDayOfMonth() + 1);
        return next;
    }

    /** "יום חמישי, 7 בינואר 2027, 23:55 ו־5 חלקים" (Jerusalem mean time, as printed luachs give it). */
    static String molad(JewishDate month) {
        JewishDate m = new JewishDate(month.getJewishYear(), month.getJewishMonth(), 1).getMolad();
        LocalDate d = m.getLocalDate();
        String time = m.getMoladHours() + ":" + (m.getMoladMinutes() < 10 ? "0" : "") + m.getMoladMinutes();
        int ch = m.getMoladChalakim();
        String chalakim = ch == 0 ? "" : ch == 1 ? " וחלק אחד" : " ו־" + ch + " חלקים";
        return MonthModel.dayName(d) + ", " + MonthModel.gregorianFull(d) + ", " + time + chalakim;
    }
}
