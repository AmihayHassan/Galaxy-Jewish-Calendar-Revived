package com.galaxyjewishcalendar.revived.events;

import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.zmanim.ZmanimRows;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;

/** The words of a time-of-day reminder, in one place so the notification, the list and the edit page say the same thing. */
public final class ZmanReminderText {
    private ZmanReminderText() {}

    private static final String[] DAY_LETTER = {"א", "ב", "ג", "ד", "ה", "ו", "ש"};

    /** The letter of a weekday (0 = Sunday): in the week header, on a chip and in a line of text. */
    public static String dayLetter(int day) { return DAY_LETTER[day]; }
    // the names do not depend on the place or the day: any will do
    private static final GeoLocation ANY_PLACE = new GeoLocation("", 31.7683, 35.2137, 0, java.time.ZoneId.of("Asia/Jerusalem"));

    /** "צאת הכוכבים"; the two authorities of the morning times are told apart ("סוף זמן שמע · מגן אברהם"). */
    public static String zmanName(String key) {
        int clock = ZmanReminder.clock(key);
        if (clock >= 0) return hour(clock);
        if (key.equals(ZmanimRows.CANDLES)) return ZmanimRows.CANDLES_NAME;
        if (key.endsWith(ZmanimRows.VISIBLE)) return zmanName(key.substring(0, key.length() - ZmanimRows.VISIBLE.length())) + " · הנראית"; // the sea-level place has no such row to read the name from
        for (ZmanimRows.Row r : ZmanimRows.of(LocalDate.of(2026, 3, 15), ANY_PLACE)) {
            if (!r.key.equals(key)) continue;
            return key.endsWith("Mga") || key.endsWith("Gra") ? r.name + " · " + (key.endsWith("Mga") ? "מג״א" : "גר״א") : r.name;
        }
        return key;
    }

    /** "5 דקות אחרי", "שעה לפני"… or "בדיוק בזמן". */
    public static String offset(ZmanReminder r) {
        if (r.minutes == 0) return "בדיוק בזמן";
        return minutes(r.minutes) + (r.after ? " אחרי" : " לפני");
    }

    /** A minute of the day as "9:05". */
    public static String hour(int minuteOfDay) { return String.format(java.util.Locale.US, "%d:%02d", minuteOfDay / 60, minuteOfDay % 60); }

    /** Why a fixed hour of the Omer pair has limits: what can be chosen, and the reason. */
    public static String clockLine(long id, int[] window) {
        return id == ZmanReminder.OMER_EVENING ? "אפשר לבחור החל מ־" + twoDigits(window[0]) + " (אחרי צאת הכוכבים)"
                : "אפשר לבחור בין " + twoDigits(window[0]) + " ל־" + twoDigits(window[1]) + " (השלמה עד השקיעה)";
    }

    /** The same for the minutes of the make-up, before or after a time of day. */
    public static String roomLine(boolean after, int most) {
        return "עד " + minutes(most) + (after ? " אחרי (השלמה עד השקיעה)" : " לפני (השלמה החל מהנץ)");
    }

    private static String twoDigits(int minuteOfDay) { return String.format(java.util.Locale.US, "%02d:%02d", minuteOfDay / 60, minuteOfDay % 60); }

    static String minutes(int m) {
        if (m == 1) return "דקה";
        if (m == 2) return "שתי דקות";
        if (m == 60) return "שעה";
        if (m == 120) return "שעתיים";
        return m + " דקות";
    }

    /** "5 דקות אחרי צאת הכוכבים". */
    public static String summary(ZmanReminder r) {
        if (ZmanReminder.clock(r.key) >= 0) return "בשעה " + zmanName(r.key);
        return r.minutes == 0 ? "בזמן " + zmanName(r.key) : offset(r) + " " + zmanName(r.key);
    }

    /** An Omer reminder's short name, on the Omer card and under the list's Omer heading. */
    public static String omerName(ZmanReminder r) { return r.id == ZmanReminder.OMER_EVENING ? "תזכורת בערב" : "השלמה ביום"; }

    /** The words an Omer reminder always starts with. */
    public static final String OMER = "ספירת העומר";

    /** The main line of a reminder: the user's note when there is one, else the timing text. An Omer reminder keeps its own name. */
    public static String title(ZmanReminder r) {
        if (r.omer()) return OMER + " · " + (r.id == ZmanReminder.OMER_EVENING ? "בערב" : "ביום");
        return r.note.isEmpty() ? summary(r) : r.note;
    }

    /** The notification of an Omer reminder: its name, with the user's addition after it. */
    public static String omerHeading(ZmanReminder r) { return r.note.isEmpty() ? OMER : OMER + " · " + r.note; }

