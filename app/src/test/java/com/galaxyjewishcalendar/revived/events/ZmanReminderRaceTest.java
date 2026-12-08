package com.galaxyjewishcalendar.revived.events;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.app.Notification;
import android.app.NotificationManager;
import android.content.Context;
import com.galaxyjewishcalendar.revived.Prefs;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.place.PlaceProvider;
import com.galaxyjewishcalendar.revived.zmanim.ZmanReminderTimes;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowNotificationManager;

/** Boot, clock and time zone changes arrive together and set the alarms again on several threads: a missed reminder is still shown once. */
@RunWith(RobolectricTestRunner.class)
@Config(shadows = ZmanReminderRaceTest.CountingNotifications.class)
public class ZmanReminderRaceTest {
    /** Counts every notification posted (the same id posted twice counts twice). */
    @Implements(NotificationManager.class)
    public static class CountingNotifications extends ShadowNotificationManager {
        static final AtomicInteger posted = new AtomicInteger();
        @Implementation @Override protected void notify(String tag, int id, Notification n) { posted.incrementAndGet(); super.notify(tag, id, n); }
    }

    private final Context c = RuntimeEnvironment.getApplication();

    @After public void realClock() { Today.use(null); }

    @Test public void twoPassesAtOnceShowEachMissedReminderOnceAndLoseNothing() throws Exception {
        LocalDate day = LocalDate.of(2026, 12, 15);
        ZmanReminder r = new ZmanReminder(0, "tzeit", true, 5, ZmanReminder.EVERY_DAY, false, true, true, day.toEpochDay());
        long at = ZmanReminderTimes.at(r, day, new PlaceProvider(c, new Prefs(c)).current(), 18);
        Today.use(Clock.fixed(Instant.ofEpochMilli(at + 30 * 60000L), ZoneId.of("Asia/Jerusalem"))); // half an hour late
        ZmanReminderStore store = new ZmanReminderStore(c);
        int rounds = 10, each = 5;
        CountingNotifications.posted.set(0);
        for (int round = 0; round < rounds; round++) {
            for (int i = 0; i < each; i++) store.save(r);
            CountDownLatch go = new CountDownLatch(1);
            Thread[] passes = new Thread[2];
            for (int t = 0; t < passes.length; t++) {
                passes[t] = new Thread(() -> { try { go.await(); } catch (InterruptedException e) { return; } Reminders.scheduleAllZman(c); });
                passes[t].start();
            }
            go.countDown();
            for (Thread t : passes) t.join();
            assertTrue("every missed one is gone from the list", store.all().isEmpty());
        }
        assertEquals("each missed reminder shown exactly once", rounds * each, CountingNotifications.posted.get());
    }
}
