package com.galaxyjewishcalendar.revived.calendar;

import static org.junit.Assert.assertEquals;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;

public class HolidayInfoTest {
    /** Every day of 2026-2036: the Java port must give exactly what the final mockup's logic gave (golden file; official days as their laws set them). */
    @Test public void matchesTheMockupForTenYears() throws Exception {
        List<String> golden = new ArrayList<>();
        try (InputStream in = getClass().getResourceAsStream("/holidays-golden-2026-2036.txt");
             BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            for (String l; (l = r.readLine()) != null; ) if (!l.isEmpty()) golden.add(l);
        }
        List<String> mine = new ArrayList<>();
        for (LocalDate d = LocalDate.of(2026, 1, 1); !d.isAfter(LocalDate.of(2036, 12, 31)); d = d.plusDays(1)) {
            HolidayInfo i = HolidayInfo.of(d.getYear(), d.getMonthValue(), d.getDayOfMonth());
            if (!i.names.isEmpty() || !i.kind.isEmpty()) mine.add(d + "|" + String.join(" · ", i.names) + "|" + i.kind);
        }
        assertEquals(golden.size(), mine.size());
        for (int k = 0; k < golden.size(); k++) assertEquals("line " + (k + 1), golden.get(k), mine.get(k));
    }

    /** 5 Iyar on Shabbat (2025), which the golden years do not have: Thursday, as on calendar.2net.co.il. */
    @Test public void independenceDayFallingOnShabbatIsMarkedOnThursday() {
        assertEquals("[יום הזיכרון]", HolidayInfo.of(2025, 4, 30).names.toString());
        assertEquals("[יום העצמאות]", HolidayInfo.of(2025, 5, 1).names.toString());
        assertEquals("[]", HolidayInfo.of(2025, 5, 3).names.toString());
        assertEquals("[יום העצמאות]", HolidayInfo.of(1948, 5, 14).names.toString()); // the declaration, a Friday, before the law
    }

    @Test public void lettersAreWrittenLikeTheCalendar() {
        assertEquals("ה׳", Letters.number(5));
        assertEquals("י״ח", Letters.number(18));
        assertEquals("ט״ו", Letters.number(15));
        assertEquals("ט״ז", Letters.number(16));
        assertEquals("ל׳", Letters.number(30));
    }
}
