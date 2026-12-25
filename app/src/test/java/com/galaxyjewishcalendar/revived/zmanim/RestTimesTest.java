package com.galaxyjewishcalendar.revived.zmanim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.Test;

/** The one Shabbat rule, taken from a place and a moment. 2026-12-04 is a Friday, 12-05 Shabbat; 2026-06-26 a Friday in summer. */
public class RestTimesTest {
    private static final ZoneId IL = ZoneId.of("Asia/Jerusalem");
    private static final GeoLocation JERUSALEM = new GeoLocation("Jerusalem", 31.7683, 35.2137, 780, IL);

    private static long ms(LocalDateTime t) { return t.atZone(IL).toInstant().toEpochMilli(); }

    private static long zman(LocalDate d, String key) {
        for (ZmanimRows.Row r : ZmanimRows.of(d, JERUSALEM)) if (r.key.equals(key)) return r.millis;
        throw new AssertionError(key);
    }

    @Test public void sixInTheEveningIsShabbatInWinterAndNotInSummer() {
        assertTrue("winter Friday 18:00 is after sunset", RestTimes.inShabbat(ms(LocalDateTime.of(2026, 12, 4, 18, 0)), JERUSALEM));
        assertFalse("summer Friday 18:00 is before it", RestTimes.inShabbat(ms(LocalDateTime.of(2026, 6, 26, 18, 0)), JERUSALEM));
    }

    /** The default place with a phone abroad, or a place saved before a flight: the sun times are read on the phone's own clock. */
    @Test public void aPhoneFarFromThePlaceKeepsShabbatOnShabbat() {
        String byDefault = com.galaxyjewishcalendar.revived.place.PlaceProvider.DEFAULT_NAME;
        for (String[] c : new String[][] {{byDefault, "America/New_York"}, {"saved before the flight", "America/New_York"}, {byDefault, "Europe/London"},
                {byDefault, "Australia/Sydney"}, {byDefault, "Pacific/Honolulu"}, {byDefault, "Pacific/Kiritimati"}}) {
            ZoneId z = ZoneId.of(c[1]);
            GeoLocation g = new GeoLocation(c[0], 31.7683, 35.2137, 780, z);
            java.util.function.BiFunction<Integer, Integer, Long> at = (day, hour) -> LocalDateTime.of(2027, 1, day, hour, 0).atZone(z).toInstant().toEpochMilli();
            String where = c[0] + " / " + c[1];
            long stars = RestTimes.nightfall(LocalDate.of(2027, 1, 13), g);
            assertTrue(where + " nightfall in the evening of the same day", stars > at.apply(13, 16) && stars < at.apply(13, 20));
            assertFalse(where + " Friday noon", RestTimes.inShabbat(at.apply(15, 12), g));
            assertTrue(where + " Friday night", RestTimes.inShabbat(at.apply(15, 20), g));
            assertTrue(where + " Shabbat noon", RestTimes.inShabbat(at.apply(16, 12), g));
            assertTrue(where + " Shabbat afternoon", RestTimes.inShabbat(at.apply(16, 16), g));
            assertFalse(where + " after Shabbat", RestTimes.inShabbat(at.apply(16, 20), g));
        }
    }

    @Test public void aPlaceThatFitsThePhonesClockIsNotMoved() {
        String byDefault = com.galaxyjewishcalendar.revived.place.PlaceProvider.DEFAULT_NAME;
        for (GeoLocation g : new GeoLocation[] {new GeoLocation(byDefault, 31.7683, 35.2137, 780, IL), new GeoLocation("Paris", 48.85, 2.35, 35, ZoneId.of("Europe/Paris")),
                new GeoLocation("Kashgar", 39.47, 75.99, 1270, ZoneId.of("Asia/Urumqi")), new GeoLocation("Madrid", 40.42, -3.7, 650, ZoneId.of("Europe/Madrid"))}) {
            for (LocalDate d : new LocalDate[] {LocalDate.of(2027, 1, 13), LocalDate.of(2027, 7, 14)}) {
                long tzeit = 0;
                for (ZmanimRows.Row r : ZmanimRows.of(d, g)) if (r.key.equals("tzeit")) tzeit = r.millis;
                assertEquals(g.getLocationName(), tzeit, RestTimes.nightfall(d, g));
            }
        }
    }

    @Test public void theHebrewDayTurnsWhenTheStarsComeOut() {
        LocalDate apr22 = LocalDate.of(2027, 4, 22), may11 = LocalDate.of(2027, 5, 11);
        assertEquals(apr22, RestTimes.hebrewDay(zman(apr22, "shkia") + 5 * 60000L, apr22, JERUSALEM)); // after sunset, no stars yet
        LocalDate first = RestTimes.hebrewDay(zman(apr22, "tzeit"), apr22, JERUSALEM);
        assertEquals("the evening of 22 April 2027 starts the count", 1, com.galaxyjewishcalendar.revived.calendar.Omer.day(first));
        assertEquals("the night of Independence Day", 20, com.galaxyjewishcalendar.revived.calendar.Omer.day(RestTimes.hebrewDay(zman(may11, "tzeit") + 60000L, may11, JERUSALEM)));
    }

    @Test public void itNamesShabbatAndYomTov() {
        assertEquals("שבת", RestTimes.name(ms(LocalDateTime.of(2026, 12, 4, 18, 0)), JERUSALEM)); // Friday evening
        assertEquals("שבת", RestTimes.name(ms(LocalDateTime.of(2026, 12, 5, 12, 0)), JERUSALEM));
        assertEquals("the evening before Yom Kippur (a Monday)", "חג", RestTimes.name(ms(LocalDateTime.of(2026, 9, 20, 20, 0)), JERUSALEM));
        assertEquals("חג", RestTimes.name(ms(LocalDateTime.of(2026, 9, 21, 12, 0)), JERUSALEM));
    }

    @Test public void itRunsFromSunsetOnTheEveUntilTheStarsComeOut() {
        LocalDate friday = LocalDate.of(2026, 12, 4), saturday = friday.plusDays(1);
        assertFalse(RestTimes.inShabbat(zman(friday, "shkia") - 5 * 60000L, JERUSALEM));
        assertTrue(RestTimes.inShabbat(zman(friday, "shkia") + 5 * 60000L, JERUSALEM));
        assertTrue("Saturday noon", RestTimes.inShabbat(ms(saturday.atTime(12, 0)), JERUSALEM));
        assertTrue(RestTimes.inShabbat(zman(saturday, "tzeit") - 5 * 60000L, JERUSALEM));
        assertFalse(RestTimes.inShabbat(zman(saturday, "tzeit") + 5 * 60000L, JERUSALEM));
        assertFalse("a Thursday", RestTimes.inShabbat(ms(LocalDateTime.of(2026, 12, 3, 20, 0)), JERUSALEM));
    }
}
