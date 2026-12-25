package com.galaxyjewishcalendar.revived.events;

import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.function.LongPredicate;

/**
 * One calendar event. Pure Java (unit tested). Times are minutes since midnight; a repeating event repeats at the same time of day.
 * {@code end} only matters for one-time events (they may span days); a repeat covers the start day of each occurrence.
 */
public final class Event {
    /** Order matters: the number is stored in the database and matches the design. */
    public enum Repeat { ONCE, DAILY, WEEKLY, GREG_MONTHLY, HEB_MONTHLY, GREG_YEARLY, HEB_YEARLY, DAYS }

    /** Reminder choices (index stored in the database): none, at the time, 5 min, 15 min, 1 hour, 1 day, 1 week before. */
    public static final int[] REMINDER_MINUTES = {-1, 0, 5, 15, 60, 1440, 10080};
    public static final String[] REMINDER_LABEL = {"ללא", "בזמן האירוע", "5 דקות לפני", "15 דקות לפני", "שעה לפני", "יום לפני", "שבוע לפני"};
    public static final String[] REPEAT_LABEL = {"חד-פעמי", "יומי", "שבועי", "חודשי · לוח לועזי", "חודשי · לוח עברי", "שנתי · לוח לועזי", "שנתי · לוח עברי", "בחירת ימים"};
    /** The Sunday-to-Thursday choice of {@link Repeat#DAYS}: the one a plain preset of the days offers. */
    public static final String WEEKDAYS_LABEL = "ימים א–ה", WEEKDAYS_HELP = "ראשון עד חמישי", DAYS_HELP = "ימים לבחירתכם, בכל שבוע";
    public static final int WEEKDAYS = ZmanReminder.WEEKDAYS;

    /** Longest title kept (a pasted or imported summary can be huge). */
    public static final int MAX_TITLE = 200;

    /** A title as it is kept: never null, at most {@link #MAX_TITLE} letters. */
    public static String clip(String title) { return title == null ? "" : title.length() > MAX_TITLE ? title.substring(0, MAX_TITLE) : title; }

    public long id;
    public String title;
    public LocalDate start, end;
    public int startMin, endMin;
    public Repeat repeat = Repeat.ONCE;
    /** For {@link Repeat#DAYS}: the days of the week it takes place on, as bits (Sunday = bit 0), the same as a reminder's days. */
    public int days = WEEKDAYS;
    /** Index into {@link #REMINDER_MINUTES}. */
    public int reminder = 1;
    /** The reminder of a repeating event also rings on Shabbat and holidays (off by default: it is silent from sunset on the eve until the stars come out). */
    public boolean shabbat;

    public Event() { }

    public Event(long id, String title, LocalDate start, int startMin, LocalDate end, int endMin, Repeat repeat, int reminder) {
        this.id = id; this.title = title; this.start = start; this.startMin = startMin; this.end = end; this.endMin = endMin;
        this.repeat = repeat; this.reminder = reminder;
    }

    public Event copy() {
        Event e = new Event(id, title, start, startMin, end, endMin, repeat, reminder);
        e.shabbat = shabbat;
        e.days = days;
        return e;
    }

    public static String hhmm(int minutes) { return String.format(java.util.Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60); }

    /** The bit of this day's weekday in a days mask (Sunday = bit 0). */
    public static int dayBit(LocalDate d) { return 1 << d.getDayOfWeek().getValue() % 7; }

    /** A repeat on chosen days has no first day when the start is on a day that is not chosen: the start moves to the next chosen one (the end with it). */
    public void alignStart() {
        if (repeat == Repeat.DAYS && days == 0) return; // no day is chosen: nothing to move to
        for (int i = 0; i < 7 && !occursOn(start); i++) { start = start.plusDays(1); end = end.plusDays(1); }
    }

    /** True when the event takes place on this day. */
    public boolean occursOn(LocalDate d) {
        if (d.isBefore(start)) return false;
        switch (repeat) {
            case ONCE: return !d.isAfter(end);
            case DAILY: return true;
            case WEEKLY: return d.getDayOfWeek() == start.getDayOfWeek();
            case DAYS: return (days & dayBit(d)) != 0;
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

    /** Every start of a repeat has a moment its reminder would ring; this many in a row can be silent (Shabbat) before the search gives up. */
    private static final int MAX_SILENT_SKIPS = 12; // a daily one skips two at most; 12 in a row is a weekly Shabbat event or a holiday that never moves

    /**
     * Like {@link #nextStartAfter}, passing the starts whose reminder is silent: a repeat that has a reminder and is not set to ring on Shabbat
     * skips the ones where {@code silent} says the reminder's moment is in Shabbat. Null when there is none (or all {@link #MAX_SILENT_SKIPS} next ones are).
     */
    public LocalDateTime nextRingingStartAfter(LocalDateTime after, ZoneId zone, LongPredicate silent) {
        LocalDateTime s = nextStartAfter(after);
        for (int i = 0; s != null && silenced(s, zone, silent); i++) {
            if (i == MAX_SILENT_SKIPS) return null;
            s = nextStartAfter(s);
        }
        return s;
    }

    /** The occurrence on {@code d} is one whose reminder is silent (see {@link #nextRingingStartAfter}). */
    public boolean silentOn(LocalDate d, ZoneId zone, LongPredicate silent) {
        return occursOn(d) && silenced(startOn(d), zone, silent);
    }

    /** The moment the reminder of the occurrence on {@code d} rings (only for an event that has a reminder). */
    public long alertMillis(LocalDate d, ZoneId zone) {
        return alertAt(startOn(d), zone);
    }

    private LocalDateTime startOn(LocalDate d) { return LocalDateTime.of(d, LocalTime.of(startMin / 60, startMin % 60)); }

    /** The moment the reminder of the occurrence that starts at {@code start} rings. */
    private long alertAt(LocalDateTime start, ZoneId zone) { return start.minusMinutes(REMINDER_MINUTES[reminder]).atZone(zone).toInstant().toEpochMilli(); }

    private boolean silenced(LocalDateTime start, ZoneId zone, LongPredicate silent) {
        return repeat != Repeat.ONCE && reminder > 0 && reminder < REMINDER_MINUTES.length && !shabbat
                && silent.test(alertAt(start, zone));
    }

    /** Next moment the reminder should fire after {@code afterMillis} (not in a silent one, see {@link #nextRingingStartAfter}), or -1 for none. */
    public long nextReminderMillis(long afterMillis, ZoneId zone, LongPredicate silent) {
        if (reminder <= 0 || reminder >= REMINDER_MINUTES.length) return -1;
        int before = REMINDER_MINUTES[reminder];
        LocalDateTime cursor = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(afterMillis), zone).plusMinutes(before);
        LocalDateTime s = nextRingingStartAfter(cursor, zone, silent);
        if (s == null) return -1;
        return alertAt(s, zone);
    }
}
