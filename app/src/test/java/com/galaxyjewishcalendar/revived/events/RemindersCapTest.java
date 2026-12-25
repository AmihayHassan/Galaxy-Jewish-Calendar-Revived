package com.galaxyjewishcalendar.revived.events;

import com.galaxyjewishcalendar.revived.Today;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import com.galaxyjewishcalendar.revived.events.Event.Repeat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowAlarmManager;

/** Android allows about 500 alarms per app and throws beyond that: the app arms only the soonest events and never crashes on the limit. */
@RunWith(RobolectricTestRunner.class)
public class RemindersCapTest {
    private final Context c = RuntimeEnvironment.getApplication();

    private void addEvents(int n) {
        EventStore store = new EventStore(c);
        List<Event> list = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            LocalDate day = Today.date().plusDays(10 + i);
            list.add(new Event(0, "e" + i, day, 9 * 60, day, 10 * 60, Repeat.ONCE, 1));
        }
        store.insertAll(list);
        store.close();
    }

    @Test public void onlyTheSoonestFourHundredAreArmedAndARefillIsSet() {
        addEvents(450);
        assertTrue(Reminders.scheduleAll(c));
        int armed = shadowOf(c.getSystemService(AlarmManager.class)).getScheduledAlarms().size();
        assertEquals("400 events + the weekly refill", Reminders.MAX_ARMED + 1, armed);
    }

    @Test public void theRefillComesBeforeTheFirstWaitingEvent() {
        addEvents(450);
        Reminders.scheduleAll(c);
        long refill = -1, firstWaiting = -1;
        long[] at = new long[450];
        for (ShadowAlarmManager.ScheduledAlarm a : shadowOf(c.getSystemService(AlarmManager.class)).getScheduledAlarms()) {
            if (Reminders.ACTION_REFILL.equals(shadowOf(a.operation).getSavedIntent().getAction())) refill = a.getTriggerAtMs();
        }
        EventStore store = new EventStore(c);
        List<Event> all = store.all();
        store.close();
        for (Event e : all) at[Integer.parseInt(e.title.substring(1))] = e.nextReminderMillis(System.currentTimeMillis(), java.time.ZoneId.systemDefault(), moment -> false);
        firstWaiting = at[Reminders.MAX_ARMED];
        assertTrue("a refill is set", refill > 0);
        assertTrue("and it comes before the 401st event is due", refill < firstWaiting);
    }

    @Test public void fewEventsAreAllArmed() {
        addEvents(5);
        Reminders.scheduleAll(c);
        assertEquals(5 + 1, shadowOf(c.getSystemService(AlarmManager.class)).getScheduledAlarms().size());
    }

    /** An alarm manager that refuses as Android does at the limit. */
    @Implements(AlarmManager.class)
    public static class RefusingAlarms extends ShadowAlarmManager {
        @Implementation protected void setExactAndAllowWhileIdle(int type, long triggerAtMillis, PendingIntent operation) { throw limit(); }

        @Implementation protected void setAndAllowWhileIdle(int type, long triggerAtMillis, PendingIntent operation) { throw limit(); }

        private static IllegalStateException limit() { return new IllegalStateException("Maximum limit of concurrent alarms 500 reached."); }
    }

    @Config(shadows = RefusingAlarms.class)
    @Test public void aRefusedAlarmIsReportedNotThrown() {
        addEvents(3);
        assertFalse("scheduleAll says some were not set", Reminders.scheduleAll(c));
        Event e = new Event(0, "x", Today.date().plusDays(3), 9 * 60, Today.date().plusDays(3), 10 * 60, Repeat.ONCE, 1);
        assertFalse(Reminders.schedule(c, e));
    }
}
