package com.galaxyjewishcalendar.revived.zmanim;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.Test;

/** 2026-12-04 is a Friday, 12-05 Shabbat, 12-06 Sunday. */
public class ZmanReminderTimesTest {
    private static final ZoneId IL = ZoneId.of("Asia/Jerusalem");
    private static final GeoLocation JERUSALEM = new GeoLocation("Jerusalem", 31.7683, 35.2137, 780, IL);
    private static final GeoLocation TROMSO = new GeoLocation("Tromso", 69.65, 18.96, 0, java.time.ZoneId.of("Europe/Oslo"));

    private static long ms(int month, int day, int hour, int minute) { return LocalDateTime.of(2026, month, day, hour, minute).atZone(IL).toInstant().toEpochMilli(); }

    private static long zman(LocalDate d, String key) {
        for (ZmanimRows.Row r : ZmanimRows.of(d, JERUSALEM)) if (r.key.equals(key)) return r.millis;
        throw new AssertionError(key);
    }

    private static ZmanReminder tzeit5(int days, boolean shabbat) { return new ZmanReminder(1, "tzeit", true, 5, days, shabbat, true); }

    private static LocalDate dayOf(long t) { return java.time.Instant.ofEpochMilli(t).atZone(IL).toLocalDate(); }

    @Test public void aVisibleSunReminderUsesTheVisibleTimeAndFallsBackToTheMainRowAtSeaLevel() {
        LocalDate day = LocalDate.of(2026, 12, 6);
        ZmanReminder r = new ZmanReminder(1, "shkiaVisible", false, 10, ZmanReminder.EVERY_DAY, false, true);
        assertEquals(zman(day, "shkiaVisible") - 10 * 60000L, ZmanReminderTimes.at(r, day, JERUSALEM, 18));
        GeoLocation sea = new GeoLocation("Tel Aviv", 32.0853, 34.7818, 0, IL);
        long main = ZmanimRows.of(day, sea).stream().filter(x -> x.key.equals("shkia")).findFirst().get().millis;
        assertEquals("no separate visible row here: the main one is it", main - 10 * 60000L, ZmanReminderTimes.at(r, day, sea, 18));
        assertEquals("שקיעה · הנראית", com.galaxyjewishcalendar.revived.events.ZmanReminderText.zmanName("shkiaVisible"));
    }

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

    @Test public void aSundayToThursdayMidnightReminderGoesByTheZmansOwnDayNotTheDayItRings() {
        // summer time: chatzot halayla is about 00:45, on the next calendar day. 2026-06-04 is a Thursday.
        ZmanReminder r = new ZmanReminder(1, "chatzotNight", true, 0, ZmanReminder.WEEKDAYS, false, true);
        LocalDate thursday = LocalDate.of(2026, 6, 4), saturday = LocalDate.of(2026, 6, 6);
        assertEquals("it really rings after midnight", thursday.plusDays(1), dayOf(zman(thursday, "chatzotNight")));
        assertEquals("Thursday night rings (early on Friday)", zman(thursday, "chatzotNight"), ZmanReminderTimes.next(r, ms(6, 4, 20, 0), JERUSALEM, 18));
        assertEquals("Saturday night does not ring: the next is Sunday night", zman(saturday.plusDays(1), "chatzotNight"), ZmanReminderTimes.next(r, ms(6, 6, 20, 0), JERUSALEM, 18));
    }

    @Test public void aMondayReminderWaitsThreeWeeksWhenSukkotAndSheminiAtzeretBothFallOnMonday() {
        LocalDate sukkot = LocalDate.of(2029, 9, 24), atzeret = LocalDate.of(2029, 10, 1);
        assertEquals(java.time.DayOfWeek.MONDAY, sukkot.getDayOfWeek());
        assertTrue(com.galaxyjewishcalendar.revived.calendar.ShabbatLine.isRestDay(sukkot) && com.galaxyjewishcalendar.revived.calendar.ShabbatLine.isRestDay(atzeret));
        ZmanReminder mondays = new ZmanReminder(1, "netz", true, 0, 1 << 1, false, true);
        long now = LocalDateTime.of(2029, 9, 17, 12, 0).atZone(IL).toInstant().toEpochMilli(); // after that Monday's sunrise
        long at = ZmanReminderTimes.next(mondays, now, JERUSALEM, 18);
        assertEquals(LocalDate.of(2029, 10, 8), dayOf(at));
    }

