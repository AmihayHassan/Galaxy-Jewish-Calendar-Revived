package com.galaxyjewishcalendar.revived.events;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import com.galaxyjewishcalendar.revived.MainActivity;
import com.galaxyjewishcalendar.revived.R;
import java.time.LocalDate;
import java.util.List;

/** Shows the reminder notification, then schedules the next one. Also restores all alarms after boot, app update and a time zone change (the event times are wall-clock times, so the moments move). */
public final class ReminderReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        String action = intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action) || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action) || Intent.ACTION_TIMEZONE_CHANGED.equals(action)) {
            Reminders.scheduleAll(c);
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
        ZmanReminder r = new ZmanReminderStore(c).get(id);
        if (r == null || !r.on) return;
        Reminders.ensureZmanChannel(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm != null) {
            PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            Notification n = new Notification.Builder(c, Reminders.ZMAN_CHANNEL)
                    .setSmallIcon(R.drawable.ic_bell)
                    .setContentTitle(ZmanReminderText.zmanName(r.key))
                    .setContentText(ZmanReminderText.offset(r))
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .setCategory(Notification.CATEGORY_REMINDER)
                    .build();
            try { nm.notify(Reminders.ZMAN_CODE_BASE + (int) id, n); } catch (SecurityException ignored) { /* notification permission refused: nothing to show */ }
        }
        if (r.once) new ZmanReminderStore(c).save(r.withOn(false)); // a one-time reminder is done: it stays in the list, switched off
        else Reminders.scheduleZman(c, r); // the next one
    }

    private void notify(Context c, Event e) {
        Reminders.ensureChannel(c);
        NotificationManager nm = c.getSystemService(NotificationManager.class);
        if (nm == null) return;
        PendingIntent open = PendingIntent.getActivity(c, 0, new Intent(c, MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Notification n = new Notification.Builder(c, Reminders.CHANNEL)
                .setSmallIcon(R.drawable.ic_bell)
                .setContentTitle(e.title.isEmpty() ? "אירוע" : e.title)
                .setContentText(Event.hhmm(e.startMin) + " – " + Event.hhmm(e.endMin))
                .setContentIntent(open)
                .setAutoCancel(true)
                .setCategory(Notification.CATEGORY_EVENT)
                .build();
        try { nm.notify((int) e.id, n); } catch (SecurityException ignored) { /* notification permission refused: nothing to show */ }
    }
}
