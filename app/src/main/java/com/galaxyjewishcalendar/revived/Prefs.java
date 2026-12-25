package com.galaxyjewishcalendar.revived;

import android.content.Context;
import android.content.SharedPreferences;

/** The few user settings. Changes apply at once; nothing is ever overwritten by the screen size. */
public final class Prefs {
    public static final String HOL_NONE = "none", HOL_DOT = "dot", HOL_NAME = "name";
    public static final int CANDLE_DEFAULT = 18, CANDLE_MIN = 1, CANDLE_MAX = 60;

    /** The keys of {@link #local}. */
    private static final String[] LOCAL_KEYS = {"lat", "lon", "elev", "placeName", "updLast", "updSkip"};

    private final SharedPreferences p;
    /** What belongs to this phone only: the place, whether the location and notification questions were asked, the update check. Android's backup leaves this file out, so a restore on a new phone asks and checks again. */
    private final SharedPreferences local;

    public Prefs(Context c) {
        Context app = c.getApplicationContext();
        p = app.getSharedPreferences("settings", Context.MODE_PRIVATE);
        local = app.getSharedPreferences("local", Context.MODE_PRIVATE);
        moveLocalKeys();
    }

    /**
     * Versions up to 0.1.3 kept these in the settings file, which is backed up: move them over once (the old "my location" name becomes "no name").
     * The "location asked" flag is not moved, only dropped: an old backup on a new phone would otherwise never ask for the permission it does not have.
     */
    private void moveLocalKeys() {
        if (!p.contains("lat") && !p.contains("askedLocation") && !p.contains("updLast") && !p.contains("updSkip")) return;
        java.util.Map<String, ?> all = p.getAll();
        SharedPreferences.Editor to = local.edit(), from = p.edit().remove("askedLocation");
        for (String k : LOCAL_KEYS) {
            Object v = all.get(k);
            if (v == null) continue;
            if (v instanceof Boolean) to.putBoolean(k, (Boolean) v);
            else if (v instanceof Long) to.putLong(k, (Long) v);
            else if (v instanceof Float) to.putFloat(k, (Float) v);
            else to.putString(k, "המיקום שלי".equals(v) ? "" : (String) v);
            from.remove(k);
        }
        to.apply();
        from.apply();
    }

    /** The month screen's calendar: Hebrew (default) or Gregorian, kept for the next start. */
    public boolean gregorian() { return p.getBoolean("greg", false); }
    public void setGregorian(boolean v) { p.edit().putBoolean("greg", v).apply(); }

    /** Show the other calendar's date in each cell. */
    public boolean showOtherDate() { return p.getBoolean("oth", true); }
    public void setShowOtherDate(boolean v) { p.edit().putBoolean("oth", v).apply(); }

    /** How holidays show in the cells: HOL_NONE, HOL_DOT or HOL_NAME. */
    public String holidayStyle() { return p.getString("hol", HOL_NAME); }
    public void setHolidayStyle(String v) { p.edit().putString("hol", v).apply(); }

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
        if (!local.contains("lat")) return null;
        return new double[] {Double.longBitsToDouble(local.getLong("lat", 0)), Double.longBitsToDouble(local.getLong("lon", 0)), local.getFloat("elev", 0f)};
    }
    public String savedPlaceName() { return local.getString("placeName", ""); }
    public void savePlace(double lat, double lon, double elevation, String name) {
        local.edit().putLong("lat", Double.doubleToLongBits(lat)).putLong("lon", Double.doubleToLongBits(lon)).putFloat("elev", (float) elevation)
                .putString("placeName", name).apply();
    }

    /** Check for a new version when the app opens (at most once a day). Off by default: nothing goes to the network unless the user asks. */
    public boolean updateAuto() { return p.getBoolean("updAuto", false); }
    public void setUpdateAuto(boolean v) { p.edit().putBoolean("updAuto", v).apply(); }

    /** When the last update check succeeded (millis), and the version the user chose to stay without. */
    public long lastUpdateCheck() { return local.getLong("updLast", 0); }
    public void setLastUpdateCheck(long millis) { local.edit().putLong("updLast", millis).apply(); }
    public String skippedVersion() { return local.getString("updSkip", ""); }
    public void setSkippedVersion(String v) { local.edit().putString("updSkip", v).apply(); }

    /**
     * Daily learning: the cycles the user turned on (their ids, comma separated). Nothing is on to start with, and a cycle added in
     * a later version stays off until it is chosen.
     */
    public java.util.Set<String> learningShown() {
        java.util.Set<String> out = new java.util.HashSet<>();
        for (String s : p.getString("learnShow", "").split(",")) if (!s.isEmpty()) out.add(s);
        return out;
    }
    public void setLearningShown(java.util.Set<String> shown) {
        p.edit().putString("learnShow", String.join(",", new java.util.TreeSet<>(shown))).apply();
    }

    /** The look: {@code Colors.DARK} (the default), LIGHT, or SYSTEM (follow the system). */
    public int theme() {
        int t = p.getInt("theme", com.galaxyjewishcalendar.revived.ui.Colors.DARK);
        return t == com.galaxyjewishcalendar.revived.ui.Colors.LIGHT || t == com.galaxyjewishcalendar.revived.ui.Colors.SYSTEM ? t : com.galaxyjewishcalendar.revived.ui.Colors.DARK; // a stray saved number means dark
    }
    public void setTheme(int theme) { p.edit().putInt("theme", theme).apply(); }
    /** The palette: {@code Colors.CLASSIC} (the default, also for everyone who never chose), MODERN or MAGEN. */
    public int palette() {
        int v = p.getInt("palette", com.galaxyjewishcalendar.revived.ui.Colors.CLASSIC);
        return v == com.galaxyjewishcalendar.revived.ui.Colors.MODERN || v == com.galaxyjewishcalendar.revived.ui.Colors.MAGEN ? v : com.galaxyjewishcalendar.revived.ui.Colors.CLASSIC;
    }
    public void setPalette(int palette) { p.edit().putInt("palette", palette).apply(); }
    /** Stronger text, lines and colours, on top of the dark or the light look. */
    public boolean highContrast() { return p.getBoolean("contrast", false); }
    public void setHighContrast(boolean on) { p.edit().putBoolean("contrast", on).apply(); }

    /** The location permission is asked once; after that the user decides in the system settings. */
    public boolean askedLocation() { return local.getBoolean("askedLocation", false); }
    public void setAskedLocation() { local.edit().putBoolean("askedLocation", true).apply(); }

    /** Android has answered the notification question at least once (after two refusals it stops showing it). */
    public boolean askedNotifications() { return local.getBoolean("askedNotifications", false); }
    public void setAskedNotifications() { local.edit().putBoolean("askedNotifications", true).apply(); }
}
