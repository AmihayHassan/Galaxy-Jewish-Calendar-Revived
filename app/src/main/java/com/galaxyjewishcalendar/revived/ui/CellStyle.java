package com.galaxyjewishcalendar.revived.ui;

import com.galaxyjewishcalendar.revived.Prefs;

/** What a month cell shows, decided once for the whole grid (same for every month). */
public final class CellStyle {
    public final int tier;
    public final boolean showSub;
    public final String holidayStyle;
    /** Shift of the big date upwards in dp (only between 65 and 73 dp cells, so two-line labels fit). */
    public final float nudgeDp;

    public CellStyle(int tier, boolean showOtherDate, String holidayStyle, float nudgeDp) {
        this.tier = tier;
        this.showSub = showOtherDate && tier != Tier.D;
        this.holidayStyle = holidayStyle;
        this.nudgeDp = nudgeDp;
    }

    /** Holiday written in the cell: only on the roomy tiers and when the user picked "name". */
    public boolean showLabel() { return (tier == Tier.A || tier == Tier.B) && holidayStyle.equals(Prefs.HOL_NAME); }

    /** Small dot instead of the name: tiers C and D, or when the user picked "dot"; never when "none". */
    public boolean showDot() {
        if (holidayStyle.equals(Prefs.HOL_NONE)) return false;
        return tier == Tier.C || tier == Tier.D || holidayStyle.equals(Prefs.HOL_DOT);
    }

    public boolean twoLinesAllowed() { return tier == Tier.A; }

    public boolean sameAs(CellStyle o) {
        return o != null && tier == o.tier && showSub == o.showSub && holidayStyle.equals(o.holidayStyle) && nudgeDp == o.nudgeDp;
    }
}
