package com.galaxyjewishcalendar.revived.zmanim;

import com.kosherjava.zmanim.ComplexZmanimCalendar;
import com.kosherjava.zmanim.util.GeoLocation;
import java.util.Date;

/**
 * Daily times by the Or HaChaim luach (as calendar.2net.co.il / maor.orhachaim.org): everything comes from KosherJava
 * with the elevation-adjusted sun and temporal ("zmanis") minutes. The luach rounds to the nearest minute.
 *
 * The library's 72-zmanis and GRA methods read getSeaLevelSunrise()/getSeaLevelSunset(), so here those two return the
 * elevation-adjusted times, and getSunrise()/getSunset() (the rows shown to the user) return the true sea-level ones.
 */
public class OrHaChaimCalendar extends ComplexZmanimCalendar {
    private static final long HALF_MINUTE = 30000L;
    private static final long MINUTE = 60000L;
    private boolean ready; // the library's constructor calls into overridden methods before our fields exist

    public OrHaChaimCalendar(GeoLocation g) {
        super(g);
        ready = true;
    }

    private Date round(Date d) { return d == null ? null : getTimeOffset(d, HALF_MINUTE); }

    private Date hours(Date base, double hours) {
        return base == null ? null : getTimeOffset(base, (long) (hours * getShaahZmanisGra()));
    }

    private Date tzaisRaw() { return hours(getSeaLevelSunset(), 13.5 / 60); } // 13.5 temporal minutes after sunset

    @Override public Date getSeaLevelSunrise() { return ready ? super.getSunrise() : super.getSeaLevelSunrise(); }
    @Override public Date getSeaLevelSunset() { return ready ? super.getSunset() : super.getSeaLevelSunset(); }
    @Override public Date getSunrise() { return ready ? round(super.getSeaLevelSunrise()) : super.getSunrise(); }
    @Override public Date getSunset() { return ready ? round(super.getSeaLevelSunset()) : super.getSunset(); }

    @Override public Date getAlosHashachar() { return round(getAlos72Zmanis()); }
    /** 6 temporal minutes after dawn: earliest time for tallit and tefillin. */
    public Date getMisheyakir() { return round(hours(getAlos72Zmanis(), 0.1)); }
    @Override public Date getSofZmanShmaMGA() { return round(getSofZmanShmaMGA72MinutesZmanis()); }
    @Override public Date getSofZmanTfilaMGA() { return round(getSofZmanTfilaMGA72MinutesZmanis()); }
    @Override public Date getSofZmanShmaGRA() { return round(super.getSofZmanShmaGRA()); }
    @Override public Date getSofZmanTfilaGRA() { return round(super.getSofZmanTfilaGRA()); }
    /** The luach's midday is halfway between sunrise and sunset (6 temporal hours), not true solar noon. */
    @Override public Date getChatzos() { return round(hours(getSeaLevelSunrise(), 6)); }
    /** 30 minutes after midday, fixed or temporal, whichever is later (as the luach does). */
    @Override public Date getMinchaGedola() {
        Date temporal = super.getMinchaGedola(), fixed = getMinchaGedola30Minutes();
        return round(temporal == null || (fixed != null && fixed.after(temporal)) ? fixed : temporal);
    }
    @Override public Date getMinchaKetana() { return round(super.getMinchaKetana()); }
    @Override public Date getPlagHamincha() { return round(hours(tzaisRaw(), -1.25)); }
    @Override public Date getTzais() { return round(tzaisRaw()); }
    @Override public Date getTzais72() { return round(getTzais72Zmanis()); }

    /** Candle lighting: the user's number of minutes before sunset. */
    public Date getCandleLighting(int minutesBeforeSunset) {
        Date s = getSunset();
        return s == null ? null : getTimeOffset(s, -minutesBeforeSunset * MINUTE);
    }
}
