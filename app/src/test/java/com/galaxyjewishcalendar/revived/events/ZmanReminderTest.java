package com.galaxyjewishcalendar.revived.events;

import com.galaxyjewishcalendar.revived.Prefs;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.place.PlaceProvider;
import com.galaxyjewishcalendar.revived.zmanim.ZmanReminderTimes;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowAlarmManager;

@RunWith(RobolectricTestRunner.class)
public class ZmanReminderTest {
    private final Context c = RuntimeEnvironment.getApplication();

    private ZmanReminder tzeit() { return new ZmanReminder(0, "tzeit", true, 5, ZmanReminder.EVERY_DAY, false, true); }

    @Test public void theListSurvivesSavingAndReading() {
        ZmanReminderStore s = new ZmanReminderStore(c);
        ZmanReminder a = s.save(tzeit()), b = s.save(new ZmanReminder(0, "shkia", false, 30, ZmanReminder.WEEKDAYS, true, false));
        assertTrue("ids are chosen by the store and differ", a.id > 0 && b.id > a.id);
        List<ZmanReminder> all = new ZmanReminderStore(c).all();
        assertEquals(2, all.size());
        assertEquals("shkia", all.get(1).key);
        assertEquals(30, all.get(1).minutes);
        assertEquals(ZmanReminder.WEEKDAYS, all.get(1).days);
        assertTrue(all.get(1).shabbat && !all.get(1).after && !all.get(1).on);
        s.save(a.withOn(false));
        assertTrue(!s.get(a.id).on);
        s.delete(a.id);
        assertNull(s.get(a.id));
        assertEquals(1, s.all().size());
    }

    /** Fires the evening Omer reminder at {@code utc} and returns its notification (the only one there is). */
    private android.app.Notification eveningOmer(String utc) {
        Today.use(java.time.Clock.fixed(java.time.Instant.parse(utc), java.time.ZoneId.of("Asia/Jerusalem")));
        ZmanReminderStore s = new ZmanReminderStore(c);
        if (s.get(ZmanReminder.OMER_EVENING) == null) s.save(ZmanReminder.omerDefault(ZmanReminder.OMER_EVENING).withOn(true));
        c.getSystemService(NotificationManager.class).cancelAll();
        new ReminderReceiver().onReceive(c, new Intent(c, ReminderReceiver.class).setAction(Reminders.ACTION_ZMAN).putExtra(Reminders.EXTRA_ID, ZmanReminder.OMER_EVENING));
        return shadowOf(c.getSystemService(NotificationManager.class)).getAllNotifications().get(0);
    }

    private long morningRing() {
        ZmanReminder m = new ZmanReminderStore(c).omer(ZmanReminder.OMER_MORNING);
        Prefs prefs = new Prefs(c);
        return ZmanReminderTimes.next(m, Today.millis(), new PlaceProvider(c, prefs).current(), prefs.candleMinutes());
    }

    private static java.time.LocalDate dayOf(long at) { return java.time.Instant.ofEpochMilli(at).atZone(java.time.ZoneId.of("Asia/Jerusalem")).toLocalDate(); }

    @Test public void alreadyCountedSilencesThatOneMorning() {
        try {
            assertEquals("marking works without a morning reminder too", "כבר ספרתי", eveningOmer("2027-05-03T17:00:00Z").actions[0].title.toString());
            ZmanReminderStore s = new ZmanReminderStore(c);
            s.save(ZmanReminder.omerDefault(ZmanReminder.OMER_MORNING).withOn(true));
            android.app.Notification n = eveningOmer("2027-05-03T17:00:00Z"); // Monday evening
            assertEquals("כבר ספרתי", n.actions[0].title.toString());
            Intent press = shadowOf(n.actions[0].actionIntent).getSavedIntent();
            assertEquals(java.time.LocalDate.of(2027, 5, 4), dayOf(morningRing()));
            Today.use(java.time.Clock.fixed(java.time.Instant.parse("2027-05-03T22:00:00Z"), java.time.ZoneId.of("Asia/Jerusalem"))); // pressed after midnight: still that morning
            new ReminderReceiver().onReceive(c, press);
            assertTrue("the switch stays on", s.get(ZmanReminder.OMER_MORNING).on);
            assertEquals("the next one is a day later", java.time.LocalDate.of(2027, 5, 5), dayOf(morningRing()));
            assertEquals("and the notification is gone", 0, shadowOf(c.getSystemService(NotificationManager.class)).size());
            assertEquals("Friday night: nothing to skip, still to mark", 1, eveningOmer("2027-05-07T17:00:00Z").actions.length);
        } finally {
            Today.use(null);
        }
    }

    @Test public void anUnreadableListIsDroppedNotACrash() {
        c.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("zmanReminders", "{not json").commit();
        assertTrue(new ZmanReminderStore(c).all().isEmpty());
    }

