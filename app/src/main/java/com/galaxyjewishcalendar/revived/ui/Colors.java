package com.galaxyjewishcalendar.revived.ui;

/**
 * Every colour of the app (in three palettes: classic, modern and מגן עיניי), named after its Material 3 role. The values depend on the look the person chose (dark or light, and
 * high contrast on top): {@link #apply} sets them once, before any view is built, and the activity is recreated when the choice
 * changes. Nothing else in the code holds a colour literal, except colours that are a mix of two roles and the white of a logo plate and of initials on their fixed dark disc (in CreditsCard).
 * Contrast (WCAG): text 4.5:1 or more on every surface it sits on, edges of anything you tap 3:1 or more; high contrast reaches 7:1.
 */
public final class Colors {
    private Colors() {}

    public static final int DARK = 0, LIGHT = 1, SYSTEM = 2;
    /** The palettes: the original colours, the soft, even Material 3 ones, and those of the מגן עיניי edition (its brand teal and gold). */
    public static final int CLASSIC = 0, MODERN = 1, MAGEN = 2;

    public static int SURFACE, SURFACE_CONTAINER, SURFACE_CONTAINER_HIGH, SURFACE_CONTAINER_HIGHEST, BAR;
    public static int ON_SURFACE, ON_SURFACE_VARIANT, ON_SURFACE_DIM, OUT_OF_MONTH;
    public static int OUTLINE, OUTLINE_VARIANT, EDGE;
    public static int PRIMARY, ON_PRIMARY, PRIMARY_CONTAINER, PRIMARY_TEXT, SUB_SELECTED, TODAY;
    public static int RING_SELECTED, RING_TODAY, RING_BOTH;
    public static int FRIDAY, SATURDAY, FRIDAY_HEADER, SATURDAY_HEADER;
    public static int DANGER, ERROR;
    /** The wheat of the Omer (straw yellow, paler and greener than the amber of the holidays): the icon only, never a number or a text. */
    public static int OMER;
    private static boolean omerHidden;
    /** High contrast only, 0 otherwise: the gray that shows between the day cells and the line round each of them (3:1 on the cell). */
    public static int GRID_GAP, GRID_LINE;

    /**
     * The wheat behind a day of the count in the month grid as ARGB; 0 = none (high contrast). Straw, or white on the dark looks' selection fill
     * (white would not show on a light one). Half strength, a quarter on a day of another month. A name over it gets a see-through outline in the
     * cell's color (CellView).
     */
    public static int omerWash(boolean inMonth, boolean selected) {
        if (omerHidden) return 0;
        return (selected && !isLight() ? 0xFFFFFF : OMER & 0xFFFFFF) | (inMonth || selected ? 0x80 : 0x40) << 24;
    }
    public static int THUMB_ON, THUMB_TICK;
    /** Over a pressed or focused view: the text colour at a low opacity (Material state layer). */
    public static int PRESS, SCRIM;
    private static int hol, holTint, erev, erevTint, fast, fastTint, rc, rcTint;
    private static final String[] PHASES = {"sun", "mid", "set", "night", "night2", "dark"};
    private static int[] phaseAccent;
    private static int phaseDefault;
    private static boolean light;

    static { apply(DARK, false, true); }

    public static boolean isLight() { return light; }

    /** Sets every colour for the chosen look; {@code systemNight} is what the phone is on now (used when the choice is SYSTEM). */
    public static void apply(int theme, boolean highContrast, boolean systemNight) { apply(theme, CLASSIC, highContrast, systemNight); }

    /** As above, in the chosen palette (CLASSIC, MODERN or MAGEN). */
    public static void apply(int theme, int pal, boolean highContrast, boolean systemNight) {
        shownTheme = theme; shownPalette = pal; shownHighContrast = highContrast; shownNight = systemNight;
        light = theme == LIGHT || (theme == SYSTEM && !systemNight);
        GRID_GAP = GRID_LINE = 0;
        if (light) { if (pal == MODERN) modernLight(); else if (pal == MAGEN) magenLight(); else classicLight(); }
        else { if (pal == MODERN) modernDark(); else if (pal == MAGEN) magenDark(); else classicDark(); }
        if (highContrast) {
            if (pal == MODERN) { if (light) modernHighContrastLight(); else modernHighContrastDark(); }
            else if (light) highContrastLight(); else highContrastDark();
            if (pal == MAGEN && light) PRIMARY = PRIMARY_TEXT = RING_SELECTED = THUMB_TICK = FRIDAY = FRIDAY_HEADER = 0xFF00506A; // teal, not the classic blue
            if (pal == MAGEN && !light) { FRIDAY_HEADER = PRIMARY; GRID_GAP = 0xFF3D424D; } // its card is lighter than classic's
        }
        BAR = pal == MAGEN && light ? SURFACE_CONTAINER : SURFACE_CONTAINER_HIGH; // magen light keeps its white bars; its chips are gray
        omerHidden = highContrast;
    }

