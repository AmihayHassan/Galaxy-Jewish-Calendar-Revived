package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;

/** The 24 dp circle of an option row: the ring turns blue and fills from the middle while the check mark draws in. */
final class RadioMark extends AmtView {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int checkColor;

    RadioMark(Context c, int checkColor) {
        super(c);
        this.checkColor = checkColor;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); // the whole row is the control
    }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(Ui.dpi(getContext(), 24), Ui.dpi(getContext(), 24));
    }

    @Override protected void onDraw(Canvas c) {
        float s = Ui.dp(getContext(), 1), cx = getWidth() / 2f, cy = getHeight() / 2f;
        p.setStyle(Paint.Style.FILL);
        p.setColor(Colors.PRIMARY);
        c.drawCircle(cx, cy, 11 * s * amt, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2 * s);
        p.setColor(mix(Colors.OUTLINE, Colors.PRIMARY, amt));
        c.drawCircle(cx, cy, 11 * s, p);
        if (amt > 0.1f) { // the check is drawn from its short end to its long end as amt grows
            float k = Math.min(1f, (amt - 0.1f) / 0.9f);
            float x0 = cx - 5 * s, y0 = cy, x1 = cx - 1.5f * s, y1 = cy + 3.5f * s, x2 = cx + 5.5f * s, y2 = cy - 4 * s;
            p.setColor(checkColor);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(2.4f * s);
            float first = Math.min(1f, k * 2f), second = Math.max(0f, k * 2f - 1f);
            c.drawLine(x0, y0, x0 + (x1 - x0) * first, y0 + (y1 - y0) * first, p);
            if (second > 0) c.drawLine(x1, y1, x1 + (x2 - x1) * second, y1 + (y2 - y1) * second, p);
        }
    }
}