    @Test public void oneBrokenEntryIsSkippedAndTheRestKept() {
        ZmanReminderStore s = new ZmanReminderStore(c);
        s.save(tzeit());
        String good = c.getSharedPreferences("settings", Context.MODE_PRIVATE).getString("zmanReminders", "");
        String mixed = "[{\"id\":9}," + good.substring(1); // an entry with missing fields first
        c.getSharedPreferences("settings", Context.MODE_PRIVATE).edit().putString("zmanReminders", mixed).commit();
        assertEquals("the readable one survives", 1, s.all().size());
        assertEquals("the loss is reported once", 1, s.dropUnreadable());
        assertEquals("and the damaged entry is gone for good", 0, s.dropUnreadable());
        assertEquals(1, s.all().size());
    }

    @Test public void schedulingSetsOneAlarmInTheFutureAndOffCancelsIt() {
        ZmanReminder r = new ZmanReminderStore(c).save(tzeit());
        Reminders.scheduleZman(c, r);
        AlarmManager am = c.getSystemService(AlarmManager.class);
        ShadowAlarmManager.ScheduledAlarm alarm = shadowOf(am).getNextScheduledAlarm();
        assertNotNull(alarm);
        assertTrue(alarm.getTriggerAtMs() > System.currentTimeMillis());
        Reminders.scheduleZman(c, r.withOn(false));
        assertNull("switched off: no alarm", shadowOf(am).getNextScheduledAlarm());
    }

    @Test public void firingShowsTheNotificationAndSchedulesTheNextDay() {
        ZmanReminder r = new ZmanReminderStore(c).save(tzeit());
        new ReminderReceiver().onReceive(c, new Intent(c, ReminderReceiver.class).setAction(Reminders.ACTION_ZMAN).putExtra(Reminders.EXTRA_ID, r.id));
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        assertEquals(1, shadowOf(nm).size());
        assertEquals("צאת הכוכבים", shadowOf(shadowOf(nm).getAllNotifications().get(0)).getContentTitle().toString());
        assertNotNull("the next one is set", shadowOf(c.getSystemService(AlarmManager.class)).getNextScheduledAlarm());
    }

    @Test public void aNoteIsTheWholeNotificationMessage() {
        ZmanReminder r = new ZmanReminderStore(c).save(tzeit().withNote("לקחת תרופה"));
        new ReminderReceiver().onReceive(c, new Intent(c, ReminderReceiver.class).setAction(Reminders.ACTION_ZMAN).putExtra(Reminders.EXTRA_ID, r.id));
        android.app.Notification n = shadowOf(c.getSystemService(NotificationManager.class)).getAllNotifications().get(0);
        assertEquals("לקחת תרופה", shadowOf(n).getContentTitle().toString());
        assertNull("no timing text under it", shadowOf(n).getContentText());
    }

    @Test public void aOneTimeReminderFiresOnceThenRemovesItself() {
        ZmanReminderStore s = new ZmanReminderStore(c);
        ZmanReminder r = s.save(new ZmanReminder(0, "tzeit", true, 5, ZmanReminder.EVERY_DAY, false, true, true));
        assertTrue("saved as one-time", s.get(r.id).once);
        new ReminderReceiver().onReceive(c, new Intent(c, ReminderReceiver.class).setAction(Reminders.ACTION_ZMAN).putExtra(Reminders.EXTRA_ID, r.id));
        assertEquals(1, shadowOf(c.getSystemService(NotificationManager.class)).size());
        assertNull("it removes itself from the list", s.get(r.id));
        assertNull("and nothing is set for tomorrow", shadowOf(c.getSystemService(AlarmManager.class)).getNextScheduledAlarm());
    }

    @Test public void aDatedReminderWhoseDayWentByIsDroppedWhenAlarmsAreSetAgain() {
        ZmanReminderStore s = new ZmanReminderStore(c);
        ZmanReminder gone = s.save(new ZmanReminder(0, "tzeit", true, 5, ZmanReminder.EVERY_DAY, false, true, true, java.time.LocalDate.of(2020, 1, 1).toEpochDay()));
        ZmanReminder ahead = s.save(new ZmanReminder(0, "tzeit", true, 5, ZmanReminder.EVERY_DAY, false, true, true, Today.date().plusDays(3).toEpochDay()));
        Reminders.scheduleAllZman(c);
        assertNull("the phone was off on its day: it would sit in the list for ever", s.get(gone.id));
        assertNotNull(s.get(ahead.id));
        assertEquals("long gone: no late notification", 0, shadowOf(c.getSystemService(NotificationManager.class)).size());
    }

    @Test public void aDeletedOrSwitchedOffReminderStaysSilent() {
        ZmanReminderStore s = new ZmanReminderStore(c);
        ZmanReminder r = s.save(tzeit().withOn(false));
        new ReminderReceiver().onReceive(c, new Intent(c, ReminderReceiver.class).setAction(Reminders.ACTION_ZMAN).putExtra(Reminders.EXTRA_ID, r.id));
        s.delete(r.id);
        new ReminderReceiver().onReceive(c, new Intent(c, ReminderReceiver.class).setAction(Reminders.ACTION_ZMAN).putExtra(Reminders.EXTRA_ID, r.id));
        assertEquals(0, shadowOf(c.getSystemService(NotificationManager.class)).size());
    }