    private static int shownTheme, shownPalette;
    private static boolean shownHighContrast, shownNight;

    /**
     * What stands for a palette where one is chosen, in the look that is on now: its page color, then the colors the calendar draws with
     * (controls, שבת, holidays, ערב חג, fasts, ראש חודש). UI thread only: it puts that palette on for a moment.
     */
    static int[] sample(int pal) {
        int theme = shownTheme, was = shownPalette;
        boolean hc = shownHighContrast, night = shownNight;
        apply(theme, pal, hc, night);
        int[] c = {SURFACE, PRIMARY, SATURDAY, hol, erev, fast, rc};
        apply(theme, was, hc, night);
        return c;
    }

    private static void classicLight() {
        OMER = 0xFF7D6E1C;
        SURFACE = 0xFFF7F9FC; SURFACE_CONTAINER = 0xFFFFFFFF; SURFACE_CONTAINER_HIGH = 0xFFECEFF4; SURFACE_CONTAINER_HIGHEST = 0xFFE1E6EF;
        ON_SURFACE = 0xFF1A1C20; ON_SURFACE_VARIANT = 0xFF3A3F4A; ON_SURFACE_DIM = 0xFF565D6B; OUT_OF_MONTH = 0xFF6B7280;
        OUTLINE = 0xFF767C88; OUTLINE_VARIANT = 0xFFD8DCE3; EDGE = 0xFFC5CBD6;
        PRIMARY = 0xFF1F5FAD; ON_PRIMARY = 0xFFFFFFFF; PRIMARY_CONTAINER = 0xFFD3E3FF; PRIMARY_TEXT = 0xFF1F5FAD; SUB_SELECTED = 0xFF0B1B33; TODAY = 0xFFE3ECF8;
        RING_SELECTED = 0xFF1F5FAD; RING_TODAY = 0xFF2F6FD0; RING_BOTH = 0xFF8C6100;
        FRIDAY = 0xFF0061A4; SATURDAY = 0xFFB3200F; FRIDAY_HEADER = 0xFF2F5BC7; SATURDAY_HEADER = 0xFFC8102E;
        DANGER = 0xFFB3261E; ERROR = 0xFF9C1C16;
        THUMB_ON = 0xFFFFFFFF; THUMB_TICK = 0xFF1F5FAD;
        PRESS = 0x1F1A1C20; SCRIM = 0x52000000;
        hol = 0xFFA3209F; holTint = 0xFF8E1B99; erev = 0xFF6D3FB8; erevTint = 0xFF5B2F9C;
        fast = 0xFF8A5A00; fastTint = 0xFF7A5100; rc = 0xFFB3261E; rcTint = 0xFFA12C2C;
        phaseAccent = new int[] {0xFF8C6100, 0xFF0F6E8C, 0xFFB34A1E, 0xFF7A4BA8, 0xFF6A4590, 0xFF5C6270};
        phaseDefault = 0xFF767C88;
    }

