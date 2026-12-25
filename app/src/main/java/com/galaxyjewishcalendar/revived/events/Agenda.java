package com.galaxyjewishcalendar.revived.events;

import com.galaxyjewishcalendar.revived.calendar.HolidayInfo;
import com.galaxyjewishcalendar.revived.calendar.WeekPortion;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;

/**
 * What the search page lists: the coming days that have a holiday, a weekly portion or an event, and the same found by name.
 * One instance per opening of the page: what it works out about a day or an event is kept while the person types.
 */
public final class Agenda {
    public enum Scope { ALL, EVENTS, HOLIDAYS, PORTIONS }

    /** Before anything is typed the list comes this many dates at a time, with no last date. */
    public static final int PAGE = 10;
    /** A search shows at most this many events (a title like "א" could match thousands of imported ones). */
    public static final int MAX_EVENTS = 200;
    /**
     * A search looks a year ahead for a portion, and further only when that finds nothing (two portions read together can be years
     * away, and so can פורים קטן).
     */
    private static final int FAR_SEARCH = 4 * 366, PORTION_SEARCH = 396;
    private static final Pattern MARKS = Pattern.compile("[׳״'\"]"), VAVS = Pattern.compile("ו{2,}"), YODS = Pattern.compile("י{2,}"), VOWELS = Pattern.compile("[וי]");
    private static final Set<String> FASTS = new HashSet<>(Arrays.asList("צום גדליה", "יום כיפור", "עשרה בטבת", "תענית אסתר", "שבעה עשר בתמוז", "תשעה באב"));

    /** A holiday that starts on a row's date and lasts until {@link #last} (the same day for most). */
    public static final class Holiday {
        public final String name, kind;
        public final LocalDate last;
        Holiday(String name, String kind, LocalDate last) { this.name = name; this.kind = kind; this.last = last; }
    }

    /** One date and what is listed on it. */
    public static final class Row {
        public final LocalDate date;
        /** A one-time event that is over (only a search shows those). */
        public final boolean past;
        public final List<Holiday> holidays = new ArrayList<>();
        /** "פרשת ויחי" on a Shabbat, or null. */
        public String portion;
        public final List<Event> events = new ArrayList<>();
        Row(LocalDate date, boolean past) { this.date = date; this.past = past; }
        public int count() { return holidays.size() + events.size() + (portion == null ? 0 : 1); }
    }

    private static final class Hit {
        final LocalDate date;
        final Event event;
        final boolean past;
        Hit(LocalDate date, Event event, boolean past) { this.date = date; this.event = event; this.past = past; }
    }

    private final LocalDate today;
    private final List<Event> events;
    private final Map<LocalDate, HolidayInfo> infos = new HashMap<>();
    private final Map<LocalDate, String> portions = new HashMap<>();
    private final Map<Event, LocalDate> nexts = new HashMap<>();
    private final Map<Event, String> titles = new HashMap<>();
    private boolean cut, more;

    public Agenda(LocalDate today, List<Event> events) {
        this.today = today;
        this.events = events;
    }

    /**
     * With an empty {@code query}, the first {@code dates} coming dates; otherwise everything that has every word typed in its name
     * (any order). Upcoming rows come first, soonest first, then the one-time events that are over, latest first.
     */
    public List<Row> list(String query, Scope scope, int dates) {
        cut = more = false;
        String typed = plain(query);
        String[] words = typed.isEmpty() ? new String[0] : typed.split("\\s+");
        boolean search = words.length > 0, all = scope == Scope.ALL;
        TreeMap<LocalDate, Row> coming = new TreeMap<>(), past = new TreeMap<>(Collections.reverseOrder());
        // nothing typed: look further and further until the dates asked for are there, and one more (events alone need no looking: each has its next)
        for (int days = 60; ; days *= 2) {
            coming.clear();
            if (all || scope == Scope.EVENTS) addEvents(words, all && !search, days, coming, past);
            if (all || scope == Scope.HOLIDAYS) addHolidays(words, search ? FAR_SEARCH : days, coming);
            if ((all || scope == Scope.PORTIONS) && !addPortions(words, all && !search, search ? PORTION_SEARCH : days, coming) && search)
                addPortions(words, false, FAR_SEARCH, coming);
            if (search || scope == Scope.EVENTS || coming.size() > dates) break;
        }
        List<Row> out = new ArrayList<>(coming.values());
        if (!search && out.size() > dates) {
            more = true;
            return new ArrayList<>(out.subList(0, dates));
        }
        out.addAll(past.values());
        return out;
    }

