package com.galaxyjewishcalendar.revived.events;

import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.galaxyjewishcalendar.revived.calendar.MonthModel.Mode;
import com.galaxyjewishcalendar.revived.events.Event.Repeat;
import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Events as standard iCalendar (.ics) text, for export and import. Pure Java (unit tested).
 * Export: daily / Sunday-to-Thursday / weekly / Gregorian monthly and yearly repeats are written as real repeating events; Hebrew repeats have no standard form,
 * so they become separate dated events for a limited time ({@code hebrewMonths}). Times are written without a time zone ("floating"),
 * which calendars show in the user's own zone.
 */
public final class Ics {
    private Ics() { }

    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss");
    private static final DateTimeFormatter UTC_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'");

    // ---------- export ----------
    /** How many separate events a Hebrew repeat creates for the chosen horizon (0 for events that are not Hebrew repeats). */
    public static int copiesOf(Event e, int hebrewMonths) {
        if (e.repeat != Repeat.HEB_MONTHLY && e.repeat != Repeat.HEB_YEARLY) return 0;
        return hebrewDates(e, hebrewMonths).size();
    }

    /** Total number of separate events created by Hebrew repeats (shown to the user before exporting). */
    public static int totalCopies(List<Event> events, int hebrewMonths) {
        int n = 0;
        for (Event e : events) n += copiesOf(e, hebrewMonths);
        return n;
    }

    public static boolean hasHebrewRepeat(List<Event> events) {
        for (Event e : events) if (e.repeat == Repeat.HEB_MONTHLY || e.repeat == Repeat.HEB_YEARLY) return true;
        return false;
    }

    /** Dates of a Hebrew repeat from its start up to {@code months} later. Walks Hebrew months/years (fast even for 100 years). */
    static List<LocalDate> hebrewDates(Event e, int months) {
        LocalDate limit = e.start.plusMonths(months);
        List<LocalDate> out = new ArrayList<>();
        JewishDate js = new JewishDate(e.start);
        int day = js.getJewishDayOfMonth();
        if (e.repeat == Repeat.HEB_MONTHLY) {
            LocalDate a = MonthModel.monthStart(Mode.HEBREW, e.start);
            for (int guard = 0; guard < 1500; guard++, a = MonthModel.shiftMonth(Mode.HEBREW, a, 1)) {
                LocalDate d = a.plusDays(MonthModel.hebrewDay(day, MonthModel.monthLength(Mode.HEBREW, a)) - 1);
                if (d.isBefore(e.start)) continue;
                if (!d.isBefore(limit)) break;
                out.add(d);
            }
        } else {
            int month = js.getJewishMonth(), year = js.getJewishYear();
            for (int y = year; y <= year + months / 12 + 30; y++) {
                JewishDate j = new JewishDate();
                j.setJewishDate(y, MonthModel.hebrewMonth(month, JewishDate.isJewishLeapYear(y)), 1);
                j.setJewishDayOfMonth(MonthModel.hebrewDay(day, j.getDaysInJewishMonth()));
                LocalDate d = j.getLocalDate();
                if (d.isBefore(e.start)) continue;
                if (!d.isBefore(limit)) break;
                out.add(d);
            }
        }
        return out;
    }

    public static String write(List<Event> events, int hebrewMonths, Instant now) {
        StringBuilder sb = new StringBuilder();
        line(sb, "BEGIN:VCALENDAR");
        line(sb, "VERSION:2.0");
        line(sb, "PRODID:" + PRODID + "HE");
        line(sb, "CALSCALE:GREGORIAN");
        String stamp = LocalDateTime.ofInstant(now, ZoneOffset.UTC).format(UTC_STAMP);
        for (Event e : events) {
            if (e.repeat == Repeat.HEB_MONTHLY || e.repeat == Repeat.HEB_YEARLY) {
                int i = 0;
                for (LocalDate d : hebrewDates(e, hebrewMonths)) {
                    long lenDays = e.end.toEpochDay() - e.start.toEpochDay();
                    vevent(sb, e, e.id + "-" + (i++), stamp, d, d.plusDays(lenDays), null);
                }
            } else vevent(sb, e, String.valueOf(e.id), stamp, e.start, e.end, rrule(e));
        }
        line(sb, "END:VCALENDAR");
        return sb.toString();
    }

    private static final java.util.List<String> BYDAY = java.util.Arrays.asList("SU", "MO", "TU", "WE", "TH", "FR", "SA");
    private static final java.util.regex.Pattern BYDAY_LIST = java.util.regex.Pattern.compile("BYDAY=([^;]*)");

