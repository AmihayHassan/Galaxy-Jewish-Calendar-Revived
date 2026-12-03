package com.galaxyjewishcalendar.revived.ui;

/** Typing rules of one two-digit time field (hour max 23, minute max 59), as pure functions. */
final class TimeTyping {
    private TimeTyping() {}

    /** Text after typing {@code ch} after {@code base} (0-2 digits), or null to reject the keystroke. A first digit that cannot start a valid two-digit value becomes "0X". */
    static String next(String base, char ch, int max) {
        if (ch < '0' || ch > '9') return null;
        if (base.isEmpty()) return ch - '0' > max / 10 ? "0" + ch : String.valueOf(ch);
        if (base.length() != 1) return null;
        String r = base + ch;
        return Integer.parseInt(r) > max ? null : r;
    }

    /** {@link #next} applied to every typed (or pasted) char; null if any is rejected. */
    static String insert(String base, CharSequence typed, int max) {
        String t = base;
        for (int i = 0; i < typed.length() && t != null; i++) t = next(t, typed.charAt(i), max);
        return t;
    }
}
