package com.galaxyjewishcalendar.revived.events;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.galaxyjewishcalendar.revived.events.Event.Repeat;
import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import org.junit.Test;

public class EventTest {
    private static Event ev(LocalDate start, LocalDate end, Repeat r) {
        return new Event(1, "x", start, 9 * 60, end, 10 * 60, r, 1);
    }

    @Test public void onceSpansDays() {
        Event e = ev(LocalDate.of(2026, 5, 10), LocalDate.of(2026, 5, 12), Repeat.ONCE);
        assertFalse(e.occursOn(LocalDate.of(2026, 5, 9)));
        assertTrue(e.occursOn(LocalDate.of(2026, 5, 11)));
        assertFalse(e.occursOn(LocalDate.of(2026, 5, 13)));
    }

    @Test public void repeatsNeverBeforeStart() {
        for (Repeat r : Repeat.values()) {
            Event e = ev(LocalDate.of(2026, 5, 10), LocalDate.of(2026, 5, 10), r);
            assertFalse(r.name(), e.occursOn(LocalDate.of(2026, 5, 9)));
            assertTrue(r.name(), e.occursOn(LocalDate.of(2026, 5, 10)));
        }
    }

    @Test public void weeklyAndGregorianMonthlySkipShortMonths() {
        Event w = ev(LocalDate.of(2026, 5, 10), LocalDate.of(2026, 5, 10), Repeat.WEEKLY);
        assertTrue(w.occursOn(LocalDate.of(2026, 5, 17)));
        assertFalse(w.occursOn(LocalDate.of(2026, 5, 18)));
        Event m = ev(LocalDate.of(2026, 1, 31), LocalDate.of(2026, 1, 31), Repeat.GREG_MONTHLY);
        assertFalse(m.occursOn(LocalDate.of(2026, 2, 28)));
        assertTrue(m.occursOn(LocalDate.of(2026, 3, 31)));
    }

    @Test public void aRepeatPassesTheStartsWhoseReminderIsSilent() {
        ZoneId z = ZoneId.of("UTC");
        java.util.function.LongPredicate fridays = at -> java.time.Instant.ofEpochMilli(at).atZone(z).getDayOfWeek() == java.time.DayOfWeek.FRIDAY;
        Event d = ev(LocalDate.of(2026, 5, 10), LocalDate.of(2026, 5, 10), Repeat.DAILY);
        d.reminder = 3; // 15 minutes before 09:00
        long thursdayNight = LocalDateTime.of(2026, 5, 14, 20, 0).atZone(z).toInstant().toEpochMilli();
        long saturday = LocalDateTime.of(2026, 5, 16, 8, 45).atZone(z).toInstant().toEpochMilli(), friday = LocalDateTime.of(2026, 5, 15, 8, 45).atZone(z).toInstant().toEpochMilli();
        assertEquals("Friday is silent", saturday, d.nextReminderMillis(thursdayNight, z, fridays));
        d.shabbat = true;
        assertEquals("unless it is set to ring on Shabbat", friday, d.nextReminderMillis(thursdayNight, z, fridays));
        d.shabbat = false;
        d.repeat = Repeat.ONCE;
        d.start = d.end = LocalDate.of(2026, 5, 15);
        assertEquals("a day picked by hand always rings", friday, d.nextReminderMillis(thursdayNight, z, fridays));
        d.repeat = Repeat.DAILY;
        d.start = d.end = LocalDate.of(2026, 5, 10);
        d.reminder = 0;
        assertEquals("no reminder, nothing to silence: the next start is the next start", LocalDateTime.of(2026, 5, 15, 9, 0), d.nextRingingStartAfter(LocalDateTime.of(2026, 5, 14, 20, 0), z, fridays));
        d.reminder = 3;
        assertEquals("a reminder that is always silent ends the search", -1, d.nextReminderMillis(thursdayNight, z, at -> true));
    }

