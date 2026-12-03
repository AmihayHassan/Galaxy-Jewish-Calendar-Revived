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
 * Export: daily / weekly / Gregorian monthly and yearly repeats are written as real repeating events; Hebrew repeats have no standard form,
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
                if (day > MonthModel.monthLength(Mode.HEBREW, a)) continue; // no such day this month: skipped
                LocalDate d = a.plusDays(day - 1);
                if (d.isBefore(e.start)) continue;
                if (!d.isBefore(limit)) break;
                out.add(d);
            }
        } else {
            int month = js.getJewishMonth(), year = js.getJewishYear();
            for (int y = year; y <= year + months / 12 + 30; y++) {
                JewishDate j = new JewishDate();
                try { j.setJewishDate(y, month, day); } catch (IllegalArgumentException ex) { continue; } // leap-only month in a plain year
                LocalDate d = j.getLocalDate();
                JewishDate back = new JewishDate(d);
                if (back.getJewishMonth() != month || back.getJewishDayOfMonth() != day) continue; // day 30 does not exist this year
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
        line(sb, "PRODID:-//Galaxy Jewish Calendar Revived//HE");
        line(sb, "CALSCALE:GREGORIAN");
        String stamp = LocalDateTime.ofInstant(now, ZoneOffset.UTC).format(UTC_STAMP);
        for (Event e : events) {
            if (e.repeat == Repeat.HEB_MONTHLY || e.repeat == Repeat.HEB_YEARLY) {
                int i = 0;
                for (LocalDate d : hebrewDates(e, hebrewMonths)) {
                    long lenDays = e.end.toEpochDay() - e.start.toEpochDay();
                    vevent(sb, e, e.id + "-" + (i++), stamp, d, d.plusDays(lenDays), null);
                }
            } else vevent(sb, e, String.valueOf(e.id), stamp, e.start, e.end, rrule(e.repeat));
        }
        line(sb, "END:VCALENDAR");
        return sb.toString();
    }

    private static String rrule(Repeat r) {
        switch (r) {
            case DAILY: return "FREQ=DAILY";
            case WEEKLY: return "FREQ=WEEKLY";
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
        if (minutesBefore % 10080 == 0) return "-P" + (minutesBefore / 1440) + "D";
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
    }

    public static Imported read(String text, ZoneId zone) {
        Imported result = new Imported();
        List<String> lines = unfold(text);
        boolean in = false, inAlarm = false;
        String summary = null, dtstart = null, dtend = null, rrule = null, trigger = null;
        for (String raw : lines) {
            String upper = raw.toUpperCase(java.util.Locale.ROOT);
            if (upper.equals("BEGIN:VEVENT")) { in = true; inAlarm = false; summary = dtstart = dtend = rrule = trigger = null; continue; }
            if (!in) continue;
            if (upper.equals("BEGIN:VALARM")) { inAlarm = true; continue; }
            if (upper.equals("END:VALARM")) { inAlarm = false; continue; }
            if (upper.equals("END:VEVENT")) {
                in = false;
                Event e = build(summary, dtstart, dtend, rrule, trigger, zone, result);
                if (e == null) result.unreadable++; else result.events.add(e);
                continue;
            }
            int colon = raw.indexOf(':');
            if (colon < 0) continue;
            String name = raw.substring(0, colon), value = raw.substring(colon + 1);
            String key = name.contains(";") ? name.substring(0, name.indexOf(';')) : name;
            key = key.toUpperCase(java.util.Locale.ROOT);
            if (inAlarm) { if (key.equals("TRIGGER") && trigger == null) trigger = value; continue; }
            switch (key) {
                case "SUMMARY": summary = unescape(value); break;
                case "DTSTART": dtstart = name.toUpperCase(java.util.Locale.ROOT).contains("VALUE=DATE") && !name.toUpperCase(java.util.Locale.ROOT).contains("DATE-TIME") ? "D" + value : value; break;
                case "DTEND": dtend = name.toUpperCase(java.util.Locale.ROOT).contains("VALUE=DATE") && !name.toUpperCase(java.util.Locale.ROOT).contains("DATE-TIME") ? "D" + value : value; break;
                case "RRULE": rrule = value; break;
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

    private static Event build(String summary, String dtstart, String dtend, String rrule, String trigger, ZoneId zone, Imported result) {
        if (dtstart == null) return null;
        try {
            boolean allDay = dtstart.startsWith("D");
            LocalDateTime s = parseStamp(dtstart, zone);
            LocalDateTime e;
            if (dtend == null) e = allDay ? s.plusDays(1) : s;
            else e = parseStamp(dtend, zone);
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
            Repeat rep = Repeat.ONCE;
            if (rrule != null) {
                String r = rrule.toUpperCase(java.util.Locale.ROOT);
                boolean complex = r.contains("COUNT=") || r.contains("UNTIL=") || r.contains("BYDAY=") || r.contains("BYMONTHDAY=") || r.contains("BYSETPOS=")
                        || (r.contains("INTERVAL=") && !r.contains("INTERVAL=1;") && !r.endsWith("INTERVAL=1"));
                if (r.contains("FREQ=DAILY")) rep = Repeat.DAILY;
                else if (r.contains("FREQ=WEEKLY")) rep = Repeat.WEEKLY;
                else if (r.contains("FREQ=MONTHLY")) rep = Repeat.GREG_MONTHLY;
                else if (r.contains("FREQ=YEARLY")) rep = Repeat.GREG_YEARLY;
                if (complex || rep == Repeat.ONCE) { result.simplifiedRepeats++; rep = Repeat.ONCE; }
            }
            Event ev = new Event(0, summary == null ? "" : summary, s.toLocalDate(), startMin, endDate, endMin, rep, reminderIndex(trigger));
            return ev;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static LocalDateTime parseStamp(String v, ZoneId zone) {
        boolean dateOnly = v.startsWith("D");
        String s = dateOnly ? v.substring(1) : v;
        if (dateOnly || s.length() == 8) return LocalDate.parse(s.substring(0, 8), DateTimeFormatter.BASIC_ISO_DATE).atStartOfDay();
        LocalDateTime t = LocalDateTime.parse(s.substring(0, 15), STAMP);
        if (s.endsWith("Z")) return t.atZone(ZoneOffset.UTC).withZoneSameInstant(zone).toLocalDateTime();
        return t; // floating or with a time zone name: taken as local time
    }

    /** Closest of our reminder choices for an iCalendar trigger ("-PT15M", "-P1D", "PT0S"); 0 (none) when there is no usable trigger. */
    static int reminderIndex(String trigger) {
        if (trigger == null) return 0;
        String t = trigger.trim().toUpperCase(java.util.Locale.ROOT);
        boolean before = t.startsWith("-");
        if (!before && !t.equals("PT0S") && !t.equals("P0D")) return 0; // after the start: not supported
        t = t.replace("-", "").replace("+", "");
        long minutes = 0;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("P(?:(\\d+)W)?(?:(\\d+)D)?(?:T(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?)?").matcher(t);
        if (!m.matches()) return 0;
        if (m.group(1) != null) minutes += Long.parseLong(m.group(1)) * 10080;
        if (m.group(2) != null) minutes += Long.parseLong(m.group(2)) * 1440;
        if (m.group(3) != null) minutes += Long.parseLong(m.group(3)) * 60;
        if (m.group(4) != null) minutes += Long.parseLong(m.group(4));
        int best = 0;
        long bestDiff = Long.MAX_VALUE;
        for (int i = 1; i < Event.REMINDER_MINUTES.length; i++) {
            long d = Math.abs(Event.REMINDER_MINUTES[i] - minutes);
            if (d < bestDiff) { bestDiff = d; best = i; }
        }
        return best;
    }
}