    @Test public void theWordsReadNaturally() {
        assertEquals("5 דקות אחרי צאת הכוכבים", ZmanReminderText.summary(tzeit()));
        assertEquals("שעה לפני שקיעה", ZmanReminderText.summary(new ZmanReminder(1, "shkia", false, 60, 0x7F, false, true)));
        assertEquals("סוף זמן שמע · גר״א", ZmanReminderText.zmanName("shmaGra"));
        assertEquals("ימים א–ה", ZmanReminderText.days(new ZmanReminder(1, "tzeit", true, 5, ZmanReminder.WEEKDAYS, false, true)));
        assertEquals("ימים ב, ד", ZmanReminderText.days(new ZmanReminder(1, "tzeit", true, 5, 0b0001010, false, true)));
    }

    /** A fixed hour never rings the night's count before the stars, nor the make-up outside daylight, wherever the phone goes. */
    @Test public void aFixedHourStaysInsideWhatTheCountAllows() {
        java.time.LocalDate day = java.time.LocalDate.of(2027, 6, 5);
        com.kosherjava.zmanim.util.GeoLocation PLACE = new com.kosherjava.zmanim.util.GeoLocation("", 31.7683, 35.2137, 0, java.time.ZoneId.of("Asia/Jerusalem"));
        ZmanReminder evening = ZmanReminder.omerDefault(ZmanReminder.OMER_EVENING), morning = ZmanReminder.omerDefault(ZmanReminder.OMER_MORNING);
        long stars = ZmanReminderTimes.at(evening, day, PLACE, 40);
        assertEquals("too early: at the stars", stars, ZmanReminderTimes.at(clock(evening, 18 * 60), day, PLACE, 40));
        long late = ZmanReminderTimes.at(clock(evening, 21 * 60 + 30), day, PLACE, 40);
        assertEquals("21:30", ZmanReminderText.whenParts(late, PLACE.getZoneId())[3]);
        for (int hour : new int[] {3, 9, 23}) assertTrue(hour + " o'clock", ZmanReminderTimes.byDaylight(ZmanReminderTimes.at(clock(morning, hour * 60), day, PLACE, 40), PLACE));

        int[] night = ZmanReminderTimes.clockWindow(ZmanReminder.OMER_EVENING, day, PLACE), noon = ZmanReminderTimes.clockWindow(ZmanReminder.OMER_MORNING, day, PLACE);
        assertTrue("after the stars " + night[0], night[0] > 19 * 60 + 30 && night[0] < 21 * 60 && night[1] == 23 * 60 + 59);
        assertTrue("in daylight " + noon[0] + " " + noon[1], noon[0] > 5 * 60 && noon[0] < 7 * 60 && noon[1] > 18 * 60 && noon[1] < 20 * 60);
        assertEquals("בשעה 21:30", ZmanReminderText.summary(clock(evening, 21 * 60 + 30)));
        // years ahead: an early Shavuot (2029) still respects the late one of 2035
        long late2035 = ZmanReminderTimes.at(evening, java.time.LocalDate.of(2035, 6, 12), PLACE, 40);
        String[] hm = ZmanReminderText.whenParts(late2035, PLACE.getZoneId())[3].split(":");
        int[] from2029 = ZmanReminderTimes.clockWindow(ZmanReminder.OMER_EVENING, java.time.LocalDate.of(2029, 1, 1), PLACE);
        assertTrue(from2029[0] + " " + hm[0] + ":" + hm[1], from2029[0] >= Integer.parseInt(hm[0]) * 60 + Integer.parseInt(hm[1]));
    }

    /** Far north the sun sets after midnight; a phone clock far from the place's sun leaves no hour at all. Neither may invert the hours. */
    @Test public void theHoursNeverComeOutBackwards() {
        java.time.LocalDate day = java.time.LocalDate.of(2027, 6, 5);
        com.kosherjava.zmanim.util.GeoLocation north = new com.kosherjava.zmanim.util.GeoLocation("", 64.84, -147.72, 0, java.time.ZoneId.of("America/Anchorage"));
        int[] morning = ZmanReminderTimes.clockWindow(ZmanReminder.OMER_MORNING, day, north);
        assertNotNull(morning);
        assertTrue(morning[0] + " " + morning[1], morning[0] < morning[1]);
        com.kosherjava.zmanim.util.GeoLocation elsewhere = new com.kosherjava.zmanim.util.GeoLocation("", 31.7683, 35.2137, 0, java.time.ZoneId.of("America/New_York"));
        assertNull(ZmanReminderTimes.clockWindow(ZmanReminder.OMER_MORNING, day, elsewhere));
    }

    private static ZmanReminder clock(ZmanReminder r, int minute) { return r.with(ZmanReminder.clockKey(minute), true, 0, r.days, r.shabbat, false, 0); }
}
