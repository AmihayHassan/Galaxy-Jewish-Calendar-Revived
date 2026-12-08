package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.view.ViewGroup;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** A sheet opens at the top of its new content, and an option list opens with the current choice in sight. */
@RunWith(RobolectricTestRunner.class)
public class SheetScrollTest extends AppDriver {
    private Sheet sheet() { return find(activity.getWindow().getDecorView()); }

    private static Sheet find(View v) {
        if (v instanceof Sheet && v.isShown()) return (Sheet) v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { Sheet s = find(((ViewGroup) v).getChildAt(i)); if (s != null) return s; }
        return null;
    }

    private static View inside(View v, String text) {
        if (text.equals(text(v))) return v;
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) { View f = inside(((ViewGroup) v).getChildAt(i), text); if (f != null) return f; }
        return null;
    }

    private void zmanSheet() {
        launch();
        tapExact("עוד");
        tapExact("הגדרות");
        tap("תזכורות לזמני היום");
        tapExact("תזכורת חדשה"); // tzeit: near the end of the list
        tap("הזמן, ");
    }

    @Test public void newContentStartsAtTheTop() {
        zmanSheet();
        Sheet s = sheet();
        s.scrollBodyTo(10_000);
        assertTrue("the list is long enough to scroll", s.scrollY() > 0);
        Object mine = new Object();
        s.body();
        s.claim(mine); // another owner takes the sheet over
        assertEquals(0, s.scrollY());
    }

    @Test public void theSameOwnerRedrawingInPlaceKeepsItsPlace() {
        zmanSheet();
        Sheet s = sheet();
        Object mine = new Object();
        s.body();
        s.claim(mine);
        s.scrollBodyTo(10_000);
        int y = s.scrollY();
        assertTrue(y > 0);
        s.body();
        s.claim(mine); // a delete or an undo redraws the open list
        assertEquals(y, s.scrollY());
    }

    @Test public void theChosenTimeIsAThirdOfTheWayDown() {
        zmanSheet();
        Sheet s = sheet();
        ViewGroup body = (ViewGroup) inside(s, "הזמן").getParent(); // the sheet's column starts with its title
        View row = null;
        for (int i = 0; i < body.getChildCount(); i++) if (body.getChildAt(i) instanceof OptionRow && body.getChildAt(i).createAccessibilityNodeInfo().isChecked()) row = body.getChildAt(i);
        int h = ((View) body.getParent()).getHeight();
        assertTrue("it was below the first screenful", row.getBottom() > h);
        int want = Math.min(row.getTop() - h / 3, body.getHeight() - h); // a third of the way down, unless the list ends first
        assertEquals(want, s.scrollY());
        assertTrue("fully in sight", row.getTop() >= s.scrollY() && row.getBottom() <= s.scrollY() + h);
    }

    @Test public void anEarlyChoiceDoesNotScroll() {
        zmanSheet();
        tap("עלות השחר"); // the first time of the day; picking it closes the sheet
        tap("הזמן, ");
        assertEquals("already in the first screenful", 0, sheet().scrollY());
    }

}