    private static void classicDark() {
        OMER = 0xFFE6D48A;
        SURFACE = 0xFF0D0F14; SURFACE_CONTAINER = 0xFF161A22; SURFACE_CONTAINER_HIGH = 0xFF1C2029; SURFACE_CONTAINER_HIGHEST = 0xFF2A3442;
        ON_SURFACE = 0xFFECEEF3; ON_SURFACE_VARIANT = 0xFFC3C8D2; ON_SURFACE_DIM = 0xFFAAB1BE; OUT_OF_MONTH = 0xFF8A93A3;
        OUTLINE = 0xFF8A93A3; OUTLINE_VARIANT = 0xFF2A2E38; EDGE = 0xFF3D424D;
        PRIMARY = 0xFF8FC1FF; ON_PRIMARY = 0xFF0B1B33; PRIMARY_CONTAINER = 0xFF1F4E8C; PRIMARY_TEXT = 0xFFC3D6F5; SUB_SELECTED = 0xFFD6E6FF; TODAY = 0xFF1B2A44;
        RING_SELECTED = 0xFF8FC1FF; RING_TODAY = 0xFF6AA9FF; RING_BOTH = 0xFFFFD166;
        FRIDAY = 0xFF14AAF9; SATURDAY = 0xFFFF6B5A; FRIDAY_HEADER = 0xFF5B8DEF; SATURDAY_HEADER = 0xFFFF5A3C;
        DANGER = 0xFFFF8A80; ERROR = 0xFFFFB4AB;
        THUMB_ON = ON_SURFACE; THUMB_TICK = PRIMARY_CONTAINER;
        PRESS = 0x29ECEEF3; SCRIM = 0x8C000000;
        hol = 0xFFE64BF0; holTint = 0xFFF6AEF9; erev = 0xFFED91ED; erevTint = 0xFFF7D1F7;
        fast = 0xFFD19A12; fastTint = 0xFFE4C366; rc = 0xFFEF8F8F; rcTint = 0xFFF6B9B9;
        phaseAccent = new int[] {0xFFF5B93A, 0xFF95D2EB, 0xFFE8794A, 0xFFB07CD6, 0xFF9468BC, 0xFF8A93A3};
        phaseDefault = 0xFF3D424D;
    }

    // The מגן עיניי values are that edition's own, unchanged (its ui/Colors on the magen-einai branch of the contributor's fork); only the role names are ours.
    private static void magenLight() {
        OMER = 0xFF7D6E1C;
        SURFACE = 0xFFF2F4F6; SURFACE_CONTAINER = 0xFFFFFFFF; SURFACE_CONTAINER_HIGH = 0xFFEFF3F5; SURFACE_CONTAINER_HIGHEST = 0xFFE3E7EB;
        ON_SURFACE = 0xFF1B2328; ON_SURFACE_VARIANT = 0xFF46525B; ON_SURFACE_DIM = 0xFF5B6770; OUT_OF_MONTH = 0xFFA6B0B7;
        OUTLINE = 0xFF9AA5AD; OUTLINE_VARIANT = 0xFFE3E7EB; EDGE = 0xFFCED5DB;
        PRIMARY = 0xFF1A7C9B; ON_PRIMARY = 0xFFFFFFFF; PRIMARY_CONTAINER = 0xFFD9EEF5; PRIMARY_TEXT = 0xFF1A7C9B; SUB_SELECTED = 0xFF145E76; TODAY = 0xFFEDF6F9;
        RING_SELECTED = 0xFF1A7C9B; RING_TODAY = 0xFF7CBFD5; RING_BOTH = 0xFFB08A3E;
        FRIDAY = 0xFF1A7C9B; SATURDAY = 0xFFB0372B; FRIDAY_HEADER = 0xFF1A7C9B; SATURDAY_HEADER = 0xFFB0372B;
        DANGER = 0xFFB3261E; ERROR = 0xFFB3261E;
        THUMB_ON = 0xFFFFFFFF; THUMB_TICK = 0xFF1A7C9B;
        PRESS = 0x1F000000; SCRIM = 0x66000000;
        hol = 0xFF9A6B14; holTint = 0xFF86600F; erev = 0xFFA9823A; erevTint = 0xFF8F6C2B;
        fast = 0xFF52677D; fastTint = 0xFF4A5E72; rc = 0xFF6A4FA3; rcTint = 0xFF5E4596;
        phaseAccent = new int[] {0xFFC08410, 0xFF2389AC, 0xFFC4512A, 0xFF6E52A6, 0xFF5D4592, 0xFF6B7780};
        phaseDefault = 0xFFCED5DB;
    }

