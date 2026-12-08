package com.galaxyjewishcalendar.revived.update;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** The version comparison and the reading of GitHub's answer (Robolectric only for org.json). */
@RunWith(RobolectricTestRunner.class)
public class UpdateCheckTest {
    @Test public void versionOfAcceptsPlainVersionsOnly() {
        assertEquals("0.1.2", UpdateCheck.versionOf("v0.1.2"));
        assertEquals("0.1.2", UpdateCheck.versionOf("0.1.2"));
        assertNull(UpdateCheck.versionOf("v1"));
        assertNull(UpdateCheck.versionOf("v0.1.2-beta"));
        assertNull(UpdateCheck.versionOf("v0.1.2/../evil"));
        assertNull(UpdateCheck.versionOf(null));
    }

    @Test public void newerMeansHigherNumberByNumber() {
        assertTrue(UpdateCheck.isNewer("v0.1.2", "0.1.1"));
        assertTrue(UpdateCheck.isNewer("0.10.0", "0.9.9")); // not compared as text
        assertTrue(UpdateCheck.isNewer("1.0", "0.9.9"));
        assertFalse(UpdateCheck.isNewer("0.1.1", "0.1.1"));
        assertFalse(UpdateCheck.isNewer("0.1.0", "0.1.1"));
        assertFalse(UpdateCheck.isNewer("1.0", "1.0.0"));
        assertFalse(UpdateCheck.isNewer("0.1.1", "0.1.1-debug"));
        assertTrue(UpdateCheck.isNewer("0.1.2", "0.1.1-debug"));
        assertFalse(UpdateCheck.isNewer("0.1.2", ""));
        assertFalse(UpdateCheck.isNewer("0.1.2", null));
        assertFalse(UpdateCheck.isNewer("junk", "0.1.1"));
    }

    @Test public void onlyAPublishedPlainReleaseCounts() throws Exception {
        assertEquals("0.1.2", UpdateCheck.latestVersion("{\"tag_name\":\"v0.1.2\",\"draft\":false,\"prerelease\":false}"));
        assertNull(UpdateCheck.latestVersion("{\"tag_name\":\"v0.1.2\",\"draft\":true}"));
        assertNull(UpdateCheck.latestVersion("{\"tag_name\":\"v0.1.2\",\"prerelease\":true}"));
        assertNull(UpdateCheck.latestVersion("{\"tag_name\":\"nightly\"}"));
        assertNull(UpdateCheck.latestVersion("{}"));
    }

    @Test public void theLinkIsBuiltHereFromTheVersion() {
        assertEquals("https://github.com/AmihayHassan/Galaxy-Jewish-Calendar-Revived/releases/download/v0.1.2/galaxy-jewish-calendar-0.1.2.apk", UpdateCheck.apkUrl("0.1.2"));
    }

    @Test(expected = org.json.JSONException.class)
    public void anAnswerThatIsNotJsonFails() throws Exception {
        UpdateCheck.latestVersion("<html>rate limited</html>");
    }
}
