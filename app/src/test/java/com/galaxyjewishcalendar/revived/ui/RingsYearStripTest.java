package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;

import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.galaxyjewishcalendar.revived.events.ZmanReminderStore;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/**
 * The years strip above the table of next rings: it shows the years of the top row until a new year's title reaches the top edge,
 * the new year then rides in from below while the old one leaves upwards, and takes over once the title has passed the strip.
 * A weekly reminder over 80 rows always crosses one Hebrew and one Gregorian new year, whatever today is.
 */
@RunWith(RobolectricTestRunner.class)
public class RingsYearStripTest extends AppDriver {
    private static final java.util.concurrent.Executor REAL_WORKER = ChoiceSheets.worker;

    @Before public void ringsAtOnce() { ChoiceSheets.worker = Runnable::run; }

    @After public void ringsOnTheirThread() { ChoiceSheets.worker = REAL_WORKER; }

    private Sheet sheet;
    private ViewGroup table;

    private void openTable() {
        new ZmanReminderStore(RuntimeEnvironment.getApplication()).save(new ZmanReminder(0, "tzeit", true, 5, 0x02, false, true)); // Mondays only
        launch();
        tapExact("עוד");
        tapExact("הגדרות");
        tap("תזכורות לזמני היום");
        tap("5 דקות אחרי צאת הכוכבים");
        tap("לחצו לרשימת התזכורות הבאות");
        for (int i = 0; i < 7; i++) tapExact("להציג עוד");
        sheet = find(activity.getWindow().getDecorView(), Sheet.class);
        View firstRow = null;
        for (View v : screen()) if (desc(v).startsWith("הבאה: ") && !desc(v).contains("לחצו")) firstRow = v; // not the form's own line under the sheet
        assertNotNull("the table has rows", firstRow);
        table = (ViewGroup) firstRow.getParent().getParent(); // the nearest row sits in a frame
    }

    private static <T> T find(View v, Class<T> type) {
        if (type.isInstance(v) && v.isShown()) return type.cast(v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { T f = find(((ViewGroup) v).getChildAt(i), type); if (f != null) return f; }
        return null;
    }

    /** The year title of one calendar (0 Hebrew, at the start; 1 Gregorian, at the end): a row of two texts without a TalkBack sentence (the nearest ring's frame is not a row). */
    private View heading(int side) {
        for (int i = 0; i < table.getChildCount(); i++) {
            View c = table.getChildAt(i);
            if (c instanceof android.widget.LinearLayout && desc(c).isEmpty() && ((ViewGroup) c).getChildCount() == 2 && !text(((ViewGroup) c).getChildAt(side)).isEmpty()) return c;
        }
        return null;
    }

    /** The strip's slot of one calendar: [0] the year shown, [1] the coming one. */
    private TextView[] slot(int side) {
        ViewGroup top = (ViewGroup) sheet.header().getChildAt(0), strip = (ViewGroup) top.getChildAt(2), s = (ViewGroup) strip.getChildAt(side);
        return new TextView[] {(TextView) s.getChildAt(0), (TextView) s.getChildAt(1)};
    }

    /** Scrolls so the title's own text starts {@code t} pixels below the top edge of the list (negative: above it). */
    private void textAt(View heading, int t) {
        sheet.scrollBodyTo(table.getTop() + heading.getTop() + heading.getPaddingTop() - t);
        assertEquals("the list could scroll that far", table.getTop() + heading.getTop() + heading.getPaddingTop() - t, sheet.scrollY());
    }

    private void check(int side) {
        View h = heading(side);
        assertNotNull("a new " + (side == 0 ? "Hebrew" : "Gregorian") + " year starts in the table", h);
        String year = text(((ViewGroup) h).getChildAt(side));
        int strip = Ui.dpi(activity, 20), other = 1 - side;
        TextView[] s = slot(side);

        textAt(h, 5);
        String old = s[0].getText().toString();
        String otherYear = slot(other)[0].getText().toString();
        assertNotEquals("before the title reaches the top the strip keeps the old year", year, old);
        assertEquals(View.INVISIBLE, s[1].getVisibility());

        textAt(h, -strip / 2);
        assertEquals("halfway: the old year is still there, moved up by the rise", old, s[0].getText().toString());
        assertEquals(-strip / 2f, s[0].getTranslationY(), 1f);
        assertEquals("and the new one comes in from below", View.VISIBLE, s[1].getVisibility());
        assertEquals(year, s[1].getText().toString());
        assertEquals(strip / 2f, s[1].getTranslationY(), 1f);

        textAt(h, -strip - 2);
        assertEquals("once past the strip the new year is the one shown", year, s[0].getText().toString());
        assertEquals(0f, s[0].getTranslationY(), 0.01f);
        assertEquals(View.INVISIBLE, s[1].getVisibility());
        assertEquals("the other calendar's year stays put", otherYear, slot(other)[0].getText().toString());
    }

    @Test public void theGregorianYearChangesInTheStripAsItsTitlePasses() {
        openTable();
        check(1);
    }

    @Test public void theHebrewYearChangesInTheStripAsItsTitlePasses() {
        openTable();
        check(0);
    }
}
