package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import android.view.View;
import com.galaxyjewishcalendar.revived.Today;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** The phone flows of tools/e2e, on the JVM. Same labels, same steps; ids match (t08 = e2e t08). */
@RunWith(RobolectricTestRunner.class)
public class AppFlowTest extends AppDriver {
    static final String[] GREG = {"ינואר", "פברואר", "מרץ", "אפריל", "מאי", "יוני", "יולי", "אוגוסט", "ספטמבר", "אוקטובר", "נובמבר", "דצמבר"};

    @Before public void start() { launch(); }


    static String cellLabel(LocalDate d) { return d.getDayOfMonth() + " ב" + GREG[d.getMonthValue() - 1] + " " + d.getYear(); }

    void newEvent(String title) {
        tap("אירוע חדש");
        assertTrue(dump(), has("שמירה"));
        if (!title.isEmpty()) type("כותרת", title);
        tapExact("שמירה");
    }

    void openDay() { if (!has("היום הקודם")) tapExact("אירועי היום"); }

    @Test public void t01_launch() {
        for (String l : new String[] {"זמני היום", "אירועי היום", "עוד", "חודש קדימה", "אירוע חדש"}) assertTrue("home is missing " + l + "\n" + dump(), has(l));
        assertTrue("today cell", has(", היום"));
    }

    @Test public void t02_month_year_nav() {
        // mid-month: near a month edge the grid shows the neighbour month's days, today included, depending on the real date
        Today.use(Clock.fixed(Instant.parse("2026-12-22T09:00:00Z"), ZoneId.of("Asia/Jerusalem")));
        launch();
        tap("חודש קדימה");
        assertFalse("today still visible one month ahead", has(", היום"));
        tap("חזרה להיום");
        assertTrue(has(", היום"));
        tap("שנה אחורה");
        assertFalse("today visible a year back", has(", היום"));
        tap("חזרה להיום");
        assertTrue(has(", היום"));
        tap("שנה קדימה");
        tap("חזרה להיום");
        assertTrue(has(", היום"));
    }

    @Test public void t04_gregorian_toggle() {
        tapExact("לועזי");
        assertTrue("Gregorian month name is the header", hasExact(GREG[Today.date().getMonthValue() - 1]));
        tapExact("עברי");
        assertFalse("back on the Hebrew header", hasExact(GREG[Today.date().getMonthValue() - 1]));
    }

    @Test public void t04b_the_calendar_choice_and_the_day_survive_a_restart_and_a_recreate() {
        tapExact("לועזי");
        restart();
        assertTrue("Gregorian is remembered for the next start", hasExact(GREG[Today.date().getMonthValue() - 1]));
        tap("חודש קדימה");
        String next = GREG[Today.date().plusMonths(1).getMonthValue() - 1];
        assertTrue(hasExact(next));
        controller.recreate(); // a font-size or dark-mode change
        activity = controller.get();
        idle();
        assertTrue("still on the month that was open", hasExact(next));
    }

    @Test public void t05_times_screen() {
        tapExact("זמני היום");
        assertFalse("home hidden under the times screen", has("חודש קדימה"));
        assertTrue("times screen looks empty", screen().size() > 8);
        back();
        assertTrue(has("חודש קדימה"));
    }

    @Test public void t06_menu_and_settings() {
        tapExact("עוד");
        for (String l : new String[] {"מעבר לתאריך", "הגדרות", "ייצוא אירועים", "ייבוא אירועים"}) assertTrue(l + "\n" + dump(), has(l));
        tapExact("הגדרות");
        assertTrue(has("תצוגת הלוח"));
        assertTrue("candle lighting setting missing", has("הדלקת נרות בערב שבת"));
        back();
        assertTrue(has("חודש קדימה"));
    }

    @Test public void t07_go_to_date() {
        tapExact("עוד");
        tap("מעבר לתאריך");
        assertTrue("date picker looks empty", screen().size() > 5);
        back();
        assertTrue(has("חודש קדימה"));
    }

    @Test public void t08_create_event_and_next_row() {
        newEvent("E2Etest");
        assertTrue("next-event row not shown on home\n" + dump(), has("האירוע הבא: E2Etest"));
        openDay();
        assertTrue(has("E2Etest"));
        assertTrue("event row not tappable", has("לחיצה לעריכה"));
    }

