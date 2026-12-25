package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.events.ZmanOffset;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import java.util.function.Consumer;

/**
 * Before / exactly at the time / after, and how many minutes (quick chips and a − / + stepper). It holds no memory of its own: the host
 * gives it a {@link ZmanOffset}, hears every change and gives the new value back. The minutes collapse away while "בזמן" is chosen.
 */
public final class OffsetPicker extends LinearLayout {
    private static final int[] QUICK = {5, 10, 15, 30, 60};

    private final Segmented side;
    private final LinearLayout minutesBox;
    private final FillChip[] chips = new FillChip[QUICK.length];
    private TextView number;
    private final TextView why; // why the minutes stop where they do
    private int most = ZmanReminder.MAX_MINUTES;
    private ZmanOffset cur = new ZmanOffset(true, false, ZmanOffset.DEFAULT_MINUTES);
    private Consumer<ZmanOffset> onChange = o -> { };

    public OffsetPicker(Context c) {
        super(c);
        setOrientation(VERTICAL);
        side = new Segmented(c, new String[] {"לפני", "בזמן", "אחרי"}, 48);
        side.setOnPick(i -> change(i == 1 ? cur.withExact(true) : cur.withExact(false).withAfter(i == 2)));
        addView(side, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        minutesBox = Widgets.column(c);
        addView(minutesBox, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        Widgets.gap(c, minutesBox, 10);
        minutesBox.addView(stepperRow());
        why = Widgets.text(c, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        why.setGravity(Gravity.CENTER);
        why.setPadding(0, Ui.dpi(c, 8), 0, 0);
        why.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        why.setVisibility(GONE);
        minutesBox.addView(why);
        Widgets.gap(c, minutesBox, 10);
        LinearLayout row = Widgets.row(c);
        for (int i = 0; i < QUICK.length; i++) {
            final int m = QUICK[i];
            chips[i] = new FillChip(c, String.valueOf(m), Type.BODY, 48, m + " דקות");
            chips[i].setOnClickListener(v -> change(cur.withMinutes(m)));
            LayoutParams lp = new LayoutParams(0, Ui.dpi(c, 48), 1);
            lp.setMargins(Ui.dpi(c, 3), 0, Ui.dpi(c, 3), 0);
            row.addView(chips[i], lp);
        }
        minutesBox.addView(row);
    }

    public void setOnChange(Consumer<ZmanOffset> l) { onChange = l; }

    /** Show this value; {@code animate} glides the segment, fades the chips and collapses or opens the minutes. */
    public void set(ZmanOffset o, boolean animate) {
        cur = o;
        side.select(o.exact ? 1 : o.after ? 2 : 0, animate);
        for (int i = 0; i < chips.length; i++) chips[i].set(!o.exact && QUICK[i] == o.minutes, animate);
        if (animate) Motion.swap(number, String.valueOf(o.minutes)); else number.setText(String.valueOf(o.minutes));
        ((View) number.getParent()).setContentDescription(o.minutes + " דקות");
        if (animate) Motion.reveal(minutesBox, !o.exact); else minutesBox.setVisibility(o.exact ? GONE : VISIBLE);
    }

    /** For a time that must not be anticipated (the Omer is counted only once the night has come): there is no "before". */
    public void setNoBefore(boolean on) { side.hideFirst(on); }

    /** The most minutes that may be chosen ("+" stops there, chips beyond it are off) and the line saying why; null when there is no limit. */
    public void limit(int max, String line) {
        most = max;
        for (int i = 0; i < chips.length; i++) {
            chips[i].setEnabled(QUICK[i] <= max);
            chips[i].setAlpha(QUICK[i] <= max ? 1f : 0.4f);
        }
        why.setVisibility(line == null ? GONE : VISIBLE);
        if (line == null) return;
        why.setText(line);
        why.setTextColor(cur.minutes > max ? Colors.ERROR : Colors.ON_SURFACE_VARIANT); // kept as chosen, never changed unasked
    }

    private void change(ZmanOffset o) { onChange.accept(o); }

    /** Round minus and plus buttons around the number, the word "דקות" under it. */
    private View stepperRow() {
        Context c = getContext();
        LinearLayout row = Widgets.row(c);
        row.setGravity(Gravity.CENTER);
        row.addView(stepButton("−", "הפחתת דקה", -1));
        LinearLayout num = Widgets.column(c);
        num.setGravity(Gravity.CENTER);
        number = Widgets.text(c, Type.HUGE, Colors.ON_SURFACE, Widgets.bold());
        number.setGravity(Gravity.CENTER);
        TextView word = Widgets.text(c, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        word.setText("דקות");
        word.setGravity(Gravity.CENTER);
        num.addView(number, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        num.addView(word, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
        row.addView(num, new LayoutParams(Ui.dpi(c, 96), LayoutParams.WRAP_CONTENT));
        row.addView(stepButton("+", "הוספת דקה", 1));
        return row;
    }

    private View stepButton(String sign, String description, int delta) {
        Context c = getContext();
        TextView b = Widgets.text(c, Type.XLARGE, Colors.ON_SURFACE, Widgets.bold());
        b.setText(sign);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Widgets.ring(c, Colors.SURFACE_CONTAINER_HIGH, Colors.OUTLINE, 24));
        b.setContentDescription(description);
        b.setClickable(true);
        b.setOnClickListener(v -> {
            if (delta > 0 && cur.minutes + delta > most) Motion.nudge(why);
            else change(cur.withMinutes(cur.minutes + delta));
        });
        b.setLayoutParams(new LayoutParams(Ui.dpi(c, 48), Ui.dpi(c, 48)));
        return b;
    }
}
