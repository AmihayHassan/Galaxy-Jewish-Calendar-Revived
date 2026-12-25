package com.galaxyjewishcalendar.revived.zmanim;

import com.galaxyjewishcalendar.revived.calendar.ShabbatLine;
import com.kosherjava.zmanim.util.GeoLocation;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.Date;
import java.util.Locale;

/** The time that goes with a home-card line: candle lighting when Shabbat or a holiday starts, stars out when it ends; dawn or sunset when a fast starts. */
public final class MomentTimes {
    private MomentTimes() {}

    /** The moment itself, or -1 when the sun does not rise or set (far north). */
    public static long millis(ShabbatLine.Moment m, LocalDate day, GeoLocation where, int candleMinutes) {
        OrHaChaimCalendar z = new OrHaChaimCalendar(where);
        z.setLocalDate(day);
        Date t;
        switch (m.at) {
            case CANDLES: t = z.getCandleLighting(candleMinutes); break;
            case DAWN: t = z.getAlosHashachar(); break;
            case SUNSET: t = z.getSunset(); break;
            default: t = z.getTzais();
        }
        return t == null ? -1 : t.getTime();
    }

    /** "H:mm", or an empty string when the sun does not rise or set (far north). */
    public static String time(ShabbatLine.Moment m, LocalDate day, GeoLocation where, int candleMinutes) {
        long t = millis(m, day, where, candleMinutes);
        if (t < 0) return "";
        SimpleDateFormat f = new SimpleDateFormat("H:mm", Locale.US);
        f.setTimeZone(java.util.TimeZone.getTimeZone(where.getZoneId()));
        return f.format(new Date(t));
    }

    /** "כניסת הצום 5:08", "צאת הצום 19:01": each moment that has a time, words then time. */
    public static java.util.List<String> parts(java.util.List<ShabbatLine.Moment> ms, LocalDate day, GeoLocation where, int candleMinutes) {
        java.util.List<String> out = new java.util.ArrayList<>();
        for (ShabbatLine.Moment m : ms) {
            String t = time(m, day, where, candleMinutes);
            if (!t.isEmpty()) out.add(m.label + " " + t);
        }
        return out;
    }

    /** The moments on one line: "כניסת הצום 5:08 · צאת הצום 19:01". Empty when none has a time. */
    public static String line(java.util.List<ShabbatLine.Moment> ms, LocalDate day, GeoLocation where, int candleMinutes) {
        return String.join(" · ", parts(ms, day, where, candleMinutes));
    }
}