    /** The days of a rule's BYDAY as bits (Sunday = bit 0): 0 when it has none, -1 when it names anything but plain days (like 1MO: the first Monday). */
    private static int byDayMask(String rule) {
        java.util.regex.Matcher m = BYDAY_LIST.matcher(rule);
        if (!m.find()) return 0;
        int mask = 0;
        for (String d : m.group(1).split(",")) {
            int i = BYDAY.indexOf(d);
            if (i < 0) return -1;
            mask |= 1 << i;
        }
        return mask;
    }

    private static String rrule(Event e) {
        switch (e.repeat) {
            case DAILY: return "FREQ=DAILY";
            case WEEKLY: return "FREQ=WEEKLY";
            case DAYS: {
                StringBuilder days = new StringBuilder();
                for (int i = 0; i < 7; i++) if ((e.days >> i & 1) != 0) days.append(days.length() == 0 ? "" : ",").append(BYDAY.get(i));
                return "FREQ=WEEKLY;BYDAY=" + days;
            }
            case GREG_MONTHLY: return "FREQ=MONTHLY";
            case GREG_YEARLY: return "FREQ=YEARLY";
            default: return null;
        }
    }

    private static void vevent(StringBuilder sb, Event e, String uid, String stamp, LocalDate from, LocalDate to, String rrule) {
        line(sb, "BEGIN:VEVENT");
        line(sb, "UID:" + uid + "@galaxyjewishcalendar.revived");
        line(sb, "DTSTAMP:" + stamp);
        line(sb, "DTSTART:" + LocalDateTime.of(from, java.time.LocalTime.of(e.startMin / 60, e.startMin % 60)).format(STAMP));
        line(sb, "DTEND:" + LocalDateTime.of(to, java.time.LocalTime.of(e.endMin / 60, e.endMin % 60)).format(STAMP));
        line(sb, "SUMMARY:" + escape(e.title));
        if (rrule != null) line(sb, "RRULE:" + rrule);
        line(sb, "X-GJC-SHABBAT:" + (e.shabbat ? "1" : "0")); // ours: other calendars ignore it. Always written, so a file of ours without it is from before the switch existed
        if (e.reminder > 0 && e.reminder < Event.REMINDER_MINUTES.length) {
            line(sb, "BEGIN:VALARM");
            line(sb, "ACTION:DISPLAY");
            line(sb, "DESCRIPTION:" + escape(e.title));
            line(sb, "TRIGGER:" + trigger(Event.REMINDER_MINUTES[e.reminder]));
            line(sb, "END:VALARM");
        }
        line(sb, "END:VEVENT");
    }

    private static String trigger(int minutesBefore) {
        if (minutesBefore == 0) return "PT0S";
        if (minutesBefore % 1440 == 0) return "-P" + (minutesBefore / 1440) + "D";
        if (minutesBefore % 60 == 0) return "-PT" + (minutesBefore / 60) + "H";
        return "-PT" + minutesBefore + "M";
    }

    static String escape(String s) {
        return s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace("\r\n", "\\n").replace("\n", "\\n");
    }

