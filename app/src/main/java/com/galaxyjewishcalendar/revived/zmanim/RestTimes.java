package com.galaxyjewishcalendar.revived.zmanim;

import com.galaxyjewishcalendar.revived.calendar.ShabbatLine;
import com.galaxyjewishcalendar.revived.place.PlaceProvider;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;

/** When Shabbat and yom tov are in force at a place: the one rule every silenced alert (times of day, repeating events) goes by. */
public final class RestTimes {
    private RestTimes() {}

    private static final long HOUR = 3600000L;

    /** From sunset on the eve until the stars come out when it ends, for Shabbat and yom tov alike (two days in a row are one stretch). */
    public static boolean inShabbat(long at, GeoLocation where) {
        LocalDate day = Instant.ofEpochMilli(at).atZone(where.getZoneId()).toLocalDate();
        if (!ShabbatLine.isRestDay(day)) return ShabbatLine.isRestDay(day.plusDays(1)) && at >= moment(day, "shkia", where, 0);
        if (ShabbatLine.isRestDay(day.plusDays(1))) return true;
        return at < moment(day, "tzeit", where, 40 * 60000L); // the last day of the stretch ends at tzeit (40 min after sunset if the library has none)
    }

    /** {@link #inShabbat} at one place, as the test a silenced alert is judged by. */
    public static java.util.function.LongPredicate in(GeoLocation where) { return at -> inShabbat(at, where); }

    /** "שבת" or "חג": which of the two the moment is in (ask only about a moment {@link #inShabbat} says is in one). */
    public static String name(long at, GeoLocation where) {
        LocalDate day = Instant.ofEpochMilli(at).atZone(where.getZoneId()).toLocalDate();
        return (ShabbatLine.isRestDay(day) ? day : day.plusDays(1)).getDayOfWeek() == java.time.DayOfWeek.SATURDAY ? "שבת" : "חג";
    }

    /** Whether {@code at} on the civil {@code day} is after sunset there: the Hebrew date has already turned to the next one. */
    public static boolean afterSunset(long at, LocalDate day, GeoLocation where) { return at >= moment(day, "shkia", where, 0); }

    /**
     * The civil day whose Hebrew date it is at {@code now}: the Hebrew date turns when the stars come out, the Gregorian one at midnight, so between
     * the two this is the next day. {@code civil} is the day {@code now} is in.
     */
    public static LocalDate hebrewDay(long now, LocalDate civil, GeoLocation where) {
        return now >= nightfall(civil, where) ? civil.plusDays(1) : civil;
    }

    /** When the stars come out on {@code civil} (40 minutes after sunset if the library has no time; never, where the sun does not set). */
    public static long nightfall(LocalDate civil, GeoLocation where) { return moment(civil, "tzeit", where, 40 * 60000L); }

    private static long moment(LocalDate day, String key, GeoLocation where, long fallbackAfterSunset) {
        long sunset = -1;
        for (ZmanimRows.Row row : ZmanimRows.of(day, where)) {
            if (row.key.equals(key) && row.millis >= 0) return onThisClock(row.millis, where);
            if (row.key.equals("shkia")) sunset = row.millis;
        }
        return sunset < 0 ? Long.MAX_VALUE : onThisClock(sunset, where) + fallbackAfterSunset;
    }

    /**
     * A sun time of {@code where} as the phone's clock should read it. It is moved only when the phone is plainly somewhere else: the place is the
     * Jerusalem default and the clock is not Israel's, or its longitude is more than 4 hours from the clock (no fix since a flight). The time of
     * day at the place is then taken as the time of day here: rough, but Shabbat stays on Shabbat. The times of day shown are not moved.
     */
    private static long onThisClock(long at, GeoLocation where) {
        ZoneId zone = where.getZoneId();
        long sun = Math.round(where.getLongitude() * 240_000), clock = zone.getRules().getOffset(Instant.ofEpochMilli(at)).getTotalSeconds() * 1000L;
        long apart = Math.floorMod(sun - clock + 12 * HOUR, 24 * HOUR) - 12 * HOUR;
        boolean stranger = PlaceProvider.DEFAULT_NAME.equals(where.getLocationName()) && !zone.getRules().equals(ZoneId.of("Asia/Jerusalem").getRules());
        if (!stranger && Math.abs(apart) <= 4 * HOUR) return at;
        return LocalDateTime.ofInstant(Instant.ofEpochMilli(at + sun), ZoneOffset.UTC).atZone(zone).toInstant().toEpochMilli();
    }
}
