package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import com.galaxyjewishcalendar.revived.events.EventStore;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.shadows.ShadowActivity;

/** Importing a file through the system picker: the same file twice adds nothing, and a file that is not a calendar adds nothing and does not crash. */
@RunWith(RobolectricTestRunner.class)
public class ImportFlowTest extends AppDriver {
    private static final String ICS = "BEGIN:VCALENDAR\r\nVERSION:2.0\r\nBEGIN:VEVENT\r\nUID:a\r\nSUMMARY:Imported one\r\nDTSTART:20261220T090000\r\nDTEND:20261220T100000\r\nEND:VEVENT\r\n"
            + "BEGIN:VEVENT\r\nUID:b\r\nSUMMARY:Imported two\r\nDTSTART:20261221T090000\r\nDTEND:20261221T100000\r\nEND:VEVENT\r\nEND:VCALENDAR\r\n";

    @Before public void start() { launch(); }

    private void importFile(String text) {
        Uri uri = Uri.parse("content://test/file" + System.nanoTime() + ".ics");
        shadowOf(activity.getContentResolver()).registerInputStream(uri, new ByteArrayInputStream(text.getBytes(StandardCharsets.UTF_8)));
        tapExact("עוד");
        tap("ייבוא אירועים");
        ShadowActivity.IntentForResult picker = shadowOf(activity).getNextStartedActivityForResult();
        shadowOf(activity).receiveResult(picker.intent, Activity.RESULT_OK, new Intent().setData(uri));
        idle();
    }

    private int stored() {
        EventStore s = new EventStore(activity);
        try { return s.all().size(); } finally { s.close(); }
    }

    @Test public void theSameFileTwiceAddsNothingTheSecondTime() {
        importFile(ICS);
        assertEquals(2, stored());
        assertTrue(dump(), has("יובאו 2 אירועים"));
        importFile(ICS);
        assertEquals("duplicates are skipped", 2, stored());
        assertTrue(dump(), has("יובאו 0 אירועים") && has("2 כבר היו"));
    }

    @Test public void aFileThatIsNotACalendarAddsNothing() {
        importFile("this is not a calendar \0\0 BEGIN:VEVENT");
        assertEquals(0, stored());
        assertTrue(dump(), has("יובאו 0 אירועים"));
    }
}
