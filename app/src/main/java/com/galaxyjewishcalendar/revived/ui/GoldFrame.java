package com.galaxyjewishcalendar.revived.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BlurMaskFilter;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;

/**
 * The room around the wheat square, where it lights up once the night is counted (owner's example): a double gold frame standing a little off the
 * square, and for a moment a soft glow and four sparkles; then only the frame stays. Taken back, the gold fades out. With motion off it is just
 * on or off.
 */
final class GoldFrame extends FrameLayout {
    static final int SIZE = 88; // dp: the 40 of the square and the room the frame, the glow and the stars need around it
    private static final int RADIUS = 10; // the square's corner
    private static final float INNER = 2, OUTER = 5.5f; // how far out each frame stands
    private static final long BURST_MS = 1800, FRAME_MS = 900, FADE_MS = 300;
    /** Each sparkle: where from the square's center, its size (center to tip), and when in the burst it starts. */
    private static final float[][] SPARKLES = {{24, -25, 5, 0}, {-26, 25, 4, 0.12f}, {-29, -19, 3.5f, 0.22f}, {29, 18, 3.5f, 0.32f}};

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final View square;
    private final RectF box = new RectF();
    private final Path path = new Path();
    private float light; // the frame: 0 = dark, 1 = lit and still; above 1 while it springs into place
    private float burst = 1; // the clock of the glow and the sparkles: 1 = over
    private Bitmap halo; // the glow, blurred once into an alpha mask (a hardware canvas cannot blur)
    private ValueAnimator glowing, bursting;

    GoldFrame(Context c, View square) {
        super(c);
        this.square = square;
        setWillNotDraw(false);
        addView(square, new LayoutParams(Ui.dpi(c, 40), Ui.dpi(c, 40), Gravity.CENTER));
    }

    boolean lit() { return light > 0; }

    boolean sparkling() { return burst < 1; }

    /** {@code animate}: the state has just changed on screen, so it lights up (or goes dark) before the eyes. */
    void set(boolean on, boolean animate) {
        cancel();
        burst = 1;
        light = on ? 1 : 0;
        if (!animate || !Motion.enabled(getContext())) { invalidate(); return; }
        if (on) {
            light = 0;
            glowing = run(FRAME_MS, v -> light = v, 0f, 1.3f, 1f);
            burst = 0;
            bursting = run(BURST_MS, v -> burst = v, 0f, 1f);
        } else {
            light = 1;
            glowing = run(FADE_MS, v -> light = v, 1f, 0f);
        }
    }

    private interface Step { void to(float v); }

    private ValueAnimator run(long ms, Step step, float... values) {
        ValueAnimator a = ValueAnimator.ofFloat(values).setDuration(ms);
        a.setInterpolator(new LinearInterpolator());
        a.addUpdateListener(x -> {
            step.to((float) x.getAnimatedValue());
            invalidate();
        });
        a.start();
        return a;
    }

    private void cancel() {
        if (glowing != null) glowing.cancel();
        if (bursting != null) bursting.cancel();
    }

    @Override protected void onDetachedFromWindow() {
        super.onDetachedFromWindow();
        cancel();
    }

    /** Up fast, held a moment, gone by the end of the burst: it outlasts the sparkles a little. */
    private float glow() { return burst < 0.12f ? burst / 0.12f : burst < 0.55f ? 1 : (1 - burst) / 0.45f; }

    private Bitmap halo() {
        if (halo == null || halo.getWidth() != getWidth() || halo.getHeight() != getHeight()) {
            halo = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ALPHA_8);
            Canvas into = new Canvas(halo);
            Paint soft = new Paint(Paint.ANTI_ALIAS_FLAG);
            soft.setStyle(Paint.Style.STROKE);
            for (float[] pass : new float[][] {{7, 8}, {3, 4}}) { // stroke and blur in dp: a wide faint one, a close bright one
                soft.setStrokeWidth(dp(pass[0]));
                soft.setMaskFilter(new BlurMaskFilter(dp(pass[1]), BlurMaskFilter.Blur.NORMAL));
                round(into, dp(OUTER), soft);
            }
        }
        return halo;
    }

    /** The glow and the outer frame, behind the square. */
    @Override protected void onDraw(Canvas canvas) {
        if (light <= 0) return;
        if (burst < 1 && getWidth() > 0) {
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(alpha(0.65f * glow()));
            canvas.drawBitmap(halo(), 0, 0, paint);
        }
        frame(canvas, 3 + (OUTER - 3) * Math.min(light, 1.2f)); // the outer one springs out past its place and settles
    }

    /** Over the square: the inner frame and the sparkles. */
    @Override protected void dispatchDraw(Canvas canvas) {
        super.dispatchDraw(canvas);
        if (light <= 0) return;
        frame(canvas, INNER);
        if (burst >= 1) return;
        paint.setStyle(Paint.Style.FILL);
        for (float[] s : SPARKLES) sparkle(canvas, s);
    }

    private void frame(Canvas canvas, float outset) {
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(dp(1.5f));
        paint.setColor(alpha(light));
        round(canvas, dp(outset), paint);
    }

    private void round(Canvas canvas, float outset, Paint with) {
        box.set(square.getLeft() - outset, square.getTop() - outset, square.getRight() + outset, square.getBottom() + outset);
        float r = dp(RADIUS) + outset;
        canvas.drawRoundRect(box, r, r, with);
    }

    /** A four-pointed star that twinkles once: it grows with a slight turn, and dies out. */
    private void sparkle(Canvas canvas, float[] s) {
        float p = (burst - s[3]) / 0.45f;
        if (p <= 0 || p >= 1) return;
        float grown = (float) Math.sin(Math.PI * p), size = dp(s[2]) * (0.3f + 0.7f * grown), in = size * 0.25f;
        float x = (square.getLeft() + square.getRight()) / 2f + dp(s[0]), y = (square.getTop() + square.getBottom()) / 2f + dp(s[1]);
        path.reset();
        path.moveTo(x, y - size);
        path.lineTo(x + in, y - in);
        path.lineTo(x + size, y);
        path.lineTo(x + in, y + in);
        path.lineTo(x, y + size);
        path.lineTo(x - in, y + in);
        path.lineTo(x - size, y);
        path.lineTo(x - in, y - in);
        path.close();
        paint.setColor(alpha(grown));
        canvas.save();
        canvas.rotate(15 * p, x, y);
        canvas.drawPath(path, paint);
        canvas.restore();
    }

    private static int alpha(float a) { return Math.round(255 * Math.max(0, Math.min(1, a))) << 24 | Colors.OMER & 0xFFFFFF; }

    private float dp(float v) { return Ui.dp(getContext(), v); }
}
