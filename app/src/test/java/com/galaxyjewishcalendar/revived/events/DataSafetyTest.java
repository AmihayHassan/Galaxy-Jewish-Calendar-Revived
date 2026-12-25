package com.galaxyjewishcalendar.revived.events;

import com.galaxyjewishcalendar.revived.Today;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.res.XmlResourceParser;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.time.LocalDate;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** Events must outlive updates, restarts and reinstalls. */
@RunWith(RobolectricTestRunner.class)
public class DataSafetyTest {
    private final Context app = RuntimeEnvironment.getApplication();

    private Event add(String title) {
        LocalDate d = Today.date();
        EventStore s = new EventStore(app);
        Event e = s.insert(new Event(0, title, d, 600, d, 660, Event.Repeat.ONCE, 0));
        s.close();
        return e;
    }

    @Test public void eventsSurviveReopeningTheDatabase() {
        add("E2Ekeep");
        assertEquals("E2Ekeep", new EventStore(app).all().get(0).title);
    }

    @Test public void aNewerDatabaseFileDoesNotDestroyOrBlockTheEvents() { // e.g. an older build installed over a newer one
        add("E2Ekeep");
        new SQLiteOpenHelper(app, "events.db", null, 3) {
            @Override public void onCreate(SQLiteDatabase db) { }
            @Override public void onUpgrade(SQLiteDatabase db, int a, int b) { }
        }.getWritableDatabase().close(); // the file is now version 3
        assertEquals("E2Ekeep", new EventStore(app).all().get(0).title);
    }

    @Test public void eventsFromTheFirstDatabaseVersionKeepRingingOnShabbatAsTheyDid() {
        new SQLiteOpenHelper(app, "events.db", null, 1) {
            @Override public void onCreate(SQLiteDatabase db) {
                db.execSQL("CREATE TABLE events (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, start_day INTEGER NOT NULL,"
                        + " end_day INTEGER NOT NULL, start_min INTEGER NOT NULL, end_min INTEGER NOT NULL, repeat INTEGER NOT NULL, reminder INTEGER NOT NULL)");
                db.execSQL("INSERT INTO events (title, start_day, end_day, start_min, end_min, repeat, reminder) VALUES ('E2Eold', 20000, 20000, 600, 660, 1, 3)");
            }
            @Override public void onUpgrade(SQLiteDatabase db, int a, int b) { }
        }.getWritableDatabase().close();
        EventStore s = new EventStore(app);
        Event e = s.all().get(0);
        assertEquals("E2Eold", e.title);
        assertEquals(Event.Repeat.DAILY, e.repeat);
        assertEquals(3, e.reminder);
        assertTrue("an event made before the switch existed rings as it always did", e.shabbat);
        s.insert(new Event(0, "E2Enew", Today.date(), 600, Today.date(), 660, Event.Repeat.DAILY, 3));
        for (Event x : s.all()) if (x.title.equals("E2Enew")) assertTrue("a new event is silent on Shabbat unless it says otherwise", !x.shabbat);
    }

    @Test public void anUpgradeThatAnotherOpenerAlreadyDidIsNotRunTwice() {
        add("E2Etwice"); // the file is now version 3
        try (EventStore s = new EventStore(app)) {
            s.onUpgrade(s.getWritableDatabase(), 1, 3); // a second opener that had read version 1 before the first one finished
            assertEquals("E2Etwice", s.all().get(0).title);
        }
    }

    @Test public void backupIsOnAndCoversTheEventsAndSettings() throws Exception {
        assertTrue("allowBackup", (app.getApplicationInfo().flags & ApplicationInfo.FLAG_ALLOW_BACKUP) != 0);
        for (String rules : new String[] {"backup_rules", "data_extraction_rules"}) {
            int id = app.getResources().getIdentifier(rules, "xml", app.getPackageName());
            assertTrue(rules + " exists", id != 0);
            boolean db = false, prefs = false;
            try (XmlResourceParser p = app.getResources().getXml(id)) {
                while (p.next() != XmlResourceParser.END_DOCUMENT) {
                    if (p.getEventType() == XmlResourceParser.START_TAG && "include".equals(p.getName())) {
                        db |= "database".equals(p.getAttributeValue(null, "domain")) && "events.db".equals(p.getAttributeValue(null, "path"));
                        prefs |= "sharedpref".equals(p.getAttributeValue(null, "domain")) && "settings.xml".equals(p.getAttributeValue(null, "path")); // local.xml (the place, the update check) stays out
                    }
                }
            }
            assertTrue(rules + " includes events.db and the settings", db && prefs);
        }
    }
}
