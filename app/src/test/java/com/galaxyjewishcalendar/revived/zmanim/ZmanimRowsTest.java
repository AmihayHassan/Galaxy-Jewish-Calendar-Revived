package com.galaxyjewishcalendar.revived.zmanim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import java.util.List;
import java.util.TimeZone;
import org.junit.Test;

public class ZmanimRowsTest {
    private static final GeoLocation TLV = new GeoLocation("Tel Aviv", 32.0853, 34.7818, 0, java.time.ZoneId.of("Asia/Jerusalem"));
    private static final GeoLocation HIGH = new GeoLocation("Jerusalem", 31.7683, 35.2137, 780, java.time.ZoneId.of("Asia/Jerusalem"));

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

    @Test public void visibleSunRowsAppearOnlyWhereElevationChangesTheMinute() {
        LocalDate d = LocalDate.of(2026, 12, 3);
        List<ZmanimRows.Row> high = ZmanimRows.of(d, HIGH);
        assertEquals(17, high.size());
        assertEquals("netzVisible", high.get(3).key);
        assertTrue("seen from 780 m the sun rises earlier, yet its row stays right after the main one", high.get(3).minutes < high.get(2).minutes);
        assertEquals("shkiaVisible", high.get(13).key);
        assertTrue("and sets later", high.get(13).minutes > high.get(12).minutes);
        for (ZmanimRows.Row r : ZmanimRows.of(d, TLV)) assertTrue(r.key, !r.key.endsWith(ZmanimRows.VISIBLE));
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
