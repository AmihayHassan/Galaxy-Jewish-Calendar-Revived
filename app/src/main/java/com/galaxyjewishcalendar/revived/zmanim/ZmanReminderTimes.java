package com.galaxyjewishcalendar.revived.zmanim;

import com.galaxyjewishcalendar.revived.calendar.Omer;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

/**
 * When a time-of-day reminder fires next. Only the next moment is ever worked out: the search stops at the first allowed day (at most
 * three months ahead: one weekday can wait 21 days when a holiday falls on it twice), and the alarm that fires schedules the one after it.
 */
public final class ZmanReminderTimes {
    private ZmanReminderTimes() {}

    private static final int SEARCH_DAYS = 90;
    /** An Omer reminder waits from Shavuot to the next Pesach (a leap year is up to 385 days). */
    private static final int OMER_SEARCH_DAYS = 400;

    /** Millis of the next firing after {@code now}, or -1 when there is none soon (every day filtered out, or the time does not exist there). */
    public static long next(ZmanReminder r, long now, GeoLocation where, int candleMinutes) {
        if (r.dated()) { long at = at(r, LocalDate.ofEpochDay(r.date), where, candleMinutes); return at > now ? at : -1; } // the user picked this day: no weekday or Shabbat filter
        ZoneId zone = where.getZoneId();
        LocalDate first = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().minusDays(1); // a time just after midnight can belong to the evening before
        for (int i = 0; i <= (r.omer() ? OMER_SEARCH_DAYS : SEARCH_DAYS); i++) {
            // the count's own days only, checked before any time is worked out; an evening belongs to the Hebrew day that begins in it
            if (r.omer() && Omer.day(first.plusDays(r.id == ZmanReminder.OMER_EVENING ? i + 1 : i)) == 0) continue;
            if (r.omer() && first.plusDays(i).toEpochDay() == r.date) continue; // already counted: no reminder to make it up
            long at = at(r, first.plusDays(i), where, candleMinutes);
            if (at <= now) continue;
            if (r.key.equals(ZmanimRows.CANDLES)) return at; // the calendar decides which evenings: no weekday or Shabbat filter
            // the weekday is the zman's own day, as the times screen lists it (chatzot halayla rings after midnight); Monday = 1 … Sunday = 7, so % 7 gives Sunday = 0
            if (!r.hasDay(first.plusDays(i).getDayOfWeek().getValue() % 7)) continue;
            if (!r.shabbat && RestTimes.inShabbat(at, where)) continue;
            return at;
        }
        return -1;
    }

    /**
     * The next {@code n} firings after {@code after}, each found from the one before it (so asking again from the last one continues the
     * list). Fewer come back when there are no more, or the next one is later than {@code until}.
     */
    public static java.util.List<Long> upcoming(ZmanReminder r, long after, int n, long until, GeoLocation where, int candleMinutes) {
        java.util.List<Long> out = new java.util.ArrayList<>();
        for (long from = after; out.size() < n; ) {
            long at = next(r, from, where, candleMinutes);
            if (at < 0 || at > until) break;
            out.add(at);
            from = at;
        }
        return out;
    }

    /** Whether this moment is between sunrise and sunset of its own day: when a missed count can still be made up. */
    public static boolean byDaylight(long at, GeoLocation where) {
        long netz = -1, shkia = -1;
        for (ZmanimRows.Row row : ZmanimRows.of(Instant.ofEpochMilli(at).atZone(where.getZoneId()).toLocalDate(), where)) {
            if (row.key.equals("netz")) netz = row.millis;
            if (row.key.equals("shkia")) shkia = row.millis;
        }
        return netz >= 0 && at >= netz && at < shkia;
    }

    /** Whether the reminder is on and its next ring after {@code now} is on {@code day}: there is still something to silence. */
    public static boolean ringsOn(ZmanReminder r, LocalDate day, long now, GeoLocation where, int candleMinutes) {
        long at = r.on ? next(r, now, where, candleMinutes) : -1;
        return at >= 0 && Instant.ofEpochMilli(at).atZone(where.getZoneId()).toLocalDate().equals(day);
    }

    /**
     * Where a fixed hour may lie on {@code day}: the night's count not before the stars are out, the make-up between sunrise and sunset.
     * {first, last} in millis, or null when the sun never gets there.
     */
    private static long[] span(long id, LocalDate day, GeoLocation where) {
        boolean evening = id == ZmanReminder.OMER_EVENING;
        long end = day.plusDays(1).atStartOfDay(where.getZoneId()).toInstant().toEpochMilli() - 60000; // a fixed hour stays on its own date
        long from = -1, to = evening ? end : -1;
        for (ZmanimRows.Row row : ZmanimRows.of(day, where)) {
            if (row.key.equals(evening ? "tzeit" : "netz")) from = row.millis;
            if (!evening && row.key.equals("shkia") && row.millis >= 0) to = Math.min(end, row.millis - 60000); // far north the sun sets after midnight
        }
        return from < 0 || to < 0 ? null : new long[] {from, to};
    }

