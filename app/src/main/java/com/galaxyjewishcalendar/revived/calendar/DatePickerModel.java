package com.galaxyjewishcalendar.revived.calendar;

import com.galaxyjewishcalendar.revived.calendar.MonthModel.Mode;
import com.kosherjava.zmanim.hebrewcalendar.JewishDate;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * State and rules of the "go to date" picker: one date, shown as day / month / year of either calendar. Pure Java (unit tested).
 * Hebrew months are listed in calendar order of the year, Tishrei first.
 */
public final class DatePickerModel {
    public enum Unit { DAY, WEEK, MONTH, YEAR }

    public static final String[] GREG_MONTH = {"ינואר", "פברואר", "מרץ", "אפריל", "מאי", "יוני", "יולי", "אוגוסט", "ספטמבר", "אוקטובר", "נובמבר", "דצמבר"};
    private static final int HEB_MIN = 5660, HEB_MAX = 6100, GREG_MIN = 1900, GREG_MAX = 2200;
    /** Nothing before 1 January 1900 (or before {@link #setMin}); a change that would land earlier is refused and the date stays. */
    public static final LocalDate MIN_DATE = LocalDate.of(1900, 1, 1);

    private Mode mode;
    private LocalDate date;
    private LocalDate min = MIN_DATE;

    public DatePickerModel(Mode mode, LocalDate date) { this.mode = mode; this.date = date; }

    public Mode mode() { return mode; }

    public LocalDate date() { return date; }

    public void setMode(Mode m) { mode = m; }

    /** The earliest day that can be reached (an end date cannot go before its start); null for the general limit. */
    public void setMin(LocalDate m) { min = m == null || m.isBefore(MIN_DATE) ? MIN_DATE : m; }

    /** Whether {@code d} is not before the earliest day. */
    public boolean reaches(LocalDate d) { return !d.isBefore(min); }

    public void setDate(LocalDate d) { date = d; }

    private boolean heb() { return mode == Mode.HEBREW; }

    // ---------- fields ----------
    public int day() { return heb() ? new JewishDate(date).getJewishDayOfMonth() : date.getDayOfMonth(); }

    public int dayCount() { return MonthModel.monthLength(mode, MonthModel.monthStart(mode, date)); }

    public int year() { return heb() ? new JewishDate(date).getJewishYear() : date.getYear(); }

    public String yearText(int y) { return heb() ? Letters.number(y % 1000) : String.valueOf(y); }

    public String dayText(int d) { return heb() ? Letters.glyph(d) : String.valueOf(d); } // a lone numeral in a wheel and a field: no marks (the year keeps its own)

    public List<String> monthNames() {
        List<String> out = new ArrayList<>();
        if (!heb()) {
            for (String s : GREG_MONTH) out.add(s);
            return out;
        }
        for (LocalDate s : hebrewMonthStarts(year())) out.add(HolidayInfo.monthName(new JewishDate(s)));
        return out;
    }

    public int monthIndex() {
        if (!heb()) return date.getMonthValue() - 1;
        List<LocalDate> starts = hebrewMonthStarts(year());
        return starts.indexOf(MonthModel.monthStart(Mode.HEBREW, date));
    }

    static List<LocalDate> hebrewMonthStarts(int year) {
        JewishDate first = new JewishDate();
        first.setJewishDate(year, JewishDate.TISHREI, 1);
        LocalDate s = first.getLocalDate();
        List<LocalDate> out = new ArrayList<>();
        while (new JewishDate(s).getJewishYear() == year) {
            out.add(s);
            s = MonthModel.shiftMonth(Mode.HEBREW, s, 1);
        }
        return out;
    }

    // ---------- changes ----------
    /** A change that lands before the earliest day goes to that day instead (an end date moved back stops at its start); before 1900 it is refused. */
    private void keepInRange(LocalDate before) { if (date.isBefore(min)) date = min.equals(MIN_DATE) ? before : min; }

    // ---------- what the wheels show: nothing before the earliest day ----------
    /** Whether day {@code d} of the shown month is on or after the earliest day. */
    public boolean dayVisible(int d) { return !date.plusDays(d - day()).isBefore(min); }

    /** Whether month {@code i} (as in {@link #monthIndex}) of the shown year has a day on or after the earliest day. */
    public boolean monthVisible(int i) {
        LocalDate first = heb() ? hebrewMonthStarts(year()).get(i) : LocalDate.of(date.getYear(), i + 1, 1);
        return !first.plusDays(MonthModel.monthLength(mode, first) - 1).isBefore(min);
    }

    /** Whether year {@code y} has a day on or after the earliest day. */
    public boolean yearVisible(int y) {
        if (!heb()) return !LocalDate.of(y, 12, 31).isBefore(min);
        List<LocalDate> starts = hebrewMonthStarts(y);
        LocalDate last = starts.get(starts.size() - 1);
        return !last.plusDays(MonthModel.monthLength(Mode.HEBREW, last) - 1).isBefore(min);
    }

    public void setDay(int d) {
        if (d < 1 || d > dayCount()) return;
        LocalDate keep = date;
        date = date.plusDays(d - day());
        keepInRange(keep);
    }

    public void setMonthIndex(int i) {
        LocalDate keep = date;
        monthIndex0(i);
        keepInRange(keep);
    }

