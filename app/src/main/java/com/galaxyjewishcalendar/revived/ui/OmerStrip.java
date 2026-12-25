package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/**
 * The seven weeks of the Omer, the first at the right: a finished week is a full bar, a coming week an outline, and the week that is going on opens into its seven days as dots:
 * the days that have passed are filled dots, today a bigger filled dot (size, not colour alone), the days to come outlined dots. On the last day of a week (7, 14, ...) nothing is going on: that week is simply a full bar. Dots are as tall as the bars. Decoration only: the text says the same.
 */
final class OmerStrip extends View {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box = new RectF();
    private final float barW, barH, dot, big, gap, groupGap, stroke;
    private String pattern = "";

    OmerStrip(Context c) {
        super(c);
        barW = Ui.dp(c, 24);
        barH = Ui.dp(c, 5);
        dot = Ui.dp(c, 5);
        big = Ui.dp(c, 8); // today
        gap = Ui.dp(c, 4); // between the days of the open week
        groupGap = Ui.dp(c, 8); // between weeks, and between a week and the open one
        stroke = Ui.dp(c, 1.25f);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(stroke);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /**
     * Right to left, one letter per mark: F a finished week, O a coming week, and for the week going on p a day that has passed, t today, f a day to come.
     * Day 33 (the fifth day of the fifth week) is "FFFFppppt ff OO" without the spaces; day 14 is "FF OOOOO".
     */
    static String pattern(int day) {
        StringBuilder s = new StringBuilder();
        int done = day / 7, open = day % 7; // open: the days counted in the week going on, 0 when a week has just ended
        for (int w = 0; w < 7; w++) {
            if (w < done) s.append('F');
            else if (w == done && open > 0) for (int d = 1; d <= 7; d++) s.append(d < open ? 'p' : d == open ? 't' : 'f');
            else s.append('O');
        }
        return s.toString();
    }

    void set(int day) {
        pattern = pattern(day);
        requestLayout();
        invalidate();
    }

    private float width(char c) { return c == 'F' || c == 'O' ? barW : c == 't' ? big : dot; }

    private float gapBefore(char prev, char c) { return (prev == 'F' || prev == 'O' || c == 'F' || c == 'O') ? groupGap : gap; }

    @Override protected void onMeasure(int w, int h) {
        float total = 0;
        for (int i = 0; i < pattern.length(); i++) total += width(pattern.charAt(i)) + (i == 0 ? 0 : gapBefore(pattern.charAt(i - 1), pattern.charAt(i)));
        setMeasuredDimension(Math.round(total), Math.round(Math.max(barH, big)));
    }

    @Override protected void onDraw(Canvas canvas) {
        fill.setColor(Colors.ON_SURFACE_VARIANT);
        line.setColor(Colors.OUTLINE);
        float x = getWidth(), mid = getHeight() / 2f, half = stroke / 2f;
        for (int i = 0; i < pattern.length(); i++) {
            char c = pattern.charAt(i);
            if (i > 0) x -= gapBefore(pattern.charAt(i - 1), c);
            float w = width(c), left = x - w, cx = left + w / 2f;
            if (c == 'F' || c == 'O') {
                box.set(left + half, mid - barH / 2f + half, x - half, mid + barH / 2f - half);
                canvas.drawRoundRect(box, barH / 2f, barH / 2f, c == 'F' ? fill : line);
            } else if (c == 'f') {
                canvas.drawCircle(cx, mid, dot / 2f - half, line);
            } else {
                canvas.drawCircle(cx, mid, w / 2f, fill); // a passed day, or today (bigger)
            }
            x = left;
        }
    }
}