    private static void magenDark() {
        OMER = 0xFFE6D48A;
        SURFACE = 0xFF0F1417; SURFACE_CONTAINER = 0xFF182026; SURFACE_CONTAINER_HIGH = 0xFF1B252B; SURFACE_CONTAINER_HIGHEST = 0xFF232E35;
        ON_SURFACE = 0xFFF1F4F6; ON_SURFACE_VARIANT = 0xFFC4CCD2; ON_SURFACE_DIM = 0xFFA4AFB6; OUT_OF_MONTH = 0xFF65727A;
        OUTLINE = 0xFF5B6870; OUTLINE_VARIANT = 0xFF29333A; EDGE = 0xFF3A464E;
        PRIMARY = 0xFF62BCDA; ON_PRIMARY = 0xFF06242F; PRIMARY_CONTAINER = 0xFF1C4A5B; PRIMARY_TEXT = 0xFFA3D6E8; SUB_SELECTED = 0xFFCDEBF4; TODAY = 0xFF1A3039;
        RING_SELECTED = 0xFF62BCDA; RING_TODAY = 0xFF3F91AD; RING_BOTH = 0xFFD8B66F;
        FRIDAY = 0xFF62BCDA; SATURDAY = 0xFFF28B7C; FRIDAY_HEADER = 0xFF62BCDA; SATURDAY_HEADER = 0xFFF28B7C;
        DANGER = 0xFFFF8A80; ERROR = 0xFFFFB4AB;
        THUMB_ON = 0xFFF1F4F6; THUMB_TICK = 0xFF1C4A5B;
        PRESS = 0x33FFFFFF; SCRIM = 0x8C000000;
        hol = 0xFFE3BE6F; holTint = 0xFFEDD08F; erev = 0xFFEBD39F; erevTint = 0xFFF2E0B8;
        fast = 0xFFAEBDCE; fastTint = 0xFFC6D1DD; rc = 0xFFBCA9E8; rcTint = 0xFFD0C3F1;
        phaseAccent = new int[] {0xFFF2BE4E, 0xFF8ED0E8, 0xFFEE8458, 0xFFB69AE0, 0xFF9C80CC, 0xFF8A97A0};
        phaseDefault = 0xFF3A464E;
    }

    private static void modernLight() {
        OMER = 0xFF7D6E1C;
        SURFACE = 0xFFF8F9FB; SURFACE_CONTAINER = 0xFFEDEEF0; SURFACE_CONTAINER_HIGH = 0xFFE7E8EA; SURFACE_CONTAINER_HIGHEST = 0xFFE1E3E4;
        ON_SURFACE = 0xFF2E3132; ON_SURFACE_VARIANT = 0xFF4C5458; ON_SURFACE_DIM = 0xFF586064; OUT_OF_MONTH = 0xFF61696E;
        OUTLINE = 0xFF757D82; OUTLINE_VARIANT = 0xFFC5CDD2; EDGE = 0xFFBAC2C7;
        PRIMARY = 0xFF006C89; ON_PRIMARY = 0xFFFFFFFF; PRIMARY_CONTAINER = 0xFFACE5FF; PRIMARY_TEXT = 0xFF006C89; SUB_SELECTED = 0xFF003545; TODAY = 0xFFCAEEFF;
        RING_SELECTED = 0xFF006C89; RING_TODAY = 0xFF338DAD; RING_BOTH = 0xFF8B6007;
        FRIDAY = 0xFF00718F; SATURDAY = 0xFFAB342C; FRIDAY_HEADER = 0xFF00718F; SATURDAY_HEADER = 0xFFAB342C;
        DANGER = 0xFFAF2E27; ERROR = 0xFF9B1F1B;
        THUMB_ON = 0xFFFFFFFF; THUMB_TICK = 0xFF006C89;
        PRESS = 0x1F2E3132; SCRIM = 0x52000000;
        hol = 0xFF866200; holTint = 0xFF795900; erev = 0xFF9E551C; erevTint = 0xFF924B13;
        fast = 0xFF5F6974; fastTint = 0xFF55606A; rc = 0xFF705E9C; rcTint = 0xFF665492;
        phaseAccent = new int[] {0xFF8C6700, 0xFF00788A, 0xFFAB5530, 0xFF7563A2, 0xFF67689E, 0xFF666E73};
        phaseDefault = 0xFF757D82;
    }

