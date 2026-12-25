package com.galaxyjewishcalendar.revived.ui;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/**
 * A fully rounded badge on the top edge of a card, drawn as a tab of the card: the card's colour, outlined only above the edge, and
 * flared at both feet with a small concave curve into the card's own border. The body is inset by {@code flare} on each side, so the flares
 * stay inside the bounds (give the view that much extra side padding).
 *
 * @param edge  where the card's border runs, in px from the badge's top (the middle of its line)
 * @param flare radius of the foot curves in px
 */
final class EdgeBadgeBackground extends Drawable {
    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG), line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float edge, flare;
    private final Path outline = new Path(), body = new Path();
    private final RectF oval = new RectF();
    private float rise = 1; // 1 the badge stands in place; 0 it is all below the card edge (hidden by the clip)

    EdgeBadgeBackground(int fillColor, int lineColor, float lineWidth, float edge, float flare) {
        fill.setColor(fillColor);
        line.setColor(lineColor);
        line.setStyle(Paint.Style.STROKE);
        line.setStrokeWidth(lineWidth);
        this.edge = edge;
        this.flare = flare;
    }

    /** The badge emerges from the card edge as {@code p} goes from 0 to 1: it slides up behind a clip at the edge, so nothing of it shows inside the card. */
    void setRise(float p) { rise = p; invalidateSelf(); }

    @Override public void draw(Canvas c) {
        float w = getBounds().width(), h = getBounds().height(), r = h / 2, f = flare;
        // the foot curve touches the card's line from above and the badge's end cap from outside: its centre is f above the line and r + f from the cap's centre
        float up = edge - f, reach = (float) Math.sqrt(Math.max(0, (r + f) * (r + f) - (r - up) * (r - up)));
        float leftCap = f + r, rightCap = w - f - r, leftFoot = leftCap - reach, rightFoot = rightCap + reach;
        float theta = (float) Math.toDegrees(Math.atan2(r - up, reach)); // where the foot curve meets the cap, seen from the curve's centre
        outline.rewind();
        outline.moveTo(leftFoot, edge);
        outline.arcTo(box(leftFoot - f, up - f, leftFoot + f, up + f), 90, theta - 90);
        outline.arcTo(box(leftCap - r, 0, leftCap + r, h), theta + 180, 90 - theta);
        outline.lineTo(rightCap, 0);
        outline.arcTo(box(rightCap - r, 0, rightCap + r, h), 270, 90 - theta);
        outline.arcTo(box(rightFoot - f, up - f, rightFoot + f, up + f), 180 - theta, theta - 90);
        body.set(outline);
        body.lineTo(rightFoot, h);
        body.lineTo(leftFoot, h);
        body.close();
        c.save();
        c.translate(getBounds().left, getBounds().top);
        float below = edge + line.getStrokeWidth() / 2;
        if (rise < 1) { c.clipRect(0, 0, w, below); c.translate(0, (1 - rise) * below); }
        c.drawPath(body, fill);
        c.drawPath(outline, line);
        c.restore();
    }

    private RectF box(float l, float t, float r, float b) { oval.set(l, t, r, b); return oval; }

    @Override public void setAlpha(int a) { fill.setAlpha(a); line.setAlpha(a); invalidateSelf(); }

    @Override public void setColorFilter(ColorFilter f) { fill.setColorFilter(f); line.setColorFilter(f); invalidateSelf(); }

    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
