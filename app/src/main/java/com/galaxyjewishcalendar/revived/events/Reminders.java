package com.galaxyjewishcalendar.revived.events;

import com.galaxyjewishcalendar.revived.Today;

import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import com.galaxyjewishcalendar.revived.Prefs;
import com.galaxyjewishcalendar.revived.place.PlaceProvider;
import com.galaxyjewishcalendar.revived.zmanim.RestTimes;
import com.galaxyjewishcalendar.revived.zmanim.ZmanReminderTimes;
import com.galaxyjewishcalendar.revived.zmanim.ZmanimRows;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Schedules one alarm per event (its next reminder). When it fires, {@link ReminderReceiver} shows the notification and schedules the next. */
public final class Reminders {
    public static final String CHANNEL = "events", ZMAN_CHANNEL = "zmanim";
    static final String EXTRA_ID = "id", ACTION_ZMAN = "com.galaxyjewishcalendar.revived.REMIND_ZMAN", ACTION_REFILL = "com.galaxyjewishcalendar.revived.REFILL";
    static final int ZMAN_CODE_BASE = 0x40000000; // keeps these request codes apart from the event ids
    /** Android allows about 500 alarms per app and throws beyond that: only the soonest events are armed, and a refill alarm runs {@link #scheduleAll} again to arm the rest. */
    static final int MAX_ARMED = 400;
    private static final long REFILL_MILLIS = 7 * 24 * 3600 * 1000L;
    /** A one-time reminder whose moment passed less than this ago (the phone was off, or the alarm came late) still shows, late, once (not candle lighting: late, it would ring on Shabbat). */
    static final long LATE_MILLIS = 3600 * 1000L;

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

    /** Whether alarms ring on the minute (Android 12 lets the user refuse it; then the system may shift them). */
    public static boolean canRingExactly(Context c) {
        return android.os.Build.VERSION.SDK_INT < 31 || c.getSystemService(AlarmManager.class).canScheduleExactAlarms();
    }

    /** Sets one alarm: exact when the user allowed it, otherwise the system may shift it by a few minutes. False when Android refuses it (too many alarms). */
    private static boolean arm(Context c, AlarmManager am, long at, PendingIntent pi) {
        try {
            if (canRingExactly(c)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            return true;
        } catch (RuntimeException refused) { return false; }
    }

    /** (Re)schedule the next reminder of this event, or cancel when it has none. False when Android refused the alarm. */
    public static boolean schedule(Context c, Event e) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        return am == null || set(c, am, e, nextMillis(e, place(c)));
    }

    private static GeoLocation place(Context c) { return new PlaceProvider(c, new Prefs(c)).current(); }

    /** The reminder is silent while Shabbat or a holiday is in force at the saved place (the same rule as the times-of-day reminders). */
    private static long nextMillis(Event e, GeoLocation where) { return e.nextReminderMillis(Today.millis(), ZoneId.systemDefault(), RestTimes.in(where)); }

    private static boolean set(Context c, AlarmManager am, Event e, long at) {
        if (at < 0) { am.cancel(intent(c, e.id)); return true; }
        return arm(c, am, at, intent(c, e.id));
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

    /** Sets the alarm for the next moment of this time-of-day reminder, or cancels it when it is off or has none soon. False when Android refused the alarm. */
    public static boolean scheduleZman(Context c, ZmanReminder r) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am == null) return true;
        Prefs prefs = new Prefs(c);
        long at = r.on ? ZmanReminderTimes.next(r, Today.millis(), new PlaceProvider(c, prefs).current(), prefs.candleMinutes()) : -1;
        if (at < 0) { am.cancel(zmanIntent(c, r.id)); return true; }
        return arm(c, am, at, zmanIntent(c, r.id));
    }

    public static void cancelZman(Context c, long id) {
        AlarmManager am = c.getSystemService(AlarmManager.class);
        if (am != null) am.cancel(zmanIntent(c, id));
    }

    public static void scheduleAllZman(Context c) {
        ZmanReminderStore store = new ZmanReminderStore(c);
        Prefs prefs = new Prefs(c);
        GeoLocation where = new PlaceProvider(c, prefs).current();
        long now = Today.millis();
        synchronized (ZmanReminderStore.LOCK) { // with the alarm that fires: a missed one-time reminder is shown by one of them only
            for (ZmanReminder r : store.all()) {
                if (r.dated() && ZmanReminderTimes.next(r, now, where, prefs.candleMinutes()) < 0) { // its day has gone by
                    long at = ZmanReminderTimes.at(r, LocalDate.ofEpochDay(r.date), where, prefs.candleMinutes());
                    boolean late = r.on && !r.key.equals(ZmanimRows.CANDLES) && at >= 0 && now - at <= LATE_MILLIS; // missed by a reboot or a late alarm: better late than silent
                    if (store.delete(r.id) && late) ReminderReceiver.notifyZman(c, r);
                } else scheduleZman(c, r);
            }
        }
    }

    /**
     * After boot or an app update all alarms are gone; after a time zone change they sit at the old moments. Set them all again: the soonest
     * {@link #MAX_ARMED} events, then a weekly refill alarm that arms the rest. False when Android still refused an alarm.
     */
    public static boolean scheduleAll(Context c) {
        scheduleAllZman(c); // first: a slow pass over many events must not hold these back
        AlarmManager am = c.getSystemService(AlarmManager.class);
        EventStore store = new EventStore(c);
        List<Event> events;
        try { events = store.all(); } finally { store.close(); }
        GeoLocation where = place(c);
        List<long[]> due = new ArrayList<>(); // {index, moment}
        for (int i = 0; i < events.size(); i++) {
            long at = nextMillis(events.get(i), where);
            if (at >= 0) due.add(new long[] {i, at});
            else if (am != null) am.cancel(intent(c, events.get(i).id));
        }
        due.sort((a, b) -> Long.compare(a[1], b[1]));
        boolean all = true;
        for (int k = 0; k < due.size() && am != null; k++) {
            Event e = events.get((int) due.get(k)[0]);
            if (k < MAX_ARMED) all &= set(c, am, e, due.get(k)[1]);
            else am.cancel(intent(c, e.id)); // not yet: the refill arms it when it is among the soonest
        }
        // when events are waiting, refill at the moment of the middle armed one: the first waiting event is later than that, so it is armed in time
        long refillAt = due.size() > MAX_ARMED ? due.get(MAX_ARMED / 2)[1] : Today.millis() + REFILL_MILLIS;
        if (am != null) arm(c, am, refillAt, PendingIntent.getBroadcast(c, -1,
                new Intent(c, ReminderReceiver.class).setAction(ACTION_REFILL), PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE));
        return all;
    }
}