    @Test public void aSaturdayOnlyReminderThatStaysSilentOnShabbatNeverRings() {
        ZmanReminder saturdays = new ZmanReminder(1, "netz", true, 0, 1 << 6, false, true);
        assertEquals(-1, ZmanReminderTimes.next(saturdays, ms(12, 6, 8, 0), JERUSALEM, 18));
    }

    private static final long FAR = Long.MAX_VALUE;

    private static java.util.List<LocalDate> dates(java.util.List<Long> millis) {
        java.util.List<LocalDate> out = new java.util.ArrayList<>();
        for (long m : millis) out.add(dayOf(m));
        return out;
    }

    @Test public void upcomingListsTheNextTenOfAWeeklyReminder() {
        ZmanReminder r = tzeit5(1 | 1 << 2 | 1 << 4, false); // Sunday, Tuesday, Thursday
        java.util.List<LocalDate> got = dates(ZmanReminderTimes.upcoming(r, ms(12, 6, 8, 0), 10, FAR, JERUSALEM, 18));
        assertEquals(java.util.Arrays.asList(6, 8, 10, 13, 15, 17, 20, 22, 24, 27), got.stream().map(LocalDate::getDayOfMonth).collect(java.util.stream.Collectors.toList()));
    }

    @Test public void upcomingSkipsAHolidayWeekday() {
        ZmanReminder mondays = new ZmanReminder(1, "netz", true, 0, 1 << 1, false, true);
        long now = LocalDateTime.of(2029, 9, 17, 12, 0).atZone(IL).toInstant().toEpochMilli();
        java.util.List<LocalDate> got = dates(ZmanReminderTimes.upcoming(mondays, now, 2, FAR, JERUSALEM, 18));
        assertEquals(java.util.Arrays.asList(LocalDate.of(2029, 10, 8), LocalDate.of(2029, 10, 15)), got); // not Sukkot (24 Sep) or Shemini Atzeret (1 Oct)
    }

    @Test public void showMoreContinuesFromTheLastOneShown() {
        ZmanReminder r = tzeit5(ZmanReminder.EVERY_DAY, false);
        long now = ms(12, 6, 8, 0);
        java.util.List<Long> first = ZmanReminderTimes.upcoming(r, now, 10, FAR, JERUSALEM, 18);
        java.util.List<Long> second = ZmanReminderTimes.upcoming(r, first.get(9), 10, FAR, JERUSALEM, 18);
        java.util.List<Long> all = ZmanReminderTimes.upcoming(r, now, 20, FAR, JERUSALEM, 18);
        java.util.List<Long> joined = new java.util.ArrayList<>(first);
        joined.addAll(second);
        assertEquals(all, joined);
    }

    @Test public void upcomingStopsAtTheLimitAndWhenNothingRingsWithoutThrowing() {
        ZmanReminder r = tzeit5(ZmanReminder.EVERY_DAY, false);
        long now = ms(12, 6, 8, 0);
        assertEquals("a week of evenings (Friday night is Shabbat), then the limit", 6, ZmanReminderTimes.upcoming(r, now, 100, now + 7 * 86400000L, JERUSALEM, 18).size());
        assertEquals("Saturday only and silent on Shabbat: no list", 0, ZmanReminderTimes.upcoming(new ZmanReminder(1, "netz", true, 0, 1 << 6, false, true), now, 10, FAR, JERUSALEM, 18).size());
    }

    @Test public void theHebrewDateTurnsAtSunset() {
        LocalDate d = LocalDate.of(2026, 12, 8);
        assertTrue("the evening belongs to the next Hebrew day", RestTimes.afterSunset(zman(d, "tzeit") + 5 * 60000L, d, JERUSALEM));
        assertTrue("the morning does not", !RestTimes.afterSunset(zman(d, "netz"), d, JERUSALEM));
    }

    @Test public void noDaysChosenMeansNoReminder() {
        assertEquals(-1, ZmanReminderTimes.next(tzeit5(0, false), ms(12, 6, 8, 0), JERUSALEM, 18));
    }

    @Test public void aTimeThatDoesNotExistThereIsSkippedWithoutLooping() {
        long mid = LocalDateTime.of(2026, 6, 21, 12, 0).atZone(ZoneId.of("Europe/Oslo")).toInstant().toEpochMilli();
        long at = ZmanReminderTimes.next(new ZmanReminder(1, "tzeit", true, 5, ZmanReminder.EVERY_DAY, true, true), mid, TROMSO, 18);
        assertTrue("no tzeit in the midnight sun: it is the first one after it ends, or none within the window", at == -1 || at - mid > 30 * 86400000L);
    }

