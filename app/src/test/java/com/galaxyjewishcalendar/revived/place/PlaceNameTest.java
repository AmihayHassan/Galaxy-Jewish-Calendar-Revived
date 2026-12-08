package com.galaxyjewishcalendar.revived.place;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.location.Address;
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** The place name shown is always Hebrew: an Arabic or English answer from the geocoder is passed over. */
@RunWith(RobolectricTestRunner.class)
public class PlaceNameTest {
    private static Address town(String locality, String subArea) {
        Address a = new Address(Locale.ROOT);
        a.setLocality(locality);
        a.setSubAdminArea(subArea);
        return a;
    }

    @Test public void aHebrewNameIsKept() {
        assertEquals("ירושלים", PlaceProvider.hebrewName(Collections.singletonList(town("ירושלים", null))));
    }

    @Test public void anArabicFirstAnswerIsSkippedForALaterHebrewOne() {
        assertEquals("ירושלים", PlaceProvider.hebrewName(Arrays.asList(town("القدس", null), town("Jerusalem", "ירושלים"))));
    }

    @Test public void theDistrictIsUsedWhenThereIsNoTown() {
        assertEquals("מחוז ירושלים", PlaceProvider.hebrewName(Collections.singletonList(town(null, "מחוז ירושלים"))));
    }

    @Test public void noHebrewAtAllGivesNothing() {
        assertNull(PlaceProvider.hebrewName(Arrays.asList(town("القدس", null), town("Jerusalem", null))));
        assertNull(PlaceProvider.hebrewName(Collections.emptyList()));
        assertNull(PlaceProvider.hebrewName(null));
    }
}
