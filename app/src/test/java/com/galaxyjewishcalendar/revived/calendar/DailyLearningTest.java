package com.galaxyjewishcalendar.revived.calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.calendar.DailyLearning.Cycle;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.Test;

/**
 * The daily-learning tables against @hebcal/learning itself: tools/learning/generate.mjs wrote, for every cycle, a
 * fingerprint of every day's portion from 1990 to 2240 and a few hundred readable samples (expected.txt). Any slip in
 * the arithmetic here (an off-by-one, a wrong skip day, a wrong Hebrew key) changes a fingerprint.
 */
public class DailyLearningTest {
    private static final DailyLearning LEARNING = new DailyLearning(name -> new FileInputStream(new File("src/main/assets/learning", name)));

    private static List<String> expected() throws Exception {
        List<String> out = new ArrayList<>();
        try (InputStream in = DailyLearningTest.class.getResourceAsStream("/learning/expected.txt");
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String s; (s = r.readLine()) != null; ) if (!s.startsWith("#")) out.add(s);
        }
        return out;
    }

    private static Cycle byId(String id) {
        for (Cycle c : Cycle.values()) if (c.id.equals(id)) return c;
        throw new AssertionError("no cycle " + id);
    }

    @Test public void everyDayFrom1990To2240MatchesTheSource() throws Exception {
        long from = 0, to = 0;
        Map<Cycle, String> want = new HashMap<>();
        for (String s : expected()) {
            String[] p = s.split(" ");
            if (p[0].equals("range")) { from = Long.parseLong(p[1]); to = Long.parseLong(p[2]); }
            if (p[0].equals("sha256")) want.put(byId(p[1]), p[2]);
        }
        assertEquals("every cycle has a fingerprint", Cycle.values().length, want.size());
        for (Cycle c : Cycle.values()) {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            for (long d = from; d <= to; d++) {
                String s = LEARNING.of(c, LocalDate.ofEpochDay(d));
                md.update(((s == null ? "" : s) + "\n").getBytes(StandardCharsets.UTF_8));
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : md.digest()) hex.append(String.format("%02x", b));
            assertEquals(c.id, want.get(c), hex.toString());
        }
    }

    @Test public void samplesMatchTheSource() throws Exception {
        int n = 0;
        for (String s : expected()) {
            if (!s.startsWith("day ")) continue;
            int tab = s.indexOf('\t');
            String[] p = s.substring(0, tab).split(" ");
            LocalDate d = LocalDate.ofEpochDay(Long.parseLong(p[1]));
            String want = s.substring(tab + 1);
            String got = LEARNING.of(byId(p[2]), d);
            assertEquals(p[2] + " on " + d, want, got == null ? "" : got);
            n++;
        }
        assertTrue(n > 1000);
    }

    /** One day spelled out (1 Tevet 5787), so a change in the wording shows up here and not only as a different fingerprint. */
    @Test public void oneDayInWords() {
        LocalDate d = LocalDate.of(2026, 12, 11);
        assertEquals("ערכין כ״ד", LEARNING.of(Cycle.BAVLI, d));
        assertEquals("סנהדרין נ״ג", LEARNING.of(Cycle.YERUSHALMI, d));
        assertEquals("כתובות ל״ז", LEARNING.of(Cycle.YERUSHALMI_OZ, d));
        assertEquals("סוכה כ״ח ע״ב", LEARNING.of(Cycle.AMUD, d));
        assertEquals("נגעים פרק ז׳ משנה ה׳ עד פרק ח׳ משנה א׳", LEARNING.of(Cycle.MISHNA, d));
        assertEquals("ראש השנה פרק ב׳", LEARNING.of(Cycle.PEREK, d));
        assertEquals("יחזקאל פרק ל״ח", LEARNING.of(Cycle.NACH, d));
        assertEquals("הלכות שחיטה פרק י״ד", LEARNING.of(Cycle.RAMBAM1, d));
        assertEquals("הלכות נחלות פרקים ט׳–י״א", LEARNING.of(Cycle.RAMBAM3, d));
        assertEquals("הלכות רכילות כלל א׳ סעיפים ד׳–ה׳", LEARNING.of(Cycle.CHOFETZ_CHAIM, d));
        assertEquals("לקוטי אמרים פרק ד׳", LEARNING.of(Cycle.TANYA, d));
        assertEquals("תהילים א׳–ט׳", LEARNING.of(Cycle.TEHILLIM, d));
    }

    @Test public void noYerushalmiOnYomKippurAndTishaBav() {
        assertNull(LEARNING.of(Cycle.YERUSHALMI, LocalDate.of(2027, 10, 11))); // 10 Tishrei 5788
        assertNull(LEARNING.of(Cycle.YERUSHALMI, LocalDate.of(2027, 8, 12)));  // 9 Av 5787, a Thursday
        assertNull(LEARNING.of(Cycle.YERUSHALMI, LocalDate.of(2029, 7, 22)));  // 10 Av 5789: the 9th is Shabbat, the fast moves to Sunday
        assertNotNull(LEARNING.of(Cycle.YERUSHALMI, LocalDate.of(2029, 7, 21))); // that Shabbat itself has a daf
        assertNotNull(LEARNING.of(Cycle.BAVLI, LocalDate.of(2027, 10, 11)));   // the Bavli has no such gap
    }

    @Test public void nothingBeforeACycleBegan() {
        assertNull(LEARNING.of(Cycle.AMUD, LocalDate.of(2023, 1, 1)));          // Dirshu's Amud Yomi began in October 2023
        assertNull(LEARNING.of(Cycle.YERUSHALMI_OZ, LocalDate.of(2022, 1, 1)));
        assertNotNull(LEARNING.of(Cycle.BAVLI, LocalDate.of(2200, 1, 1)));       // and keeps going as far as the calendar does
    }

    @Test public void aMissingTableShowsNothing() {
        DailyLearning none = new DailyLearning(name -> { throw new java.io.FileNotFoundException(name); });
        assertNull(none.of(Cycle.BAVLI, LocalDate.of(2026, 12, 11)));
        assertTrue(none.of(LocalDate.of(2026, 12, 11), java.util.EnumSet.allOf(Cycle.class)).isEmpty());
    }
}
