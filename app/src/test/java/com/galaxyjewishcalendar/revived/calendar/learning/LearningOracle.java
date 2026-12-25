package com.galaxyjewishcalendar.revived.calendar.learning;

import static org.junit.Assert.assertEquals;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDate;

/**
 * Checks a cycle against the source of truth: every day from the day it began (1900 at the earliest) to 2400 must give exactly the text @hebcal/learning
 * gives (the fingerprint in expected.txt, written by tools/learning/generate.mjs). When it does not, the first readable
 * samples that differ are listed, so the slip is easy to find.
 */
public final class LearningOracle {
    private LearningOracle() {}

    /** @param id the cycle's id, as in DailyLearning.Cycle.id (for example "mishna") */
    public static void assertMatches(String id, Calc calc) throws Exception {
        long from = 0, to = 0;
        String want = null;
        StringBuilder wrong = new StringBuilder();
        int bad = 0;
        try (InputStream in = LearningOracle.class.getResourceAsStream("/learning/expected.txt");
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String s; (s = r.readLine()) != null; ) {
                String[] p = s.split("[ \t]");
                if (p[0].equals("sha256") && p[1].equals(id)) { // "sha256 <id> <first epochDay> <last epochDay> <hash>"
                    from = Long.parseLong(p[2]);
                    to = Long.parseLong(p[3]);
                    want = p[4];
                }
                if (p[0].equals("day") && p[2].equals(id)) { // a readable sample: "day <epochDay> <id>\t<text>"
                    LocalDate day = LocalDate.ofEpochDay(Long.parseLong(p[1]));
                    String got = calc.of(day), expected = s.substring(s.indexOf('\t') + 1);
                    if (!expected.equals(got == null ? "" : got) && bad++ < 5) wrong.append('\n').append(day).append("  got: ").append(got).append("  want: ").append(expected);
                }
            }
        }
        MessageDigest md = MessageDigest.getInstance("SHA-256");
        for (long d = from; d <= to; d++) {
            String got = calc.of(LocalDate.ofEpochDay(d));
            md.update(((got == null ? "" : got) + "\n").getBytes(StandardCharsets.UTF_8));
        }
        StringBuilder hex = new StringBuilder();
        for (byte b : md.digest()) hex.append(String.format("%02x", b));
        assertEquals(id + ": differs from the source on some day from its start to 2400" + (bad > 0 ? "; samples that differ:" + wrong : ""), want, hex.toString());
    }
}