    @Test public void silentOnIsTrueOnlyForARepeatWithAReminderThatIsSilentThatDay() {
        ZoneId z = ZoneId.of("UTC");
        java.util.function.LongPredicate fridays = at -> java.time.Instant.ofEpochMilli(at).atZone(z).getDayOfWeek() == java.time.DayOfWeek.FRIDAY;
        Event d = ev(LocalDate.of(2026, 5, 10), LocalDate.of(2026, 5, 10), Repeat.DAILY);
        d.reminder = 3;
        assertTrue(d.silentOn(LocalDate.of(2026, 5, 15), z, fridays));
        assertFalse("a Thursday", d.silentOn(LocalDate.of(2026, 5, 14), z, fridays));
        d.shabbat = true;
        assertFalse("set to ring on Shabbat", d.silentOn(LocalDate.of(2026, 5, 15), z, fridays));
        d.shabbat = false;
        d.reminder = 0;
        assertFalse("no reminder, nothing is silenced", d.silentOn(LocalDate.of(2026, 5, 15), z, fridays));
        d.reminder = 3;
        d.repeat = Repeat.WEEKLY;
        d.start = d.end = LocalDate.of(2026, 5, 15);
        assertEquals("the alert is 15 minutes before 09:00", LocalDateTime.of(2026, 5, 15, 8, 45).atZone(z).toInstant().toEpochMilli(), d.alertMillis(LocalDate.of(2026, 5, 15), z));
    }

    @Test public void sundayToThursdaySkipsFridayAndSaturday() {
        Event e = ev(LocalDate.of(2026, 5, 10), LocalDate.of(2026, 5, 10), Repeat.DAYS); // a Sunday
        for (int day = 10; day <= 14; day++) assertTrue("" + day, e.occursOn(LocalDate.of(2026, 5, day)));
        assertFalse("Friday", e.occursOn(LocalDate.of(2026, 5, 15)));
        assertFalse("Saturday", e.occursOn(LocalDate.of(2026, 5, 16)));
        assertTrue("Sunday again", e.occursOn(LocalDate.of(2026, 5, 17)));
        assertEquals("the one after Thursday is Sunday", LocalDateTime.of(2026, 5, 17, 9, 0), e.nextStartAfter(LocalDateTime.of(2026, 5, 14, 9, 0)));
    }

    @Test public void chosenDaysTakePlaceOnThoseDaysOnly() {
        Event e = ev(LocalDate.of(2026, 5, 11), LocalDate.of(2026, 5, 11), Repeat.DAYS); // a Monday
        e.days = 1 << 1 | 1 << 3; // Monday and Wednesday
        assertTrue(e.occursOn(LocalDate.of(2026, 5, 11)));
        assertFalse("Tuesday", e.occursOn(LocalDate.of(2026, 5, 12)));
        assertTrue(e.occursOn(LocalDate.of(2026, 5, 13)));
        assertFalse("Sunday", e.occursOn(LocalDate.of(2026, 5, 17)));
        assertEquals("the one after Wednesday is next Monday", LocalDateTime.of(2026, 5, 18, 9, 0), e.nextStartAfter(LocalDateTime.of(2026, 5, 13, 9, 0)));
        assertEquals("a copy keeps the days", e.days, e.copy().days);
    }

    @Test public void aStartOnAnUnchosenDayMovesToTheNextChosenOne() {
        Event e = ev(LocalDate.of(2026, 5, 15), LocalDate.of(2026, 5, 16), Repeat.DAYS); // Friday to Saturday, Sunday to Thursday chosen
        e.alignStart();
        assertEquals(LocalDate.of(2026, 5, 17), e.start);
        assertEquals("the end moves with it", LocalDate.of(2026, 5, 18), e.end);
    }