    /** Shavuot falls latest about once in a few years: a fixed hour is checked against the counts of this many years ahead. */
    private static final int WINDOW_YEARS = 10;

    /**
     * The hours (minutes of the day) that keep the rule on every day of every count of the coming years: {first, last}; null when no hour
     * does (the phone's clock far from the saved place's sun).
     */
    public static int[] clockWindow(long id, LocalDate from, GeoLocation where) {
        int first = 0, last = 24 * 60 - 1;
        for (LocalDate d : countDays(id, from, where)) {
            long[] span = span(id, d, where);
            if (span == null) continue;
            first = Math.max(first, minuteOfDay(span[0] + 59999, where)); // the first whole minute inside
            last = Math.min(last, minuteOfDay(span[1], where));
        }
        return first <= last ? new int[] {first, last} : null;
    }

    /**
     * How many minutes before / after its time of day the make-up may ring and stay in daylight on every day of those counts:
     * {before, after}, each at most {@link ZmanReminder#MAX_MINUTES}.
     */
    public static int[] offsetRoom(ZmanReminder r, LocalDate from, GeoLocation where, int candleMinutes) {
        ZmanReminder plain = r.with(r.key, true, 0, r.days, r.shabbat, r.once, r.date);
        long before = ZmanReminder.MAX_MINUTES, after = ZmanReminder.MAX_MINUTES;
        for (LocalDate d : countDays(r.id, from, where)) {
            long[] span = span(r.id, d, where);
            long at = at(plain, d, where, candleMinutes);
            if (span == null || at < 0) continue;
            before = Math.min(before, (at - span[0]) / 60000);
            after = Math.min(after, (span[1] - at) / 60000);
        }
        return new int[] {(int) Math.max(0, before), (int) Math.max(0, after)};
    }

    /** The days of the counts of the coming years, as far as the sun tells them apart: it repeats yearly, so each date (and clock shift) once. */
    private static java.util.List<LocalDate> countDays(long id, LocalDate from, GeoLocation where) {
        java.util.List<LocalDate> days = new java.util.ArrayList<>();
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (LocalDate d = from, end = from.plusYears(WINDOW_YEARS); d.isBefore(end); d = d.plusDays(1)) {
            if (Omer.day(id == ZmanReminder.OMER_EVENING ? d.plusDays(1) : d) == 0) continue;
            if (seen.add(java.time.MonthDay.from(d) + " " + where.getZoneId().getRules().getOffset(d.atTime(12, 0)))) days.add(d);
        }
        return days;
    }

    private static int minuteOfDay(long at, GeoLocation where) {
        java.time.ZonedDateTime t = Instant.ofEpochMilli(at).atZone(where.getZoneId());
        return t.getHour() * 60 + t.getMinute();
    }

    /** The moment the time (plus offset) has on this date, or -1 when the sun never gets there. */
    public static long at(ZmanReminder r, LocalDate day, GeoLocation where, int candleMinutes) {
        if (r.key.equals(ZmanimRows.CANDLES)) { // exists only on the day before Shabbat or a holiday
            ZmanimRows.Row candles = ZmanimRows.candles(day, where, candleMinutes);
            return candles == null || candles.millis < 0 ? -1 : candles.millis + r.offsetMillis();
        }
        int clock = ZmanReminder.clock(r.key);
        if (clock >= 0) { // the form refuses an hour outside the span; this keeps it there when the phone moves
            long[] span = span(r.id, day, where);
            if (span == null) return -1;
            long chosen = day.atTime(clock / 60, clock % 60).atZone(where.getZoneId()).toInstant().toEpochMilli();
            return Math.max(span[0], Math.min(span[1], chosen));
        }
        ZmanimRows.Row same = null; // a "visible" row in the same minute as its main row is not listed that day: the main row is it
        for (ZmanimRows.Row row : ZmanimRows.of(day, where)) {
            if (row.key.equals(r.key)) return row.millis < 0 ? -1 : row.millis + r.offsetMillis();
            if (r.key.equals(row.key + ZmanimRows.VISIBLE)) same = row;
        }
        return same == null || same.millis < 0 ? -1 : same.millis + r.offsetMillis();
    }
}
