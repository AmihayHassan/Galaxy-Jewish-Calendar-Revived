package com.galaxyjewishcalendar.revived.events;

import org.json.JSONException;
import org.json.JSONObject;

/** A reminder tied to a time of day: "every day, 5 minutes after tzeit". Plain data; the next moment is worked out by ZmanReminderTimes. */
public final class ZmanReminder {
    /** Days as bits, Sunday = bit 0 … Saturday = bit 6. */
    public static final int EVERY_DAY = 0x7F, WEEKDAYS = 0x1F; // Sunday–Thursday
    public static final int MAX_MINUTES = 180, MAX_NOTE = 60;

    /** The two built-in reminders to count the Omer, in the evening and in the morning: fixed ids, off until turned on, never deleted. */
    public static final long OMER_EVENING = 0x20000001L, OMER_MORNING = 0x20000002L;

    /** How one of the two starts: the evening one when the stars come out, the morning one two hours after sunrise; off, and silent on Shabbat. */
    public static ZmanReminder omerDefault(long id) {
        boolean evening = id == OMER_EVENING;
        return new ZmanReminder(id, evening ? "tzeit" : "netz", true, evening ? 0 : 120, EVERY_DAY, false, false);
    }

    private static final String CLOCK = "clock:";

    /** A fixed hour instead of a time of day (the Omer pair only): the key holds the minute of the day. */
    public static String clockKey(int minuteOfDay) { return CLOCK + minuteOfDay; }

    /** That minute of the day, or -1 when the key is a time of day. */
    public static int clock(String key) { return key.startsWith(CLOCK) ? Integer.parseInt(key.substring(CLOCK.length())) : -1; }

    public final long id;
    /** A {@code ZmanimRows.Row.key}, or a {@link #clockKey}. */
    public final String key;
    public final boolean after;
    public final int minutes;
    public final int days;
    /** Also on Shabbat and yom tov (off by default). */
    public final boolean shabbat;
    public final boolean on;
    /** Fires once (on {@link #date} when it has one, else the next time the time comes) and then removes itself. */
    public final boolean once;
    /** For a one-time reminder: the day it is for, as an epoch day; 0 = no day, the next time the time comes.
     *  For the Omer morning reminder: the day whose count was already said, which it stays silent on. */
    public final long date;
    /** What the user wants the notification (and the list) to say instead of the timing text; empty = the timing text. */
    public final String note;

    public ZmanReminder(long id, String key, boolean after, int minutes, int days, boolean shabbat, boolean on) { this(id, key, after, minutes, days, shabbat, on, false, 0); }

    public ZmanReminder(long id, String key, boolean after, int minutes, int days, boolean shabbat, boolean on, boolean once) { this(id, key, after, minutes, days, shabbat, on, once, 0); }

    public ZmanReminder(long id, String key, boolean after, int minutes, int days, boolean shabbat, boolean on, boolean once, long date) { this(id, key, after, minutes, days, shabbat, on, once, date, ""); }

    public ZmanReminder(long id, String key, boolean after, int minutes, int days, boolean shabbat, boolean on, boolean once, long date, String note) {
        String n = note == null ? "" : note.trim();
        this.note = n.length() > MAX_NOTE ? n.substring(0, MAX_NOTE).trim() : n;
        this.once = once; this.date = date;
        this.id = id; this.key = key; this.after = after;
        this.minutes = Math.max(0, Math.min(MAX_MINUTES, minutes));
        this.days = days & EVERY_DAY; this.shabbat = shabbat; this.on = on;
    }

    public ZmanReminder with(String key, boolean after, int minutes, int days, boolean shabbat, boolean once, long date) { return new ZmanReminder(id, key, after, minutes, days, shabbat, on, once, date, note); }
    public ZmanReminder withOn(boolean on) { return new ZmanReminder(id, key, after, minutes, days, shabbat, on, once, date, note); }
    public ZmanReminder withNote(String note) { return new ZmanReminder(id, key, after, minutes, days, shabbat, on, once, date, note); }
    /** The Omer morning reminder with the day it stays silent on (0: none). */
    public ZmanReminder withSkip(long day) { return new ZmanReminder(id, key, after, minutes, days, shabbat, on, once, day, note); }
    ZmanReminder withId(long id) { return new ZmanReminder(id, key, after, minutes, days, shabbat, on, once, date, note); }

    /** One of the two built-in Omer reminders. */
    public boolean omer() { return id == OMER_EVENING || id == OMER_MORNING; }

    /** A one-time reminder for one chosen day. */
    public boolean dated() { return once && date > 0; }

    /** Signed offset from the time, in milliseconds. */
    public long offsetMillis() { return (after ? 1 : -1) * minutes * 60000L; }

    public boolean hasDay(int dayOfWeekSundayIs0) { return (days >> dayOfWeekSundayIs0 & 1) != 0; }

    JSONObject toJson() throws JSONException {
        return new JSONObject().put("id", id).put("key", key).put("after", after).put("min", minutes).put("days", days).put("shabbat", shabbat).put("on", on).put("once", once).put("date", date).put("note", note);
    }

    static ZmanReminder fromJson(JSONObject o) throws JSONException {
        return new ZmanReminder(o.getLong("id"), o.getString("key"), o.getBoolean("after"), o.getInt("min"), o.getInt("days"), o.getBoolean("shabbat"), o.getBoolean("on"), o.optBoolean("once", false), o.optLong("date", 0), o.optString("note", ""));
    }
}