    private static void modernDark() {
        OMER = 0xFFE0CF86;
        SURFACE = 0xFF15181A; SURFACE_CONTAINER = 0xFF1F2224; SURFACE_CONTAINER_HIGH = 0xFF272A2C; SURFACE_CONTAINER_HIGHEST = 0xFF323537;
        ON_SURFACE = 0xFFD6D7D9; ON_SURFACE_VARIANT = 0xFFB5BDC1; ON_SURFACE_DIM = 0xFFA4ACB1; OUT_OF_MONTH = 0xFF8A9296;
        OUTLINE = 0xFF858D91; OUTLINE_VARIANT = 0xFF3B4347; EDGE = 0xFF495155;
        PRIMARY = 0xFF73C6E8; ON_PRIMARY = 0xFF00313F; PRIMARY_CONTAINER = 0xFF004D63; PRIMARY_TEXT = 0xFF7ED1F4; SUB_SELECTED = 0xFFACE5FF; TODAY = 0xFF003545;
        RING_SELECTED = 0xFF73C6E8; RING_TODAY = 0xFF4AA0C1; RING_BOTH = 0xFFDAA54D;
        FRIDAY = 0xFF65B8DA; SATURDAY = 0xFFFF8073; FRIDAY_HEADER = 0xFF65B8DA; SATURDAY_HEADER = 0xFFFF8073;
        DANGER = 0xFFFFACA2; ERROR = 0xFFFFB4AB;
        THUMB_ON = 0xFFD6D7D9; THUMB_TICK = 0xFF004D63;
        PRESS = 0x29D6D7D9; SCRIM = 0x8C000000;
        hol = 0xFFD5A73F; holTint = 0xFFEABA50; erev = 0xFFF2985A; erevTint = 0xFFFFAF7A;
        fast = 0xFFA4AFBB; fastTint = 0xFFB7C2CE; rc = 0xFFB7A3E7; rcTint = 0xFFCBB6FC;
        phaseAccent = new int[] {0xFFD8AA41, 0xFF5FBDD2, 0xFFFD966C, 0xFFBAA6EA, 0xFFABABE6, 0xFFAAB2B6};
        phaseDefault = 0xFF858D91;
    }

    private static void highContrastDark() {
        OMER = 0xFFF0E2A0;
        GRID_GAP = 0xFF3A3F4A; GRID_LINE = 0xFF646A7A;
        ON_SURFACE = THUMB_ON = 0xFFFFFFFF; ON_SURFACE_VARIANT = 0xFFDDE3EC; ON_SURFACE_DIM = OUTLINE = 0xFFC3C8D2; OUT_OF_MONTH = 0xFF9AA2B1;
        OUTLINE_VARIANT = EDGE = 0xFF5A6070; SATURDAY = SATURDAY_HEADER = 0xFFFF8A80; FRIDAY_HEADER = 0xFF8FC1FF;
        PRESS = 0x3DFFFFFF;
        hol = holTint; erev = erevTint; fast = fastTint; rc = rcTint;
    }

    private static void highContrastLight() {
        OMER = 0xFF4F4500;
        GRID_GAP = 0xFFC5CBD6; GRID_LINE = 0xFF8A909C;
        ON_SURFACE = 0xFF000000; ON_SURFACE_VARIANT = 0xFF2A2D34; ON_SURFACE_DIM = OUTLINE = 0xFF44474F; OUT_OF_MONTH = 0xFF4A505E;
        OUTLINE_VARIANT = EDGE = 0xFF767C88; PRIMARY = PRIMARY_TEXT = RING_SELECTED = THUMB_TICK = FRIDAY_HEADER = 0xFF174A8A;
        FRIDAY = 0xFF004C80; SATURDAY = SATURDAY_HEADER = 0xFF9A1B0C;
        PRESS = 0x33000000;
        hol = holTint = 0xFF7A1585; erev = erevTint = 0xFF4F2A8A; fast = fastTint = 0xFF6B4600; rc = rcTint = 0xFF8A1F1F;
    }

    /** The modern palette in high contrast: the surfaces stay even softer, while text, edges and the day colours (Saturday, holidays) reach 7:1. */
    private static void modernHighContrastLight() {
        OMER = 0xFF4F4500;
        GRID_GAP = 0xFFBEC4C8; GRID_LINE = 0xFF838B8F;
        SURFACE = 0xFFFBFCFE; SURFACE_CONTAINER = 0xFFF5F6F8; SURFACE_CONTAINER_HIGH = 0xFFEFF1F3; SURFACE_CONTAINER_HIGHEST = 0xFFEAEBED;
        ON_SURFACE = 0xFF0E1113; ON_SURFACE_VARIANT = 0xFF2E363A; ON_SURFACE_DIM = 0xFF3B4347; OUT_OF_MONTH = 0xFF4C5458; OUTLINE = 0xFF4C5458;
        OUTLINE_VARIANT = 0xFF8F979C; EDGE = 0xFF7D8589; PRIMARY = 0xFF005269; PRIMARY_TEXT = 0xFF005269; SUB_SELECTED = 0xFF002A37;
        RING_SELECTED = 0xFF005269; RING_TODAY = 0xFF006782; RING_BOTH = 0xFF604100; FRIDAY = 0xFF004D63; SATURDAY = 0xFF8A1C18;
        FRIDAY_HEADER = 0xFF004D63; SATURDAY_HEADER = 0xFF8A1C18; DANGER = 0xFF8E1313; ERROR = 0xFF870D0E; THUMB_TICK = 0xFF005269;
        PRESS = 0x330E1113; SCRIM = 0x66000000; hol = 0xFF5C4300; holTint = 0xFF503A00; erev = 0xFF733600; erevTint = 0xFF652E00; fast = 0xFF3E4852;
        fastTint = 0xFF353F49; rc = 0xFF4E3C78; rcTint = 0xFF44336E;
        phaseAccent = new int[] {0xFF6D5000, 0xFF005E6C, 0xFF8C3D1B, 0xFF5C4A87, 0xFF4F5084, 0xFF4E565A}; phaseDefault = 0xFF4C5458;
    }

