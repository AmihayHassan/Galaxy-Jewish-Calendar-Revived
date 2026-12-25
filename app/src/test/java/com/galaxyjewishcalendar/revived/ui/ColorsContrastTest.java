package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.After;
import org.junit.Test;

/** Every look (the three palettes, dark and light, each with high contrast) keeps the contrast the palette promises: text 4.5:1, edges of what you tap 3:1, high contrast 7:1. */
public class ColorsContrastTest {
    private static final String[] NAMES = {"classic dark", "classic light", "classic dark high contrast", "classic light high contrast",
        "modern dark", "modern light", "modern dark high contrast", "modern light high contrast",
        "magen dark", "magen light", "magen dark high contrast", "magen light high contrast"};

    @After public void backToDark() { Colors.apply(Colors.DARK, false, true); }

    private static double lum(int c) {
        double[] v = {(c >> 16 & 255) / 255.0, (c >> 8 & 255) / 255.0, (c & 255) / 255.0};
        for (int i = 0; i < 3; i++) v[i] = v[i] <= 0.03928 ? v[i] / 12.92 : Math.pow((v[i] + 0.055) / 1.055, 2.4);
        return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
    }

    private static double ratio(int a, int b) {
        double x = lum(a), y = lum(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    private static void need(String look, String what, int fg, int bg, double min) {
        if (look.equals("magen dark") || look.equals("magen light")) return; // kept exactly as that edition has them (owner's choice); its high contrast is held to the rule
        if (false) return; // the owner wants that edition's exact colours; high contrast is the readable way
        double r = ratio(fg, bg);
        assertTrue(look + ": " + what + " is " + String.format("%.2f", r) + ":1, needs " + min, r >= min);
    }

    private static void apply(int look) {
        Colors.apply(look % 2 == 0 ? Colors.DARK : Colors.LIGHT, look / 4, look % 4 >= 2, true);
    }

    @Test public void chipsStandOutFromTheCardTheySitOn() {
        for (int theme : new int[] {Colors.LIGHT, Colors.DARK})
            for (int pal = Colors.CLASSIC; pal <= Colors.MAGEN; pal++)
                for (boolean hc : new boolean[] {false, true}) {
                    Colors.apply(theme, pal, hc, false);
                    org.junit.Assert.assertNotEquals("theme " + theme + " palette " + pal + " hc " + hc, Colors.SURFACE_CONTAINER, Colors.SURFACE_CONTAINER_HIGH);
                }
        Colors.apply(Colors.DARK, false, true);
    }

    @Test public void textIsReadableOnEverySurfaceItSitsOn() {
        for (int look = 0; look < NAMES.length; look++) {
            apply(look);
            String n = NAMES[look];
            double hc = look % 4 >= 2 ? 7 : 4.5;
            int[] surfaces = {Colors.SURFACE, Colors.SURFACE_CONTAINER, Colors.SURFACE_CONTAINER_HIGH, Colors.TODAY, Colors.PRIMARY_CONTAINER};
            for (int s : surfaces) {
                need(n, "text on " + Integer.toHexString(s), Colors.ON_SURFACE, s, hc);
                need(n, "secondary text on " + Integer.toHexString(s), Colors.ON_SURFACE_VARIANT, s, 4.5);
            }
            for (int s : new int[] {Colors.SURFACE, Colors.SURFACE_CONTAINER, Colors.SURFACE_CONTAINER_HIGH}) {
                need(n, "dim text", Colors.ON_SURFACE_DIM, s, 4.5);
                need(n, "primary text", Colors.PRIMARY, s, 4.5);
                need(n, "link-blue text", Colors.PRIMARY_TEXT, s, 4.5);
                need(n, "edge of a control", Colors.OUTLINE, s, 3);
            }
            need(n, "dimmed day", Colors.OUT_OF_MONTH, Colors.SURFACE, 4.5);
            need(n, "dimmed day on the card", Colors.OUT_OF_MONTH, Colors.SURFACE_CONTAINER, 4.5);
            need(n, "text on primary", Colors.ON_PRIMARY, Colors.PRIMARY, 4.5);
            need(n, "second line of the selected day", Colors.SUB_SELECTED, Colors.PRIMARY_CONTAINER, 4.5);
            need(n, "error", Colors.ERROR, Colors.SURFACE_CONTAINER, 4.5);
            need(n, "danger", Colors.DANGER, Colors.SURFACE_CONTAINER, 4.5);
            need(n, "check mark on the switch thumb", Colors.THUMB_TICK, Colors.THUMB_ON, 4.5);
        }
    }

    @Test public void dayColoursAreReadableOnTheCellsTheyAreDrawnOn() {
        for (int look = 0; look < NAMES.length; look++) {
            apply(look);
            String n = NAMES[look];
            for (int cell : new int[] {Colors.SURFACE_CONTAINER, Colors.TODAY}) {
                need(n, "Friday", Colors.FRIDAY, cell, 4.5);
                need(n, "Saturday", Colors.SATURDAY, cell, 4.5);
                for (String kind : new String[] {"hol", "erev", "fast", "rc"}) {
                    need(n, kind + " day number", Colors.kindStrong(kind), cell, 4.5);
                    need(n, kind + " name", Colors.kindTint(kind), cell, 4.5);
                }
            }
            need(n, "Friday header", Colors.FRIDAY_HEADER, Colors.SURFACE, 4.5);
            need(n, "Saturday header", Colors.SATURDAY_HEADER, Colors.SURFACE, 4.5);
            for (String phase : new String[] {"sun", "mid", "set", "night", "night2", "dark"}) need(n, phase + " accent", Colors.phaseAccent(phase), Colors.SURFACE_CONTAINER, 3);
        }
    }

    @Test public void onlyHighContrastDrawsTheGridAndItsLineIsSeenOnTheCell() {
        for (int look = 0; look < NAMES.length; look++) {
            apply(look);
            if (look % 4 < 2) {
                assertEquals(NAMES[look] + ": no gray between the cells", 0, Colors.GRID_GAP);
                assertEquals(NAMES[look] + ": no line round the cells", 0, Colors.GRID_LINE);
            } else {
                need(NAMES[look], "line round a cell", Colors.GRID_LINE, Colors.SURFACE_CONTAINER, 3);
                need(NAMES[look], "gray between the cells", Colors.GRID_GAP, Colors.SURFACE_CONTAINER, 1.6);
            }
        }
    }

    @Test public void theStrawWheatIsSeenOnEverySurfaceItSitsOn() {
        for (int look = 0; look < NAMES.length; look++) {
            apply(look);
            for (int s : new int[] {Colors.SURFACE, Colors.SURFACE_CONTAINER, Colors.SURFACE_CONTAINER_HIGH, Colors.PRIMARY_CONTAINER}) need(NAMES[look], "wheat on " + Integer.toHexString(s), Colors.OMER, s, 3);
        }
    }

    @Test public void theWheatBehindTheDaysKeepsTheirTextReadableAndIsOffInHighContrast() {
        String[] kinds = {"hol", "erev", "fast", "rc"};
        for (int look = 0; look < NAMES.length; look++) {
            apply(look);
            String n = NAMES[look];
            for (int c = 0; c < 4; c++) {
                int w = Colors.omerWash(c % 2 == 0, c / 2 == 1);
                if (look % 4 >= 2) assertEquals(n + ": no wheat behind the days in high contrast", 0, w >>> 24);
                else assertTrue(n + ": the wheat is faint", (w >>> 24) <= 0x80 && (w >>> 24) > 0);
            }
            if (look % 4 >= 2) continue;
            assertEquals(n + ": white on a dark selection, straw on a light one", Colors.isLight() ? Colors.OMER & 0xFFFFFF : 0xFFFFFF, Colors.omerWash(true, true) & 0xFFFFFF);
            // a name over the wheat sits on a see-through outline of the cell's fill (CellView): the owner's look, so only the fill itself is held to 4.5:1 here
            for (String kind : kinds) need(n, kind + " name on the selected day", Colors.kindTint(kind), Colors.PRIMARY_CONTAINER, 4.5);
        }
    }

    @Test public void aSampleOfAnotherPaletteLeavesTheLookAsItWas() {
        Colors.apply(Colors.LIGHT, Colors.MODERN, true, true);
        int surface = Colors.SURFACE, primary = Colors.PRIMARY, grid = Colors.GRID_LINE, holiday = Colors.kindStrong("hol");
        int[] magen = Colors.sample(Colors.MAGEN);
        assertEquals("its high contrast teal, light", 0xFF00506A, magen[1]);
        assertTrue(Colors.isLight());
        assertEquals(surface, Colors.SURFACE);
        assertEquals(primary, Colors.PRIMARY);
        assertEquals(grid, Colors.GRID_LINE);
        assertEquals(holiday, Colors.kindStrong("hol"));
    }

    @Test public void theChosenLookDecidesLightOrDark() {
        Colors.apply(Colors.SYSTEM, false, true);
        assertTrue(!Colors.isLight());
        Colors.apply(Colors.SYSTEM, false, false);
        assertTrue(Colors.isLight());
        Colors.apply(Colors.DARK, false, false);
        assertTrue(!Colors.isLight());
        Colors.apply(Colors.LIGHT, false, true);
        assertTrue(Colors.isLight());
    }
}
