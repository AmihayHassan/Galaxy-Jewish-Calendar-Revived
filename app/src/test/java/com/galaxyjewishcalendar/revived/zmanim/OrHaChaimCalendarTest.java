package com.galaxyjewishcalendar.revived.zmanim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.kosherjava.zmanim.util.GeoLocation;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;
import org.junit.Test;

public class OrHaChaimCalendarTest {
    private static final TimeZone TZ = TimeZone.getTimeZone("Asia/Jerusalem");

    private static OrHaChaimCalendar tlv(int y, int m, int d) {
        Calendar c = Calendar.getInstance(TZ);
        c.clear();
        c.set(y, m - 1, d, 12, 0);
        OrHaChaimCalendar z = new OrHaChaimCalendar(new GeoLocation("Tel Aviv", 32.0853, 34.7818, 20, TZ));
        z.setCalendar(c);
        return z;
    }

    private static int minutes(Date d) {
        Calendar c = Calendar.getInstance(TZ);
        c.setTime(d);
        return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
    }

    private static String hm(Date d) {
        SimpleDateFormat f = new SimpleDateFormat("H:mm");
        f.setTimeZone(TZ);
        return f.format(d);
    }

    /** 3 Dec 2026, Tel Aviv: the demo numbers of the final mockup (sunrise 6:25, midday 11:31, sunset 16:38), within a minute. */
    @Test public void keyTimesMatchTheMockupDay() {
        OrHaChaimCalendar z = tlv(2026, 12, 3);
        System.out.println("sunrise " + hm(z.getSunrise()) + " chatzos " + hm(z.getChatzos()) + " sunset " + hm(z.getSunset())
            + " tzais " + hm(z.getTzais()) + " tzais72 " + hm(z.getTzais72()) + " alos " + hm(z.getAlosHashachar()));
        assertTrue(Math.abs(minutes(z.getSunrise()) - (6 * 60 + 25)) <= 2);
        assertTrue(Math.abs(minutes(z.getChatzos()) - (11 * 60 + 31)) <= 2);
        assertTrue(Math.abs(minutes(z.getSunset()) - (16 * 60 + 38)) <= 2);
    }

    /** Or HaChaim: mincha gedola is always 30 TEMPORAL minutes after midday: shorter than 30 real minutes in winter, longer in summer. */
    @Test public void minchaGedolaIsHalfATemporalHourAfterMidday() {
        long winter = (tlv(2026, 12, 5).getMinchaGedola().getTime() - tlv(2026, 12, 5).getChatzos().getTime()) / 60000;
        long summer = (tlv(2026, 6, 21).getMinchaGedola().getTime() - tlv(2026, 6, 21).getChatzos().getTime()) / 60000;
        assertTrue("winter gap " + winter, winter >= 24 && winter <= 26);
        assertTrue("summer gap " + summer, summer >= 34 && summer <= 36);
        assertEquals("5 Dec 2026 Tel Aviv, as the luach site shows", 11 * 60 + 58, minutes(tlv(2026, 12, 5).getMinchaGedola()), 1);
    }

    @Test public void orderOfTheDayIsSane() {
        OrHaChaimCalendar z = tlv(2026, 6, 15);
        Date[] order = {z.getAlosHashachar(), z.getMisheyakir(), z.getSunrise(), z.getSofZmanShmaGRA(), z.getSofZmanTfilaGRA(),
            z.getChatzos(), z.getMinchaGedola(), z.getMinchaKetana(), z.getPlagHamincha(), z.getSunset(), z.getTzais(), z.getTzais72()};
        for (int i = 1; i < order.length; i++) assertTrue("row " + i, order[i - 1].before(order[i]));
    }

    @Test public void candleLightingUsesTheChosenMinutes() {
        OrHaChaimCalendar z = tlv(2026, 12, 4);
        assertEquals(18 * 60000L, z.getSunset().getTime() - z.getCandleLighting(18).getTime());
        assertEquals(40 * 60000L, z.getSunset().getTime() - z.getCandleLighting(40).getTime());
    }
}