    /** The last {@link #list} has further dates. */
    public boolean more() { return more; }

    /** The last {@link #list} left events out ({@link #MAX_EVENTS}). */
    public boolean cut() { return cut; }

    /** Something is typed: marks and spaces alone are not. */
    public static boolean isSearch(String query) { return !plain(query).isEmpty(); }

    /**
     * {@code byDay}: every day of the next {@code days} an event falls on (a daily one, one on chosen days and a long one only the
     * first time, so they do not fill the page). Otherwise each event once, at its next date.
     */
    private void addEvents(String[] words, boolean byDay, int days, Map<LocalDate, Row> coming, Map<LocalDate, Row> past) {
        List<Hit> hits = new ArrayList<>();
        for (Event e : events) {
            String title = titles.get(e);
            if (title == null) titles.put(e, title = plain(e.title == null ? "" : e.title));
            if (!matches(words, title)) continue;
            if (byDay) {
                boolean once = e.repeat == Event.Repeat.ONCE || e.repeat == Event.Repeat.DAILY || e.repeat == Event.Repeat.DAYS;
                for (int i = 0; i < days; i++) {
                    LocalDate d = today.plusDays(i);
                    if (!e.occursOn(d)) continue;
                    hits.add(new Hit(d, e, false));
                    if (once) break;
                }
            } else {
                LocalDate d = next(e);
                if (d != null) hits.add(new Hit(d, e, false));
                else if (words.length > 0 && e.repeat == Event.Repeat.ONCE) hits.add(new Hit(e.start, e, true));
            }
        }
        Comparator<Hit> order = Comparator.comparing((Hit h) -> h.past)
                .thenComparingLong(h -> h.past ? -h.date.toEpochDay() : h.date.toEpochDay()).thenComparingInt(h -> h.event.startMin);
        hits.sort(order);
        cut = words.length > 0 && hits.size() > MAX_EVENTS;
        for (Hit h : hits.subList(0, cut ? MAX_EVENTS : hits.size())) row(h.past ? past : coming, h.date, h.past).events.add(h.event);
    }

    /** Today when it is on today, else its next start; null when it will not come again. */
    private LocalDate next(Event e) {
        if (!nexts.containsKey(e)) {
            LocalDate d = today;
            if (!e.occursOn(today)) {
                LocalDateTime s = e.nextStartAfter(today.atStartOfDay());
                d = s == null ? null : s.toLocalDate();
            }
            nexts.put(e, d);
        }
        return nexts.get(e);
    }

