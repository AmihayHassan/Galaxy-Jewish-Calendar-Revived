package com.galaxyjewishcalendar.revived.events;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Icon;
import android.widget.Toast;
import com.galaxyjewishcalendar.revived.MainActivity;
import com.galaxyjewishcalendar.revived.Prefs;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.place.PlaceProvider;
import com.galaxyjewishcalendar.revived.zmanim.ZmanReminderTimes;
import java.time.LocalDate;
import java.time.LocalTime;

/** Shows the reminder notification, then schedules the next one. Also restores all alarms after boot, app update, a time zone or clock change and exact alarms allowed again (the event times are wall-clock times, so the moments move). */
public final class ReminderReceiver extends BroadcastReceiver {
    /** Android 12: the user allowed exact alarms again (AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED, API 31). */
    static final String EXACT_ALLOWED = "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED";
    /** The evening Omer notification's "already counted" button; {@link #EXTRA_DAY} is the day of that count. */
    static final String ACTION_COUNTED = "com.galaxyjewishcalendar.revived.OMER_COUNTED";
    static final String EXTRA_DAY = "day";
    /** Set while the screen is in front: a pop-up notification takes no focus, so nothing else would redraw the card. */
    public static Runnable onCounted;

    @Override public void onReceive(Context c, Intent intent) {
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action) || Intent.ACTION_TIMEZONE_CHANGED.equals(action)
                || Intent.ACTION_TIME_CHANGED.equals(action) || EXACT_ALLOWED.equals(action) || Reminders.ACTION_REFILL.equals(action)) {
            PendingResult async = goAsync(); // many events can take a while: off the main thread, and the system waits for finish()
            if (async == null) { Reminders.scheduleAll(c); return; } // called directly, not by the system
            new Thread(() -> { try { Reminders.scheduleAll(c); } finally { async.finish(); } }).start();
            return;
        }
        if (ACTION_COUNTED.equals(action)) {
            long day = intent.getLongExtra(EXTRA_DAY, 0);
            boolean silences = morningStillToRing(c, LocalDate.ofEpochDay(day));
            skipMorning(c, day);
            Toast.makeText(c, silences ? SILENCED : MARKED, Toast.LENGTH_LONG).show();
            if (onCounted != null) onCounted.run();
            return;
        }
        long id = intent.getLongExtra(Reminders.EXTRA_ID, -1);
        if (id < 0) return;
        if (Reminders.ACTION_ZMAN.equals(action)) { fireZman(c, id); return; }
        EventStore store = new EventStore(c);
        try {
            for (Event e : store.all()) {
                if (e.id != id) continue;
                notify(c, e);
                Reminders.schedule(c, e); // next occurrence of a repeating event; nothing for a one-time event
            }
        } finally { store.close(); }
    }

    private void fireZman(Context c, long id) {
        synchronized (ZmanReminderStore.LOCK) { // with Reminders.scheduleAllZman, which may be showing this one late right now
            ZmanReminder r = new ZmanReminderStore(c).get(id);
            if (r == null || !r.on) return;
            if (r.once && !new ZmanReminderStore(c).delete(r.id)) return; // a one-time reminder is done: it removes itself
            notifyZman(c, r);
            if (!r.once) Reminders.scheduleZman(c, r); // the next one
        }
    }

    /** Said of a count that is marked, on the Omer card and after the notification's button. */
    public static final String MARKED = "הספירה סומנה";
    /** What "already counted" also does while the morning reminder is still to ring for that count. */
    public static final String SILENCED = "תזכורת ההשלמה לא תצלצל הפעם";

    /**
     * The count was said in the evening: it is marked, and the morning reminder of that one day stays silent, its switch as it was. 0 takes it
     * back. The mark is kept on the morning reminder also while that is off: it is how a person sees that they counted.
     */
    public static void skipMorning(Context c, long day) {
        ZmanReminderStore store = new ZmanReminderStore(c);
        synchronized (ZmanReminderStore.LOCK) {
            ZmanReminder morning = store.omer(ZmanReminder.OMER_MORNING);
            Reminders.scheduleZman(c, store.save(morning.withSkip(day)));
        }
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null && day != 0) nm.cancel(Reminders.ZMAN_CODE_BASE + (int) ZmanReminder.OMER_EVENING); // counted: the evening one has nothing left to say
    }

    private static boolean morningStillToRing(Context c, LocalDate day) {
        Prefs prefs = new Prefs(c);
        ZmanReminder morning = new ZmanReminderStore(c).omer(ZmanReminder.OMER_MORNING).withSkip(0);
        return ZmanReminderTimes.ringsOn(morning, day, Today.millis(), new PlaceProvider(c, prefs).current(), prefs.candleMinutes());
    }

    /** The button of the evening Omer notification. */
    private static Notification.Action countedAction(Context c) {
        LocalDate evening = Today.time().isBefore(LocalTime.NOON) ? Today.date().minusDays(1) : Today.date(); // a late alarm can arrive after midnight
        LocalDate day = evening.plusDays(1);
        Intent i = new Intent(c, ReminderReceiver.class).setAction(ACTION_COUNTED).putExtra(EXTRA_DAY, day.toEpochDay());
        PendingIntent press = PendingIntent.getBroadcast(c, 0, i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Action.Builder((Icon) null, "כבר ספרתי", press).build();
    }

    static void notifyZman(Context c, ZmanReminder r) {
        Reminders.ensureZmanChannel(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) {
            Intent tap = new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            if (r.omer()) tap.setAction(MainActivity.ACTION_OMER); // opens on the Omer card; the action also keeps it apart from the other reminders' intent
            PendingIntent open = PendingIntent.getActivity(c, 0, tap, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            boolean noted = !r.note.isEmpty(); // a note is the whole message
            Notification.Builder b = new Notification.Builder(c, Reminders.ZMAN_CHANNEL)
                    .setSmallIcon(R.drawable.ic_stat_bell)
                    .setContentTitle(r.omer() ? ZmanReminderText.omerHeading(r) : noted ? r.note : ZmanReminderText.zmanName(r.key))
                    .setContentText(r.omer() ? ZmanReminderText.omerBody(r) : noted ? null : ZmanReminderText.offset(r))
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .setCategory(Notification.CATEGORY_REMINDER);
            if (r.id == ZmanReminder.OMER_EVENING) b.addAction(countedAction(c));
            try { nm.notify(Reminders.ZMAN_CODE_BASE + (int) r.id, b.build()); } catch (SecurityException ignored) { /* notification permission refused: nothing to show */ }
        }
    }

    private void notify(Context c, Event e) {
        Reminders.ensureChannel(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(c, Reminders.CHANNEL)
                .setSmallIcon(R.drawable.ic_stat_bell)
                .setContentTitle(e.title.isEmpty() ? "אירוע" : e.title)
                .setContentText(Event.hhmm(e.startMin) + " – " + Event.hhmm(e.endMin))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_EVENT)
                .build();
        try { nm.notify((int) e.id, n); } catch (SecurityException ignored) { /* notification permission refused: nothing to show */ }
    }
}
