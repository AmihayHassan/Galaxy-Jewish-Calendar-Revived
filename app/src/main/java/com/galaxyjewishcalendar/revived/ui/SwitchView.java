package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

/** Large on/off switch (72 x 40 dp) with a check mark on the thumb when on. It eases between the two states. The on/off meaning never relies on colour alone. */
public final class SwitchView extends AmtView {
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private final float[] tick = new float[8];

    public SwitchView(Context c) {
        super(c);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO); // the whole row is the control
    }

    /** Jump to the state (no motion). */
    public void setOn(boolean v) { setOn(v, false); }

    @Override protected void onMeasure(int w, int h) {
        setMeasuredDimension(Ui.dpi(getContext(), 72), Ui.dpi(getContext(), 40));
    }

    @Override protected void onDraw(Canvas c) {
        Context ctx = getContext();
        float w = getWidth(), h = getHeight(), edge = Ui.dp(ctx, 2), radius = h / 2;
        p.setStyle(Paint.Style.FILL);
        p.setColor(mix(Colors.BAR, Colors.ACCENT, amt));
        r.set(0, 0, w, h);
        c.drawRoundRect(r, radius, radius, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(edge);
        p.setColor(mix(0xFF8A93A3, Colors.ACCENT, amt));
        r.set(edge / 2, edge / 2, w - edge / 2, h - edge / 2);
        c.drawRoundRect(r, radius, radius, p);

        // the thumb is a little smaller when off and grows as it arrives; "on" is at the left in this right-to-left screen
        float pad = Ui.dp(ctx, 4), t = Ui.dp(ctx, 26) + Ui.dp(ctx, 6) * amt;
        float left = pad + Ui.dp(ctx, 16), right = w - pad - Ui.dp(ctx, 16);
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        float offX = rtl ? right : left, onX = rtl ? left : right;
        float cx = offX + (onX - offX) * amt;
        p.setStyle(Paint.Style.FILL);
        p.setColor(mix(0xFFAAB1BE, Colors.WHITE, amt));
        c.drawCircle(cx, h / 2, t / 2, p);
        if (amt > 0.05f) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeJoin(Paint.Join.ROUND);
            p.setStrokeWidth(Ui.dp(ctx, 3));
            p.setColor(Colors.SELECTED);
            p.setAlpha((int) (255 * amt));
            float u = Ui.dp(ctx, 1) * amt;
            tick[0] = cx - 6 * u;
            tick[1] = h / 2;
            tick[2] = cx - 2 * u;
            tick[3] = h / 2 + 4 * u;
            tick[4] = cx - 2 * u;
            tick[5] = h / 2 + 4 * u;
            tick[6] = cx + 6 * u;
            tick[7] = h / 2 - 5 * u;
            c.drawLines(tick, p);
        }
    }
}
