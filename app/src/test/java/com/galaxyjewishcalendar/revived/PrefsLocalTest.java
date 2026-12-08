package com.galaxyjewishcalendar.revived;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import com.galaxyjewishcalendar.revived.place.PlaceProvider;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.TimeZone;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** What belongs to this phone only (place, location question, update check) lives apart from the backed-up settings. */
@RunWith(RobolectricTestRunner.class)
public class PrefsLocalTest {
    private final Context c = RuntimeEnvironment.getApplication();

    @Test public void oldSettingsFilesMoveTheirPlaceOverOnce() {
        c.getSharedPreferences("settings", Context.MODE_PRIVATE).edit()
                .putLong("lat", Double.doubleToLongBits(32.1)).putLong("lon", Double.doubleToLongBits(34.8)).putFloat("elev", 20f)
                .putString("placeName", "המיקום שלי").putBoolean("askedLocation", true).putString("updSkip", "0.1.9").putBoolean("oth", false).commit();
        Prefs p = new Prefs(c);
        assertEquals(32.1, p.savedPlace()[0], 0);
        assertEquals("the old placeholder text means no name", "", p.savedPlaceName());
        assertFalse("not carried over: an old backup on a new phone must ask for the permission again", p.askedLocation());
        assertEquals("0.1.9", p.skippedVersion());
        android.content.SharedPreferences settings = c.getSharedPreferences("settings", Context.MODE_PRIVATE);
        assertFalse("moved out of the backed-up file", settings.contains("lat") || settings.contains("askedLocation") || settings.contains("updSkip"));
        assertFalse("an ordinary setting stays", p.showOtherDate());
    }

    @Test public void aFreshPhoneKnowsNoPlaceAndHasNotAsked() {
        Prefs p = new Prefs(c);
        assertEquals(null, p.savedPlace());
        assertFalse(p.askedLocation());
    }

    @Test public void aPlaceWithoutANameIsCalledUnknown() {
        Prefs p = new Prefs(c);
        p.savePlace(32.1, 34.8, 20, "");
        assertEquals("מיקום לא ידוע", new PlaceProvider(c, p).current().getLocationName());
        p.savePlace(32.1, 34.8, 20, "תל אביב");
        assertEquals("תל אביב", new PlaceProvider(c, p).current().getLocationName());
    }

    @Test public void theCalendarChoiceIsKept() {
        Prefs p = new Prefs(c);
        assertFalse(p.gregorian());
        p.setGregorian(true);
        assertTrue(new Prefs(c).gregorian());
    }

    @Test public void todayFollowsThePhonesZoneAfterATrip() {
        TimeZone before = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Kiritimati")); // UTC+14
            LocalDate east = Today.date();
            TimeZone.setDefault(TimeZone.getTimeZone("Pacific/Pago_Pago")); // UTC-11, a day or two behind
            LocalDate west = Today.date();
            assertEquals(LocalDate.now(ZoneId.of("Pacific/Kiritimati")), east);
            assertEquals(LocalDate.now(ZoneId.of("Pacific/Pago_Pago")), west);
            assertNotNull(west);
            assertTrue("the zone was not fixed when the class loaded", east.isAfter(west));
        } finally { TimeZone.setDefault(before); }
    }
}
