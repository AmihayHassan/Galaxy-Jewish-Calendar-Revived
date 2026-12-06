package com.galaxyjewishcalendar.revived.events;

import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.zmanim.ZmanimRows;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import java.util.TimeZone;

/** The words of a time-of-day reminder, in one place so the notification, the list and the edit page say the same thing. */
public final class ZmanReminderText {
    private ZmanReminderText() {}

    private static final String[] DAY_LETTER = {"א׳", "ב׳", "ג׳", "ד׳", "ה׳", "ו׳", "ש׳"};
    // the names do not depend on the place or the day: any will do
    private static final GeoLocation ANY_PLACE = new GeoLocation("", 31.7683, 35.2137, 0, TimeZone.getTimeZone("Asia/Jerusalem"));

    /** "צאת הכוכבים"; the two authorities of the morning times are told apart ("סוף זמן שמע · מגן אברהם"). */
    public static String zmanName(String key) {
        if (key.equals(ZmanimRows.CANDLES)) return ZmanimRows.CANDLES_NAME;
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

    static String minutes(int m) {
        if (m == 1) return "דקה";
        if (m == 2) return "שתי דקות";
        if (m == 60) return "שעה";
        return m + " דקות";
    }

    /** "5 דקות אחרי צאת הכוכבים". */
    public static String summary(ZmanReminder r) {
        return r.minutes == 0 ? "בזמן " + zmanName(r.key) : offset(r) + " " + zmanName(r.key);
    }

    /** "יום שני, 7 בדצמבר, 17:03". */
    public static String when(long millis, java.time.ZoneId zone) {
        java.time.ZonedDateTime t = java.time.Instant.ofEpochMilli(millis).atZone(zone);
        return com.galaxyjewishcalendar.revived.calendar.MonthModel.dayName(t.toLocalDate()) + ", " + t.getDayOfMonth() + " ב"
                + com.galaxyjewishcalendar.revived.calendar.DatePickerModel.GREG_MONTH[t.getMonthValue() - 1] + ", " + String.format(java.util.Locale.US, "%d:%02d", t.getHour(), t.getMinute());
    }

    /** "היום" for today, else "יום ג׳ 10.12". */
    public static String dayWord(LocalDate d) { return d.equals(Today.date()) ? "היום" : shortDay(d); }

    /** "יום ג׳ 10.12". */
    public static String shortDay(java.time.LocalDate d) {
        return "יום " + DAY_LETTER[d.getDayOfWeek().getValue() % 7] + " " + d.getDayOfMonth() + "." + d.getMonthValue();
    }

    /** "כל יום", "ימים א׳–ה׳" or the letters of the chosen days. */
    public static String days(ZmanReminder r) {
        if (r.dated()) return "פעם אחת · " + shortDay(java.time.LocalDate.ofEpochDay(r.date));
        if (r.once) return r.shabbat ? "פעם אחת, גם בשבת וחג" : "פעם אחת";
        if (r.key.equals(ZmanimRows.CANDLES)) return "כל ערב שבת וחג";
        if (r.days == ZmanReminder.EVERY_DAY) return r.shabbat ? "כל יום, גם בשבת וחג" : "כל יום, מלבד שבת וחג";
        if (r.days == ZmanReminder.WEEKDAYS) return r.shabbat ? "ימים א׳–ה׳, גם בחג" : "ימים א׳–ה׳";
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 7; i++) if (r.hasDay(i)) b.append(b.length() == 0 ? "" : ", ").append(DAY_LETTER[i]);
        return b.length() == 0 ? "אף יום" : "ימים " + b;
    }
}
