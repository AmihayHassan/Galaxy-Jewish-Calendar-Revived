package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.widget.EditText;

import com.galaxyjewishcalendar.revived.events.Event;
import com.galaxyjewishcalendar.revived.events.EventStore;

import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

import java.time.LocalDate;

@RunWith(RobolectricTestRunner.class)
public class AgendaScreenTest extends AppDriver {
    private void open() {
        new EventStore(RuntimeEnvironment.getApplication()).insert(new Event(0, "רופא שיניים", LocalDate.of(2026, 12, 24), 990, LocalDate.of(2026, 12, 24), 1020, Event.Repeat.ONCE, 0));
        launch();
        tapExact("עוד");
        tap("סדר יום וחיפוש");
    }

    private void type(String s) {
        field().setText(s);
        idle();
    }

    private EditText field() {
        for (android.view.View v : screen()) if (v instanceof EditText) return (EditText) v;
        throw new AssertionError(dump());
    }

    @Test public void thePageOpensOnTheComingDays() {
        open();
        assertTrue(dump(), has("להציג עוד"));
        assertTrue(dump(), has("עשרה בטבת"));
        assertTrue(dump(), has("16:30 רופא שיניים"));
        assertFalse(dump(), hasExact("ניקוי החיפוש"));
        assertFalse("the field waits for a tap", field().isFocused());
    }

    @Test public void aHolidayIsFoundAndTheScopeNarrows() {
        open();
        type("פורים");
        assertTrue(dump(), has("פורים"));
        tapExact("אירועים");
        assertTrue(dump(), has("לא נמצא באירועים"));
        tapExact("חיפוש בהכול");
        assertTrue(dump(), has("תוצאות"));
        tapExact("ניקוי החיפוש");
        assertTrue(dump(), has("להציג עוד"));
        type("אין כזה דבר");
        assertTrue(dump(), has("לא נמצאו תוצאות"));
        assertFalse(dump(), has("חיפוש בהכול"));
    }

    @Test public void tappingAnEventGoesToItsDayAndOpensItsCard() {
        open();
        type("רופא");
        tap("16:30 רופא");
        assertFalse(dump(), has("סדר יום וחיפוש"));
        assertTrue(dump(), has("רופא שיניים"));
        assertTrue(dump(), has("סגירה"));
    }

    @Test public void onALaterDayTheListMovesOn() {
        open();
        com.galaxyjewishcalendar.revived.Today.use(java.time.Clock.fixed(java.time.Instant.parse("2026-12-25T09:00:00Z"), java.time.ZoneId.of("Asia/Jerusalem")));
        controller.pause().resume();
        idle();
        assertFalse(dump(), has("רופא שיניים"));
    }

    @Test public void marksAloneAreNotASearch() {
        open();
        type("\"");
        assertTrue(dump(), has("להציג עוד"));
    }

    @Test public void showMoreAddsDatesUnderTheOnesThere() {
        open();
        assertFalse(dump(), has("שבועות"));
        tapExact("להציג עוד");
        tapExact("להציג עוד");
        assertTrue(dump(), has("שבועות"));
        assertTrue(dump(), has("עשרה בטבת"));
    }

    @Test public void everyRowHasItsDateInBothCalendarsAndTheYearsAreAbove() {
        open();
        assertTrue(dump(), hasExact("תשפ״ז")); // the strip's: the rows say their years only inside a sentence
        assertTrue(dump(), hasExact("2026"));
        assertTrue(dump(), hasExact("2027")); // the title where the new year starts
        assertTrue(dump(), has("הבא"));
    }

    @Test public void backFromADayReturnsToTheSameSearch() {
        open();
        type("חנוכה");
        tap("תשפ״ח"); // next year's: nothing on that day but the holiday
        assertFalse(dump(), has("סדר יום וחיפוש"));
        back();
        assertTrue(dump(), has("סדר יום וחיפוש"));
        assertEquals("חנוכה", field().getText().toString());
    }

    @Test public void backClosesTheDayCardAndThenReturns() {
        open();
        type("רופא");
        tap("16:30 רופא");
        back();
        assertFalse(dump(), has("סדר יום וחיפוש"));
        back();
        assertTrue(dump(), has("סדר יום וחיפוש"));
        assertEquals("רופא", field().getText().toString());
    }

    @Test public void choosingAnotherDayForgetsTheReturn() {
        open();
        type("חנוכה");
        tap("תשפ״ח");
        for (android.view.View v : screen())
            if (v instanceof CellView && !((CellView) v).cell().selected) { tapView(v); break; }
        back();
        assertFalse(dump(), has("סדר יום וחיפוש"));
    }

    @Test public void theDatesShownAreStillThereAfterBack() {
        open();
        tapExact("להציג עוד");
        tapExact("להציג עוד");
        tap("שבועות");
        back();
        assertTrue(dump(), has("שבועות"));
    }

    @Test public void undoingADeleteBringsTheEventBackToTheList() {
        open();
        type("רופא");
        tap("16:30 רופא");
        tap("מחק את רופא שיניים");
        back();
        back();
        assertTrue(dump(), has("לא נמצאו תוצאות"));
        tapExact("ביטול");
        assertTrue(dump(), has("16:30 רופא שיניים"));
    }

    @Test public void backClosesThePage() {
        open();
        activity.onBackPressed();
        idle();
        assertFalse(dump(), has("להציג עוד"));
    }
}
