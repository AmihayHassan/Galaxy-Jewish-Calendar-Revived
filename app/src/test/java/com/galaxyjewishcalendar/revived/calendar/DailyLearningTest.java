package com.galaxyjewishcalendar.revived.calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.calendar.DailyLearning.Cycle;
import com.galaxyjewishcalendar.revived.calendar.learning.LearningOracle;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import org.junit.Test;

/**
 * The cycles as the app lists them, against @hebcal/learning itself: tools/learning/generate.mjs wrote, for every cycle, a
 * fingerprint of every day's portion from 1990 to 2240 and a few readable samples (expected.txt). Any slip in a cycle
 * (an off-by-one, a wrong skip day, a wrong name) changes a fingerprint.
 */
public class DailyLearningTest {
    private static Cycle byId(String id) {
        for (Cycle c : Cycle.values()) if (c.id.equals(id)) return c;
        throw new AssertionError("no cycle " + id);
    }

    @Test public void everyDayFrom1900To2400MatchesTheSource() throws Exception {
        for (Cycle c : Cycle.values()) LearningOracle.assertMatches(c.id, day -> DailyLearning.of(c, day));
    }

    @Test public void samplesMatchTheSource() throws Exception {
        int n = 0;
        try (InputStream in = DailyLearningTest.class.getResourceAsStream("/learning/expected.txt");
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String s; (s = r.readLine()) != null; ) {
                if (!s.startsWith("day ")) continue;
                int tab = s.indexOf('\t');
                String[] p = s.substring(0, tab).split(" ");
                LocalDate d = LocalDate.ofEpochDay(Long.parseLong(p[1]));
                String got = DailyLearning.of(byId(p[2]), d);
                assertEquals(p[2] + " on " + d, s.substring(tab + 1), got == null ? "" : got);
                n++;
            }
        }
        assertTrue(n > 1000);
    }

    /** One day spelled out (1 Tevet 5787), so a change in the wording shows up here and not only as a different fingerprint. */
    @Test public void oneDayInWords() {
        LocalDate d = LocalDate.of(2026, 12, 11);
        assertEquals("ערכין כ״ד", DailyLearning.of(Cycle.BAVLI, d));
        assertEquals("סנהדרין נ״ג", DailyLearning.of(Cycle.YERUSHALMI, d));
        assertEquals("כתובות ל״ז", DailyLearning.of(Cycle.YERUSHALMI_OZ, d));
        assertEquals("סוכה כ״ח ע״ב", DailyLearning.of(Cycle.AMUD, d));
        assertEquals("נגעים פרק ז׳ משנה ה׳ עד פרק ח׳ משנה א׳", DailyLearning.of(Cycle.MISHNA, d));
        assertEquals("ראש השנה פרק ב׳", DailyLearning.of(Cycle.PEREK, d));
        assertEquals("יחזקאל פרק ל״ח", DailyLearning.of(Cycle.NACH, d));
        assertEquals("הלכות שחיטה פרק י״ד", DailyLearning.of(Cycle.RAMBAM1, d));
        assertEquals("הלכות נחלות פרקים ט׳–י״א", DailyLearning.of(Cycle.RAMBAM3, d));
        assertEquals("הלכות רכילות כלל א׳ סעיפים ד׳–ה׳", DailyLearning.of(Cycle.CHOFETZ_CHAIM, d));
        assertEquals("לקוטי אמרים פרק ד׳", DailyLearning.of(Cycle.TANYA, d));
        assertEquals("תהילים א׳–ט׳", DailyLearning.of(Cycle.TEHILLIM, d));
    }

    @Test public void noYerushalmiOnYomKippurAndTishaBav() {
        assertNull(DailyLearning.of(Cycle.YERUSHALMI, LocalDate.of(2027, 10, 11))); // 10 Tishrei 5788
        assertNull(DailyLearning.of(Cycle.YERUSHALMI, LocalDate.of(2027, 8, 12)));  // 9 Av 5787, a Thursday
        assertNull(DailyLearning.of(Cycle.YERUSHALMI, LocalDate.of(2029, 7, 22)));  // 10 Av 5789: the 9th is Shabbat, the fast moves to Sunday
        assertNotNull(DailyLearning.of(Cycle.YERUSHALMI, LocalDate.of(2029, 7, 21))); // that Shabbat itself has a daf
        assertNotNull(DailyLearning.of(Cycle.BAVLI, LocalDate.of(2027, 10, 11)));   // the Bavli has no such gap
    }

    @Test public void nothingBeforeACycleBegan() {
        assertNull(DailyLearning.of(Cycle.AMUD, LocalDate.of(2023, 1, 1)));          // Dirshu's Amud Yomi began in October 2023
        assertNull(DailyLearning.of(Cycle.YERUSHALMI_OZ, LocalDate.of(2022, 1, 1)));
        assertNotNull(DailyLearning.of(Cycle.BAVLI, LocalDate.of(2200, 1, 1)));       // and keeps going as far as the calendar does
    }
}