    static String unescape(String s) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                out.append(n == 'n' || n == 'N' ? '\n' : n);
            } else out.append(c);
        }
        return out.toString();
    }

    /** One content line, folded at 75 bytes (UTF-8) as the format requires, ended with CRLF. */
    private static void line(StringBuilder sb, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        if (bytes.length <= 75) { sb.append(text).append("\r\n"); return; }
        int start = 0, limit = 75;
        while (start < bytes.length) {
            int end = Math.min(bytes.length, start + limit);
            while (end < bytes.length && (bytes[end] & 0xC0) == 0x80) end--; // never cut inside a multi-byte character
            sb.append(new String(bytes, start, end - start, StandardCharsets.UTF_8)).append("\r\n");
            start = end;
            if (start < bytes.length) sb.append(' ');
            limit = 74; // the leading space counts
        }
    }

    // ---------- import ----------
    public static final class Imported {
        public final List<Event> events = new ArrayList<>();
        /** Events that had a repeat this app cannot keep (every 2 weeks, ends after N times...): imported as a single event. */
        public int simplifiedRepeats;
        /** Blocks that could not be read at all. */
        public int unreadable;
        /** Cancelled events and changed occurrences of a repeating event: read, and left out on purpose. */
        public int skipped;
    }

    /** The properties of one VEVENT block that the import uses. A date carries its time zone ({@code TZID}) when the file names one. */
    private static final class Block {
        String summary, rrule, trigger, duration;
        Stamp start, end;
        /** A cancelled event or one changed occurrence of a repeating event: left out (the repeating event itself is imported). */
        boolean skipped;
        boolean hasExdate, shabbat;
    }

    /** A date or date-time value, whether it is a whole day, and the zone the file gave it (null = none, taken as local time). */
    private static final class Stamp {
        final String value;
        final boolean dateOnly;
        final ZoneId zone;
        Stamp(String name, String value) {
            String n = name.toUpperCase(java.util.Locale.ROOT);
            this.value = value;
            this.dateOnly = n.contains("VALUE=DATE") && !n.contains("DATE-TIME");
            ZoneId z = null;
            for (String part : name.split(";")) {
                if (!part.toUpperCase(java.util.Locale.ROOT).startsWith("TZID=")) continue;
                try { z = ZoneId.of(part.substring(5).replace("\"", "")); } catch (java.time.DateTimeException unknown) { /* a name like "Israel Standard Time": taken as local time */ }
            }
            this.zone = z;
        }
    }

    private static final String PRODID = "-//Galaxy Jewish Calendar Revived//";

    public static Imported read(String text, ZoneId zone) {
        Imported result = new Imported();
        boolean in = false, inAlarm = false, ours = false; // ours: a file of this app; its events without the Shabbat line are from before the switch, and rang on Shabbat
        Block b = null;
        for (String raw : unfold(text)) {
            String upper = raw.toUpperCase(java.util.Locale.ROOT);
            if (upper.equals("BEGIN:VEVENT")) { in = true; inAlarm = false; b = new Block(); b.shabbat = ours; continue; }
            if (!in) { if (upper.startsWith("PRODID:")) ours = raw.substring(7).trim().startsWith(PRODID); continue; }
            if (upper.equals("BEGIN:VALARM")) { inAlarm = true; continue; }
            if (upper.equals("END:VALARM")) { inAlarm = false; continue; }
            if (upper.equals("END:VEVENT")) {
                in = false;
                Event e = b.skipped ? null : build(b, zone, result);
                if (b.skipped) result.skipped++;
                else if (e == null) result.unreadable++;
                else result.events.add(e);
                continue;
            }
            int colon = raw.indexOf(':');
            if (colon < 0) continue;
            String name = raw.substring(0, colon), value = raw.substring(colon + 1);
            String key = (name.contains(";") ? name.substring(0, name.indexOf(';')) : name).toUpperCase(java.util.Locale.ROOT);
            if (inAlarm) { if (key.equals("TRIGGER") && b.trigger == null) b.trigger = value; continue; }
            switch (key) {
                case "SUMMARY": b.summary = unescape(value); break;
                case "DTSTART": b.start = new Stamp(name, value); break;
                case "DTEND": b.end = new Stamp(name, value); break;
                case "DURATION": b.duration = value; break;
                case "RRULE": b.rrule = value; break;
                case "X-GJC-SHABBAT": b.shabbat = value.trim().equals("1"); break;
                case "EXDATE": b.hasExdate = true; break;
                case "RECURRENCE-ID": b.skipped = true; break;
                case "STATUS": if (value.trim().equalsIgnoreCase("CANCELLED")) b.skipped = true; break;
                default: break;
            }
        }
        return result;
    }

    static List<String> unfold(String text) {
        List<String> out = new ArrayList<>();
        for (String l : text.split("\r?\n", -1)) {
            if ((l.startsWith(" ") || l.startsWith("\t")) && !out.isEmpty()) out.set(out.size() - 1, out.get(out.size() - 1) + l.substring(1));
            else out.add(l);
        }
        return out;
    }

    /** The years an imported event may be in: the date pickers stop there, and a year such as 0000 would crash the event form. */
    private static final int MIN_YEAR = 1900, MAX_YEAR = 2200;

    private static Event build(Block b, ZoneId zone, Imported result) {
        if (b.start == null) return null;
        try {
            boolean allDay = b.start.dateOnly;
            LocalDateTime s = parseStamp(b.start, zone);
            LocalDateTime e;
            long length = b.duration == null ? -1 : durationMinutes(b.duration);
            if (b.end != null) e = parseStamp(b.end, zone);
            else if (length >= 0) e = s.plusMinutes(length);
            else e = allDay ? s.plusDays(1) : s;
            int startMin = s.getHour() * 60 + s.getMinute(), endMin;
            LocalDate endDate;
            if (allDay) { // all-day end is the day after the last day
                endDate = e.toLocalDate().minusDays(1);
                if (endDate.isBefore(s.toLocalDate())) endDate = s.toLocalDate();
                endMin = 23 * 60 + 59;
            } else {
                endDate = e.toLocalDate();
                endMin = e.getHour() * 60 + e.getMinute();
                if (e.isBefore(s)) { endDate = s.toLocalDate(); endMin = startMin; }
            }
            if (s.getYear() < MIN_YEAR || endDate.getYear() > MAX_YEAR || endDate.getYear() < MIN_YEAR || s.getYear() > MAX_YEAR) return null;
            Repeat rep = Repeat.ONCE;
            boolean simplified = false;
            int byDay = 0;
            if (b.rrule != null) {
                String r = b.rrule.toUpperCase(java.util.Locale.ROOT);
                boolean weekly = r.contains("FREQ=WEEKLY");
                byDay = weekly ? byDayMask(r) : r.contains("BYDAY=") ? -1 : 0; // days of the week are kept for a weekly rule only
                boolean complex = r.contains("COUNT=") || r.contains("UNTIL=") || byDay < 0 || r.contains("BYMONTHDAY=") || r.contains("BYSETPOS=")
                        || (r.contains("INTERVAL=") && !r.contains("INTERVAL=1;") && !r.endsWith("INTERVAL=1"));
                if (r.contains("FREQ=DAILY")) rep = Repeat.DAILY;
                else if (weekly) {
                    if (byDay > 0) byDay = turned(byDay, java.time.temporal.ChronoUnit.DAYS.between(dateAsWritten(b.start), s.toLocalDate()));
                    rep = byDay > 0 && byDay != Event.dayBit(s.toLocalDate()) ? Repeat.DAYS : Repeat.WEEKLY;
                }
                else if (r.contains("FREQ=MONTHLY")) rep = Repeat.GREG_MONTHLY;
                else if (r.contains("FREQ=YEARLY")) rep = Repeat.GREG_YEARLY;
                simplified = complex || rep == Repeat.ONCE || b.hasExdate; // skipped dates cannot be kept either
                if (complex || rep == Repeat.ONCE) rep = Repeat.ONCE;
            }
            if (simplified) result.simplifiedRepeats++;
            Event ev = new Event(0, Event.clip(b.summary), s.toLocalDate(), startMin, endDate, endMin, rep, allDay ? 0 : reminderIndex(b.trigger)); // an all-day event's "before" would ring at midnight
            ev.shabbat = b.shabbat;
            if (rep == Repeat.DAYS) { ev.days = byDay; ev.alignStart(); }
            return ev;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    /** The date as the file writes it, in the file's own time zone: the one its BYDAY days go with. */
    private static LocalDate dateAsWritten(Stamp st) { return LocalDate.parse(st.value.trim().substring(0, 8), java.time.format.DateTimeFormatter.BASIC_ISO_DATE); }

    /** The days of the week in {@code mask}, moved {@code by} days on: the event's time falls on another date here. */
    private static int turned(int mask, long by) {
        int n = (int) Math.floorMod(by, 7L);
        return ((mask << n) | (mask >> (7 - n))) & ZmanReminder.EVERY_DAY;
    }

    private static LocalDateTime parseStamp(Stamp st, ZoneId zone) {
        String s = st.value;
        if (st.dateOnly || s.length() == 8) return LocalDate.parse(s.substring(0, 8), DateTimeFormatter.BASIC_ISO_DATE).atStartOfDay();
        LocalDateTime t = LocalDateTime.parse(s.substring(0, 15), STAMP);
        if (s.endsWith("Z")) return t.atZone(ZoneOffset.UTC).withZoneSameInstant(zone).toLocalDateTime();
        if (st.zone != null) return t.atZone(st.zone).withZoneSameInstant(zone).toLocalDateTime();
        return t; // floating: shown at the same clock time
    }

    private static final java.util.regex.Pattern DURATION = java.util.regex.Pattern.compile("P(?:(\\d+)W)?(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?)?");

    /** An iCalendar duration ("PT1H30M", "P1D", "P1W"; a sign is ignored) in minutes, or -1 when the text is not one. */
    static long durationMinutes(String text) {
        java.util.regex.Matcher m = DURATION.matcher(text.trim().toUpperCase(java.util.Locale.ROOT).replace("-", "").replace("+", ""));
        if (!m.matches()) return -1;
        long minutes = 0;
        long[] unit = {10080, 1440, 60, 1};
        for (int i = 0; i < unit.length; i++) if (m.group(i + 1) != null) minutes += Long.parseLong(m.group(i + 1)) * unit[i];
        return minutes;
    }

    /** Closest of our reminder choices for an iCalendar trigger ("-PT15M", "-P1D", "PT0S"); 0 (none) when there is no usable trigger. */
    static int reminderIndex(String trigger) {
        if (trigger == null) return 0;
        String t = trigger.trim().toUpperCase(java.util.Locale.ROOT);
        boolean before = t.startsWith("-");
        if (!before && !t.equals("PT0S") && !t.equals("P0D")) return 0; // after the start: not supported
        long minutes = durationMinutes(t);
        if (minutes < 0) return 0;
        int best = 0;
        long bestDiff = Long.MAX_VALUE;
        for (int i = 1; i < Event.REMINDER_MINUTES.length; i++) {
            long d = Math.abs(Event.REMINDER_MINUTES[i] - minutes);
            if (d < bestDiff) { bestDiff = d; best = i; }
        }
        return best;
    }
}