    /** A holiday of several days is one item, on its first day. A search gives each holiday's next time only. */
    private void addHolidays(String[] words, int days, Map<LocalDate, Row> coming) {
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < days; i++) {
            LocalDate d = today.plusDays(i);
            HolidayInfo info = info(d);
            for (int n = 0; n < info.names.size(); n++) {
                String full = info.names.get(n), key = festival(full);
                if (i > 0 && on(d.minusDays(1), key)) continue; // it started earlier
                LocalDate last = d;
                StringBuilder names = new StringBuilder(searched(full)); // every day's name: "ח׳ חנוכה" and "ראש השנה ב׳" are inner days
                while (on(last.plusDays(1), key)) {
                    last = last.plusDays(1);
                    for (String other : info(last).names) if (festival(other).equals(key)) names.append(' ').append(searched(other));
                }
                if (words.length > 0 && (!named(words, names.toString()) || !seen.add(key))) continue;
                row(coming, d, false).holidays.add(new Holiday(key, info.kinds.get(n), last));
            }
        }
    }

    /** {@code listedOnly}: the portion only on the Shabbatot that are on the page for something else. */
    private boolean addPortions(String[] words, boolean listedOnly, int days, Map<LocalDate, Row> coming) {
        Set<String> seen = new HashSet<>();
        for (LocalDate d = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SATURDAY)); d.isBefore(today.plusDays(days)); d = d.plusWeeks(1)) {
            if (listedOnly && !coming.containsKey(d)) continue;
            String p = portion(d);
            if (p.isEmpty()) continue;
            if (words.length > 0 && (!named(words, plain(p)) || !seen.add(p.split(" · ")[0]))) continue;
            row(coming, d, false).portion = p;
        }
        return !seen.isEmpty();
    }

    private static Row row(Map<LocalDate, Row> rows, LocalDate d, boolean past) {
        Row r = rows.get(d);
        if (r == null) rows.put(d, r = new Row(d, past));
        return r;
    }

    private HolidayInfo info(LocalDate d) {
        HolidayInfo i = infos.get(d);
        if (i == null) infos.put(d, i = HolidayInfo.of(d.getYear(), d.getMonthValue(), d.getDayOfMonth()));
        return i;
    }

    private String portion(LocalDate shabbat) {
        String p = portions.get(shabbat);
        if (p == null) {
            String w = WeekPortion.of(shabbat);
            portions.put(shabbat, p = w == null ? "" : "פרשת " + w);
        }
        return p;
    }

    private boolean on(LocalDate d, String key) {
        for (String n : info(d).names) if (festival(n).equals(key)) return true;
        return false;
    }

    /** The name a holiday of several days goes by as a whole: "ג׳ חנוכה" is "חנוכה". */
    static String festival(String name) {
        if (name.endsWith(" חנוכה") && !name.equals("ערב חנוכה")) return "חנוכה";
        return name.startsWith("ראש השנה") ? "ראש השנה" : name;
    }

    /** What a search looks in for a holiday: its name, the other ways people write it, and "צום" for a fast. */
    private static String searched(String name) {
        String also = "";
        if (name.equals("ל״ג לעומר")) also = " ל״ג בעומר";
        else if (name.equals("תשעה באב")) also = " ט׳ באב";
        else if (name.equals("שבעה עשר בתמוז")) also = " י״ז בתמוז";
        else if (name.equals("עשרה בטבת")) also = " י׳ בטבת";
        return plain(name + also + (FASTS.contains(name) ? " צום" : ""));
    }

    /** Letters only as they matter to a search: no geresh or quotes, a maqaf is a space, a doubled ו or י is one, no case. */
    static String plain(String s) {
        String t = MARKS.matcher(s.toLowerCase(Locale.ROOT)).replaceAll("").replace('־', ' ').replace('-', ' ');
        return YODS.matcher(VAVS.matcher(t).replaceAll("ו")).replaceAll("י").trim();
    }

    /**
     * Like {@link #matches}, for a holiday's or portion's name, which is also written with or without ו and י (מצורע, מצרע). Only a
     * word that keeps three letters without them is compared that way: shorter ones would match anything.
     */
    private static boolean named(String[] words, String text) {
        String bare = VOWELS.matcher(text).replaceAll("");
        for (String w : words) {
            if (text.contains(w)) continue;
            String b = VOWELS.matcher(w).replaceAll("");
            if (b.length() < 3 || !bare.contains(b)) return false;
        }
        return true;
    }

    private static boolean matches(String[] words, String text) {
        for (String w : words) if (!text.contains(w)) return false;
        return true;
    }
}
