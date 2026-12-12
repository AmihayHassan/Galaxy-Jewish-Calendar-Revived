package com.galaxyjewishcalendar.revived.events;

import com.galaxyjewishcalendar.revived.calendar.HolidayInfo;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/** What the agenda page lists: the coming days that have a holiday or an event, and events found by their title. */
public final class Agenda {
    private Agenda() {}

    /** How many days the agenda looks ahead. */
    public static final int DAYS = 60;
    /** At most this many search results (a title like "א" could match thousands of imported events). */
    public static final int MAX_HITS = 200;

    /** A day with something on it. */
    public static final class Day {
        public final LocalDate date;
        public final HolidayInfo info;
        public final List<Event> events;

        Day(LocalDate date, HolidayInfo info, List<Event> events) { this.date = date; this.info = info; this.events = events; }
    }

    /** An event that matches a search, with its next date (or, when it will not come again, the date it was). */
    public static final class Hit {
        public final Event event;
        public final LocalDate date;
        public final boolean past;

        Hit(Event event, LocalDate date, boolean past) { this.event = event; this.date = date; this.past = past; }
    }

    /** The days from {@code from} (included) over {@code days} days that have a holiday or an event; events by start time. */
    public static List<Day> coming(LocalDate from, int days, List<Event> events) {
        List<Day> out = new ArrayList<>();
        for (int i = 0; i < days; i++) {
            LocalDate d = from.plusDays(i);
            HolidayInfo info = HolidayInfo.of(d.getYear(), d.getMonthValue(), d.getDayOfMonth());
            List<Event> on = new ArrayList<>();
            for (Event e : events) if (e.occursOn(d)) on.add(e);
            on.sort(Comparator.comparingInt(e -> e.startMin));
            if (!info.names.isEmpty() || !on.isEmpty()) out.add(new Day(d, info, on));
        }
        return out;
    }

    /**
     * Events whose title holds the words typed (any order, any case, extra spaces ignored). The coming ones first, soonest
     * first; then those that will not come again, latest first.
     */
    public static List<Hit> search(String query, List<Event> events, LocalDate today) {
        String[] words = query.trim().toLowerCase(Locale.ROOT).split("\\s+");
        List<Hit> coming = new ArrayList<>(), past = new ArrayList<>();
        for (Event e : events) {
            String title = e.title == null ? "" : e.title.toLowerCase(Locale.ROOT);
            boolean all = true;
            for (String w : words) if (!w.isEmpty() && !title.contains(w)) { all = false; break; }
            if (!all) continue;
            java.time.LocalDateTime next = e.nextStartAfter(today.atStartOfDay().minusSeconds(1));
            if (next != null) coming.add(new Hit(e, next.toLocalDate(), false));
            else past.add(new Hit(e, e.start, true));
        }
        coming.sort(Comparator.comparing((Hit h) -> h.date).thenComparingInt(h -> h.event.startMin));
        past.sort(Comparator.comparing((Hit h) -> h.date).reversed());
        coming.addAll(past);
        return coming.size() > MAX_HITS ? new ArrayList<>(coming.subList(0, MAX_HITS)) : coming;
    }
}
