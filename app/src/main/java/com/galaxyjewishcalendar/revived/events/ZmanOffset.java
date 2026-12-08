package com.galaxyjewishcalendar.revived.events;

/**
 * How far from a time a reminder rings: before, after, or exactly at it. The minutes are kept even while "exactly at the time" is chosen,
 * so going back to before / after finds them again. This is the one value the edit page and the saved memory share.
 */
public final class ZmanOffset {
    public static final int DEFAULT_MINUTES = 5;

    public final boolean after, exact;
    public final int minutes;

    public ZmanOffset(boolean after, boolean exact, int minutes) {
        this.after = after;
        this.exact = exact;
        this.minutes = Math.max(1, Math.min(ZmanReminder.MAX_MINUTES, minutes));
    }

    /** What a saved reminder says; {@code minutesWhenExact} are the minutes to keep in mind when it rings exactly at the time. */
    public static ZmanOffset of(ZmanReminder r, int minutesWhenExact) {
        return new ZmanOffset(r.after, r.minutes == 0, r.minutes == 0 ? minutesWhenExact : r.minutes);
    }

    public ZmanOffset withAfter(boolean v) { return new ZmanOffset(v, exact, minutes); }

    public ZmanOffset withExact(boolean v) { return new ZmanOffset(after, v, minutes); }

    public ZmanOffset withMinutes(int m) { return new ZmanOffset(after, exact, m); }

    /** What goes into a reminder: 0 minutes means exactly at the time (and then the side does not matter). */
    public int ringMinutes() { return exact ? 0 : minutes; }

    public boolean ringAfter() { return exact || after; }
}
