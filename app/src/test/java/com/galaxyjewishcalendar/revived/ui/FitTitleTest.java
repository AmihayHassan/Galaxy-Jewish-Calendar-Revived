package com.galaxyjewishcalendar.revived.ui;

import static org.junit.Assert.assertEquals;

import android.view.View.MeasureSpec;
import android.view.ViewGroup;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;

@RunWith(RobolectricTestRunner.class)
public class FitTitleTest {
    private static FitTitle title() {
        FitTitle t = new FitTitle(RuntimeEnvironment.getApplication());
        t.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)); // as a parent gives it
        t.set("שלושה ושלושים יום לעומר", "33 יום לעומר");
        return t;
    }

    private static String shownAt(int widthPx, int mode) {
        FitTitle t = title();
        t.measure(MeasureSpec.makeMeasureSpec(widthPx, mode), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        return t.getText().toString();
    }

    @Test public void theWordsShowWhileTheyFit() {
        assertEquals("שלושה ושלושים יום לעומר", shownAt(100000, MeasureSpec.AT_MOST));
        assertEquals("no limit: the words", "שלושה ושלושים יום לעומר", shownAt(0, MeasureSpec.UNSPECIFIED));
    }

    @Test public void theDigitsShowWhenTheWordsDoNotFit() {
        assertEquals("33 יום לעומר", shownAt(1, MeasureSpec.AT_MOST));
    }

    @Test public void theWordsComeBackWhenThereIsRoomAgain() {
        FitTitle t = title();
        t.measure(MeasureSpec.makeMeasureSpec(1, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        t.measure(MeasureSpec.makeMeasureSpec(100000, MeasureSpec.AT_MOST), MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED));
        assertEquals("שלושה ושלושים יום לעומר", t.getText().toString());
    }
}