    /** And what it says. No number and no day: it must be right whenever it is read. */
    public static String omerBody(ZmanReminder r) {
        return r.id == ZmanReminder.OMER_EVENING ? "לא לשכוח לספור את העומר" : "לא ספרתם בלילה? אפשר לספור עכשיו, בלי ברכה";
    }

    /** The set repeat of an Omer reminder: the evening one counts nights. */
    public static String omerAll(ZmanReminder r) { return r.id == ZmanReminder.OMER_EVENING ? "כל לילות הספירה" : "כל ימי הספירה"; }

    public static String omerShabbat(ZmanReminder r) {
        String when = r.id == ZmanReminder.OMER_EVENING ? "לילי שבת וחג" : "שבת וחג";
        return r.shabbat ? "גם ב" + when : "מלבד " + when;
    }

    /** The muted line under it: the repeat, with the timing text first when the note has taken the main line. */
    public static String detail(ZmanReminder r) {
        if (r.omer()) return (r.note.isEmpty() ? "" : r.note + " · ") + summary(r) + " · " + days(r);
        return r.note.isEmpty() ? days(r) : summary(r) + " · " + days(r);
    }

    /** The switch that keeps an alert silent on Shabbat and holidays: the times-of-day reminders and the repeating events say it the same way. */
    public static final String SHABBAT_TITLE = "לא להתריע בשבת ובחג";

    public static String shabbatHelp(boolean silent) {
        return silent ? "שקט מהשקיעה עד צאת הכוכבים" : "התזכורת תצלצל גם בשבת ובחג";
    }

    /** "יום שני, 7 בדצמבר, 17:03". */
    public static String when(long millis, java.time.ZoneId zone) { return when(millis, zone, false); }

    /** The same; {@code motzei} says the evening after Shabbat ends instead of "שבת" (the time is after sunset on a Saturday). */
    public static String when(long millis, java.time.ZoneId zone, boolean motzei) {
        String[] p = whenParts(millis, zone);
        return (motzei ? "מוצאי שבת" : p[0]) + ", " + p[1] + " ב" + p[2] + ", " + p[3];
    }

    /** The moment in four pieces: {"יום שני", "7", "דצמבר", "17:03"} (the table of rings sets them in columns). */
    public static String[] whenParts(long millis, java.time.ZoneId zone) {
        java.time.ZonedDateTime t = java.time.Instant.ofEpochMilli(millis).atZone(zone);
        return new String[] {com.galaxyjewishcalendar.revived.calendar.MonthModel.dayName(t.toLocalDate()), String.valueOf(t.getDayOfMonth()),
                com.galaxyjewishcalendar.revived.calendar.DatePickerModel.GREG_MONTH[t.getMonthValue() - 1], String.format(java.util.Locale.US, "%d:%02d", t.getHour(), t.getMinute())};
    }

    /** "היום" for today, else "יום ג 10.12". */
    public static String dayWord(LocalDate d) { return d.equals(Today.date()) ? "היום" : shortDay(d); }

    /** "יום ג 10.12". */
    public static String shortDay(java.time.LocalDate d) {
        return "יום " + DAY_LETTER[d.getDayOfWeek().getValue() % 7] + " " + d.getDayOfMonth() + "." + d.getMonthValue();
    }

    /** "כל יום", "ימים א–ה" or the letters of the chosen days. */
    public static String days(ZmanReminder r) {
        if (r.omer()) return omerAll(r) + ", " + omerShabbat(r);
        if (r.dated()) return "פעם אחת · " + shortDay(java.time.LocalDate.ofEpochDay(r.date));
        if (r.once) return r.shabbat ? "פעם אחת, גם בשבת וחג" : "פעם אחת";
        if (r.key.equals(ZmanimRows.CANDLES)) return "כל ערב שבת וחג";
        if (r.days == ZmanReminder.EVERY_DAY) return r.shabbat ? "כל יום, גם בשבת וחג" : "כל יום, מלבד שבת וחג";
        if (r.days == ZmanReminder.WEEKDAYS) return r.shabbat ? Event.WEEKDAYS_LABEL + ", גם בחג" : Event.WEEKDAYS_LABEL;
        return dayList(r.days);
    }

    /** "כל יום", "ימים א–ה" or the letters of the days in the mask (Sunday = bit 0): "יום ב" for one, "ימים ב, ה" for more. */
    public static String dayList(int mask) {
        if (mask == ZmanReminder.EVERY_DAY) return "כל יום";
        if (mask == ZmanReminder.WEEKDAYS) return Event.WEEKDAYS_LABEL;
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 7; i++) if ((mask >> i & 1) != 0) b.append(b.length() == 0 ? "" : ", ").append(DAY_LETTER[i]);
        return b.length() == 0 ? "אף יום" : (Integer.bitCount(mask) == 1 ? "יום " : "ימים ") + b;
    }
}
