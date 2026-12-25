package com.galaxyjewishcalendar.revived.calendar;

import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * One displayed month (Hebrew or Gregorian) as a list of cells, plus the month/year navigation rules.
 * Pure Java, no Android classes, so it is unit tested. A month is identified by its first day ("anchor").
 */
public final class MonthModel {
    public enum Mode { HEBREW, GREGORIAN }

    public static final class Cell {
        public final LocalDate date;
        public final boolean inMonth, today, selected;
        /** The day of the Omer count this date is (1..49), 0 outside it. */
        public final int omer;
        /** Weekday column, 0 = Sunday (drawn at the right edge in RTL). */
        public final int column;
        /** Big text and the small text of the other calendar. */
        public final String main, sub;
        /** Short holiday name for the cell (empty when none) and the colour class of the day ("hol", "fast", "erev", "rc", ""). */
        public final String label, kind;
        /** Full text for TalkBack: weekday, both dates, holidays. */
        public final String description;
        /** Set by the screen after building the model: at least one event happens on this day (drawn as a small dot in the corner). */
        public boolean hasEvents;
        /** Every event of the day has an alert that stays silent (Shabbat or a holiday): the mark is a ring. */
        public boolean silent;

        Cell(LocalDate date, boolean inMonth, boolean today, boolean selected, int column, String main, String sub,
             String label, String kind, String description, int omer) {
            this.omer = omer;
            this.date = date; this.inMonth = inMonth; this.today = today; this.selected = selected; this.column = column;
            this.main = main; this.sub = sub; this.label = label; this.kind = kind; this.description = description;
        }
    }

    public final Mode mode;
    public final LocalDate anchor;
    public final List<Cell> cells;
    public final int rows;
    /** Month name and year as shown in the month/year bar. */
    public final String monthTitle, yearTitle;

    private MonthModel(Mode mode, LocalDate anchor, List<Cell> cells, int rows, String monthTitle, String yearTitle) {
        this.mode = mode; this.anchor = anchor; this.cells = Collections.unmodifiableList(cells); this.rows = rows;
        this.monthTitle = monthTitle; this.yearTitle = yearTitle;
    }

    // ---------- names ----------
    private static final String[] GREG_MONTH = {"ינואר", "פברואר", "מרץ", "אפריל", "מאי", "יוני", "יולי", "אוגוסט", "ספטמבר", "אוקטובר", "נובמבר", "דצמבר"};
    private static final String[] WEEKDAY = {"ראשון", "שני", "שלישי", "רביעי", "חמישי", "שישי", "שבת"};

    /** "שני": the weekday without "יום", for a slot with little room. */
    public static String weekdayShort(LocalDate d) { return WEEKDAY[d.getDayOfWeek().getValue() % 7]; }

    public static String dayName(LocalDate d) {
        int w = d.getDayOfWeek().getValue() % 7;
        return w == 6 ? "שבת" : "יום " + WEEKDAY[w];
    }

    public static String hebrewFull(LocalDate d) { return hebrewDayMonth(d) + " " + hebrewYear(d); }

    /** "כ״ו בכסלו". */
    public static String hebrewDayMonth(LocalDate d) { return hebrewDay(d) + " " + hebrewMonth(d); }

    /** "כ״ו". */
    public static String hebrewDay(LocalDate d) { return Letters.number(new JewishDate(d).getJewishDayOfMonth()); }

    /** "בכסלו". */
    public static String hebrewMonth(LocalDate d) { return "ב" + HolidayInfo.monthName(new JewishDate(d)); }

    /** "תשפ״ז". */
    public static String hebrewYear(LocalDate d) { return Letters.number(new JewishDate(d).getJewishYear() % 1000); }

    public static String gregorianFull(LocalDate d) { return d.getDayOfMonth() + " " + gregorianMonth(d) + " " + d.getYear(); }

    /** "בדצמבר". */
    public static String gregorianMonth(LocalDate d) { return "ב" + GREG_MONTH[d.getMonthValue() - 1]; }

    /**
     * The date in the other calendar as four separate pieces: short weekday, day, month ("ב…"), year; {@code hebrew} for the Hebrew date.
     */
    public static String[] dateParts(LocalDate d, boolean hebrew) {
        return hebrew
                ? new String[] {weekdayShort(d), hebrewDay(d), hebrewMonth(d), hebrewYear(d)}
                : new String[] {weekdayShort(d), String.valueOf(d.getDayOfMonth()), gregorianMonth(d), String.valueOf(d.getYear())};
    }

    /** Every text one piece of {@link #dateParts} can take in one calendar, to give each its width once (the widest is what counts). */
    public static List<String> datePartSamples(int part, boolean hebrew) {
        List<String> out = new ArrayList<>();
        switch (part) {
            case 0: for (int i = 0; i < 7; i++) out.add(weekdayShort(LocalDate.of(2026, 12, 13).plusDays(i))); break;
            case 1:
                if (hebrew) for (int i = 1; i <= 30; i++) out.add(Letters.number(i));
                else for (int i = 1; i <= 31; i++) out.add(String.valueOf(i));
                break;
            case 2:
                if (hebrew) for (int m = 1; m <= 13; m++) out.add("ב" + HolidayInfo.monthName(new JewishDate(5784, m, 1))); // 5784 has the Adar I and II
                else for (String m : GREG_MONTH) out.add("ב" + m);
                break;
            default:
                if (hebrew) for (int y = 5700; y < 5900; y++) out.add(Letters.number(y % 1000));
                else out.add("2026");
        }
        return out;
    }

