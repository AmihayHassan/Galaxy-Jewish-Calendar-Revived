package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.TextView;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

/** The candle-lighting line on the home card: the first time a Friday is picked, its words must be measured with the new text (they came up with no width, only a chevron). */
@RunWith(RobolectricTestRunner.class)
public class MomentLineTest extends AppDriver {
    private TextView label() {
        List<View> all = new ArrayList<>();
        for (View v : screen()) if (v instanceof HomeScreen) walk(v, all);
        for (View v : all) if (v instanceof TextView && text(v).contains("כניסת שבת")) return (TextView) v;
        return null;
    }

    @Test public void fridaysLineHasItsWordsTheFirstTimeItIsPicked() {
        launch();
        for (View v : screen()) if (v instanceof HomeScreen) ((HomeScreen) v).goTo(LocalDate.of(2026, 12, 11));
        idle();
        TextView label = label();
        assertNotNull(label);
        assertTrue("the words have a width", label.getWidth() > 0);
    }

    private TextView line(String start) {
        List<View> all = new ArrayList<>();
        for (View v : screen()) if (v instanceof HomeScreen) walk(v, all);
        for (View v : all) if (v instanceof TextView && v.isShown() && text(v).startsWith(start)) return (TextView) v;
        return null;
    }

    @Test public void aFastDayShowsItsStartAndEndOnOneLineAndTheCardKeepsItsHeight() {
        launch();
        HomeScreen home = null;
        for (View v : screen()) if (v instanceof HomeScreen) home = (HomeScreen) v;
        home.goTo(LocalDate.of(2026, 12, 8)); // a Tuesday
        idle();
        int plain = home.getHeight();
        assertTrue("no fast line on a plain day", line("\uFFFC כניסת הצום") == null);
        home.goTo(LocalDate.of(2026, 9, 14)); // צום גדליה
        idle();
        TextView first = line("\uFFFC כניסת הצום"), second = line("צאת הצום");
        assertNotNull("the start of the fast", first);
        assertNotNull("and its end", second);
        assertTrue("on the same row, side by side", first.getParent() == second.getParent());
        assertTrue("equal halves: " + first.getWidth() + " vs " + second.getWidth(), Math.abs(first.getWidth() - second.getWidth()) <= 1);
        assertTrue("one line each", first.getLineCount() <= 1 && second.getLineCount() <= 1);
        assertTrue("the card is as tall as on a plain day", home.getHeight() == plain);
    }

    @Test public void thePressHighlightKeepsItsDistanceFromThePlusAndTheTextStaysPut() {
        launch();
        HomeScreen home = null;
        for (View v : screen()) if (v instanceof HomeScreen) home = (HomeScreen) v;
        home.goTo(LocalDate.of(2026, 9, 14));
        idle();
        List<View> all = new ArrayList<>();
        walk(home, all);
        View plus = null;
        for (View v : all) if ("אירוע חדש".contentEquals(String.valueOf(v.getContentDescription()))) plus = v;
        TextView date = line("יום ");
        assertNotNull(plus);
        assertNotNull(date);
        View block = (View) date.getParent();
        int[] b = new int[2], p = new int[2];
        block.getLocationInWindow(b);
        plus.getLocationInWindow(p);
        float dp = block.getResources().getDisplayMetrics().density;
        assertTrue("the highlight stops at least 10 dp short of the plus: " + (b[0] - (p[0] + plus.getWidth())) / dp, b[0] - (p[0] + plus.getWidth()) >= 10 * dp);
        assertTrue("the text keeps clear of the highlight's edges", block.getPaddingLeft() >= 10 * dp && block.getPaddingRight() >= 10 * dp);
    }

    @Test public void theCandlesLeadAShabbatLineAndANormalDayOrAFastHasNone() {
        launch();
        HomeScreen home = null;
        for (View v : screen()) if (v instanceof HomeScreen) home = (HomeScreen) v;
        home.goTo(LocalDate.of(2026, 12, 25)); // a Friday
        idle();
        TextView fri = label();
        assertNotNull(fri);
        assertTrue("the two candles lead the words", text(fri).startsWith("\uFFFC "));
        home.goTo(LocalDate.of(2026, 12, 26)); // Shabbat ends
        idle();
        TextView sat = line("\uFFFC צאת שבת");
        assertNotNull("the havdalah candle leads the end", sat);
        home.goTo(LocalDate.of(2026, 9, 20)); // the eve of Yom Kippur: the candles and the fast
        idle();
        assertNotNull("the candles and the crossed burger and glass lead the start", line("\uFFFC \uFFFC כניסת הצום"));
        home.goTo(LocalDate.of(2026, 9, 14)); // a fast: two halves, the start led by the crossed burger and glass
        idle();
        TextView fast = line("\uFFFC כניסת הצום");
        assertNotNull("the start of a fast has the crossed burger and glass", fast);
        assertTrue("its end ends with the three stars", text(line("צאת הצום")).endsWith("\uFFFC"));
        home.goTo(LocalDate.of(2026, 12, 26)); // Shabbat ends: the havdalah candle at the start, the stars at the far end
        idle();
        assertTrue(text(line("\uFFFC 16:")).startsWith("\uFFFC "));
    }
}
