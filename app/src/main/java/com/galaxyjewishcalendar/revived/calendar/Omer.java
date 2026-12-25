package com.galaxyjewishcalendar.revived.calendar;

import com.kosherjava.zmanim.hebrewcalendar.JewishCalendar;
import java.time.LocalDate;

/**
 * The Omer count: day 1 is 16 Nisan, day 49 is 5 Sivan (Erev Shavuot). The app shows the date's own number (the app's day turns at midnight, not at tzeit).
 */
public final class Omer {
    private Omer() {}

    private static final String[] WEEKS = {"", "שבוע אחד", "שני שבועות", "שלושה שבועות", "ארבעה שבועות", "חמישה שבועות", "שישה שבועות", "שבעה שבועות"};
    private static final String[] DAYS = {"", "יום אחד", "שני ימים", "שלושה ימים", "ארבעה ימים", "חמישה ימים", "שישה ימים"};
    private static final String[] UNITS = {"", "אחד", "שניים", "שלושה", "ארבעה", "חמישה", "שישה", "שבעה", "שמונה", "תשעה"};
    private static final String[] TENS = {"", "", "עשרים", "שלושים", "ארבעים"};

    /** The day of the Omer for this date, 1 to 49, or 0 outside the counting. */
    public static int day(LocalDate date) { return Math.max(0, new JewishCalendar(date).getDayOfOmer()); }

    /** "20 יום לעומר" (the grammar of the count: "יום אחד", "2 ימים" up to 10, then "11 יום"). */
    public static String title(int n) { return count(n, String.valueOf(n)); }

    /** The same title in words: "שני ימים לעומר", "עשרה ימים לעומר", "שלושה ושלושים יום לעומר". Throws outside 1..49. */
    public static String titleWords(int n) { return n == 2 ? "שני ימים לעומר" : count(n, words(n)); }

    /** The sentence to read aloud or to show opened: "היום שמונה ושלושים יום לעומר". Throws outside 1..49. */
    public static String today(int n) { return "היום " + titleWords(n); }

    private static String count(int n, String number) {
        return n == 1 ? "יום אחד לעומר" : number + (n <= 10 ? " ימים" : " יום") + " לעומר";
    }

    /** "שהם שני שבועות ושני ימים" from the 7th day on; empty before. */
    public static String weeks(int n) {
        if (n < 7) return "";
        int w = n / 7, d = n % 7;
        return "שהם " + WEEKS[w] + (d == 0 ? "" : " ו" + DAYS[d]);
    }

    /** The number in words, units first as counted aloud: "שישה עשר", "שלושה ושלושים". Throws outside 1..49 (the tables end there). */
    static String words(int n) {
        if (n < 1 || n > 49) throw new IllegalArgumentException("Omer day " + n);
        int u = n % 10;
        return switch (n / 10) {
            case 0 -> UNITS[u];
            case 1 -> u == 0 ? "עשרה" : (u == 2 ? "שנים" : UNITS[u]) + " עשר"; // twelve is "שנים", not "שניים"
            default -> u == 0 ? TENS[n / 10] : UNITS[u] + " ו" + TENS[n / 10];
        };
    }

    /** "היום שלושה ושלושים לעומר, שהם ארבעה שבועות וחמישה ימים". Throws outside 1..49. */
    public static String spoken(int n) {
        String day = today(n), w = weeks(n); // today first: it rejects n before weeks can index past its table
        return w.isEmpty() ? day : day + ", " + w;
    }
}
