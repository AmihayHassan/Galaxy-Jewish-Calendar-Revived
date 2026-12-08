package com.galaxyjewishcalendar.revived.events;

import com.galaxyjewishcalendar.revived.Today;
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
        assertEquals("ימים א׳–ה׳", ZmanReminderText.days(new ZmanReminder(1, "tzeit", true, 5, ZmanReminder.WEEKDAYS, false, true)));
        assertEquals("ימים ב׳, ד׳", ZmanReminderText.days(new ZmanReminder(1, "tzeit", true, 5, 0b0001010, false, true)));
    }
}
