package com.galaxyjewishcalendar.revived.ui;

import com.galaxyjewishcalendar.revived.Today;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.robolectric.Shadows.shadowOf;

import android.app.AlarmManager;
import android.content.Context;
import android.content.Intent;
import android.view.View;
import com.galaxyjewishcalendar.revived.events.Event;
import com.galaxyjewishcalendar.revived.events.EventStore;
import java.time.LocalDate;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** More phone flows of tools/e2e on the JVM: time sheet, wheels, long titles, message bars, settings, export. Test ids match e2e. */
@RunWith(RobolectricTestRunner.class)
public class AppFlow2Test extends AppDriver {
    static final String SHORT_HE = "פגישה עם רופא המשפחה";
    static final String LONG_HE = "ארוחת ערב משפחתית גדולה לכבוד יום הולדת שמונים של סבתא רחל בבית הוריי בירושלים עם כל הדודים הדודות בני הדודים והילדים ואחרי זה עוגה וקפה ושירים ".repeat(2);
    static final String NO_SPACES = "א".repeat(600);
    static final String MIXED = "Meeting עם John בשעה 15:30 ✓ (חשוב!) 😀";

    @Before public void start() { launch(); }

    void newEvent(String title) {
        tap("אירוע חדש");
        if (!title.isEmpty()) type("כותרת", title);
        tapExact("שמירה");
    }

    void openDay() { if (!has("היום הקודם")) tapExact("אירועי היום"); }

    /** Four saved events on today, then a fresh start so the home screen shows them. */
    void seedNames() {
        EventStore st = new EventStore(RuntimeEnvironment.getApplication());
        String[] titles = {SHORT_HE, LONG_HE, NO_SPACES, MIXED};
        LocalDate d = Today.date();
        for (int i = 0; i < 4; i++) st.insert(new Event(0, titles[i], d, 600 + 100 * i, d, 660 + 100 * i, Event.Repeat.ONCE, i == 3 ? 1 : 0));
        restart();
    }

    /** Types a time into the time sheet, field by field, like the phone test. */
    void setTime(String row, int hh, int mm) {
        tap(row);
        tapField("שעה");
        typeFocused(String.format("%02d", hh));
        tapField("דקות");
        typeFocused(String.format("%02d", mm));
        tapExact("אישור");
    }

    @Test public void t13_snack_swipe_dismiss() {
        newEvent("E2Etest");
        openDay();
        tap("מחק את E2Etest");
        View bar = null;
        for (View v : screen()) if (v instanceof Snack) bar = v;
        assertTrue("no message bar\n" + dump(), bar != null);
        View msg = need("נמחק"); // swipe across the bar itself: the gesture only starts on the bar, not on the empty layer around it
        int[] m = new int[2], o = new int[2];
        msg.getLocationInWindow(m);
        bar.getLocationInWindow(o);
        float y = m[1] - o[1] + msg.getHeight() / 2f;
        drag(bar, bar.getWidth() * 0.9f, y, bar.getWidth() * 0.1f, y, 6, 150);
        advance(500); // the bar flies off by an animator, which runs on the test clock
        assertFalse("bar still there after a swipe", has("נמחק"));
        assertTrue("sheet closed together with the snack", has("אין אירועים ביום זה"));
    }

    /** A time field's text: its parts (hour, colon, minute) read left to right. */
    private String clockText(View box) {
        java.util.List<View> parts = new java.util.ArrayList<>();
        walk(box, parts);
        StringBuilder s = new StringBuilder();
        for (View v : parts) if (v instanceof android.widget.TextView) s.append(text(v));
        return s.toString();
    }

