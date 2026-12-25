package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.view.View;
import android.view.ViewGroup;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import java.time.LocalDate;

/** The 5 or 6 week rows of day cells. Fills the space it is given; 3 dp gaps; column 0 (Sunday) is at the right in RTL. */
public final class MonthGrid extends ViewGroup {
    public interface OnDay { void onDay(LocalDate date); }

    private static final int MAX_CELLS = 42;
    private final CellView[] views = new CellView[MAX_CELLS];
    private int rows = 6, shown;
    private OnDay listener;

    public MonthGrid(Context c) {
        super(c);
        if (Colors.GRID_GAP != 0) setBackgroundColor(Colors.GRID_GAP);
        for (int i = 0; i < MAX_CELLS; i++) {
            CellView v = new CellView(c);
            v.setOnClickListener(x -> {
                if (listener != null && ((CellView) x).cell() != null) listener.onDay(((CellView) x).cell().date);
            });
            views[i] = v;
            addView(v);
        }
    }

    public void setOnDay(OnDay l) { listener = l; }

    public void setModel(MonthModel m, CellStyle style) {
        rows = m.rows;
        shown = m.cells.size();
        // a week whose longest holiday name needs two lines gets two-line labels in every cell of that week
        float maxWidth = getWidth() > 0 ? (getWidth() - 6 * Ui.dp(getContext(), 3)) / 7 - Ui.dp(getContext(), 2) : Ui.dp(getContext(), 48);
        for (int i = 0; i < MAX_CELLS; i++) {
            CellView v = views[i];
            if (i >= shown) { v.setVisibility(View.GONE); continue; }
            v.setVisibility(View.VISIBLE);
            boolean two = false;
            for (int k = 0; k < 7; k++) {
                MonthModel.Cell o = m.cells.get(i / 7 * 7 + k);
                if (!o.label.isEmpty() && v.measureLabel(o.label) > maxWidth) two = true;
            }
            v.bind(m.cells.get(i), style, two);
        }
        requestLayout();
    }

    @Override protected void onMeasure(int wSpec, int hSpec) {
        setMeasuredDimension(resolveSize(0, wSpec), resolveSize(0, hSpec));
    }

    @Override protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int gap = Ui.dpi(getContext(), 3), w = r - l, h = b - t;
        int cw = (w - 6 * gap) / 7, ch = (h - (rows - 1) * gap) / rows;
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        for (int i = 0; i < shown; i++) {
            int row = i / 7, col = i % 7, vis = rtl ? 6 - col : col;
            int x = vis * (cw + gap), y = row * (ch + gap);
            CellView v = views[i];
            v.measure(MeasureSpec.makeMeasureSpec(cw, MeasureSpec.EXACTLY), MeasureSpec.makeMeasureSpec(ch, MeasureSpec.EXACTLY));
            v.layout(x, y, x + cw, y + ch);
        }
    }
}
