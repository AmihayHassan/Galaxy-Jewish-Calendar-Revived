package com.galaxyjewishcalendar.revived.zmanim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.calendar.ShabbatLine;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import org.junit.Test;

public class MomentTimesTest {
    private static final GeoLocation TLV = new GeoLocation("Tel Aviv", 32.0853, 34.7818, 20, java.time.ZoneId.of("Asia/Jerusalem"));

    private static int minutes(String hm) {
        String[] p = hm.split(":");
        return Integer.parseInt(p[0]) * 60 + Integer.parseInt(p[1]);
    }

    @Test public void fridayCandlesFollowTheChosenMinutes() {
        LocalDate fri = LocalDate.of(2026, 12, 4);
        ShabbatLine.Moment m = ShabbatLine.of(2026, 12, 4);
        int c18 = minutes(MomentTimes.time(m, fri, TLV, 18)), c40 = minutes(MomentTimes.time(m, fri, TLV, 40));
        assertEquals(22, c18 - c40);
        assertTrue("candles in the afternoon: " + c18, c18 > 15 * 60 && c18 < 17 * 60 + 30);
    }

    @Test public void saturdayEndsAfterSunset() {
        LocalDate sat = LocalDate.of(2026, 12, 5);
        ShabbatLine.Moment m = ShabbatLine.of(2026, 12, 5);
        int out = minutes(MomentTimes.time(m, sat, TLV, 18));
        int candlesFri = minutes(MomentTimes.time(ShabbatLine.of(2026, 12, 4), LocalDate.of(2026, 12, 4), TLV, 18));
        assertTrue(out > candlesFri); // stars out is later than the previous evening's candles
        assertTrue("stars out around 16:45: " + out, out > 16 * 60 + 30 && out < 17 * 60 + 15);
    }

    @Test public void aMinorFastStartsAtDawnAndEndsAtStars() {
        LocalDate fast = LocalDate.of(2026, 9, 14); // צום גדליה
        java.util.List<ShabbatLine.Moment> ms = ShabbatLine.day(2026, 9, 14);
        int start = minutes(MomentTimes.time(ms.get(0), fast, TLV, 18)), end = minutes(MomentTimes.time(ms.get(1), fast, TLV, 18));
        assertTrue("dawn is before sunrise: " + start, start > 4 * 60 && start < 6 * 60);
        assertTrue("stars are after sunset: " + end, end > 18 * 60 && end < 20 * 60);
    }

    @Test public void tishaBavStartsAtSunsetOnItsEve() {
        LocalDate eve = LocalDate.of(2026, 7, 22);
        int start = minutes(MomentTimes.time(ShabbatLine.day(2026, 7, 22).get(0), eve, TLV, 18));
        assertTrue("sunset in July: " + start, start > 19 * 60 && start < 20 * 60 + 15);
    }
}
