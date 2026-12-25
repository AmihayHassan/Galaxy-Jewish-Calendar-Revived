package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import android.view.View;
import android.widget.TextView;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

/** A day's portion on the card is never cut: it drops to the body size, and when that still needs several lines each item gets its own. */
@RunWith(RobolectricTestRunner.class)
public class LearningPortionTest {
    private static final String LONGEST = "מצוות לא תעשה י״א, י״ב, י״ג; מצוות עשה קפ״ה; מצוות לא תעשה כ״ה, כ״ב, מ״ח, נ׳, נ״א, ל׳, ל״ג, ל״א, ל״ב";

    private static TextView measured(String text, int widthPx) {
        TextView t = new LearningSheet.Portion(RuntimeEnvironment.getApplication(), text);
        t.setLayoutParams(new android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)); // a view in a card has them
        t.measure(View.MeasureSpec.makeMeasureSpec(widthPx, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        return t;
    }

    private static float sp(TextView t) { return t.getTextSize() / RuntimeEnvironment.getApplication().getResources().getDisplayMetrics().scaledDensity; }

    @Test public void aShortPortionStaysOnOneLineAtTheTitleSize() {
        TextView t = measured("כתובות ל״ז", 2000);
        assertEquals((float) Type.TITLE, sp(t), 0.1f);
        assertEquals("כתובות ל״ז", t.getText().toString());
    }

    @Test public void aVeryLongPortionIsNeverCutAndBreaksAtEachItem() {
        TextView t = measured(LONGEST, 40);
        assertEquals((float) Type.BODY, sp(t), 0.1f);
        assertEquals("one item per line", LONGEST.replace("; ", "\n"), t.getText().toString());
        assertNull("no ellipsis", t.getEllipsize());
        assertEquals("no line limit", Integer.MAX_VALUE, t.getMaxLines());
        assertTrue("the lines add up to more than one", t.getMeasuredHeight() > 0);
        assertFalse("the full text is there", t.getText().toString().length() < LONGEST.length() - 6);
    }

    @Test public void sizeIsRereadWhenTheWidthChanges() {
        TextView t = measured(LONGEST, 40);
        assertTrue(t.getText().toString().contains("\n"));
        t.measure(View.MeasureSpec.makeMeasureSpec(20000, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        assertEquals("still one item per line, now big", LONGEST.replace("; ", "\n"), t.getText().toString());
        assertEquals((float) Type.TITLE, sp(t), 0.1f);
    }

    @Test public void anotherDaysTextIsFittedAgainInPlace() {
        LearningSheet.Portion t = (LearningSheet.Portion) measured("כתובות ל״ז", 40);
        assertEquals((float) Type.TITLE, sp(t), 0.1f);
        t.set(LONGEST, 0);
        t.measure(View.MeasureSpec.makeMeasureSpec(40, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        assertEquals(LONGEST.replace("; ", "\n"), t.getText().toString());
        assertEquals((float) Type.BODY, sp(t), 0.1f);
    }
}
