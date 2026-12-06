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
    private final SharedPreferences p;

    public ZmanReminderStore(Context c) { p = c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE); }

    public List<ZmanReminder> all() {
        List<ZmanReminder> out = new ArrayList<>();
        try {
            JSONArray a = new JSONArray(p.getString(KEY, "[]"));
            for (int i = 0; i < a.length(); i++) out.add(ZmanReminder.fromJson(a.getJSONObject(i)));
        } catch (JSONException broken) { out.clear(); } // an unreadable list is dropped rather than crashing the app on start
        return out;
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

    /** Adds a new one (its id is chosen here when it has none) or replaces the one with the same id. Returns what was saved. */
    public ZmanReminder save(ZmanReminder r) {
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

    public void delete(long id) {
        List<ZmanReminder> list = all();
        list.removeIf(r -> r.id == id);
        write(list);
    }

    private void write(List<ZmanReminder> list) {
        JSONArray a = new JSONArray();
        try { for (ZmanReminder r : list) a.put(r.toJson()); } catch (JSONException impossible) { throw new IllegalStateException(impossible); }
        p.edit().putString(KEY, a.toString()).apply();
    }
}
