package com.galaxyjewishcalendar.revived.place;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import com.galaxyjewishcalendar.revived.Prefs;
import com.kosherjava.zmanim.util.GeoLocation;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

/**
 * Where the times are calculated for. The place is the phone's location; elevation comes from the GPS altitude when the phone has one
 * (otherwise the last saved value). The last place is saved, so the screen is right at once on the next start. Nothing is sent anywhere.
 */
public final class PlaceProvider {
    public static final int REQUEST_CODE = 2;
    public static final String DEFAULT_NAME = "ירושלים (ברירת מחדל)";
    private static final String UNKNOWN_NAME = "מיקום לא ידוע";

    private final Context ctx;
    private final Prefs prefs;
    private final Handler main = new Handler(Looper.getMainLooper());
    private LocationListener pending;

    public PlaceProvider(Context c, Prefs prefs) {
        ctx = c.getApplicationContext();
        this.prefs = prefs;
    }

    /** The saved place, or Jerusalem when nothing was ever found. */
    public GeoLocation current() {
        double[] s = prefs.savedPlace();
        if (s == null) return build(DEFAULT_NAME, 31.7683, 35.2137, 780);
        String name = prefs.savedPlaceName();
        return build(name.isEmpty() ? UNKNOWN_NAME : name, s[0], s[1], s[2]);
    }

    static GeoLocation build(String name, double lat, double lon, double elevation) {
        // the library rejects negative elevation (Dead Sea area): treat as sea level
        return new GeoLocation(name, lat, lon, Math.max(0, Math.min(elevation, 4000)), java.time.ZoneId.systemDefault());
    }

    public boolean hasPermission() {
        return ctx.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                || ctx.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    public void requestPermission(Activity a) {
        a.requestPermissions(new String[] {Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION}, REQUEST_CODE);
    }

    /** Look for a fresher location; calls {@code onPlace} on the main thread when one is found. Does nothing without permission. */
    @SuppressWarnings({"deprecation", "MissingPermission"})
    public void refresh(Consumer<GeoLocation> onPlace) {
        if (!hasPermission()) return;
        LocationManager lm = ctx.getSystemService(LocationManager.class);
        if (lm == null) return;
        Location best = null;
        for (String provider : lm.getProviders(true)) {
            Location l;
            try { l = lm.getLastKnownLocation(provider); } catch (SecurityException | IllegalArgumentException e) { continue; }
            if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
        }
        if (best != null) accept(best, onPlace);
        if (pending != null) { try { lm.removeUpdates(pending); } catch (SecurityException ignored) { /* nothing to remove */ } pending = null; }
        LocationListener once = new LocationListener() {
            @Override public void onLocationChanged(Location l) {
                try { lm.removeUpdates(this); } catch (SecurityException ignored) { /* already gone */ }
                if (pending == this) pending = null;
                accept(l, onPlace);
            }
            @Override public void onStatusChanged(String p, int s, Bundle e) { }
            @Override public void onProviderEnabled(String p) { }
            @Override public void onProviderDisabled(String p) { }
        };
        pending = once;
        for (String provider : new String[] {LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER}) {
            if (!lm.isProviderEnabled(provider)) continue;
            try { lm.requestLocationUpdates(provider, 0, 0, once, Looper.getMainLooper()); } catch (SecurityException | IllegalArgumentException ignored) { /* provider not usable now */ }
        }
        // give up after 30 s so nothing keeps listening (battery)
        main.postDelayed(() -> { if (pending == once) { try { lm.removeUpdates(once); } catch (SecurityException ignored) { /* gone */ } pending = null; } }, 30000);
    }

    private void accept(Location l, Consumer<GeoLocation> onPlace) {
        double[] old = prefs.savedPlace();
        double elevation = l.hasAltitude() ? l.getAltitude() : old == null ? 0 : old[2];
        String name = prefs.savedPlaceName();
        // keep the old name while the place is the same; when it moved, forget it and look the new one up in the background (no name = "unknown place")
        boolean moved = old == null || Math.abs(old[0] - l.getLatitude()) > 0.02 || Math.abs(old[1] - l.getLongitude()) > 0.02;
        if (moved) name = "";
        prefs.savePlace(l.getLatitude(), l.getLongitude(), elevation, name);
        onPlace.accept(current());
        if (name.isEmpty()) lookUpName(l, onPlace);
    }

    /** The first town or district name written in Hebrew among the geocoder's answers; null when it answered in another language (the place then stays unnamed). */
    static String hebrewName(List<Address> answers) {
        if (answers == null) return null;
        for (Address a : answers)
            for (String n : new String[] {a.getLocality(), a.getSubAdminArea()})
                if (n != null && n.codePoints().anyMatch(c -> c >= 0x0590 && c <= 0x05FF)) return n;
        return null;
    }

    private void lookUpName(Location l, Consumer<GeoLocation> onPlace) {
        new Thread(() -> {
            try {
                if (!Geocoder.isPresent()) return;
                String name = hebrewName(new Geocoder(ctx, new Locale("he", "IL")).getFromLocation(l.getLatitude(), l.getLongitude(), 5));
                if (name == null) return;
                main.post(() -> { // on the main thread, in order with accept(): the check and the save cannot interleave with a newer place
                    double[] s = prefs.savedPlace();
                    if (s == null || s[0] != l.getLatitude() || s[1] != l.getLongitude()) return; // the phone moved on meanwhile: this name belongs to the old place
                    prefs.savePlace(s[0], s[1], s[2], name);
                    onPlace.accept(current());
                });
            } catch (Exception ignored) { /* no network or no geocoder: the place stays unnamed */ }
        }, "place-name").start();
    }
}
