package com.galaxyjewishcalendar.revived.events;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.events.Event.Repeat;
import java.time.LocalDate;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** The alarm of an event rings: the notification is shown, and a repeating event gets its next alarm. */
@RunWith(RobolectricTestRunner.class)
public class ReminderReceiverEventTest {
    private final Context c = RuntimeEnvironment.getApplication();

    private Event save(Repeat repeat) {
        LocalDate day = Today.date().minusDays(1);
        EventStore store = new EventStore(c);
        try { return store.insert(new Event(0, "פגישה", day, 9 * 60, day, 10 * 60, repeat, 1)); } finally { store.close(); }
    }

    private void ring(long id) {
        new ReminderReceiver().onReceive(c, new Intent(c, ReminderReceiver.class).setAction("com.galaxyjewishcalendar.revived.REMIND").putExtra(Reminders.EXTRA_ID, id));
    }

    private List<Notification> shown() { return shadowOf(c.getSystemService(NotificationManager.class)).getAllNotifications(); }

    private int alarms() { return shadowOf(c.getSystemService(AlarmManager.class)).getScheduledAlarms().size(); }

    @Test public void aRepeatingEventNotifiesAndArmsItsNextOccurrence() {
        Event e = save(Repeat.DAILY);
        assertEquals(0, alarms());
        ring(e.id);
        assertEquals(1, shown().size());
        assertEquals("פגישה", shown().get(0).extras.getString(Notification.EXTRA_TITLE));
        assertEquals("the next day's alarm", 1, alarms());
        assertTrue("and it is ahead of us", shadowOf(c.getSystemService(AlarmManager.class)).getNextScheduledAlarm().triggerAtTime > Today.millis());
    }

    @Test public void aOneTimeEventNotifiesAndArmsNothing() {
        Event e = save(Repeat.ONCE);
        ring(e.id);
        assertEquals(1, shown().size());
        assertEquals(0, alarms());
    }

    @Test public void anEventThatWasDeletedMeanwhileShowsNothing() {
        Event e = save(Repeat.DAILY);
        EventStore store = new EventStore(c);
        store.delete(e.id);
        store.close();
        ring(e.id);
        assertTrue(shown().isEmpty());
        assertEquals(0, alarms());
    }
}
