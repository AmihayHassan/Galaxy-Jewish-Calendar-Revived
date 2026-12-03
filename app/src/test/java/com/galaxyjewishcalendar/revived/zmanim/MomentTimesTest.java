package com.galaxyjewishcalendar.revived.zmanim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.calendar.ShabbatLine;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import java.util.TimeZone;
import org.junit.Test;

public class MomentTimesTest {
    private static final GeoLocation TLV = new GeoLocation("Tel Aviv", 32.0853, 34.7818, 20, TimeZone.getTimeZone("Asia/Jerusalem"));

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
}
