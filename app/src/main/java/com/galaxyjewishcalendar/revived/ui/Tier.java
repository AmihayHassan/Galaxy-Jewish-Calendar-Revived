package com.galaxyjewishcalendar.revived.ui;

/**
 * How much a month cell shows, chosen from the height of one cell of a 6-week month. One shared function for every month,
 * so the grid never changes style between months. A small hysteresis keeps it from flickering at a boundary.
 *
 * A: other-calendar date + big date + holiday name (up to 2 lines); B: big date + one-line holiday name;
 * C: big date + dot; D: big date only.
 */
public final class Tier {
    private Tier() {}

    public static final int A = 3, B = 2, C = 1, D = 0;
    /** Height in dp of everything except the 6 week rows (bars, card, weekday row): 397 measured on the final design + 56 for the reserved next-event slot. */
    static final float CHROME_DP = 453f;
    static final float[] LOWER_BOUND = {Float.NEGATIVE_INFINITY, 48f, 56f, 65f}; // index = tier
    static final float HYSTERESIS_DP = 2f;

    /** Height of one cell when the screen area (below the status bar, above the nav bar) is {@code areaHeightDp}. */
    public static float cellHeightDp(float areaHeightDp) { return (areaHeightDp - CHROME_DP) / 6f; }

    /** From this font scale a holiday name no longer fits a cell (two-line names are cut at 1.3, still fit at 1.15). */
    static final float LARGE_TEXT = 1.3f;

    /** The tier to draw with: large text counts as a small cell, so the name gives way to a dot (the saved choice stays; the bottom card keeps the name). */
    public static int forFont(int tier, float fontScale) { return fontScale >= LARGE_TEXT && tier > C ? C : tier; }

    /** Tier for a cell height; {@code previous} is the tier used before (or -1) to apply the hysteresis. */
    public static int of(float cellDp, int previous) {
        int t = D;
        for (int k = A; k > D; k--) {
            if (cellDp >= LOWER_BOUND[k]) { t = k; break; }
        }
        if (previous >= D && previous <= A && previous != t) {
            // stay on the previous tier while within 2 dp of its edge
            float low = LOWER_BOUND[previous], high = previous == A ? Float.POSITIVE_INFINITY : LOWER_BOUND[previous + 1];
            if (cellDp >= low - HYSTERESIS_DP && cellDp < high + HYSTERESIS_DP) return previous;
        }
        return t;
    }

    /** Lift of the big date (dp) between 65 and 73 dp cells, so a two-line holiday still fits below it. */
    public static float nudgeDp(float cellDp) { return cellDp >= 73f ? 0f : cellDp >= 65f ? Math.min(4f, 73f - cellDp) : 0f; }
}
