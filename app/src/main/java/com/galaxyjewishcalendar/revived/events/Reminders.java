package com.galaxyjewishcalendar.revived.events;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import com.galaxyjewishcalendar.revived.Prefs;
import com.galaxyjewishcalendar.revived.place.PlaceProvider;
import com.galaxyjewishcalendar.revived.zmanim.ZmanReminderTimes;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.ZoneId;

/** Schedules one alarm per event (its next reminder). When it fires, {@link ReminderReceiver} shows the notification and schedules the next. */
public final class Reminders {
    public static final String CHANNEL = "events", ZMAN_CHANNEL = "zmanim";
    static final String EXTRA_ID = "id", ACTION_ZMAN = "com.galaxyjewishcalendar.revived.REMIND_ZMAN";
    static final int ZMAN_CODE_BASE = 0x40000000; // keeps these request codes apart from the event ids

    private Reminders() { }

    private static PendingIntent intent(Context c, long id) {
        Intent i = new Intent(c, ReminderReceiver.class).setAction("com.galaxyjewishcalendar.revived.REMIND").putExtra(EXTRA_ID, id);
        return PendingIntent.getBroadcast(c, (int) id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void ensureChannel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null && nm.getNotificationChannel(CHANNEL) == null) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "תזכורות לאירועים", NotificationManager.IMPORTANCE_HIGH);
            nm.createNotificationChannel(ch);
        }
    }

    /** (Re)schedule the next reminder of this event, or cancel when it has none. */
    public static void schedule(Context c, Event e) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        long at = e.nextReminderMillis(System.currentTimeMillis(), ZoneId.systemDefault());
        if (at < 0) { am.cancel(intent(c, e.id)); return; }
        // exact when the user allowed it; otherwise the system may shift it by a few minutes
        if (android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(c, e.id));
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, intent(c, e.id));
    }

    public static void cancel(Context c, long id) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(intent(c, id));
    }

    private static PendingIntent zmanIntent(Context c, long id) {
        Intent i = new Intent(c, ReminderReceiver.class).setAction(ACTION_ZMAN).putExtra(EXTRA_ID, id);
        return PendingIntent.getBroadcast(c, ZMAN_CODE_BASE + (int) id, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void ensureZmanChannel(Context c) {
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null && nm.getNotificationChannel(ZMAN_CHANNEL) == null) nm.createNotificationChannel(new NotificationChannel(ZMAN_CHANNEL, "תזכורות לזמני היום", NotificationManager.IMPORTANCE_HIGH));
    }

    /** Sets the alarm for the next moment of this time-of-day reminder, or cancels it when it is off or has none soon. */
    public static void scheduleZman(Context c, ZmanReminder r) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return;
        Prefs prefs = new Prefs(c);
        long at = r.on ? ZmanReminderTimes.next(r, System.currentTimeMillis(), new PlaceProvider(c, prefs).current(), prefs.candleMinutes()) : -1;
        if (at < 0) { am.cancel(zmanIntent(c, r.id)); return; }
        if (android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, zmanIntent(c, r.id));
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, zmanIntent(c, r.id));
    }

    public static void cancelZman(Context c, long id) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(zmanIntent(c, id));
    }

    public static void scheduleAllZman(Context c) {
        ZmanReminderStore store = new ZmanReminderStore(c);
        Prefs prefs = new Prefs(c);
        GeoLocation where = new PlaceProvider(c, prefs).current();
        for (ZmanReminder r : store.all()) {
            if (r.dated() && ZmanReminderTimes.next(r, System.currentTimeMillis(), where, prefs.candleMinutes()) < 0) store.delete(r.id); // its day has gone by
            else scheduleZman(c, r);
        }
    }

    /** After boot or an app update all alarms are gone; after a time zone change they sit at the old moments. Set them all again. */
    public static void scheduleAll(Context c) {
        EventStore store = new EventStore(c);
        try { for (Event e : store.all()) schedule(c, e); } finally { store.close(); }
        scheduleAllZman(c);
    }
}
