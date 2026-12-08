package com.galaxyjewishcalendar.revived.events;

import static org.junit.Assert.assertEquals;

import java.util.Locale;
import org.junit.Test;

public class EventTimeTextTest {
    @Test public void timesUseWesternDigitsInAnyPhoneLanguage() {
        Locale before = Locale.getDefault();
        try {
            Locale.setDefault(Locale.forLanguageTag("ar-u-nu-arab")); // a phone set to Arabic with Arabic-Indic digits
            assertEquals("05:07", Event.hhmm(5 * 60 + 7));
            assertEquals("23:59", Event.hhmm(23 * 60 + 59));
        } finally {
            Locale.setDefault(before);
        }
    }
}
