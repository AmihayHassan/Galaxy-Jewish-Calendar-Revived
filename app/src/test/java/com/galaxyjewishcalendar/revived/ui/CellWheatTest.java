package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import com.galaxyjewishcalendar.revived.Prefs;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import java.time.LocalDate;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.annotation.GraphicsMode;

/** The faint wheat behind the days of the Omer count in the month grid. */
@RunWith(RobolectricTestRunner.class)
public class CellWheatTest {
    @After public void backToDark() { Colors.apply(Colors.DARK, false, true); }

    private static CellView drawn(MonthModel.Cell cell, int w, int h) {
        CellView v = new CellView(RuntimeEnvironment.getApplication());
        v.layout(0, 0, w, h);
        v.bind(cell, new CellStyle(Tier.A, true, Prefs.HOL_NAME, 0), false);
        v.draw(new Canvas());
        return v;
    }

    private static int px(int dp) { return Ui.dpi(RuntimeEnvironment.getApplication(), dp); }

    private static boolean hasWheat(MonthModel.Cell cell) { return !drawn(cell, px(55), px(88)).wheatBounds().isEmpty(); }

    private static MonthModel.Cell cell(LocalDate day) {
        MonthModel m = MonthModel.build(MonthModel.Mode.GREGORIAN, LocalDate.of(day.getYear(), day.getMonthValue(), 1), day, day);
        for (MonthModel.Cell c : m.cells) if (c.date.equals(day)) return c;
        throw new AssertionError("no cell");
    }

    @Test public void aDayOfTheCountHasItAndAPlainDayDoesNot() {
        assertTrue("day 38", hasWheat(cell(LocalDate.of(2027, 5, 30))));
        assertFalse("a plain day", hasWheat(cell(LocalDate.of(2026, 12, 21))));
        assertFalse("Shavuot", hasWheat(cell(LocalDate.of(2027, 6, 11))));
    }

    @Test public void aDayOfAnotherMonthIsMarkedToo() {
        MonthModel m = MonthModel.build(MonthModel.Mode.GREGORIAN, LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 30), LocalDate.of(2027, 5, 30));
        for (MonthModel.Cell c : m.cells) {
            if (c.inMonth || c.omer == 0) continue;
            assertTrue(c.date.toString(), hasWheat(c));
            return;
        }
        throw new AssertionError("no Omer day outside May in the grid");
    }

    /** Today, not selected, in a May grid. */
    private static MonthModel.Cell today(LocalDate day) {
        MonthModel m = MonthModel.build(MonthModel.Mode.GREGORIAN, LocalDate.of(2027, 5, 1), LocalDate.of(2027, 5, 29), day);
        for (MonthModel.Cell c : m.cells) if (c.date.equals(day)) return c;
        throw new AssertionError("today is not in the grid");
    }

    @Test public void theTintedTodayCellHasItTooEvenWithAName() {
        assertTrue("a plain day", hasWheat(today(LocalDate.of(2027, 5, 30))));
        assertTrue("Lag BaOmer", hasWheat(today(LocalDate.of(2027, 5, 25))));
    }

    /** How each pass over the name is painted, in drawing order. */
    private static java.util.List<String> namePasses(LocalDate day, LocalDate selected, LocalDate today) {
        MonthModel m = MonthModel.build(MonthModel.Mode.GREGORIAN, LocalDate.of(day.getYear(), day.getMonthValue(), 1), selected, today);
        for (MonthModel.Cell c : m.cells) {
            if (!c.date.equals(day)) continue;
            CellView v = new CellView(RuntimeEnvironment.getApplication());
            v.layout(0, 0, px(55), px(88));
            v.bind(c, new CellStyle(Tier.A, true, Prefs.HOL_NAME, 0), false);
            java.util.List<String> passes = new java.util.ArrayList<>();
            v.draw(new Canvas(Bitmap.createBitmap(px(55), px(88), Bitmap.Config.ARGB_8888)) { // a layout draws no lines on a canvas with no size; native, because the legacy shadows lose the line's paint
                private void seen(CharSequence text, int start, int end, Paint p) {
                    if (text.subSequence(start, end).toString().contains(c.label)) passes.add(p.getStyle() + " " + Integer.toHexString(p.getColor()));
                }
                @Override public void drawText(String s, int start, int end, float x, float y, Paint p) { seen(s, start, end, p); }
                @Override public void drawText(CharSequence s, int start, int end, float x, float y, Paint p) { seen(s, start, end, p); }
                @Override public void drawText(char[] s, int index, int count, float x, float y, Paint p) { seen(new String(s), index, index + count, p); }
                @Override public void drawTextRun(CharSequence s, int start, int end, int from, int to, float x, float y, boolean rtl, Paint p) { seen(s, start, end, p); }
                @Override public void drawTextRun(char[] s, int index, int count, int from, int to, float x, float y, boolean rtl, Paint p) { seen(new String(s), index, index + count, p); }
            });
            return passes;
        }
        throw new AssertionError("no cell");
    }

    private static String outline(int fill) { return "STROKE " + Integer.toHexString(Math.round(255 * CellView.NAME_OUTLINE) << 24 | fill & 0xFFFFFF); }

    @Test @GraphicsMode(GraphicsMode.Mode.NATIVE) public void aNameOverTheWheatGetsAnOutlineInTheCellsColor() {
        LocalDate lag = LocalDate.of(2027, 5, 25), other = LocalDate.of(2027, 5, 29);
        String name = "FILL " + Integer.toHexString(Colors.kindTint("hol"));
        assertEquals("plain", java.util.Arrays.asList(outline(Colors.SURFACE_CONTAINER), name), namePasses(lag, other, other));
        assertEquals("today", java.util.Arrays.asList(outline(Colors.TODAY), name), namePasses(lag, other, lag));
        assertEquals("selected", java.util.Arrays.asList(outline(Colors.PRIMARY_CONTAINER), name), namePasses(lag, lag, other));
        LocalDate shavuot = LocalDate.of(2027, 6, 11);
        assertEquals("a name outside the count", 1, namePasses(shavuot, other, other).size());
        Colors.apply(Colors.DARK, true, true);
        assertEquals("high contrast has no wheat to cover", 1, namePasses(lag, other, other).size());
    }

    @Test public void theWheatSitsInTheBottomLeftCornerUnderTheDate() { // the date's box ends 14 dp under the middle
        android.graphics.Rect r = drawn(cell(LocalDate.of(2027, 5, 30)), px(55), px(88)).wheatBounds();
        assertTrue(r.toString(), r.left <= px(6) && r.right <= px(28) && r.top >= px(88 / 2 + 14) && r.bottom <= px(88));
    }

    @Test public void itStaysUnderTheDateInShortCellsAndAtABigFont() {
        for (float font : new float[] {1f, 2f}) {
            RuntimeEnvironment.setFontScale(font);
            for (int dp : new int[] {40, 55, 70, 88}) {
                CellView v = drawn(cell(LocalDate.of(2027, 5, 30)), px(45), px(dp));
                android.graphics.Rect r = v.wheatBounds();
                assertTrue(font + " " + dp + " " + r, r.isEmpty() || (r.top >= v.dateBaseline() && r.height() >= px(8)));
            }
        }
    }

    @Test public void highContrastDrawsNoWheat() {
        Colors.apply(Colors.DARK, true, true);
        assertFalse(hasWheat(cell(LocalDate.of(2027, 5, 30))));
    }
}