    /** Name of a holiday as it fits in a narrow cell; the bottom card shows the full name. */
    public static String shortName(String n) {
        if (n.endsWith(" חנוכה") && !n.equals("ערב חנוכה")) return "חנוכה";
        if (n.startsWith("ראש חודש")) return "ראש חודש";
        if (n.equals("ראש השנה א׳") || n.equals("ראש השנה ב׳")) return "ראש השנה";
        if (n.equals("שמיני עצרת ושמחת תורה")) return "שמיני עצרת";
        return n;
    }

    // ---------- navigation ----------
    /** First day of the month (in the given calendar) that contains {@code d}. */
    public static LocalDate monthStart(Mode mode, LocalDate d) {
        if (mode == Mode.GREGORIAN) return d.withDayOfMonth(1);
        JewishDate h = new JewishDate(d);
        return d.minusDays(h.getJewishDayOfMonth() - 1);
    }

    public static int monthLength(Mode mode, LocalDate anchor) {
        return mode == Mode.GREGORIAN ? anchor.lengthOfMonth() : new JewishDate(anchor).getDaysInJewishMonth();
    }

    /** Next (dir=1) or previous (dir=-1) month. */
    public static LocalDate shiftMonth(Mode mode, LocalDate anchor, int dir) {
        if (mode == Mode.GREGORIAN) return anchor.plusMonths(dir);
        return dir > 0 ? anchor.plusDays(monthLength(mode, anchor)) : monthStart(mode, anchor.minusDays(1));
    }

    /** The Hebrew month that a month of one year falls in, in a year that is leap or not: Adar II (13) has no plain-year twin, so it is held in Adar (12). */
    public static int hebrewMonth(int month, boolean leapYear) { return month == 13 && !leapYear ? 12 : month; }

    /** The day of a Hebrew month for a day number: day 30 in a month that has only 29 days is held on the last day. */
    public static int hebrewDay(int day, int daysInMonth) { return Math.min(day, daysInMonth); }

    /** Same month one year later/earlier (Hebrew: the same month, Adar II going to Adar in a plain year). */
    public static LocalDate shiftYear(Mode mode, LocalDate anchor, int dir) {
        if (mode == Mode.GREGORIAN) return anchor.plusYears(dir);
        JewishDate h = new JewishDate(anchor);
        int year = h.getJewishYear() + dir, month = hebrewMonth(h.getJewishMonth(), JewishDate.isJewishLeapYear(year));
        LocalDate s = anchor;
        for (int k = 0; k < 14; k++) {
            s = shiftMonth(mode, s, dir);
            JewishDate j = new JewishDate(s);
            if (j.getJewishYear() == year && j.getJewishMonth() == month) break;
        }
        return s;
    }

    /** Selected day after moving to another month: the same day number, clamped to the new month's length. */
    public static LocalDate landOn(Mode mode, LocalDate newAnchor, LocalDate selected) {
        int day = mode == Mode.GREGORIAN ? selected.getDayOfMonth() : new JewishDate(selected).getJewishDayOfMonth();
        return newAnchor.plusDays(Math.min(day, monthLength(mode, newAnchor)) - 1);
    }

    // ---------- build ----------
    public static MonthModel build(Mode mode, LocalDate anchor, LocalDate selected, LocalDate today) {
        boolean heb = mode == Mode.HEBREW;
        int len = monthLength(mode, anchor);
        int lead = anchor.getDayOfWeek().getValue() % 7; // Sunday = 0
        int rows = (lead + len + 6) / 7;
        List<Cell> cells = new ArrayList<>(rows * 7);
        for (int i = 0; i < rows * 7; i++) {
            LocalDate d = anchor.plusDays(i - lead);
            boolean in = i >= lead && i < lead + len;
            JewishDate h = new JewishDate(d);
            HolidayInfo info = HolidayInfo.of(h);
            String hebDay = Letters.glyph(h.getJewishDayOfMonth()); // a numeral alone in a cell: no marks
            String gregDay = String.valueOf(d.getDayOfMonth());
            int omer = Omer.day(d);
            String desc = dayName(d) + ", " + hebrewFull(d) + ", " + gregorianFull(d)
                    + (info.names.isEmpty() ? "" : ", " + String.join(", ", info.names))
                    + (omer > 0 ? ", " + Omer.titleWords(omer) : "");
            cells.add(new Cell(d, in, d.equals(today), d.equals(selected), i % 7, heb ? hebDay : gregDay, heb ? gregDay : hebDay,
                    info.names.isEmpty() ? "" : shortName(info.names.get(0)), info.kind, desc, omer));
        }
        JewishDate ah = new JewishDate(anchor);
        String month = heb ? HolidayInfo.monthName(ah) : GREG_MONTH[anchor.getMonthValue() - 1];
        String year = heb ? Letters.number(ah.getJewishYear() % 1000) : String.valueOf(anchor.getYear());
        return new MonthModel(mode, anchor, cells, rows, month, year);
    }
}
