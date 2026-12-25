package com.galaxyjewishcalendar.revived.events;

import android.content.Context;
import android.content.SharedPreferences;
import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONException;

/** The saved time-of-day reminders: a short list kept as one JSON string in the settings file. */
public final class ZmanReminderStore {
    private static final String KEY = "zmanReminders", NEXT_ID = "zmanReminderNextId";
    /** Every read-change-write of the list holds this: alarms are set again on several threads at once (boot, clock and zone changes arrive together). */
    static final Object LOCK = new Object();
    private final SharedPreferences p;

    public ZmanReminderStore(Context c) { p = c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE); }

    public List<ZmanReminder> all() {
        List<ZmanReminder> out = new ArrayList<>();
        read(out);
        return out;
    }

    /** Fills {@code out} with the readable reminders and returns how many entries were unreadable (they are skipped, never a crash). */
    private int read(List<ZmanReminder> out) {
        JSONArray a;
        try { a = new JSONArray(p.getString(KEY, "[]")); } catch (JSONException broken) { return 1; }
        int bad = 0;
        for (int i = 0; i < a.length(); i++) {
            try { out.add(ZmanReminder.fromJson(a.getJSONObject(i))); } catch (JSONException broken) { bad++; }
        }
        return bad;
    }

    /** How many saved reminders could not be read; they are dropped from the list now, so this reports each loss once. */
    public int dropUnreadable() {
        synchronized (LOCK) {
            List<ZmanReminder> ok = new ArrayList<>();
            int bad = read(ok);
            if (bad > 0) write(ok);
            return bad;
        }
    }

    /** The offset chosen last, so the next new reminder starts from it. */
    public ZmanOffset lastOffset() {
        return new ZmanOffset(p.getBoolean("zmanLastAfter", true), p.getBoolean("zmanLastExact", false), p.getInt("zmanLastMinutes", ZmanOffset.DEFAULT_MINUTES));
    }

    public void rememberOffset(ZmanOffset o) { p.edit().putBoolean("zmanLastAfter", o.after).putBoolean("zmanLastExact", o.exact).putInt("zmanLastMinutes", o.minutes).apply(); }

    public ZmanReminder get(long id) {
        for (ZmanReminder r : all()) if (r.id == id) return r;
        return null;
    }

    /** An Omer reminder as saved, or as it starts ({@link ZmanReminder#omerDefault}) when it was never touched. */
    public ZmanReminder omer(long id) {
        ZmanReminder r = get(id);
        return r != null ? r : ZmanReminder.omerDefault(id);
    }

    /** Adds a new one (its id is chosen here when it has none) or replaces the one with the same id. Returns what was saved. */
    public ZmanReminder save(ZmanReminder r) {
        synchronized (LOCK) { return saveLocked(r); }
    }

    private ZmanReminder saveLocked(ZmanReminder r) {
        List<ZmanReminder> list = all();
        if (r.id <= 0) {
            long id = p.getLong(NEXT_ID, 1);
            p.edit().putLong(NEXT_ID, id + 1).apply();
            r = r.withId(id);
            list.add(r);
        } else {
            boolean found = false;
            for (int i = 0; i < list.size(); i++) if (list.get(i).id == r.id) { list.set(i, r); found = true; }
            if (!found) list.add(r);
        }
        write(list);
        return r;
    }

    /** False when it was not there (already deleted, perhaps by another thread). */
    public boolean delete(long id) {
        synchronized (LOCK) {
            List<ZmanReminder> list = all();
            if (!list.removeIf(r -> r.id == id)) return false;
            write(list);
            return true;
        }
    }

    private void write(List<ZmanReminder> list) {
        JSONArray a = new JSONArray();
        try { for (ZmanReminder r : list) a.put(r.toJson()); } catch (JSONException impossible) { throw new IllegalStateException(impossible); }
        p.edit().putString(KEY, a.toString()).apply();
    }
}
