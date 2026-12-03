package com.galaxyjewishcalendar.revived;

import android.content.Context;
import android.content.SharedPreferences;

/** The few user settings. Changes apply at once; nothing is ever overwritten by the screen size. */
public final class Prefs {
    public static final String HOL_NONE = "none", HOL_DOT = "dot", HOL_NAME = "name";
    public static final String ICON_NEW = "new", ICON_CLASSIC = "classic";
    public static final int CANDLE_DEFAULT = 18, CANDLE_MIN = 1, CANDLE_MAX = 60;

    private final SharedPreferences p;

    public Prefs(Context c) { p = c.getApplicationContext().getSharedPreferences("settings", Context.MODE_PRIVATE); }

    /** Show the other calendar's date in each cell. */
    public boolean showOtherDate() { return p.getBoolean("oth", true); }
    public void setShowOtherDate(boolean v) { p.edit().putBoolean("oth", v).apply(); }

    /** How holidays show in the cells: HOL_NONE, HOL_DOT or HOL_NAME. */
    public String holidayStyle() { return p.getString("hol", HOL_NAME); }
    public void setHolidayStyle(String v) { p.edit().putString("hol", v).apply(); }

    public String icon() { return p.getString("icon", ICON_NEW); }
    public void setIcon(String v) { p.edit().putString("icon", v).apply(); }

    /** Candle lighting: minutes before sunset. */
    public int candleMinutes() { return p.getInt("candle", CANDLE_DEFAULT); }
    /** True when the user chose "custom" (the value may equal a preset). */
    public boolean candleCustom() { return p.getBoolean("candleCustom", false); }
    public void setCandle(int minutes, boolean custom) {
        p.edit().putInt("candle", clampCandle(minutes)).putBoolean("candleCustom", custom).apply();
    }

    public static int clampCandle(int minutes) { return Math.min(CANDLE_MAX, Math.max(CANDLE_MIN, minutes)); }

    /** Last known place (saved so the times are right even before a new location arrives). Null when none was ever found. */
    public double[] savedPlace() {
        if (!p.contains("lat")) return null;
        return new double[] {Double.longBitsToDouble(p.getLong("lat", 0)), Double.longBitsToDouble(p.getLong("lon", 0)), p.getFloat("elev", 0f)};
    }
    public String savedPlaceName() { return p.getString("placeName", ""); }
    public void savePlace(double lat, double lon, double elevation, String name) {
        p.edit().putLong("lat", Double.doubleToLongBits(lat)).putLong("lon", Double.doubleToLongBits(lon)).putFloat("elev", (float) elevation)
                .putString("placeName", name).apply();
    }

    /** The location permission is asked once; after that the user decides in the system settings. */
    public boolean askedLocation() { return p.getBoolean("askedLocation", false); }
    public void setAskedLocation() { p.edit().putBoolean("askedLocation", true).apply(); }
}
