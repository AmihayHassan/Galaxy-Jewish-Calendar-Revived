package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;

/**
 * One day of the month grid, drawn by hand. Layers from the design: other-calendar date on top, the big date in the middle,
 * holiday name (or a dot) at the bottom. A real View per day so TalkBack gets one focusable button per day.
 */
public final class CellView extends View {
    private final Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG), ring = new Paint(Paint.ANTI_ALIAS_FLAG), dot = new Paint(Paint.ANTI_ALIAS_FLAG), gridLine = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint main = new TextPaint(Paint.ANTI_ALIAS_FLAG), sub = new TextPaint(Paint.ANTI_ALIAS_FLAG), label = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final android.graphics.drawable.Drawable wheat;
    private final android.graphics.Path inRing = new android.graphics.Path();
    static final float NAME_OUTLINE = 0.75f; // a quarter see-through, so the ear still shows around the letters (owner's choice)

    private MonthModel.Cell cell;
    private CellStyle style;
    private static final float NAME_BOTTOM_DP = 1f; // space under the last line box of a holiday name (it holds the descent): the letters end about 3.8 dp above the cell edge, as they always did
    private boolean twoLines;
    private StaticLayout labelLayout;
    private int labelColor;
    private float dateBaseline;
    private float selAmt;                      // how selected the cell looks, 0..1: fades and grows in when the user picks the day
    private android.animation.ValueAnimator selAnim;

    public CellView(Context c) {
        super(c);
        wheat = c.getDrawable(R.drawable.ic_wheat_cell).mutate();
        ring.setStyle(Paint.Style.STROKE);
        gridLine.setStyle(Paint.Style.STROKE);
        ring.setStrokeWidth(Ui.dp(c, 2));
        main.setTextAlign(Paint.Align.CENTER);
        main.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        sub.setTextAlign(Paint.Align.CENTER);
        sub.setTextSize(Ui.sp(c, 11));
        label.setTextSize(Ui.sp(c, 11));
        label.setStrokeWidth(Ui.dp(c, 3)); // only the outline behind a name uses these two
        label.setStrokeJoin(Paint.Join.ROUND);
        label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        setClickable(true);
        setFocusable(true);
        setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
                info.setSelected(cell != null && cell.selected);
            }
        });
    }

    public MonthModel.Cell cell() { return cell; }

    /** Width of a holiday label in px at the cell's label size (used to decide the two-line rows). */
    public float measureLabel(String text) { return label.measureText(text); }

    float selection() { return selAmt; }

    private static int alpha(int color, float f) { return (color & 0xFFFFFF) | (Math.round(android.graphics.Color.alpha(color) * f) << 24); }

    public void bind(MonthModel.Cell cell, CellStyle style, boolean twoLines) {
        boolean same = this.cell != null && this.cell.date.equals(cell.date), was = this.cell != null && this.cell.selected;
        float target = cell.selected ? 1f : 0f;
        boolean running = selAnim != null && selAnim.isRunning();
        if (same && was != cell.selected && Motion.enabled(getContext()) && isAttachedToWindow() && getWidth() > 0) { // the same day became (un)selected
            if (selAnim != null) selAnim.cancel();
            selAnim = android.animation.ValueAnimator.ofFloat(selAmt, target);
            selAnim.setDuration(cell.selected ? Motion.SELECT_IN : Motion.SELECT_OUT);
            selAnim.setInterpolator(Motion.STANDARD);
            selAnim.addUpdateListener(a -> { selAmt = (float) a.getAnimatedValue(); invalidate(); });
            selAnim.start();
        } else if (!(same && running)) { // another day in this slot, or nothing changed: no effect
            if (selAnim != null) selAnim.cancel();
            selAmt = target;
        }
        this.cell = cell;
        this.style = style;
        this.twoLines = twoLines;
        String desc = cell.description + (cell.today ? ", היום" : "") + (cell.selected ? ", נבחר" : "") + (cell.hasEvents ? ", יש אירועים" + (cell.silent ? ", ללא התראה בשבת או בחג" : "") : "");
        setContentDescription(desc);
        float big = style.tier == Tier.C || style.tier == Tier.D ? 23 : 25;
        main.setTextSize(Ui.sp(getContext(), big));
        labelLayout = null;
        invalidate();
    }

    @Override protected void onDetachedFromWindow() {
        if (selAnim != null) selAnim.cancel();
        if (cell != null) selAmt = cell.selected ? 1f : 0f;
        super.onDetachedFromWindow();
    }

    @Override protected void onSizeChanged(int w, int h, int ow, int oh) {
        labelLayout = null;
    }

    private int mainColor() {
        if (cell.selected) return Colors.ON_SURFACE; // a weekday or holiday colour fails contrast on the selected fill
        if (!cell.inMonth) return Colors.OUT_OF_MONTH;
        if (!cell.kind.isEmpty()) return Colors.kindStrong(cell.kind);
        if (cell.column == 5) return Colors.FRIDAY;
        if (cell.column == 6) return Colors.SATURDAY;
        return Colors.ON_SURFACE;
    }

    @Override protected void onDraw(Canvas canvas) {
        if (cell == null || style == null) return;
        Context c = getContext();
        float w = getWidth(), h = getHeight(), r = Ui.dp(c, 7);

        bg.setColor(cell.today ? Colors.TODAY : Colors.SURFACE_CONTAINER);
        rect.set(0, 0, w, h);
        canvas.drawRoundRect(rect, r, r, bg);
        if (Colors.GRID_LINE != 0) { // high contrast: a line round each cell; the today and selection rings cover it
            float half = Ui.dp(c, 0.5f);
            gridLine.setColor(Colors.GRID_LINE);
            gridLine.setStrokeWidth(2 * half);
            rect.set(half, half, w - half, h - half);
            canvas.drawRoundRect(rect, r - half, r - half, gridLine);
        }
        float in = ring.getStrokeWidth() / 2;
        if (cell.today && selAmt < 1f) { // the today ring gives way as the selection comes in
            ring.setColor(alpha(Colors.RING_TODAY, 1f - selAmt));
            rect.set(in, in, w - in, h - in);
            canvas.drawRoundRect(rect, r - in, r - in, ring);
        }
        if (selAmt > 0f) {
            float s = Motion.SELECT_FROM_SCALE + (1f - Motion.SELECT_FROM_SCALE) * selAmt;
            canvas.save();
            canvas.scale(s, s, w / 2, h / 2);
            bg.setColor(alpha(Colors.PRIMARY_CONTAINER, selAmt));
            rect.set(0, 0, w, h);
            canvas.drawRoundRect(rect, r, r, bg);
            ring.setColor(alpha(cell.today ? Colors.RING_BOTH : Colors.RING_SELECTED, selAmt));
            rect.set(in, in, w - in, h - in);
            canvas.drawRoundRect(rect, r - in, r - in, ring);
            canvas.restore();
        }

        float boxH = Ui.dp(c, style.tier == Tier.C || style.tier == Tier.D ? 26 : 28);
        float boxTop = h / 2 - boxH / 2 - Ui.dp(c, style.nudgeDp);
        main.setColor(mainColor());
        dateBaseline = centreBaseline(main, boxTop, boxH);

        if (cell.omer > 0) { // the plain cell's straw fades into the selection fill's color
            int off = alpha(Colors.omerWash(cell.inMonth, false), 1f - selAmt), on = alpha(Colors.omerWash(cell.inMonth, true), selAmt);
            if ((off >>> 24) != 0) drawWheat(canvas, h, off);
            if ((on >>> 24) != 0) drawWheat(canvas, h, on);
        }

        if (cell.hasEvents) { // small dot in the top corner, like the design: this day has events (a ring when none of them will alert)
            dot.setColor(Colors.PRIMARY);
            if (cell.silent) {
                dot.setStyle(Paint.Style.STROKE);
                dot.setStrokeWidth(Ui.dp(c, 2f));
                canvas.drawCircle(Ui.dp(c, 10), Ui.dp(c, 10), Ui.dp(c, 3.5f), dot); // same place and size as the dot (outer edge 4.5 dp)
                dot.setStyle(Paint.Style.FILL);
            } else canvas.drawCircle(Ui.dp(c, 10), Ui.dp(c, 10), Ui.dp(c, 4), dot);
        }

        if (style.showSub) {
            sub.setColor(cell.selected ? Colors.SUB_SELECTED : cell.inMonth ? Colors.ON_SURFACE_DIM : Colors.OUT_OF_MONTH);
            canvas.drawText(cell.sub, w / 2, centreBaseline(sub, Ui.dp(c, 4), Ui.dp(c, 12)), sub);
        }

        canvas.drawText(cell.main, w / 2, dateBaseline, main);

        if (cell.label.isEmpty()) return;
        labelColor = cell.inMonth ? Colors.kindTint(cell.kind) : Colors.OUT_OF_MONTH;
        if (style.showLabel()) {
            int lines = style.twoLinesAllowed() && twoLines ? 2 : 1;
            if (labelLayout == null) {
                int width = Math.max(1, Math.round(w - Ui.dp(c, 2)));
                labelLayout = StaticLayout.Builder.obtain(cell.label, 0, cell.label.length(), label, width)
                        .setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(lines).setEllipsize(TextUtils.TruncateAt.END)
                        .setLineSpacing(0f, 0.9f).setIncludePad(false).build(); // the two lines of a name sit a little closer (0.9 is the least before the ends of ך ן ף ץ touch the line below)
            }
            float nameTop = h - labelLayout.getHeight() - Ui.dp(c, NAME_BOTTOM_DP); // the last line always sits at the bottom of the cell; a two-line name grows upward
            if (cell.omer > 0 && Colors.omerWash(cell.inMonth, false) != 0) { // an outline in the cell's own color, so the wheat never runs into the letters; it stops short of the ring
                float edge = ring.getStrokeWidth();
                canvas.save();
                rect.set(edge, edge, w - edge, h - edge);
                inRing.rewind();
                inRing.addRoundRect(rect, r - edge, r - edge, android.graphics.Path.Direction.CW);
                canvas.clipPath(inRing);
                canvas.translate(Ui.dp(c, 1), nameTop);
                label.setStyle(Paint.Style.STROKE);
                label.setColor(alpha(AmtView.mix(cell.today ? Colors.TODAY : Colors.SURFACE_CONTAINER, Colors.PRIMARY_CONTAINER, selAmt), NAME_OUTLINE));
                labelLayout.draw(canvas);
                label.setStyle(Paint.Style.FILL);
                canvas.restore();
            }
            label.setColor(labelColor);
            canvas.save();
            canvas.translate(Ui.dp(c, 1), nameTop);
            labelLayout.draw(canvas);
            canvas.restore();
        } else if (style.showDot()) {
            dot.setColor(labelColor);
            canvas.drawCircle(w / 2, h - Ui.dp(c, 3) - Ui.dp(c, 3), Ui.dp(c, 3), dot);
        }
    }

    /** A small, faint ear of wheat in the bottom-left corner: it says "this day is counted" without taking a place from the text. It never rises above the date's baseline; a short cell shrinks it, and under 8 dp it is left out. */
    private void drawWheat(Canvas canvas, float h, int color) {
        Context c = getContext();
        int bottom = Math.round(h) - Ui.dpi(c, 4), side = Math.min(Ui.dpi(c, 20), bottom - (int) Math.ceil(dateBaseline)), left = Ui.dpi(c, 5);
        if (side < Ui.dpi(c, 8)) return;
        wheat.setTint(color);
        wheat.setBounds(left, bottom - side, left + side, bottom);
        wheat.draw(canvas);
    }

    /** Where the wheat was last drawn; empty if it never was. */
    android.graphics.Rect wheatBounds() { return wheat.getBounds(); }

    float dateBaseline() { return dateBaseline; }

    /** Baseline that centres a one-line text inside a box starting at {@code top} with height {@code boxH}. */
    private static float centreBaseline(Paint p, float top, float boxH) {
        Paint.FontMetrics fm = p.getFontMetrics();
        return top + boxH / 2 - (fm.ascent + fm.descent) / 2;
    }
}