    @Test public void t09_title_required() {
        newEvent("");
        assertTrue(dump(), has("נדרשת כותרת"));
    }

    @Test public void t10_discard_prompt() {
        tap("אירוע חדש");
        type("כותרת", "zzz");
        tap("סגירה");
        assertTrue(dump(), has("האירוע החדש לא יישמר"));
        tap("המשך עריכה");
        assertTrue(has("שמירה"));
        tap("סגירה");
        tap("בטל שינויים");
        assertFalse(has("שמירה"));
        openDay();
        assertTrue("discarded event was saved anyway", has("אין אירועים ביום זה"));
    }

    @Test public void t11_edit_event() {
        newEvent("E2Etest");
        openDay();
        tap("לחיצה לעריכה");
        assertTrue(has("עריכת אירוע"));
        EditTextHelper.replace((android.widget.EditText) byDesc("כותרת"), "Edited");
        tapExact("שמירה");
        assertTrue("title was not changed\n" + dump(), has("Edited") && !has("E2Etest"));
    }

    @Test public void t12_delete_and_undo() {
        newEvent("E2Etest");
        openDay();
        tap("מחק את E2Etest");
        assertTrue("day sheet did not show the empty state\n" + dump(), has("אין אירועים ביום זה"));
        assertTrue(has("נמחק"));
        tapExact("ביטול");
        assertTrue("undo did not bring the event back", has("E2Etest"));
    }

    @Test public void t14_delete_all() {
        newEvent("E2Eone");
        openDay();
        tap("אירוע חדש");
        type("כותרת", "E2Etwo");
        tapExact("שמירה");
        if (!has("מחק את כל האירועים")) openDay();
        assertTrue("two events listed", has("E2Eone") && has("E2Etwo"));
        tap("מחק את כל האירועים");
        assertTrue(has("למחוק את כל"));
        assertTrue("nothing repeats: no warning", !has("אזהרה"));
        tap("מחק הכל");
        assertTrue(dump(), has("נמחקו") && has("אין אירועים ביום זה"));
        tapExact("ביטול");
        assertTrue("undo of delete-all did not restore both", has("E2Eone") && has("E2Etwo"));
    }

    @Test public void t14b_delete_all_warns_about_repeating_events() {
        newEvent("E2Eone");
        openDay();
        tap("אירוע חדש");
        type("כותרת", "E2Edaily");
        tapExact("חד-פעמי");
        tap("יומי");
        tapExact("שמירה");
        if (!has("מחק את כל האירועים")) openDay();
        tap("מחק את כל האירועים");
        assertTrue(dump(), has("אזהרה: גם אירועים חוזרים ימחקו"));
    }

    @Test public void t15_repeat_daily_shows_tomorrow() {
        tap("אירוע חדש");
        type("כותרת", "E2Edaily");
        tapExact("חד-פעמי");
        tap("יומי");
        tapExact("שמירה");
        tap(cellLabel(Today.date().plusDays(1)));
        openDay();
        assertTrue("daily event missing tomorrow\n" + dump(), has("E2Edaily"));
        assertTrue("repeat text missing in the day sheet", has("חוזר מדי יום"));
    }

    @Test public void t16_repeat_sheet_all_options() {
        tap("אירוע חדש");
        tapExact("חד-פעמי");
        for (String l : new String[] {"יומי", "שבועי", "לפי לוח עברי", "לפי לוח לועזי"}) assertTrue(l, has(l));
        assertEquals(2, findAll("מדי חודש", true).size());
        assertEquals(2, findAll("מדי שנה", true).size());
        tap("שבועי");
        assertTrue("chosen repeat not shown on the form", has("שבועי"));
    }

    @Test public void t17_reminder_sheet() {
        tap("אירוע חדש");
        tapExact("בזמן האירוע");
        for (String l : new String[] {"ללא", "5 דקות לפני", "15 דקות לפני", "שעה לפני", "יום לפני", "שבוע לפני"}) assertTrue(l, has(l));
        tap("שעה לפני");
        assertTrue("chosen reminder not shown on the form", hasExact("שעה לפני"));
    }

    /** Test helper: sets a whole field like select-all + type. */
    static final class EditTextHelper {
        static void replace(android.widget.EditText e, String s) { e.setText(s); }
    }
}
