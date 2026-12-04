package com.galaxyjewishcalendar.revived.events;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import java.time.ZoneId;

/** Schedules one alarm per event (its next reminder). When it fires, {@link ReminderReceiver} shows the notification and schedules the next. */
public final class Reminders {
    public static final String CHANNEL = "events";
    static final String EXTRA_ID = "id";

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

    /** After boot or an app update all alarms are gone; after a time zone change they sit at the old moments. Set them all again. */
    public static void scheduleAll(Context c) {
        EventStore store = new EventStore(c);
        try { for (Event e : store.all()) schedule(c, e); } finally { store.close(); }
    }
}
