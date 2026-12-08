package com.galaxyjewishcalendar.revived.ui;

import com.galaxyjewishcalendar.revived.Today;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ResolveInfo;
import com.galaxyjewishcalendar.revived.events.Event;
import com.galaxyjewishcalendar.revived.events.EventStore;
import com.galaxyjewishcalendar.revived.events.ReminderReceiver;
import com.galaxyjewishcalendar.revived.events.Reminders;
import java.time.LocalDate;
import java.util.List;
import java.util.TimeZone;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** Fixes of the "known issues" list: undo with other sheets, undo of several deletions, alarms after a time zone change. */
@RunWith(RobolectricTestRunner.class)
public class KnownIssuesTest extends AppDriver {
    @Before public void start() { launch(); }

    private void newEvent(String title) {
        tap("אירוע חדש");
        type("כותרת", title);
        tapExact("שמירה");
    }

    private void openDay() { if (!has("היום הקודם")) tapExact("אירועי היום"); }

    @Test public void undoDoesNotReplaceAnotherSheetThatCameAfterTheDayList() {
        newEvent("E2Etest");
        openDay();
        tap("מחק את E2Etest");
        assertTrue("delete message with undo", has("נמחק") && hasExact("ביטול"));
        tap("סגירה"); // close the day list while the message is still up
        tapExact("עוד");
        assertTrue("menu open", has("מעבר לתאריך"));
        tapExact("ביטול"); // undo, with the menu on show
        assertTrue("the menu must stay as it is\n" + dump(), has("מעבר לתאריך") && !has("היום הקודם"));
        back();
        assertTrue("the event is back\n" + dump(), has("האירוע הבא: E2Etest"));
    }

    @Test public void severalDeletionsCanBeUndoneOneByOne() {
        newEvent("E2Eone");
        openDay();
        tap("אירוע חדש");
        type("כותרת", "E2Etwo");
        tapExact("שמירה");
        if (!has("מחק את E2Eone")) openDay();
        tap("מחק את E2Eone");
        tap("מחק את E2Etwo");
        assertTrue(has("אין אירועים ביום זה"));
        assertTrue("message of the last delete", has("נמחק: E2Etwo"));
        tapExact("ביטול");
        assertTrue("last deleted comes back first", has("E2Etwo") && !has("מחק את E2Eone"));
        assertTrue("message of the one before is offered next\n" + dump(), has("נמחק: E2Eone") && hasExact("ביטול"));
        tapExact("ביטול");
        assertTrue("both are back", has("מחק את E2Eone") && has("מחק את E2Etwo"));
        assertFalse("nothing left to undo", hasExact("ביטול"));
    }

    @Test public void undoOfOldDeletionsIsNotOfferedForever() {
        newEvent("E2Eone");
        openDay();
        tap("אירוע חדש");
        type("כותרת", "E2Etwo");
        tapExact("שמירה");
        if (!has("מחק את E2Eone")) openDay();
        tap("מחק את E2Eone");
        advance(31_000); // a minute later nobody expects the first one to be restorable
        tap("מחק את E2Etwo");
        tapExact("ביטול");
        assertFalse("an old deletion is not offered again", has("נמחק: E2Eone"));
    }

    @Test public void alarmsAreSetAgainWhenTheTimeZoneChanges() {
        TimeZone before = TimeZone.getDefault();
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
            Context app = RuntimeEnvironment.getApplication();
            LocalDate d = Today.date();
            Event e = new EventStore(app).insert(new Event(0, "E2Ezone", d, 600, d, 660, Event.Repeat.DAILY, 1));
            Reminders.schedule(app, e);
            AlarmManager am = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
            long inUtc = shadowOf(am).getNextScheduledAlarm().triggerAtTime;
            TimeZone.setDefault(TimeZone.getTimeZone("Asia/Tokyo")); // the phone travels: 10:00 now means a different moment
            new ReminderReceiver().onReceive(app, new Intent(Intent.ACTION_TIMEZONE_CHANGED));
            assertNotEquals("alarm should move with the time zone", inUtc, shadowOf(am).getNextScheduledAlarm().triggerAtTime);
        } finally {
            TimeZone.setDefault(before);
        }
    }

    @Test public void theReceiverListensForTimeZoneChanges() {
        Context app = RuntimeEnvironment.getApplication();
        List<ResolveInfo> r = app.getPackageManager().queryBroadcastReceivers(new Intent(Intent.ACTION_TIMEZONE_CHANGED).setPackage(app.getPackageName()), 0);
        assertEquals("manifest receiver for TIMEZONE_CHANGED", 1, r.size());
    }
}