    @Test public void hebrewYearlyIsSameHebrewDate() {
        // 1 Tishrei 5787 (12 Sep 2026) -> 1 Tishrei 5788 (2 Oct 2027)
        Event e = ev(LocalDate.of(2026, 9, 12), LocalDate.of(2026, 9, 12), Repeat.HEB_YEARLY);
        assertTrue(e.occursOn(LocalDate.of(2027, 10, 2)));
        assertFalse(e.occursOn(LocalDate.of(2027, 9, 12)));
    }

    @Test public void hebrewMonthlyHitsEveryHebrewMonth() {
        Event e = ev(LocalDate.of(2026, 9, 12), LocalDate.of(2026, 9, 12), Repeat.HEB_MONTHLY); // 1 Tishrei
        assertTrue(e.occursOn(LocalDate.of(2026, 10, 12))); // 1 Cheshvan 5787
    }

    @Test public void nextStartAfterAndReminder() {
        ZoneId z = ZoneId.of("UTC");
        Event d = ev(LocalDate.of(2026, 5, 10), LocalDate.of(2026, 5, 10), Repeat.DAILY); // 09:00 daily
        assertEquals(LocalDateTime.of(2026, 5, 11, 9, 0), d.nextStartAfter(LocalDateTime.of(2026, 5, 10, 9, 0)));
        assertEquals(LocalDateTime.of(2026, 5, 10, 9, 0), d.nextStartAfter(LocalDateTime.of(2026, 5, 10, 8, 59)));
        d.reminder = 3; // 15 minutes before
        long after = LocalDateTime.of(2026, 5, 10, 8, 50).atZone(z).toInstant().toEpochMilli();
        assertEquals(LocalDateTime.of(2026, 5, 11, 8, 45).atZone(z).toInstant().toEpochMilli(), d.nextReminderMillis(after, z, at -> false));
        d.reminder = 0;
        assertEquals(-1, d.nextReminderMillis(after, z, at -> false));
        Event once = ev(LocalDate.of(2026, 5, 1), LocalDate.of(2026, 5, 1), Repeat.ONCE);
        assertNull(once.nextStartAfter(LocalDateTime.of(2026, 5, 10, 0, 0)));
    }

    @Test public void adarIIEventsFallInAdarInAPlainYear() {
        Event purim = ev(LocalDate.of(2024, 3, 24), LocalDate.of(2024, 3, 24), Repeat.HEB_YEARLY); // 14 Adar II 5784 (a leap year)
        assertTrue("14 Adar 5785", purim.occursOn(LocalDate.of(2025, 3, 14)));
        assertTrue("14 Adar 5786", purim.occursOn(LocalDate.of(2026, 3, 3)));
        assertTrue("14 Adar II 5787 (leap again)", purim.occursOn(LocalDate.of(2027, 3, 23)));
        assertFalse("not 14 Adar I 5787", purim.occursOn(LocalDate.of(2027, 2, 22)));
    }

    @Test public void day30IsHeldOnTheLastDayOfAShortMonth() {
        JewishDate j = new JewishDate();
        int longYear = 5784;
        for (; longYear < 5800; longYear++) { j.setJewishDate(longYear, JewishDate.KISLEV, 1); if (j.getDaysInJewishMonth() == 30) break; }
        j.setJewishDate(longYear, JewishDate.KISLEV, 30);
        LocalDate start = j.getLocalDate();
        int shortYear = longYear + 1;
        for (; shortYear < 5820; shortYear++) { j.setJewishDate(shortYear, JewishDate.KISLEV, 1); if (j.getDaysInJewishMonth() == 29) break; }
        j.setJewishDate(shortYear, JewishDate.KISLEV, 29);
        assertTrue("yearly: day 29 of a short Kislev", ev(start, start, Repeat.HEB_YEARLY).occursOn(j.getLocalDate()));
        assertTrue("monthly: the same", ev(start, start, Repeat.HEB_MONTHLY).occursOn(j.getLocalDate()));
        assertFalse("and not the day before", ev(start, start, Repeat.HEB_YEARLY).occursOn(j.getLocalDate().minusDays(1)));
    }
}
