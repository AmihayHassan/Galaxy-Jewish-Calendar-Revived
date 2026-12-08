package com.galaxyjewishcalendar.revived.zmanim;

import com.galaxyjewishcalendar.revived.calendar.ShabbatLine;
import com.kosherjava.zmanim.util.GeoLocation;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** The rows of the "times of day" screen for one day, in order, as in the final design. */
public final class ZmanimRows {
    private ZmanimRows() {}

    public static final class Row {
        /** "H:mm" or "--:--" when the sun does not reach this angle. */
        public final String time;
        /** Minutes after midnight, or -1 when there is no time. */
        public final int minutes;
        public final String name, sub;
        /** "", "sun", "mid", "set", "night", "night2" or "dark": the muted tint of key moments. */
        public final String kind;
        /** Heading shown above this row ("יום", "ערב") or an empty string. */
        public final String section;
        /** Stable id of the time, as saved in a reminder (the order and the names may change, this does not). */
        public final String key;
        /** The moment itself, or -1 when there is none. */
        public final long millis;

        Row(String time, int minutes, String name, String sub, String kind, String section, String key, long millis) {
            this.time = time; this.minutes = minutes; this.name = name; this.sub = sub; this.kind = kind; this.section = section; this.key = key; this.millis = millis;
        }
    }

    /** Ends the key of the sun rows that account for the place's elevation: shown only where that changes the minute, and always right after their main row. */
    public static final String VISIBLE = "Visible";

    /** {@code seen}, or null when it falls in the same minute as {@code seaLevel} (both are already rounded to the minute). */
    private static Date differs(Date seen, Date seaLevel) {
        return seen != null && seaLevel != null && seen.getTime() / 60000 == seaLevel.getTime() / 60000 ? null : seen;
    }

    /** The reminder-only time "candle lighting" (when Shabbat or a holiday starts): it exists only on the day before one. */
    public static final String CANDLES = "candles";
    public static final String CANDLES_NAME = "הדלקת נרות";

    /** Candle lighting of this date as a row, or null when no Shabbat or holiday starts that evening. */
    public static Row candles(LocalDate day, GeoLocation where, int candleMinutes) {
        ShabbatLine.Moment m = ShabbatLine.of(day.getYear(), day.getMonthValue(), day.getDayOfMonth());
        if (m == null || !m.entering) return null;
        long t = MomentTimes.millis(m, day, where, candleMinutes);
        int minutes = -1;
        if (t >= 0) {
            Calendar c = Calendar.getInstance(TimeZone.getTimeZone(where.getZoneId()));
            c.setTimeInMillis(t);
            minutes = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        }
        return new Row(t < 0 ? "--:--" : MomentTimes.time(m, day, where, candleMinutes), minutes, CANDLES_NAME, m.label, "set", "", CANDLES, t);
    }

    public static List<Row> of(LocalDate day, GeoLocation where) {
        TimeZone tz = TimeZone.getTimeZone(where.getZoneId());
        OrHaChaimCalendar z = new OrHaChaimCalendar(where);
        z.setLocalDate(day);
        SimpleDateFormat f = new SimpleDateFormat("H:mm", Locale.US);
        f.setTimeZone(tz);
        Calendar tmp = Calendar.getInstance(tz);

        Date midnight = z.getChatzos() == null ? null : new Date(z.getChatzos().getTime() + 12L * 3600000L);
        Object[][] spec = {
            {z.getAlosHashachar(), "עלות השחר", "72 דקות זמניות לפני הנץ", "", "", "alot"},
            {z.getMisheyakir(), "טלית ותפילין", "6 דקות זמניות אחרי עלות השחר", "", "", "tallit"},
            {z.getSunrise(), "הנץ החמה", "זריחה מישורית (גובה פני הים)", "sun", "", "netz"},
            {differs(z.getVisibleSunrise(), z.getSunrise()), "הנץ החמה", "זריחה הנראית (לפי גובה המקום)", "", "", "netz" + VISIBLE}, // always right after the main row, even where it is earlier on the clock
            {z.getSofZmanShmaMGA(), "סוף זמן שמע", "מגן אברהם", "", "", "shmaMga"},
            {z.getSofZmanShmaGRA(), "סוף זמן שמע", "לשיטת הגר״א ובעל התניא", "", "", "shmaGra"},
            {z.getSofZmanTfilaMGA(), "סוף זמן תפילה", "מגן אברהם", "", "", "tfilaMga"},
            {z.getSofZmanTfilaGRA(), "סוף זמן תפילה", "לשיטת הגר״א ובעל התניא", "", "", "tfilaGra"},
            {z.getChatzos(), "חצות היום", "אמצע היום (מהנץ עד השקיעה)", "mid", "יום", "chatzot"},
            {z.getMinchaGedola(), "מנחה גדולה", "30 דקות זמניות אחרי חצות", "", "", "minchaG"},
            {z.getMinchaKetana(), "מנחה קטנה", "9.5 שעות זמניות", "", "", "minchaK"},
            {z.getPlagHamincha(), "פלג המנחה", "1.25 שעות זמניות לפני צאת הכוכבים", "", "", "plag"},
            {z.getSunset(), "שקיעה", "שקיעה מישורית (גובה פני הים)", "set", "ערב", "shkia"},
            {differs(z.getVisibleSunset(), z.getSunset()), "שקיעה", "שקיעה הנראית (לפי גובה המקום)", "", "", "shkia" + VISIBLE},
            {z.getTzais(), "צאת הכוכבים", "13.5 דקות זמניות אחרי השקיעה", "night", "", "tzeit"},
            {z.getTzais72(), "צאת הכוכבים · רבינו תם", "72 דקות זמניות אחרי השקיעה", "night2", "", "tzeitRt"},
            {midnight, "חצות הלילה", "", "dark", "", "chatzotNight"},
        };
        List<Row> rows = new ArrayList<>();
        for (Object[] s : spec) {
            Date d = (Date) s[0];
            if (d == null && ((String) s[5]).endsWith(VISIBLE)) continue; // same minute as the sea-level row: shown once
            String time = "--:--";
            int minutes = -1;
            if (d != null) {
                time = f.format(d);
                tmp.setTime(d);
                minutes = tmp.get(Calendar.HOUR_OF_DAY) * 60 + tmp.get(Calendar.MINUTE);
            }
            rows.add(new Row(time, minutes, (String) s[1], (String) s[2], (String) s[3], (String) s[4], (String) s[5], d == null ? -1 : d.getTime()));
        }
        return Collections.unmodifiableList(rows);
    }
}
