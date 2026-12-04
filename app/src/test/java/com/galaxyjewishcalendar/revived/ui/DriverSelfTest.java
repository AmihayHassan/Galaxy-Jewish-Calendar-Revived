package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertFalse;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** The test driver must be able to fail: asking for something that is not there has to be an error, never a silent pass. */
@RunWith(RobolectricTestRunner.class)
public class DriverSelfTest extends AppDriver {
    @Before public void start() { launch(); }

    @Test(expected = AssertionError.class) public void tappingAMissingButtonFails() { tap("כפתור שלא קיים"); }

    @Test(expected = AssertionError.class) public void needingAMissingViewFails() { need("טקסט שלא קיים"); }

    @Test(expected = AssertionError.class) public void typingIntoAMissingFieldFails() { type("שדה שלא קיים", "x"); }

    @Test public void missingTextIsReportedAsMissing() { assertFalse(has("טקסט שלא קיים")); }

    @Test public void aHiddenLayerIsNotSeen() {
        tapExact("זמני היום"); // the times screen covers home: home's buttons must not be reachable under it
        assertFalse(has("חודש קדימה"));
    }
}
