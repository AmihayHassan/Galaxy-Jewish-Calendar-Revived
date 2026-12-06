package com.galaxyjewishcalendar.revived.zmanim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.TimeZone;
import org.junit.Test;

/** 2026-12-04 is a Friday, 12-05 Shabbat, 12-06 Sunday. */
public class ZmanReminderTimesTest {
    private static final ZoneId IL = ZoneId.of("Asia/Jerusalem");
    private static final GeoLocation JERUSALEM = new GeoLocation("Jerusalem", 31.7683, 35.2137, 780, TimeZone.getTimeZone(IL));
    private static final GeoLocation TROMSO = new GeoLocation("Tromso", 69.65, 18.96, 0, TimeZone.getTimeZone("Europe/Oslo"));

    private static long ms(int month, int day, int hour, int minute) { return LocalDateTime.of(2026, month, day, hour, minute).atZone(IL).toInstant().toEpochMilli(); }

    private static long zman(LocalDate d, String key) {
        for (ZmanimRows.Row r : ZmanimRows.of(d, JERUSALEM)) if (r.key.equals(key)) return r.millis;
        throw new AssertionError(key);
    }

    private static ZmanReminder tzeit5(int days, boolean shabbat) { return new ZmanReminder(1, "tzeit", true, 5, days, shabbat, true); }

    private static LocalDate dayOf(long t) { return java.time.Instant.ofEpochMilli(t).atZone(IL).toLocalDate(); }

    @Test public void nextIsTodayWhenItIsStillAhead() {
        long at = ZmanReminderTimes.next(tzeit5(ZmanReminder.EVERY_DAY, false), ms(12, 6, 8, 0), JERUSALEM, 18);
        assertEquals(zman(LocalDate.of(2026, 12, 6), "tzeit") + 5 * 60000L, at);
    }

    @Test public void nextIsTomorrowOnceTodaysHasPassed() {
        long at = ZmanReminderTimes.next(tzeit5(ZmanReminder.EVERY_DAY, false), ms(12, 6, 23, 0), JERUSALEM, 18);
        assertEquals(zman(LocalDate.of(2026, 12, 7), "tzeit") + 5 * 60000L, at);
    }

    @Test public void aDatedOnceFiresOnThatDayEvenOnShabbatAndNotAfter() {
        LocalDate shabbat = LocalDate.of(2026, 12, 5);
        ZmanReminder r = new ZmanReminder(1, "tzeit", true, 5, ZmanReminder.EVERY_DAY, false, true, true, shabbat.toEpochDay());
        long at = zman(shabbat, "tzeit") + 5 * 60000L;
        assertEquals("the day the user chose, with no Shabbat filter", at, ZmanReminderTimes.next(r, ms(12, 1, 8, 0), JERUSALEM, 18));
        assertEquals("once it has passed there is nothing more", -1, ZmanReminderTimes.next(r, at + 1, JERUSALEM, 18));
    }

    @Test public void candleLightingExistsOnlyOnTheEveAndIsNotHeldBackByShabbat() {
        ZmanReminder candles = new ZmanReminder(1, "candles", false, 10, ZmanReminder.EVERY_DAY, false, true);
        long at = ZmanReminderTimes.next(candles, ms(12, 6, 8, 0), JERUSALEM, 18); // Sunday: the next eve is Friday the 11th
        LocalDate friday = LocalDate.of(2026, 12, 11);
        assertEquals(friday, dayOf(at));
        assertEquals(ZmanimRows.candles(friday, JERUSALEM, 18).millis - 10 * 60000L, at);
        assertEquals("no candle lighting on an ordinary day", null, ZmanimRows.candles(LocalDate.of(2026, 12, 9), JERUSALEM, 18));
    }

    @Test public void fridayTzeitIsSkippedBecauseItIsAlreadyShabbat() {
        long at = ZmanReminderTimes.next(tzeit5(ZmanReminder.EVERY_DAY, false), ms(12, 4, 12, 0), JERUSALEM, 18);
        assertEquals("the end of Shabbat is the next one", LocalDate.of(2026, 12, 5), dayOf(at));
        assertEquals(zman(LocalDate.of(2026, 12, 5), "tzeit") + 5 * 60000L, at);
    }

    @Test public void fridayTzeitFiresWhenShabbatIsAllowed() {
        long at = ZmanReminderTimes.next(tzeit5(ZmanReminder.EVERY_DAY, true), ms(12, 4, 12, 0), JERUSALEM, 18);
        assertEquals(zman(LocalDate.of(2026, 12, 4), "tzeit") + 5 * 60000L, at);
    }

    @Test public void aTimeBeforeSunsetOnFridayStillFires() {
        ZmanReminder r = new ZmanReminder(1, "shkia", false, 30, ZmanReminder.EVERY_DAY, false, true);
        long at = ZmanReminderTimes.next(r, ms(12, 4, 10, 0), JERUSALEM, 18);
        assertEquals(zman(LocalDate.of(2026, 12, 4), "shkia") - 30 * 60000L, at);
    }

    @Test public void shabbatDaytimeIsSkippedButTheEveningAfterItIsNot() {
        ZmanReminder noon = new ZmanReminder(1, "chatzot", true, 0, ZmanReminder.EVERY_DAY, false, true);
        assertEquals("Shabbat noon skipped", LocalDate.of(2026, 12, 6), dayOf(ZmanReminderTimes.next(noon, ms(12, 5, 6, 0), JERUSALEM, 18)));
        long motzei = ZmanReminderTimes.next(tzeit5(ZmanReminder.EVERY_DAY, false), ms(12, 5, 6, 0), JERUSALEM, 18);
        assertEquals(zman(LocalDate.of(2026, 12, 5), "tzeit") + 5 * 60000L, motzei);
    }

    @Test public void weekdaysOnlySkipsTheWeekend() {
        long at = ZmanReminderTimes.next(tzeit5(ZmanReminder.WEEKDAYS, false), ms(12, 3, 22, 0), JERUSALEM, 18); // Thursday night, after its reminder
        assertEquals(LocalDate.of(2026, 12, 6), dayOf(at));
    }

    @Test public void noDaysChosenMeansNoReminder() {
        assertEquals(-1, ZmanReminderTimes.next(tzeit5(0, false), ms(12, 6, 8, 0), JERUSALEM, 18));
    }

    @Test public void aTimeThatDoesNotExistThereIsSkippedWithoutLooping() {
        long mid = LocalDateTime.of(2026, 6, 21, 12, 0).atZone(ZoneId.of("Europe/Oslo")).toInstant().toEpochMilli();
        assertEquals(-1, ZmanReminderTimes.next(new ZmanReminder(1, "tzeit", true, 5, ZmanReminder.EVERY_DAY, true, true), mid, TROMSO, 18));
    }

    @Test public void theResultIsAlwaysInTheFuture() {
        for (int day = 1; day <= 28; day++) {
            long now = ms(12, day, 17, 30);
            long at = ZmanReminderTimes.next(tzeit5(ZmanReminder.EVERY_DAY, false), now, JERUSALEM, 18);
            assertTrue("day " + day, at > now && at - now < 3 * 86400000L);
        }
    }
}
