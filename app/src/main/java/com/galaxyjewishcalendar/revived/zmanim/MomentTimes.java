package com.galaxyjewishcalendar.revived.zmanim;

import com.galaxyjewishcalendar.revived.calendar.ShabbatLine;
import com.kosherjava.zmanim.util.GeoLocation;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** The time that goes with the home-card line: candle lighting when Shabbat or a holiday starts, stars out when it ends. */
public final class MomentTimes {
    private MomentTimes() {}

    /** "H:mm", or an empty string when the sun does not rise or set (far north). */
    public static String time(ShabbatLine.Moment m, LocalDate day, GeoLocation where, int candleMinutes) {
        TimeZone tz = where.getTimeZone();
        Calendar c = Calendar.getInstance(tz);
        c.clear();
        c.set(day.getYear(), day.getMonthValue() - 1, day.getDayOfMonth(), 12, 0);
        OrHaChaimCalendar z = new OrHaChaimCalendar(where);
        z.setCalendar(c);
        Date t = m.entering ? z.getCandleLighting(candleMinutes) : z.getTzais();
        if (t == null) return "";
        SimpleDateFormat f = new SimpleDateFormat("H:mm", Locale.US);
        f.setTimeZone(tz);
        return f.format(t);
    }
}
