package com.galaxyjewishcalendar.revived.events;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** The app's own events database (nothing is shared with other apps). Small data: whole table is read when needed. */
public final class EventStore extends SQLiteOpenHelper {
    private static final String TABLE = "events";

    public EventStore(Context c) { super(c, "events.db", null, 3); }

    @Override public void onCreate(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE " + TABLE + " (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, start_day INTEGER NOT NULL,"
                + " end_day INTEGER NOT NULL, start_min INTEGER NOT NULL, end_min INTEGER NOT NULL, repeat INTEGER NOT NULL, reminder INTEGER NOT NULL,"
                + " shabbat INTEGER NOT NULL DEFAULT 0, days INTEGER NOT NULL DEFAULT " + Event.WEEKDAYS + ")");
    }

    /** A change must migrate with ALTER TABLE, never drop the table. Version 2: events that already existed keep ringing on Shabbat, as they did. Version 3: the days of a repeat on chosen days. */
    @Override public void onUpgrade(SQLiteDatabase db, int from, int to) {
        from = db.getVersion(); // read again, now inside the transaction: the update receiver may have upgraded it meanwhile
        if (from < 2) db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN shabbat INTEGER NOT NULL DEFAULT 1");
        if (from < 3) db.execSQL("ALTER TABLE " + TABLE + " ADD COLUMN days INTEGER NOT NULL DEFAULT " + Event.WEEKDAYS); // the old Sunday-to-Thursday repeat
    }

    /** An older app version opening a newer file must not throw (the default) or the events look lost: keep the data as it is. */
    @Override public void onDowngrade(SQLiteDatabase db, int from, int to) { }

    private static ContentValues values(Event e, boolean withId) {
        ContentValues v = new ContentValues();
        if (withId) v.put("id", e.id);
        v.put("title", Event.clip(e.title));
        v.put("start_day", e.start.toEpochDay());
        v.put("end_day", e.end.toEpochDay());
        v.put("start_min", e.startMin);
        v.put("end_min", e.endMin);
        v.put("repeat", e.repeat.ordinal());
        v.put("reminder", e.reminder);
        v.put("shabbat", e.shabbat ? 1 : 0);
        v.put("days", e.days);
        return v;
    }

    /** Insert and return the stored event (with its new id). */
    public Event insert(Event e) {
        insertAll(Collections.singletonList(e));
        return e;
    }

    /** Insert many in one transaction (an import of thousands must not be thousands of disk writes); each gets its new id. */
    public void insertAll(List<Event> events) {
        SQLiteDatabase db = getWritableDatabase();
        db.beginTransaction();
        try {
            for (Event e : events) e.id = db.insertOrThrow(TABLE, null, values(e, false));
            db.setTransactionSuccessful();
        } finally { db.endTransaction(); }
    }

    public void update(Event e) { getWritableDatabase().update(TABLE, values(e, false), "id=?", new String[] {String.valueOf(e.id)}); }

    public void delete(long id) { getWritableDatabase().delete(TABLE, "id=?", new String[] {String.valueOf(id)}); }

    /** Put back a deleted event under its old id (undo). */
    public void restore(Event e) { getWritableDatabase().insertWithOnConflict(TABLE, null, values(e, true), SQLiteDatabase.CONFLICT_REPLACE); }

    public List<Event> all() {
        List<Event> out = new ArrayList<>();
        try (Cursor c = getReadableDatabase().query(TABLE, null, null, null, null, null, "start_min, title")) {
            Event.Repeat[] reps = Event.Repeat.values();
            while (c.moveToNext()) {
                int rep = c.getInt(c.getColumnIndexOrThrow("repeat"));
                Event e = new Event(c.getLong(c.getColumnIndexOrThrow("id")), c.getString(c.getColumnIndexOrThrow("title")),
                        LocalDate.ofEpochDay(c.getLong(c.getColumnIndexOrThrow("start_day"))), c.getInt(c.getColumnIndexOrThrow("start_min")),
                        LocalDate.ofEpochDay(c.getLong(c.getColumnIndexOrThrow("end_day"))), c.getInt(c.getColumnIndexOrThrow("end_min")),
                        reps[Math.max(0, Math.min(rep, reps.length - 1))], c.getInt(c.getColumnIndexOrThrow("reminder")));
                e.shabbat = c.getInt(c.getColumnIndexOrThrow("shabbat")) != 0;
                int days = c.getInt(c.getColumnIndexOrThrow("days")) & ZmanReminder.EVERY_DAY;
                e.days = days == 0 ? Event.WEEKDAYS : days; // a repeat on no day would never happen
                out.add(e);
            }
        }
        return out;
    }

    /** Events on one day, earliest first. */
    public List<Event> on(LocalDate d) {
        List<Event> out = new ArrayList<>();
        for (Event e : all()) if (e.occursOn(d)) out.add(e);
        Collections.sort(out, (a, b) -> a.startMin != b.startMin ? Integer.compare(a.startMin, b.startMin) : a.title.compareTo(b.title));
        return out;
    }
}
