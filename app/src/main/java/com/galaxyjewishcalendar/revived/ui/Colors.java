package com.galaxyjewishcalendar.revived.ui;

import android.graphics.Color;

/** Colours of the final design (dark theme only). */
public final class Colors {
    private Colors() {}

    public static final int BG = 0xFF0D0F14, BAR = 0xFF1C2029, CARD = 0xFF161A22, DIVIDER = 0xFF2A2E38;
    public static final int WHITE = Color.WHITE, GRAY = 0xFFA3A3A3, MUTED = 0xFFC3C8D2, ACCENT = 0xFF8FC1FF, ON_ACCENT = 0xFF0B1B33;
    public static final int SELECTED = 0xFF1F4E8C, TODAY = 0xFF1B2A44;
    public static final int RING_SELECTED = 0xFF8FC1FF, RING_TODAY = 0xFF6AA9FF, RING_BOTH = 0xFFFFD166;
    public static final int FRIDAY = 0xFF14AAF9, SATURDAY = 0xFFE34C23, FRIDAY_HEADER = 0xFF3F74E8, SATURDAY_HEADER = 0xFFF91F1F;
    public static final int OUT_OF_MONTH = 0xFF6F7B8F, OUT_SUB = 0xFF6B6B6B, SUB_SELECTED = 0xFFD6E6FF, LINE = 0xFFC3D6F5;
    public static final int DISABLED_TEXT = 0xFFAAB1BE;

    /** Day number colour by kind ("hol", "fast", "erev", "rc"). */
    public static int kindStrong(String kind) {
        switch (kind) {
            case "hol": return 0xFFDF40EA;
            case "erev": return 0xFFED91ED;
            case "fast": return 0xFFD19A12;
            case "rc": return 0xFFEF8F8F;
            default: return WHITE;
        }
    }

    /** Lighter tint of the same colours, for holiday names (better contrast on the dark cell). */
    public static int kindTint(String kind) {
        switch (kind) {
            case "hol": return 0xFFF6AEF9;
            case "erev": return 0xFFF7D1F7;
            case "fast": return 0xFFE4C366;
            case "rc": return 0xFFF6B9B9;
            default: return 0xFFF6AEF9;
        }
    }
}
