package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.drawable.ColorDrawable;
import com.galaxyjewishcalendar.revived.Prefs;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import java.time.LocalDate;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** High contrast draws the month grid: gray between the cells and a line round each. */
@RunWith(RobolectricTestRunner.class)
public class GridLineTest {
    @After public void backToDark() { Colors.apply(Colors.DARK, false, true); }

    /** How many rounded rectangles a plain cell paints in the grid's line color. */
    private static int lines(int color) {
        LocalDate day = LocalDate.of(2026, 12, 21);
        MonthModel m = MonthModel.build(MonthModel.Mode.GREGORIAN, LocalDate.of(2026, 12, 1), day.minusDays(1), day.minusDays(1));
        int[] n = {0};
        for (MonthModel.Cell c : m.cells) {
            if (!c.date.equals(day)) continue;
            CellView v = new CellView(RuntimeEnvironment.getApplication());
            v.layout(0, 0, 150, 250);
            v.bind(c, new CellStyle(Tier.A, true, Prefs.HOL_NAME, 0), false);
            v.draw(new Canvas() {
                @Override public void drawRoundRect(RectF r, float rx, float ry, Paint p) {
                    if (p.getStyle() == Paint.Style.STROKE && p.getColor() == color) n[0]++;
                }
            });
        }
        return n[0];
    }

    @Test public void highContrastHasTheLineAndTheGrayBetween() {
        Colors.apply(Colors.LIGHT, true, false);
        assertEquals(1, lines(Colors.GRID_LINE));
        assertEquals(Colors.GRID_GAP, ((ColorDrawable) new MonthGrid(RuntimeEnvironment.getApplication()).getBackground()).getColor());
    }

    @Test public void theNormalLooksHaveNeither() {
        int line = 0xFF8A909C; // the light high-contrast one
        Colors.apply(Colors.LIGHT, false, false);
        assertEquals(0, lines(line));
        assertNull(new MonthGrid(RuntimeEnvironment.getApplication()).getBackground());
    }
}
