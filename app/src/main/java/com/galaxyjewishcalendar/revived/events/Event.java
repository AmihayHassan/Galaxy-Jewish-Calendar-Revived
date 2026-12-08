package com.galaxyjewishcalendar.revived.events;

import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;

/**
 * One calendar event. Pure Java (unit tested). Times are minutes since midnight; a repeating event repeats at the same time of day.
 * {@code end} only matters for one-time events (they may span days); a repeat covers the start day of each occurrence.
 */
public final class Event {
    /** Order matters: the number is stored in the database and matches the design. */
    public enum Repeat { ONCE, DAILY, WEEKLY, GREG_MONTHLY, HEB_MONTHLY, GREG_YEARLY, HEB_YEARLY }

    /** Reminder choices (index stored in the database): none, at the time, 5 min, 15 min, 1 hour, 1 day, 1 week before. */
    public static final int[] REMINDER_MINUTES = {-1, 0, 5, 15, 60, 1440, 10080};
    public static final String[] REMINDER_LABEL = {"ללא", "בזמן האירוע", "5 דקות לפני", "15 דקות לפני", "שעה לפני", "יום לפני", "שבוע לפני"};
    public static final String[] REPEAT_LABEL = {"חד-פעמי", "יומי", "שבועי", "חודשי · לוח לועזי", "חודשי · לוח עברי", "שנתי · לוח לועזי", "שנתי · לוח עברי"};

    /** Longest title kept (a pasted or imported summary can be huge). */
    public static final int MAX_TITLE = 200;

    /** A title as it is kept: never null, at most {@link #MAX_TITLE} letters. */
    public static String clip(String title) { return title == null ? "" : title.length() > MAX_TITLE ? title.substring(0, MAX_TITLE) : title; }

    public long id;
    public String title;
    public LocalDate start, end;
    public int startMin, endMin;
    public Repeat repeat = Repeat.ONCE;
    /** Index into {@link #REMINDER_MINUTES}. */
    public int reminder = 1;

    public Event() { }

    public Event(long id, String title, LocalDate start, int startMin, LocalDate end, int endMin, Repeat repeat, int reminder) {
        this.id = id; this.title = title; this.start = start; this.startMin = startMin; this.end = end; this.endMin = endMin;
        this.repeat = repeat; this.reminder = reminder;
    }

    public Event copy() { return new Event(id, title, start, startMin, end, endMin, repeat, reminder); }

    public static String hhmm(int minutes) { return String.format(java.util.Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60); }

    /** True when the event takes place on this day. */
    public boolean occursOn(LocalDate d) {
        if (d.isBefore(start)) return false;
        switch (repeat) {
            case ONCE: return !d.isAfter(end);
            case DAILY: return true;
            case WEEKLY: return d.getDayOfWeek() == start.getDayOfWeek();
            case GREG_MONTHLY: return d.getDayOfMonth() == start.getDayOfMonth();
            case GREG_YEARLY: return d.getDayOfMonth() == start.getDayOfMonth() && d.getMonth() == start.getMonth();
            case HEB_MONTHLY: {
                JewishDate a = new JewishDate(d);
                return a.getJewishDayOfMonth() == MonthModel.hebrewDay(new JewishDate(start).getJewishDayOfMonth(), a.getDaysInJewishMonth());
            }
            default: {
                JewishDate a = new JewishDate(d), b = new JewishDate(start);
                return a.getJewishMonth() == MonthModel.hebrewMonth(b.getJewishMonth(), a.isJewishLeapYear())
                        && a.getJewishDayOfMonth() == MonthModel.hebrewDay(b.getJewishDayOfMonth(), a.getDaysInJewishMonth());
            }
        }
    }

    /** First start-of-event strictly after {@code after} (a repeat's next occurrence), or null when a one-time event is over. */
    public LocalDateTime nextStartAfter(LocalDateTime after) {
        LocalTime t = LocalTime.of(startMin / 60, startMin % 60);
        LocalDate day = after.toLocalDate().isBefore(start) ? start : after.toLocalDate();
        int span = repeat == Repeat.ONCE ? 1 : (repeat == Repeat.GREG_YEARLY || repeat == Repeat.HEB_YEARLY) ? 366 * 8 + 2 : 400;
        for (int i = 0; i < span; i++, day = day.plusDays(1)) {
            if (repeat == Repeat.ONCE) {
                LocalDateTime s = LocalDateTime.of(start, t);
                return s.isAfter(after) ? s : null;
            }
            if (!occursOn(day)) continue;
            LocalDateTime s = LocalDateTime.of(day, t);
            if (s.isAfter(after)) return s;
        }
        return null;
    }

    /** The reminder of the coming start is already past (saved too close to it), so it will not ring for that start. */
    public boolean reminderMissed(long nowMillis, ZoneId zone) {
        if (reminder <= 0 || reminder >= REMINDER_MINUTES.length) return false;
        LocalDateTime now = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(nowMillis), zone), s = nextStartAfter(now);
        return s != null && !s.minusMinutes(REMINDER_MINUTES[reminder]).isAfter(now);
    }

    /** Next moment the reminder should fire after {@code afterMillis}, or -1 for none. */
    public long nextReminderMillis(long afterMillis, ZoneId zone) {
        if (reminder <= 0 || reminder >= REMINDER_MINUTES.length) return -1;
        int before = REMINDER_MINUTES[reminder];
        LocalDateTime cursor = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(afterMillis), zone).plusMinutes(before);
        LocalDateTime s = nextStartAfter(cursor);
        if (s == null) return -1;
        return s.minusMinutes(before).atZone(zone).toInstant().toEpochMilli();
    }
}