    @Test public void aHolidayIsSilencedLikeShabbatFromSunsetOnItsEveUntilTheStars() {
        // Yom Kippur 2026 is Monday 21 September: Sunday evening after sunset is silent, and Monday's own tzeit (the end) rings
        long at = ZmanReminderTimes.next(tzeit5(ZmanReminder.EVERY_DAY, false), ms(9, 20, 8, 0), JERUSALEM, 18);
        assertEquals(zman(LocalDate.of(2026, 9, 21), "tzeit") + 5 * 60000L, at);
    }

    @Test public void theResultIsAlwaysInTheFuture() {
        for (int day = 1; day <= 28; day++) {
            long now = ms(12, day, 17, 30);
            long at = ZmanReminderTimes.next(tzeit5(ZmanReminder.EVERY_DAY, false), now, JERUSALEM, 18);
            assertTrue("day " + day, at > now && at - now < 3 * 86400000L);
        }
    }

    private static LocalDateTime local(long t) { return java.time.Instant.ofEpochMilli(t).atZone(IL).toLocalDateTime(); }

    private static java.util.List<LocalDate> omerRings(long id, boolean shabbat) {
        ZmanReminder r = new ZmanReminder(id, id == ZmanReminder.OMER_EVENING ? "tzeit" : "netz", true, id == ZmanReminder.OMER_EVENING ? 0 : 120, ZmanReminder.EVERY_DAY, shabbat, true);
        long from = LocalDate.of(2026, 12, 1).atStartOfDay(IL).toInstant().toEpochMilli();
        long until = LocalDate.of(2027, 7, 1).atStartOfDay(IL).toInstant().toEpochMilli();
        java.util.List<LocalDate> days = new java.util.ArrayList<>();
        for (long at : ZmanReminderTimes.upcoming(r, from, 60, until, JERUSALEM, 18)) days.add(local(at).toLocalDate());
        return days;
    }

    /** 2027: Pesach is Thursday 22 April (15 Nisan), Shavuot Friday 11 June; so the count runs from the evening of 22 April to that of 9 June. */
    @Test public void theOmerRemindersRingThroughTheCountAndOnlyThen() {
        java.util.List<LocalDate> evening = omerRings(ZmanReminder.OMER_EVENING, true);
        assertEquals("all 49 nights", 49, evening.size());
        assertEquals("the night that starts day 1", LocalDate.of(2027, 4, 22), evening.get(0));
        assertEquals("the night that starts day 49", LocalDate.of(2027, 6, 9), evening.get(48));
        java.util.List<LocalDate> morning = omerRings(ZmanReminder.OMER_MORNING, true);
        assertEquals(49, morning.size());
        assertEquals("the morning of day 1", LocalDate.of(2027, 4, 23), morning.get(0));
        assertEquals("the morning of day 49", LocalDate.of(2027, 6, 10), morning.get(48));
    }

    @Test public void theOmerReminderIsSilentOnShabbatByItsEveningAndRingsWhenShabbatEnds() {
        java.util.List<LocalDate> evening = omerRings(ZmanReminder.OMER_EVENING, false);
        assertTrue("Friday night is Shabbat", !evening.contains(LocalDate.of(2027, 4, 23)));
        assertTrue("Motzaei Shabbat rings", evening.contains(LocalDate.of(2027, 4, 24)));
        assertTrue("the night of the seventh day of Pesach", !evening.contains(LocalDate.of(2027, 4, 27)));
        assertTrue("Yom HaAtzmaut's night is a weekday", evening.contains(LocalDate.of(2027, 5, 11)));
        assertTrue("no Shabbat morning", !omerRings(ZmanReminder.OMER_MORNING, false).contains(LocalDate.of(2027, 4, 24)));
    }

    @Test public void afterShavuotTheOmerReminderWaitsForNextYear() {
        long after = LocalDate.of(2027, 6, 11).atStartOfDay(IL).toInstant().toEpochMilli();
        ZmanReminder r = ZmanReminder.omerDefault(ZmanReminder.OMER_EVENING).withOn(true);
        assertEquals("the evening of 15 Nisan 5788", LocalDate.of(2028, 4, 11), local(ZmanReminderTimes.next(r, after, JERUSALEM, 18)).toLocalDate());
    }
}
