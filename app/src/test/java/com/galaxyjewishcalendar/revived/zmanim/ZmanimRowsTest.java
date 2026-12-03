package com.galaxyjewishcalendar.revived.zmanim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import java.util.List;
import java.util.TimeZone;
import org.junit.Test;

public class ZmanimRowsTest {
    private static final GeoLocation TLV = new GeoLocation("Tel Aviv", 32.0853, 34.7818, 20, TimeZone.getTimeZone("Asia/Jerusalem"));

    @Test public void fifteenRowsInOrderOfTheDay() {
        for (LocalDate d : new LocalDate[] {LocalDate.of(2026, 12, 3), LocalDate.of(2026, 6, 21), LocalDate.of(2027, 3, 14)}) {
            List<ZmanimRows.Row> rows = ZmanimRows.of(d, TLV);
            assertEquals(15, rows.size());
            for (int i = 1; i < rows.size() - 1; i++) {
                assertTrue(d + " row " + i + " " + rows.get(i).name, rows.get(i - 1).minutes <= rows.get(i).minutes);
            }
            assertEquals("חצות הלילה", rows.get(14).name);
            assertTrue(rows.get(14).minutes != -1);
        }
    }

    @Test public void keyMomentsAndSectionsAreMarked() {
        List<ZmanimRows.Row> rows = ZmanimRows.of(LocalDate.of(2026, 12, 3), TLV);
        assertEquals("sun", rows.get(2).kind);
        assertEquals("mid", rows.get(7).kind);
        assertEquals("יום", rows.get(7).section);
        assertEquals("set", rows.get(11).kind);
        assertEquals("ערב", rows.get(11).section);
        assertEquals("night2", rows.get(13).kind);
    }
}