    private void monthIndex0(int i) {
        if (!heb()) {
            if (i >= 0 && i < 12) date = date.withDayOfMonth(1).withMonth(i + 1).withDayOfMonth(Math.min(date.getDayOfMonth(), LocalDate.of(date.getYear(), i + 1, 1).lengthOfMonth()));
            return;
        }
        List<LocalDate> starts = hebrewMonthStarts(year());
        if (i < 0 || i >= starts.size()) return;
        date = MonthModel.landOn(Mode.HEBREW, starts.get(i), date);
    }

    public void setYear(int y) {
        LocalDate keep = date;
        year0(y);
        keepInRange(keep);
    }

    private void year0(int y) {
        if (y < (heb() ? HEB_MIN : GREG_MIN) || y > (heb() ? HEB_MAX : GREG_MAX)) return;
        if (!heb()) {
            LocalDate first = LocalDate.of(y, date.getMonthValue(), 1);
            date = first.withDayOfMonth(Math.min(date.getDayOfMonth(), first.lengthOfMonth()));
            return;
        }
        int month = MonthModel.hebrewMonth(new JewishDate(date).getJewishMonth(), JewishDate.isJewishLeapYear(y));
        List<LocalDate> starts = hebrewMonthStarts(y);
        int j = 0;
        for (int k = 0; k < starts.size(); k++) if (new JewishDate(starts.get(k)).getJewishMonth() == month) j = k;
        date = MonthModel.landOn(Mode.HEBREW, starts.get(j), date);
    }

    /** Quick jump: one day / week / month / year back (-1) or forward (+1). */
    public void jump(Unit u, int dir) {
        LocalDate keep = date;
        jump0(u, dir);
        keepInRange(keep);
    }

    private void jump0(Unit u, int dir) {
        switch (u) {
            case DAY: date = date.plusDays(dir); break;
            case WEEK: date = date.plusDays(7L * dir); break;
            case MONTH: {
                LocalDate a = MonthModel.shiftMonth(mode, MonthModel.monthStart(mode, date), dir);
                date = MonthModel.landOn(mode, a, date);
                break;
            }
            default: {
                LocalDate a = MonthModel.shiftYear(mode, MonthModel.monthStart(mode, date), dir);
                date = MonthModel.landOn(mode, a, date);
            }
        }
    }

    // ---------- typed input ----------
    /** Hebrew letters (or digits) to a number; 0 when the text is not a number. Geresh/gershayim and quotes are ignored. */
    static int parseNumber(String raw) {
        String s = raw == null ? "" : raw.replaceAll("[׳״'\"\\s]", "");
        if (s.isEmpty()) return 0;
        if (s.matches("\\d{1,4}")) return Integer.parseInt(s);
        int total = 0;
        for (char c : s.toCharArray()) {
            int v = letterValue(c);
            if (v == 0) return 0;
            total += v;
        }
        return total;
    }

    private static int letterValue(char c) {
        String order = "אבגדהוזחטיכלמנסעפצקרשת";
        int[] vals = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 20, 30, 40, 50, 60, 70, 80, 90, 100, 200, 300, 400};
        int i = order.indexOf(c);
        if (i >= 0) return vals[i];
        switch (c) { // final letters
            case 'ך': return 20;
            case 'ם': return 40;
            case 'ן': return 50;
            case 'ף': return 80;
            case 'ץ': return 90;
            default: return 0;
        }
    }

    public void typedDay(String raw) { setDay(parseNumber(raw)); }

    /** Hebrew: 5786 or 786 (also as letters); Gregorian: four digits. Anything else is ignored. */
    public void typedYear(String raw) {
        int n = parseNumber(raw);
        if (heb() && n >= 660 && n <= 1100) n += 5000;
        setYear(n);
    }

    // ---------- typing guard ----------
    private static String bare(String raw) { return raw == null ? "" : raw.replaceAll("[׳״'\"\\s]", ""); }

    private static boolean letters(String s) {
        for (char c : s.toCharArray()) if (letterValue(c) == 0) return false;
        return true;
    }

    /** True when {@code raw}, as typed so far, can still become a real day of the shown month (so 32, or 30 in February, is refused as it is typed). */
    public boolean allowsDay(String raw) {
        String s = bare(raw);
        if (s.isEmpty()) return true;
        boolean digits = s.matches("\\d+");
        if (!digits && !(heb() && letters(s))) return false;
        if (digits && s.length() > 2) return false;
        int n = parseNumber(s);
        return n >= 1 && n <= dayCount();
    }

    /** True when {@code raw}, as typed so far, can still become a year in the picker's range (Gregorian 1900-2200; Hebrew 5000-6100, also as 3 digits or letters). */
    public boolean allowsYear(String raw) {
        String s = bare(raw);
        if (s.isEmpty()) return true;
        if (s.matches("\\d+")) {
            if (s.length() > 4) return false;
            int lo = heb() ? HEB_MIN : GREG_MIN, hi = heb() ? HEB_MAX : GREG_MAX;
            for (int y = lo; y <= hi; y++) {
                String t = Integer.toString(y);
                if (t.startsWith(s) || (heb() && y >= 5660 && Integer.toString(y - 5000).startsWith(s))) return true;
            }
            return false;
        }
        return heb() && letters(s) && s.length() <= 5 && parseNumber(s) <= 1100;
    }
}
