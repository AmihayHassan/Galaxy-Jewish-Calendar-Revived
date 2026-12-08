package com.galaxyjewishcalendar.revived.ui;

import com.galaxyjewishcalendar.revived.Today;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.ViewGroup;
import com.galaxyjewishcalendar.revived.Prefs;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** Look and feel details: the mode toggle size, the today pill effect, the interactive settings preview, defaults. */
@RunWith(RobolectricTestRunner.class)
public class UiPolishTest extends AppDriver {
    private float density() { return activity.getResources().getDisplayMetrics().density; }

    @Test public void modeToggleIsCompactLikeTheDesign() {
        launch();
        View pill = need("עברי", true, 0);
        ViewGroup track = (ViewGroup) pill.getParent().getParent();
        assertTrue("toggle track is " + track.getHeight() / density() + "dp tall, the design has 36dp", track.getHeight() <= 38 * density());
        assertEquals("the sliding thumb is as tall as a pill", pill.getHeight(), track.getChildAt(0).getHeight());
    }

    /** Robolectric runs a view animation to its end inside any idle call, so the middle of the effect cannot be sampled: we check how it starts, that it is not instant, and how it ends. */
    @Test public void todayPillFadesAndScalesInAndOut() throws Exception {
        ValueAnimator.class.getMethod("setDurationScale", float.class).invoke(null, 1f); // this test wants the real animations
        launch();
        assertFalse("pill hidden while today is shown", has("חזרה להיום"));
        LocalDate d = Today.date();
        // click without idle(): the animation has only just been started
        need(AppFlowTest.cellLabel(d.getDayOfMonth() < 28 ? d.plusDays(1) : d.minusDays(1)), false, 0).performClick();
        View pill = null;
        for (View v : activity.getWindow().getDecorView().getTouchables()) if ("חזרה להיום".equals(desc(v))) pill = v;
        assertTrue("pill is there", pill != null && pill.getVisibility() == View.VISIBLE);
        assertEquals("starts invisible", 0f, pill.getAlpha(), 0.001f);
        assertEquals("starts small", Motion.TODAY_SCALE, pill.getScaleX(), 0.001f);
        advance(500);
        assertEquals(1f, pill.getAlpha(), 0.001f);
        assertEquals(1f, pill.getScaleX(), 0.001f);
        pill.performClick();
        assertTrue("does not vanish at once", pill.getVisibility() == View.VISIBLE);
        advance(500);
        assertFalse("hidden at the end", has("חזרה להיום"));
        assertEquals("ends small and clear, ready for the next time", 0f, pill.getAlpha(), 0.001f);
    }

    private List<View> previewCells() {
        List<View> all = new ArrayList<>();
        walk(activity.getWindow().getDecorView(), all);
        List<View> cells = new ArrayList<>();
        for (View v : all) if (v instanceof CellView && v.isShown() && v.getParent() instanceof ViewGroup && desc(v.getParent() instanceof View ? (View) v.getParent() : v).startsWith("תצוגה מקדימה")) cells.add(v);
        return cells;
    }

    private static void walk(View v, List<View> out) {
        out.add(v);
        if (v instanceof ViewGroup) for (int i = 0; i < ((ViewGroup) v).getChildCount(); i++) walk(((ViewGroup) v).getChildAt(i), out);
    }

    private View cellWith(String flag) { for (View c : previewCells()) if (desc(c).contains(flag)) return c; return null; }

    @Test public void settingsPreviewLetsYouPickADayAndJumpToToday() {
        launch();
        tapExact("עוד");
        tapExact("הגדרות");
        assertEquals("a week of cells", 7, previewCells().size());
        View today = cellWith(", היום");
        assertTrue("today's cell in the preview", today != null);
        assertTrue("today is also the selected day at first", desc(today).contains(", נבחר"));
        View other = null;
        for (View c : previewCells()) if (!desc(c).contains(", היום")) { other = c; break; }
        tapView(other);
        assertTrue("the tapped day is now selected", cellWith(", נבחר") != null && !desc(cellWith(", נבחר")).contains(", היום"));
        assertFalse("today is shown as today but not selected", desc(cellWith(", היום")).contains(", נבחר"));
        tap("הצג את היום הנוכחי בתצוגה המקדימה");
        assertTrue("today selected again", desc(cellWith(", היום")).contains(", נבחר"));
    }

    @Test public void tappingADayInThePreviewMovesTheSelectionWithoutRedrawingTheWeek() {
        launch();
        tapExact("עוד");
        tapExact("הגדרות");
        List<View> before = previewCells();
        View other = null;
        for (View c : before) if (!desc(c).contains(", היום")) { other = c; break; }
        tapView(other);
        List<View> after = previewCells();
        assertEquals(before.size(), after.size());
        for (int i = 0; i < before.size(); i++) assertSame("the same cells stay, nothing slides", before.get(i), after.get(i));
        assertTrue(desc(other).contains(", נבחר"));
    }

    @Test public void settingsEndWithTheVersionNumber() {
        launch();
        tapExact("עוד");
        tapExact("הגדרות");
        View line = need("גרסה", false, 0);
        String text = ((android.widget.TextView) line).getText().toString();
        assertTrue("\"גרסה <number>\", was: " + text, text.matches("גרסה .*\\d+\\.\\d+\\.\\d+.*"));
        ViewGroup column = (ViewGroup) line.getParent();
        assertSame("the version is the very last thing in the settings list", line, column.getChildAt(column.getChildCount() - 1));
    }

    @Test public void holidayNamesAreShownByDefault() {
        assertEquals(Prefs.HOL_NAME, new Prefs(RuntimeEnvironment.getApplication()).holidayStyle());
    }
}
