package com.galaxyjewishcalendar.revived.zmanim;

import com.galaxyjewishcalendar.revived.calendar.ShabbatLine;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * When a time-of-day reminder fires next. Only the next moment is ever worked out: the search stops at the first allowed day (at most
 * a fortnight ahead), and the alarm that fires schedules the one after it.
 */
public final class ZmanReminderTimes {
    private ZmanReminderTimes() {}

    private static final int SEARCH_DAYS = 15;

    /** Millis of the next firing after {@code now}, or -1 when there is none soon (every day filtered out, or the time does not exist there). */
    public static long next(ZmanReminder r, long now, GeoLocation where, int candleMinutes) {
        if (r.dated()) { long at = at(r, LocalDate.ofEpochDay(r.date), where, candleMinutes); return at > now ? at : -1; } // the user picked this day: no weekday or Shabbat filter
        ZoneId zone = where.getTimeZone().toZoneId();
        LocalDate first = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().minusDays(1); // a time just after midnight can belong to the evening before
        for (int i = 0; i <= SEARCH_DAYS; i++) {
            long at = at(r, first.plusDays(i), where, candleMinutes);
            if (at <= now) continue;
            LocalDate fireDay = Instant.ofEpochMilli(at).atZone(zone).toLocalDate();
            if (r.key.equals(ZmanimRows.CANDLES)) return at; // the calendar decides which evenings: no weekday or Shabbat filter
            if (!r.hasDay(fireDay.getDayOfWeek().getValue() % 7)) continue; // Monday = 1 … Sunday = 7, so % 7 gives Sunday = 0
            if (!r.shabbat && inShabbat(at, fireDay, where)) continue;
            return at;
        }
        return -1;
    }

    /** The moment the time (plus offset) has on this date, or -1 when the sun never gets there. */
    public static long at(ZmanReminder r, LocalDate day, GeoLocation where, int candleMinutes) {
        if (r.key.equals(ZmanimRows.CANDLES)) { // exists only on the day before Shabbat or a holiday
            ZmanimRows.Row candles = ZmanimRows.candles(day, where, candleMinutes);
            return candles == null || candles.millis < 0 ? -1 : candles.millis + r.offsetMillis();
        }
        for (ZmanimRows.Row row : ZmanimRows.of(day, where)) if (row.key.equals(r.key)) return row.millis < 0 ? -1 : row.millis + r.offsetMillis();
        return -1;
    }

    /** From sunset on the eve until the stars come out when it ends, for Shabbat and yom tov alike (two days in a row are one stretch). */
    static boolean inShabbat(long at, LocalDate day, GeoLocation where) {
        if (!ShabbatLine.isRestDay(day)) return ShabbatLine.isRestDay(day.plusDays(1)) && at >= moment(day, "shkia", where, 0);
        if (ShabbatLine.isRestDay(day.plusDays(1))) return true;
        return at < moment(day, "tzeit", where, 40 * 60000L); // the last day of the stretch ends at tzeit (40 min after sunset if the library has none)
    }

    private static long moment(LocalDate day, String key, GeoLocation where, long fallbackAfterSunset) {
        long sunset = -1;
        for (ZmanimRows.Row row : ZmanimRows.of(day, where)) {
            if (row.key.equals(key) && row.millis >= 0) return row.millis;
            if (row.key.equals("shkia")) sunset = row.millis;
        }
        return sunset < 0 ? Long.MAX_VALUE : sunset + fallbackAfterSunset;
    }
}
