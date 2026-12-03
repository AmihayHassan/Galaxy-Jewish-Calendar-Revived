package com.galaxyjewishcalendar.revived.calendar;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class ShabbatLineTest {
    /** Every day of 2026-2036: same labels as the final mockup (golden file lists only the days that have a line). */
    @Test public void matchesTheMockupForTenYears() throws Exception {
        List<String> golden = new ArrayList<>();
        try (InputStream in = getClass().getResourceAsStream("/shabbat-line-golden-2026-2036.txt");
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String l; (l = r.readLine()) != null; ) if (!l.isEmpty()) golden.add(l);
        }
        List<String> mine = new ArrayList<>();
        for (LocalDate d = LocalDate.of(2026, 1, 1); !d.isAfter(LocalDate.of(2036, 12, 31)); d = d.plusDays(1)) {
            ShabbatLine.Moment m = ShabbatLine.of(d.getYear(), d.getMonthValue(), d.getDayOfMonth());
            if (m != null) mine.add(d + "|" + m.label);
        }
        assertEquals(golden.size(), mine.size());
        for (int k = 0; k < golden.size(); k++) assertEquals("line " + (k + 1), golden.get(k), mine.get(k));
    }

    @Test public void plainWeekdayHasNoLine() {
        assertNull(ShabbatLine.of(2026, 12, 8)); // a Tuesday, no holiday
    }

    @Test public void fridayEntersAndSaturdayLeaves() {
        assertEquals("כניסת שבת", ShabbatLine.of(2026, 12, 4).label);
        assertEquals("צאת שבת", ShabbatLine.of(2026, 12, 5).label);
    }
}
