package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.Manifest;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;
import android.provider.Settings;
import com.galaxyjewishcalendar.revived.Prefs;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.events.ReminderReceiver;
import com.galaxyjewishcalendar.revived.events.Reminders;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.galaxyjewishcalendar.revived.events.ZmanReminderStore;
import com.galaxyjewishcalendar.revived.place.PlaceProvider;
import com.galaxyjewishcalendar.revived.zmanim.ZmanReminderTimes;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.shadows.ShadowAlarmManager;

/** Time-of-day reminders keep ringing on time: alarms follow every change that moves them, and the list says when the phone may hold them back. */
@RunWith(RobolectricTestRunner.class)
public class ReminderReliabilityTest extends AppDriver {
    private final Context app = RuntimeEnvironment.getApplication();

    private ZmanReminder save(ZmanReminder r) { return new ZmanReminderStore(app).save(r); }

    private static ZmanReminder tzeit() { return new ZmanReminder(0, "tzeit", true, 5, ZmanReminder.EVERY_DAY, false, true); }

    /** The moment the alarm of a time-of-day reminder is set for, or -1. */
    private long zmanAlarm() {
        for (ShadowAlarmManager.ScheduledAlarm a : shadowOf(app.getSystemService(AlarmManager.class)).getScheduledAlarms())
            if ("com.galaxyjewishcalendar.revived.REMIND_ZMAN".equals(shadowOf(a.operation).getSavedIntent().getAction())) return a.getTriggerAtMs();
        return -1;
    }

    private void receive(String action) { new ReminderReceiver().onReceive(app, new Intent(action)); }

    private boolean listens(String action) { return app.getPackageManager().queryBroadcastReceivers(new Intent(action).setPackage(app.getPackageName()), 0).size() == 1; }

    private int notifications() { return shadowOf(app.getSystemService(NotificationManager.class)).size(); }

    @Test public void changingTheCandleMinutesMovesTheCandleReminderAlarm() {
        ZmanReminder r = save(new ZmanReminder(0, "candles", true, 0, ZmanReminder.EVERY_DAY, false, true));
        launch();
        long before = zmanAlarm();
        tapExact("עוד");
        tapExact("הגדרות");
        tapExact("שבת וחג");
        tap("40 דקות");
        long expected = ZmanReminderTimes.next(r, Today.millis(), new PlaceProvider(app, new Prefs(app)).current(), 40);
        assertNotEquals(before, expected);
        assertEquals("the alarm follows the new minutes", expected, zmanAlarm());
    }

    /** Saves a one-time reminder for {@code day}, sets the clock {@code minutesLate} after its moment, and sets the alarms again as after a reboot. */
    private ZmanReminder missedBy(String key, LocalDate day, int minutesLate) {
        ZmanReminder r = save(new ZmanReminder(0, key, true, 5, ZmanReminder.EVERY_DAY, false, true, true, day.toEpochDay()));
        long at = ZmanReminderTimes.at(r, day, new PlaceProvider(app, new Prefs(app)).current(), new Prefs(app).candleMinutes());
        Today.use(Clock.fixed(Instant.ofEpochMilli(at + minutesLate * 60000L), ZoneId.of("Asia/Jerusalem")));
        receive(Intent.ACTION_BOOT_COMPLETED);
        assertNull("gone from the list either way", new ZmanReminderStore(app).get(r.id));
        return r;
    }

    @Test public void aOneTimeReminderMissedByUpToAnHourShowsLateOnce() {
        missedBy("tzeit", LocalDate.of(2026, 12, 15), 59);
        assertEquals("59 minutes late: shown", 1, notifications());
        receive(Intent.ACTION_BOOT_COMPLETED);
        assertEquals("only once", 1, notifications());
    }

    @Test public void aOneTimeReminderMissedByMoreThanAnHourIsDroppedSilently() {
        missedBy("tzeit", LocalDate.of(2026, 12, 15), 61);
        assertEquals(0, notifications());
    }

    @Test public void aMissedCandleLightingReminderNeverShowsLate() {
        missedBy("candles", LocalDate.of(2026, 12, 18), 10); // Friday: late, it would ring on Shabbat
        assertEquals(0, notifications());
    }

