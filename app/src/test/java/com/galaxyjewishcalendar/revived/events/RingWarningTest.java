package com.galaxyjewishcalendar.revived.events;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

/** The one warning the reminders list shows: the most important problem first, nothing when all is well. */
public class RingWarningTest {
    @Test public void theMostImportantProblemWins() {
        assertEquals(RingWarning.BLOCKED, RingWarning.pick(true, false, true));
        assertEquals(RingWarning.NOT_EXACT, RingWarning.pick(false, false, true));
        assertEquals(RingWarning.SAVER, RingWarning.pick(false, true, true));
        assertNull("quiet when everything is fine", RingWarning.pick(false, true, false));
    }
}