    @Test public void endDatePickerCannotGoBeforeTheStartDay() {
        tap("אירוע חדש");
        java.util.List<View> dates = new java.util.ArrayList<>();
        for (View v : screen()) if (text(v).startsWith("יום") && text(v).contains("\n")) dates.add(v);
        dates.get(1).performClick(); // the end date
        assertTrue("choosing a value says אישור, not מעבר", hasExact("אישור"));
        assertFalse(hasExact("מעבר"));
        String start = desc(wheel("יום "));
        need("יום אחורה", false, 0).performClick();
        assertEquals("the wheels stay on the start day", start, desc(wheel("יום ")));
        need("יום קדימה", false, 0).performClick();
        assertTrue("a later day is allowed", !start.equals(desc(wheel("יום "))));
    }

    @Test @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE) // real text widths
    public void atALargeFontTheShownDateSitsUnderTheTitle() {
        org.robolectric.RuntimeEnvironment.setQualifiers("w411dp-h891dp-xhdpi");
        org.robolectric.RuntimeEnvironment.setFontScale(1.3f);
        launch();
        tapExact("עוד");
        tap("מעבר לתאריך");
        View title = findAll("מעבר לתאריך", true).get(0);
        View date = need("יום ", false, 0); // the line's description starts with the weekday
        for (View v = date; v != null; v = v.getParent() instanceof View ? (View) v.getParent() : null)
            assertTrue("the date shares the title's row, which then breaks inside a word", v != title.getParent() || v == date);
    }

    @Test public void theYearLineOverAListGrowsWithTheFont() {
        org.robolectric.RuntimeEnvironment.setFontScale(2.0f);
        android.content.Context app = org.robolectric.RuntimeEnvironment.getApplication();
        assertEquals(Ui.dpi(app, 48), new YearStrip(app, Type.BODY, 24, 32, 16).getChildAt(0).getLayoutParams().height);
    }

    @Test public void t18_time_sheet_plus_hour() {
        tap("אירוע חדש");
        String before = clockText(need("שעת התחלה", false, 0));
        tap("שעת התחלה");
        tap("+שעה");
        tapExact("אישור");
        String after = clockText(need("שעת התחלה", false, 0));
        byDesc("שעת התחלה, " + after); // a screen reader hears the time, not only which box it is
        need("תאריך התחלה, ", false, 0); // and which of the two dates it is on
        need("תאריך סיום, ", false, 0);
        int h = (Integer.parseInt(before.substring(0, 2)) + 1) % 24;
        assertEquals(String.format("%02d", h) + before.substring(2), after);
    }

    @Test public void t19_end_before_start_rolls_to_next_day() {
        tap("אירוע חדש");
        type("כותרת", "E2Ebad");
        setTime("שעת התחלה", 10, 0);
        setTime("שעת סיום", 9, 0);
        assertTrue("10:00 to 09:00 means 09:00 the next day\n" + dump(), has("למחרת"));
        setTime("שעת סיום", 11, 0);
        assertFalse("a later time on the same day again", has("למחרת"));
    }

    @Test public void t20_persists_after_restart() {
        newEvent("E2Epersist");
        restart();
        assertTrue("event gone after restarting the app", has("E2Epersist"));
    }

    @Test public void t21_alarm_scheduled() {
        tap("אירוע חדש");
        type("כותרת", "E2Ealarm");
        tapExact("חד-פעמי");
        tap("יומי");
        tapExact("בזמן האירוע");
        tap("5 דקות לפני");
        tapExact("שמירה");
        AlarmManager am = (AlarmManager) activity.getSystemService(Context.ALARM_SERVICE);
        assertTrue("no alarm registered after saving an event with a reminder", shadowOf(am).getNextScheduledAlarm() != null);
    }

    @Test public void aReminderWhoseTimeHasPassedIsToldNotSilentlyDropped() {
        tap("אירוע חדש"); // the clock says 11:00
        type("כותרת", "E2Esoon");
        setTime("שעת התחלה", 11, 10);
        tapExact("בזמן האירוע");
        tap("15 דקות לפני");
        tapExact("שמירה");
        assertTrue(dump(), has("האירוע נשמר, אבל זמן התזכורת כבר עבר"));
    }

    @Test public void t22_export_empty_and_repeat_dialog() {
        tapInEvents("ייצוא אירועים");
        assertTrue(dump(), has("אין אירועים לייצוא"));
        back();
        back();
        tap("אירוע חדש");
        type("כותרת", "E2Eheb");
        tapExact("חד-פעמי");
        tap("לפי לוח עברי");
        tap("מדי חודש");
        if (has("מדי שנה") && hasExact("חזרה")) back();
        tapExact("שמירה");
        tapInEvents("ייצוא אירועים");
        assertTrue(dump(), has("חזרה לפי לוח עברי"));
        assertTrue("horizon options missing", has("30 חודשים") && has("10 שנים"));
        tapExact("ביטול");
        back();
        back();
        assertTrue(has("חודש קדימה"));
    }

    @Test public void t23_export_import_open_picker() {
        newEvent("E2Eexp");
        tapInEvents("ייצוא אירועים");
        tapExact("ייצוא");
        Intent i = shadowOf(activity).getNextStartedActivity();
        assertTrue("export should open the system file picker", i != null && Intent.ACTION_CREATE_DOCUMENT.equals(i.getAction()));
        tap("ייבוא אירועים");
        Intent j = shadowOf(activity).getNextStartedActivity();
        assertTrue("import should open the system file picker", j != null && Intent.ACTION_OPEN_DOCUMENT.equals(j.getAction()));
    }

    @Test public void t25_settings_toggles_no_crash() {
        tapExact("עוד");
        tapExact("הגדרות");
        for (String l : new String[] {"הצג גם את התאריך הלועזי", "הצג גם את התאריך העברי", "נקודה", "לא להציג", "השם כתוב בתוך היום"}) if (has(l)) tap(l);
        back();
        assertTrue(has("חודש קדימה"));
    }

    @Test public void t26_hebrew_and_long_titles_home_and_day_sheet() {
        seedNames();
        assertTrue("next-event row missing", has("מתוך 4")); // four events today: the row shows the one that is next at this hour and says "n of 4"
        openDay();
        for (String t : new String[] {SHORT_HE, MIXED}) assertTrue("title not shown: " + t, has(t));
        int rows = 0;
        for (View v : screen()) if (desc(v).contains("לחיצה לעריכה")) rows++;
        assertEquals("expected 4 event rows in the day sheet", 4, rows);
        assertTrue("new-event button missing", has("אירוע חדש"));
    }

    @Test public void t27_long_title_edit_form() {
        seedNames();
        openDay();
        tap("א".repeat(20));
        assertTrue(has("עריכת אירוע"));
        assertTrue(hasExact("שמירה"));
        tapExact("שמירה");
        assertFalse("could not save an event with a very long title", has("עריכת אירוע"));
    }

    @Test public void t28_long_title_snack_fits_and_closes() {
        seedNames();
        openDay();
        tap("מחק את " + "א".repeat(20));
        assertTrue("no delete message", has("נמחק"));
        assertTrue("snack has no close button", hasExact("סגור הודעה"));
        tapExact("סגור הודעה");
        assertFalse(has("נמחק"));
        assertTrue("sheet closed together with the snack", has("אירוע חדש"));
    }

    @Test public void t29_saved_snack_close_button() {
        newEvent("E2Etest");
        assertTrue("saved message or its close button missing", hasExact("סגור הודעה") && has("האירוע נשמר"));
        tapExact("סגור הודעה");
        assertFalse(has("האירוע נשמר"));
    }

    @Test public void t30_typed_title_is_capped() {
        tap("אירוע חדש");
        for (int i = 0; i < 3; i++) type("כותרת", "x".repeat(100));
        tapExact("שמירה");
        openDay();
        for (View v : screen()) if (desc(v).endsWith("לחיצה לעריכה")) {
            int n = 0;
            for (char c : desc(v).toCharArray()) if (c == 'x') n++;
            assertEquals("title kept " + n + " letters, expected the 200 cap", 200, n);
            return;
        }
        throw new AssertionError("no event row\n" + dump());
    }

    @Test public void t31_settings_preview_follows_choices() {
        openSettingsPage("תצוגה");
        assertTrue("display has no preview section", has("תצוגה מקדימה"));
        assertTrue("preview strip missing", has("תצוגה מקדימה של שבוע"));
        for (String choice : new String[] {"לא להציג", "נקודה"}) if (hasExact(choice)) {
            tapExact(choice);
            assertTrue("preview vanished after choosing " + choice, has("תצוגה מקדימה של שבוע"));
        }
        back();
        tapExact("שבת וחג");
        assertTrue("next Friday's candle time missing", has("בשישי הקרוב"));
        tap("18 דקות");
        String line18 = candleLine();
        tap("40 דקות");
        String line40 = candleLine();
        assertTrue("candle time did not change with the minutes: " + line18 + " / " + line40, !line18.isEmpty() && !line18.equals(line40));
    }

    private String candleLine() {
        for (View v : screen()) if (desc(v).contains("בשישי הקרוב")) return desc(v); // one spoken line; its digits are separate views
        return "";
    }

    private View wheel(String prefix) {
        for (View v : screen()) if (v instanceof Wheel && desc(v).startsWith(prefix)) return v; // not the date line, which also starts with "יום "
        throw new AssertionError("no wheel " + prefix + (char) 10 + dump());
    }

    @Test public void t32_time_wheel_drag_and_typing_rules() {
        tap("אירוע חדש");
        tap("שעת התחלה");
        int before = Integer.parseInt(fieldText("שעה"));
        View w = wheel("שעות");
        float row = w.getHeight() / 5f;
        drag(w, w.getWidth() / 2f, w.getHeight() / 2f, w.getWidth() / 2f, w.getHeight() / 2f + 3 * row, 8, 400);
        advance(1000); // let the wheel settle; newer Robolectric releases keep the main-looper clock still unless told
        int after = Integer.parseInt(fieldText("שעה"));
        int back = ((before - after) % 24 + 24) % 24;
        assertTrue("hour wheel drag: " + before + " -> " + after + ", expected about 3 steps back", back >= 3 && back <= 5);
        tapField("שעה");
        typeFocused("7");
        assertEquals("typing 7 gives 07", "07", fieldText("שעה"));
        typeFocused("6");
        assertEquals("typing 76: hour", "07", fieldText("שעה"));
        assertEquals("typing 76: minutes", "06", fieldText("דקות"));
    }

    @Test public void t33_date_wheel_drag() {
        tapExact("עוד");
        tap("מעבר לתאריך");
        View w = wheel("יום ");
        String before = desc(w);
        float row = w.getHeight() / 5f;
        drag(w, w.getWidth() / 2f, w.getHeight() / 2f, w.getWidth() / 2f, w.getHeight() / 2f + 2 * row, 8, 400);
        assertTrue("day wheel did not move when dragged", !desc(wheel("יום ")).equals(before));
    }

    @Test public void t34_event_dot_and_today_pill() {
        LocalDate d = Today.date();
        new EventStore(RuntimeEnvironment.getApplication()).insert(new Event(0, "E2Edot", d, 540, d, 600, Event.Repeat.ONCE, 1));
        restart();
        assertTrue("no day cell reports having events", has("יש אירועים"));
        assertFalse("the today pill should be hidden while today is shown", has("חזרה להיום"));
        View cell = null;
        for (View v : screen()) if (v instanceof CellView && !desc(v).contains("היום") && !desc(v).isEmpty()) { cell = v; break; }
        assertTrue("no day cell to tap", cell != null);
        tapView(cell);
        assertTrue("pill should show on another day", has("חזרה להיום"));
        tapExact("חזרה להיום");
        assertFalse("pill should hide again", has("חזרה להיום"));
    }
}
