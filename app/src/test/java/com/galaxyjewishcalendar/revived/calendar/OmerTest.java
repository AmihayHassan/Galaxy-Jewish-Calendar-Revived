package com.galaxyjewishcalendar.revived.calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

import java.time.LocalDate;
import org.junit.Test;

public class OmerTest {
    private static final LocalDate DAY1 = LocalDate.of(2027, 4, 23); // 16 Nisan 5787

    // Typed by hand from the counting rules, not generated: units first from 21 on, twelve is "שנים".
    private static final String[] WORDS = {
        "אחד", "שניים", "שלושה", "ארבעה", "חמישה", "שישה", "שבעה", "שמונה", "תשעה", "עשרה",
        "אחד עשר", "שנים עשר", "שלושה עשר", "ארבעה עשר", "חמישה עשר", "שישה עשר", "שבעה עשר", "שמונה עשר", "תשעה עשר", "עשרים",
        "אחד ועשרים", "שניים ועשרים", "שלושה ועשרים", "ארבעה ועשרים", "חמישה ועשרים", "שישה ועשרים", "שבעה ועשרים", "שמונה ועשרים", "תשעה ועשרים", "שלושים",
        "אחד ושלושים", "שניים ושלושים", "שלושה ושלושים", "ארבעה ושלושים", "חמישה ושלושים", "שישה ושלושים", "שבעה ושלושים", "שמונה ושלושים", "תשעה ושלושים", "ארבעים",
        "אחד וארבעים", "שניים וארבעים", "שלושה וארבעים", "ארבעה וארבעים", "חמישה וארבעים", "שישה וארבעים", "שבעה וארבעים", "שמונה וארבעים", "תשעה וארבעים",
    };

    private static final String[] TITLE_WORDS = {
        "יום אחד לעומר", "שני ימים לעומר", "שלושה ימים לעומר", "ארבעה ימים לעומר", "חמישה ימים לעומר",
        "שישה ימים לעומר", "שבעה ימים לעומר", "שמונה ימים לעומר", "תשעה ימים לעומר", "עשרה ימים לעומר",
        "אחד עשר יום לעומר", "שנים עשר יום לעומר", "שלושה עשר יום לעומר", "ארבעה עשר יום לעומר", "חמישה עשר יום לעומר",
        "שישה עשר יום לעומר", "שבעה עשר יום לעומר", "שמונה עשר יום לעומר", "תשעה עשר יום לעומר", "עשרים יום לעומר",
        "אחד ועשרים יום לעומר", "שניים ועשרים יום לעומר", "שלושה ועשרים יום לעומר", "ארבעה ועשרים יום לעומר", "חמישה ועשרים יום לעומר",
        "שישה ועשרים יום לעומר", "שבעה ועשרים יום לעומר", "שמונה ועשרים יום לעומר", "תשעה ועשרים יום לעומר", "שלושים יום לעומר",
        "אחד ושלושים יום לעומר", "שניים ושלושים יום לעומר", "שלושה ושלושים יום לעומר", "ארבעה ושלושים יום לעומר", "חמישה ושלושים יום לעומר",
        "שישה ושלושים יום לעומר", "שבעה ושלושים יום לעומר", "שמונה ושלושים יום לעומר", "תשעה ושלושים יום לעומר", "ארבעים יום לעומר",
        "אחד וארבעים יום לעומר", "שניים וארבעים יום לעומר", "שלושה וארבעים יום לעומר", "ארבעה וארבעים יום לעומר", "חמישה וארבעים יום לעומר",
        "שישה וארבעים יום לעומר", "שבעה וארבעים יום לעומר", "שמונה וארבעים יום לעומר", "תשעה וארבעים יום לעומר",
    };

    @Test public void countingRunsFrom16NisanTo5Sivan() {
        assertEquals("15 Nisan", 0, Omer.day(DAY1.minusDays(1)));
        assertEquals(1, Omer.day(DAY1));
        assertEquals("Lag BaOmer", 33, Omer.day(LocalDate.of(2027, 5, 25)));
        assertEquals("5 Sivan", 49, Omer.day(DAY1.plusDays(48)));
        assertEquals("Shavuot", 0, Omer.day(DAY1.plusDays(49)));
    }

    @Test public void everyDayInWords() {
        assertEquals(49, WORDS.length);
        assertEquals(49, TITLE_WORDS.length);
        for (int n = 1; n <= 49; n++) {
            assertEquals("words " + n, WORDS[n - 1], Omer.words(n));
            assertEquals("titleWords " + n, TITLE_WORDS[n - 1], Omer.titleWords(n));
        }
    }

    @Test public void everyDayInDigits() {
        assertEquals("יום אחד לעומר", Omer.title(1));
        for (int n = 2; n <= 10; n++) assertEquals(n + " ימים לעומר", Omer.title(n));
        for (int n = 11; n <= 49; n++) assertEquals(n + " יום לעומר", Omer.title(n));
    }

    @Test public void weeksUseEveryPhrase() {
        for (int n = 1; n <= 49; n++) assertEquals("day " + n + " weeks only from 7", n >= 7, !Omer.weeks(n).isEmpty());
        String[] weeks = {"שבוע אחד", "שני שבועות", "שלושה שבועות", "ארבעה שבועות", "חמישה שבועות", "שישה שבועות", "שבעה שבועות"};
        for (int w = 1; w <= 7; w++) assertEquals("שהם " + weeks[w - 1], Omer.weeks(7 * w));
        String[] days = {"יום אחד", "שני ימים", "שלושה ימים", "ארבעה ימים", "חמישה ימים", "שישה ימים"};
        for (int d = 1; d <= 6; d++) assertEquals("שהם שבוע אחד ו" + days[d - 1], Omer.weeks(7 + d));
        assertEquals("שהם שני שבועות ושני ימים", Omer.weeks(16));
        assertEquals("שהם חמישה שבועות ושישה ימים", Omer.weeks(41));
    }

    @Test public void spokenSaysTheDayThenTheWeeks() {
        assertEquals("היום יום אחד לעומר", Omer.spoken(1));
        assertEquals("היום שישה ימים לעומר", Omer.spoken(6));
        assertEquals("היום שני ימים לעומר", Omer.today(2));
        assertEquals("היום שמונה ושלושים יום לעומר", Omer.today(38));
        assertEquals("היום שבעה ימים לעומר, שהם שבוע אחד", Omer.spoken(7));
        assertEquals("היום שלושה ושלושים יום לעומר, שהם ארבעה שבועות וחמישה ימים", Omer.spoken(33));
        assertEquals("היום תשעה וארבעים יום לעומר, שהם שבעה שבועות", Omer.spoken(49));
    }

    @Test public void outsideTheCountIsRejected() {
        for (int n : new int[] {-1, 0, 50, 70, 100}) {
            assertThrows("words " + n, IllegalArgumentException.class, () -> Omer.words(n));
            assertThrows("titleWords " + n, IllegalArgumentException.class, () -> Omer.titleWords(n));
            assertThrows("spoken " + n, IllegalArgumentException.class, () -> Omer.spoken(n));
        }
    }
}
