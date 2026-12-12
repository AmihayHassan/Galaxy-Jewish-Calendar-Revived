package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.EditText;
import com.galaxyjewishcalendar.revived.events.Event;
import com.galaxyjewishcalendar.revived.events.EventStore;
import java.time.LocalDate;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** The agenda page: the coming days from the menu, the search, and a tap that goes to the day. */
@RunWith(RobolectricTestRunner.class)
public class AgendaScreenTest extends AppDriver {
    private void open() {
        tapExact("עוד");
        idle();
        tap("סדר יום וחיפוש");
        idle();
    }

    private EditText field() {
        for (View v : screen()) if (v instanceof EditText && desc(v).equals("חיפוש באירועים")) return (EditText) v;
        throw new AssertionError("no search field\n" + dump());
    }

    @Test public void listsTheComingHolidaysAndEvents() {
        new EventStore(RuntimeEnvironment.getApplication()).insert(new Event(0, "ישיבת צוות", LocalDate.of(2026, 12, 17), 600, LocalDate.of(2026, 12, 17), 660, Event.Repeat.ONCE, 0));
        launch(); // the test clock: 15 December 2026
        open();
        assertTrue(dump(), has("חגים ואירועים ב־60 הימים הקרובים"));
        assertTrue(dump(), has("עשרה בטבת"));
        assertTrue(dump(), has("10:00  ישיבת צוות"));
    }

    @Test public void theSearchFindsAnEventAndATapGoesToItsDay() {
        new EventStore(RuntimeEnvironment.getApplication()).insert(new Event(0, "בדיקת עיניים", LocalDate.of(2027, 3, 4), 540, LocalDate.of(2027, 3, 4), 600, Event.Repeat.ONCE, 0));
        launch();
        open();
        field().setText("עיניים");
        idle();
        assertTrue(dump(), has("נמצא אירוע אחד"));
        tap("בדיקת עיניים");
        idle();
        assertFalse("the page closed", has("חיפוש באירועים"));
        assertTrue("the day's events card is open on that day\n" + dump(), has("4 במרץ 2027"));
    }

    @Test public void nothingFoundSaysSo() {
        launch();
        open();
        field().setText("אין כזה");
        idle();
        assertTrue(dump(), has("לא נמצאו אירועים"));
    }

    @Test public void backClosesThePage() {
        launch();
        open();
        assertTrue(has("חיפוש באירועים"));
        back();
        assertFalse(has("חיפוש באירועים"));
    }
}