    @Test public void aClockChangeAndExactAlarmsAllowedAgainSetTheAlarmsAgain() {
        ZmanReminder r = save(tzeit()); // saved without an alarm, as after the alarms were lost
        for (String action : new String[] {Intent.ACTION_TIME_CHANGED, "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"}) {
            assertTrue("manifest receiver for " + action, listens(action));
            Reminders.cancelZman(app, r.id);
            assertEquals(-1, zmanAlarm());
            receive(action);
            assertTrue("armed again after " + action, zmanAlarm() > Today.millis());
        }
    }

    // ---------- the warning on the list ----------
    /** Everything allowed, then one reminder and the list open. */
    private PowerManager allFine() {
        shadowOf(RuntimeEnvironment.getApplication()).grantPermissions(Manifest.permission.POST_NOTIFICATIONS);
        ShadowAlarmManager.setCanScheduleExactAlarms(true);
        save(tzeit());
        return app.getSystemService(PowerManager.class);
    }

    private void openList() {
        launch();
        tapExact("עוד");
        tapExact("הגדרות");
        tap("תזכורות לזמני היום");
    }

    @Test public void noWarningWhenEverythingIsFine() {
        allFine();
        openList();
        assertFalse(dump(), has("עלולות להתאחר") || has("ההתראות כבויות"));
    }

    @Test public void batterySaverShowsTheWarningAndTheWayToUnrestricted() {
        shadowOf(allFine()).setIsPowerSaveMode(true);
        openList();
        assertTrue(dump(), has("חיסכון בסוללה פועל, ההתראות עלולות להתאחר"));
        tapExact("להגדרות הסוללה");
        assertEquals(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, shadowOf(activity).getNextStartedActivity().getAction());
    }

    @Test public void aBatteryOptimizedAppWithoutBatterySaverShowsNothing() {
        shadowOf(allFine()).setIgnoringBatteryOptimizations(app.getPackageName(), false); // Android's default for every app
        openList();
        assertFalse(dump(), has("עלולות להתאחר") || has("להגדרות הסוללה"));
    }

    @Test public void notificationsSwitchedOffInTheSystemCountAsBlocked() {
        allFine();
        shadowOf(app.getSystemService(NotificationManager.class)).setNotificationsEnabled(false);
        openList();
        assertTrue(dump(), has("ההתראות כבויות"));
    }

    @Test public void aSilencedReminderChannelCountsAsBlocked() {
        allFine();
        app.getSystemService(NotificationManager.class).createNotificationChannel(new NotificationChannel(Reminders.ZMAN_CHANNEL, "x", NotificationManager.IMPORTANCE_NONE));
        openList();
        assertTrue(dump(), has("ההתראות כבויות"));
    }

    @Test public void exactAlarmsNotAllowedShowsTheWarning() {
        allFine();
        ShadowAlarmManager.setCanScheduleExactAlarms(false);
        openList();
        assertTrue(dump(), has("שעונים מעוררים ותזכורות"));
    }

    @Test public void noWarningWhenEveryReminderIsOff() {
        shadowOf(app.getSystemService(PowerManager.class)).setIsPowerSaveMode(true);
        save(tzeit().withOn(false)); // and notifications not allowed either
        openList();
        assertFalse(dump(), has("עלולות להתאחר") || has("ההתראות כבויות"));
    }

    @Test public void theAllowButtonAsksWhileAndroidStillShowsTheQuestion() {
        save(tzeit());
        openList();
        tapExact("אפשר התראות");
        assertEquals(Manifest.permission.POST_NOTIFICATIONS, shadowOf(activity).getLastRequestedPermission().requestedPermissions[0]);
    }

    @Test public void afterTwoRefusalsTheAllowButtonOpensTheSystemSettings() {
        save(tzeit());
        new Prefs(app).setAskedNotifications();
        openList();
        shadowOf(app.getPackageManager()).setShouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS, false); // Android stopped asking
        tapExact("אפשר התראות");
        assertEquals(Settings.ACTION_APP_NOTIFICATION_SETTINGS, shadowOf(activity).getNextStartedActivity().getAction());
    }

    @Test public void comingBackRedrawsTheListOnlyWhenTheWarningChanged() {
        PowerManager pm = allFine();
        openList();
        android.view.View row = need("5 דקות אחרי צאת הכוכבים");
        controller.pause().resume();
        idle();
        assertTrue("same warning: the list is not built again", row.isAttachedToWindow());
        shadowOf(pm).setIsPowerSaveMode(true);
        controller.pause().resume();
        idle();
        assertTrue(dump(), has("חיסכון בסוללה פועל"));
    }
}
