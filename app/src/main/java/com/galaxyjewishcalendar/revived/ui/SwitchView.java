package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.View;

/** Large on/off switch (72 x 40 dp) with a check mark on the thumb when on. The on/off meaning never relies on colour alone. */
public final class SwitchView extends View {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private boolean on;

    public SwitchView(Context c) {
        super(c);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); // the whole row is the control
    }

    public void setOn(boolean v) { on = v; invalidate(); }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(Ui.dpi(getContext(), 72), Ui.dpi(getContext(), 40));
    }

    @Override protected void onDraw(Canvas c) {
        Context ctx = getContext();
        float w = getWidth(), h = getHeight(), edge = Ui.dp(ctx, 2), radius = h / 2;
        p.setStyle(Paint.Style.FILL);
        p.setColor(on ? Colors.ACCENT : Colors.BAR);
        r.set(0, 0, w, h);
        c.drawRoundRect(r, radius, radius, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(edge);
        p.setColor(on ? Colors.ACCENT : 0xFF8A93A3);
        r.set(edge / 2, edge / 2, w - edge / 2, h - edge / 2);
        c.drawRoundRect(r, radius, radius, p);

        float t = Ui.dp(ctx, 32), pad = Ui.dp(ctx, 4);
        float cx = getLayoutDirection() == LAYOUT_DIRECTION_RTL ? (on ? w - pad - t / 2 : pad + t / 2) : (on ? w - pad - t / 2 : pad + t / 2);
        // RTL: "on" is towards the start (right) in the design: thumb at the right edge when on
        if (getLayoutDirection() == LAYOUT_DIRECTION_RTL) cx = on ? pad + t / 2 : w - pad - t / 2;
        p.setStyle(Paint.Style.FILL);
        p.setColor(on ? Colors.WHITE : 0xFFAAB1BE);
        c.drawCircle(cx, h / 2, t / 2, p);
        if (on) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(Ui.dp(ctx, 3));
            p.setColor(Colors.SELECTED);
            float u = Ui.dp(ctx, 1);
            c.drawLines(new float[] {cx - 6 * u, h / 2, cx - 2 * u, h / 2 + 4 * u, cx - 2 * u, h / 2 + 4 * u, cx + 6 * u, h / 2 - 5 * u}, p);
        }
    }
}