    private static void modernHighContrastDark() {
        OMER = 0xFFF0E2A0;
        GRID_GAP = 0xFF3B3F42; GRID_LINE = 0xFF666C6F;
        SURFACE = 0xFF050809; SURFACE_CONTAINER = 0xFF191C1E; SURFACE_CONTAINER_HIGH = 0xFF232628; SURFACE_CONTAINER_HIGHEST = 0xFF303335;
        ON_SURFACE = 0xFFFFFFFF; ON_SURFACE_VARIANT = 0xFFDCE4E9; ON_SURFACE_DIM = 0xFFCBD3D8; OUT_OF_MONTH = 0xFFAFB7BC; OUTLINE = 0xFFC5CDD2;
        OUTLINE_VARIANT = 0xFF70787D; EDGE = 0xFF8F979C; PRIMARY = 0xFF7ED1F4; ON_PRIMARY = 0xFF00232F; PRIMARY_CONTAINER = 0xFF005269;
        PRIMARY_TEXT = 0xFF8ADCFF; SUB_SELECTED = 0xFFD8F2FF; TODAY = 0xFF00232F; RING_SELECTED = 0xFF7ED1F4; RING_TODAY = 0xFF84D7F9;
        RING_BOTH = 0xFFF9AD00; FRIDAY = 0xFF00CBFF; SATURDAY = 0xFFFF897D; FRIDAY_HEADER = 0xFF00CBFF; SATURDAY_HEADER = 0xFFFF897D;
        DANGER = 0xFFFFC3BC; ERROR = 0xFFFFDAD6; THUMB_ON = 0xFFFFFFFF; THUMB_TICK = 0xFF005269; PRESS = 0x3DFFFFFF; SCRIM = 0x99000000;
        hol = 0xFFEEB200; holTint = 0xFFFFC32E; erev = 0xFFFFA76B; erevTint = 0xFFFFBE95; fast = 0xFFA7BED5; fastTint = 0xFFB8CFE6; rc = 0xFFC6AFFF;
        rcTint = 0xFFD5C3FF; phaseAccent = new int[] {0xFFF5B700, 0xFF00D3F3, 0xFFFFAD8D, 0xFFCBB5FF, 0xFFBABBFF, 0xFFBAC2C7};
        phaseDefault = 0xFFC5CDD2;
    }

    /** Day number colour by kind ("hol", "fast", "erev", "rc"). */
    public static int kindStrong(String kind) {
        switch (kind) {
            case "hol": return hol;
            case "erev": return erev;
            case "fast": return fast;
            case "rc": return rc;
            default: return ON_SURFACE;
        }
    }

    /** The same colours, for holiday names (the best contrast on the cell). */
    public static int kindTint(String kind) {
        switch (kind) {
            case "hol": return holTint;
            case "erev": return erevTint;
            case "fast": return fastTint;
            case "rc": return rcTint;
            default: return holTint;
        }
    }

    /** Accent of a time-of-day phase ("sun", "mid", "set", "night", "night2", "dark"); {@code phaseDefault} for anything else. */
    public static int phaseAccent(String phase) {
        int i = java.util.Arrays.asList(PHASES).indexOf(phase);
        return i < 0 ? phaseDefault : phaseAccent[i];
    }

    /** The accent at about 10 % (the soft band behind a phase); "dark" is a plain shade, anything else none. */
    public static int phaseTint(String phase) {
        if (phase.equals("dark")) return light ? 0x14000000 : 0x61000000;
        int i = java.util.Arrays.asList(PHASES).indexOf(phase);
        return i < 0 ? 0 : ((light ? 0x1A : 0x24) << 24) | (phaseAccent[i] & 0xFFFFFF);
    }
}
