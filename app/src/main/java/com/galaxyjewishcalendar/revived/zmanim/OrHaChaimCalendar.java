package com.galaxyjewishcalendar.revived.zmanim;

import com.kosherjava.zmanim.ComprehensiveZmanimCalendar;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Date;

/**
 * Daily times by the Or HaChaim luach (as calendar.2net.co.il / maor.orhachaim.org): everything comes from KosherJava
 * with the elevation-adjusted sun and temporal ("zmanis") minutes. The luach rounds to the nearest minute.
 *
 * The library runs with elevation on, so its 72-zmanis and GRA times follow the elevation-adjusted sun. The rows shown
 * to the user as sunrise and sunset are the true sea-level ones; the elevation-adjusted ones are the "visible" rows.
 */
public class OrHaChaimCalendar {
    private static final Duration HALF_MINUTE = Duration.ofSeconds(30);
    private final ComprehensiveZmanimCalendar z;

    public OrHaChaimCalendar(GeoLocation g) {
        z = new ComprehensiveZmanimCalendar(g);
        z.setUseElevation(true);
    }

    public void setLocalDate(LocalDate day) { z.setLocalDate(day); }

    private static Date round(Instant t) { return t == null ? null : Date.from(t.plus(HALF_MINUTE)); }

    /** {@code hours} temporal hours (of the elevation-adjusted day) after {@code base}. */
    private Instant hours(Instant base, double hours) {
        Duration hour = z.getShaahZmanisGRA();
        return base == null || hour == null ? null : base.plus(Duration.ofNanos((long) (hours * hour.toNanos())));
    }

    private Instant tzaisRaw() { return hours(z.getSunset(), 13.5 / 60); } // 13.5 temporal minutes after the (elevation-adjusted) sunset

    /** Sunrise and sunset at sea level: the rows the luach prints. */
    public Date getSunrise() { return round(z.getSeaLevelSunrise()); }
    public Date getSunset() { return round(z.getSeaLevelSunset()); }

    /** Sunrise and sunset as seen from the place's elevation: what every other time follows. */
    public Date getVisibleSunrise() { return round(z.getSunrise()); }
    public Date getVisibleSunset() { return round(z.getSunset()); }

    public Date getAlosHashachar() { return round(z.getAlos72Zmanis()); }
    /** 6 temporal minutes after dawn: earliest time for tallit and tefillin. */
    public Date getMisheyakir() { return round(hours(z.getAlos72Zmanis(), 0.1)); }
    public Date getSofZmanShmaMGA() { return round(z.getSofZmanShmaMGA72MinutesZmanis()); }
    public Date getSofZmanTfilaMGA() { return round(z.getSofZmanTfilaMGA72MinutesZmanis()); }
    public Date getSofZmanShmaGRA() { return round(z.getSofZmanShmaGRA()); }
    public Date getSofZmanTfilaGRA() { return round(z.getSofZmanTfilaGRA()); }
    /** The luach's midday is halfway between sunrise and sunset (6 temporal hours), not true solar noon. */
    public Date getChatzos() { return round(hours(z.getSunrise(), 6)); }
    /** Always 30 temporal minutes (half a temporal hour) after midday, so about 25 real minutes in winter and about 35 in summer. */
    public Date getMinchaGedola() { return round(hours(z.getSunrise(), 6.5)); }
    public Date getMinchaKetana() { return round(hours(z.getSunrise(), 9.5)); }
    public Date getPlagHamincha() { return round(hours(tzaisRaw(), -1.25)); }
    public Date getTzais() { return round(tzaisRaw()); }
    public Date getTzais72() { return round(z.getTzais72Zmanis()); }

    /** Candle lighting: the user's number of minutes before sunset. */
    public Date getCandleLighting(int minutesBeforeSunset) {
        Date s = getSunset();
        return s == null ? null : new Date(s.getTime() - minutesBeforeSunset * 60000L);
    }
}
