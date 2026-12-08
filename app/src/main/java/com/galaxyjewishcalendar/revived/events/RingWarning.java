package com.galaxyjewishcalendar.revived.events;

/** Why reminders may not ring on time, most important first: the reminders list shows the first that applies, or nothing. */
public enum RingWarning {
    BLOCKED("ההתראות כבויות", "בלי הרשאה התזכורות לא יופיעו", "אפשר התראות"),
    NOT_EXACT("ההתראות עלולות להתאחר", "צריך לאפשר לאפליקציה שעונים מעוררים ותזכורות", "לאפשר"),
    SAVER("חיסכון בסוללה פועל, ההתראות עלולות להתאחר", "בהגדרות הסוללה של האפליקציה בחרו ״ללא הגבלה״", "להגדרות הסוללה");

    /** {@code hint} and {@code button} are null when there is nothing more to say or do. */
    public final String title, hint, button;

    RingWarning(String title, String hint, String button) { this.title = title; this.hint = hint; this.button = button; }

    /** The one to show, or null when all is well. */
    public static RingWarning pick(boolean blocked, boolean exactAllowed, boolean powerSave) {
        return blocked ? BLOCKED : !exactAllowed ? NOT_EXACT : powerSave ? SAVER : null;
    }
}
