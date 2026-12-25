package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.Today;
import com.galaxyjewishcalendar.revived.events.RingWarning;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;
import com.galaxyjewishcalendar.revived.zmanim.ZmanReminderTimes;
import com.kosherjava.zmanim.util.GeoLocation;

/** A reminder as a card with its switch, and the warning above such cards: the same in the reminders list and on the Omer card. */
final class ReminderViews {
    private ReminderViews() {}

    /** A reminder's middle line while its next ring is skipped. */
    static final String QUIET = "לא תצלצל בפעם הקרובה";

    /**
     * {@code shown}: each reminder's state line as last drawn (the caller keeps it across redraws), so the switch eases and the line slides
     * when they change. {@code lead}: a picture before the words, or null.
     */
    static View row(Context ctx, ZmanReminder r, String heading, String below, GeoLocation place, int candleMinutes, java.util.Map<Long, TextView> shown, int fill, View lead, Runnable open, Runnable toggle) {
        LinearLayout card = Widgets.row(ctx);
        card.setBackground(Ui.ripple(ctx, fill, 20));
        card.setMinimumHeight(Ui.dpi(ctx, 88));
        card.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 14), Ui.dpi(ctx, 16), Ui.dpi(ctx, 14));
        card.setClickable(true);
        card.setOnClickListener(v -> open.run());
        if (lead != null) card.addView(lead);
        LinearLayout texts = Widgets.column(ctx);
        texts.setPadding(Ui.dpi(ctx, 12), 0, lead == null ? 0 : Ui.dpi(ctx, 12), 0); // room before the switch, and after the picture
        TextView title = Widgets.text(ctx, Type.HEADING, r.on ? Colors.ON_SURFACE : Colors.ON_SURFACE_DIM, Widgets.bold());
        title.setText(heading);
        texts.addView(title);
        TextView detail = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        detail.setText(below);
        detail.setPadding(0, Ui.dpi(ctx, 2), 0, 0);
        FrameLayout detailLine = new FrameLayout(ctx);
        detailLine.addView(detail);
        texts.addView(detailLine);
        TextView next = Widgets.text(ctx, Type.BODY, Colors.PRIMARY, Widgets.bold());
        long at = r.on ? ZmanReminderTimes.next(r, Today.millis(), place, candleMinutes) : -1;
        next.setText(!r.on ? "כבויה" : at < 0 ? "אין תזכורת קרובה" : "הבאה: " + ZmanReminderText.when(at, place.getZoneId()));
        if (!r.on || at < 0) next.setTextColor(Colors.ON_SURFACE_DIM);
        next.setPadding(0, Ui.dpi(ctx, 4), 0, 0);
        next.setTag(new Object[] {r.on, detail}); // what the next drawing moves on from
        FrameLayout line = new FrameLayout(ctx);
        line.addView(next);
        texts.addView(line);
        TextView before = shown.put(r.id, next);
        Object[] then = before == null ? null : (Object[]) before.getTag();
        Boolean was = then == null ? null : (Boolean) then[0];
        if (then != null && !((TextView) then[1]).getText().toString().contentEquals(below) && Motion.enabled(ctx))
            slide(detailLine, (TextView) then[1], detail, detail.getLineHeight(), below.equals(QUIET));
        if (before != null && !before.getText().toString().contentEquals(next.getText()) && Motion.enabled(ctx)) slide(line, before, next, next.getLineHeight(), r.on);
        if (was != null && was != r.on) {
            title.setTextColor(was ? Colors.ON_SURFACE : Colors.ON_SURFACE_DIM);
            Motion.tint(title, r.on ? Colors.ON_SURFACE : Colors.ON_SURFACE_DIM);
        }
        card.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        SwitchView sv = new SwitchView(ctx);
        sv.setOn(was == null ? r.on : was, false);
        if (was != null && was != r.on) sv.setOn(r.on, true); // eases from what was shown before
        sv.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout hit = new FrameLayout(ctx); // the switch is 40 dp high, its touch target 48
        hit.addView(sv, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER));
        hit.setClickable(true);
        hit.setOnClickListener(v -> toggle.run());
        card.addView(hit, new LinearLayout.LayoutParams(Ui.dpi(ctx, 72), Ui.dpi(ctx, 48)));
        card.setContentDescription(heading + ", " + below + ", " + next.getText());
        hit.setContentDescription((r.on ? "כיבוי" : "הפעלה") + ": " + heading);
        hit.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
        hit.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Switch");
                info.setCheckable(true);
                info.setChecked(r.on);
            }
        });
        return card;
    }

    /** The old line leaves and the new one follows it: upwards when the reminder is on, downwards when it went off. */
    static void slide(FrameLayout line, View old, View now, float distance, boolean up) {
        float h = up ? distance : -distance;
        ((android.view.ViewGroup) old.getParent()).removeView(old);
        old.animate().cancel();
        old.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        line.addView(old, 0); // under the new one, which gets the taps
        old.animate().translationY(-h).alpha(0f).setDuration(Motion.CONTROL).setInterpolator(Motion.STANDARD).withEndAction(() -> line.removeView(old)).start();
        now.setTranslationY(h);
        now.setAlpha(0f);
        now.animate().translationY(0).alpha(1f).setDuration(Motion.CONTROL).setInterpolator(Motion.STANDARD).start();
    }

    /** Why the reminders may not ring on time, with the button that fixes it. */
    static View banner(Context ctx, RingWarning w, Runnable fix) {
        LinearLayout b = Widgets.column(ctx);
        b.setBackground(Widgets.ring(ctx, Colors.SURFACE_CONTAINER, Colors.ERROR, 16));
        b.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 14), Ui.dpi(ctx, 16), Ui.dpi(ctx, 14));
        TextView t = Widgets.text(ctx, Type.TITLE, Colors.ON_SURFACE, Widgets.bold());
        t.setText(w.title);
        b.addView(t);
        if (w.hint != null) {
            TextView h = Widgets.text(ctx, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
            h.setText(w.hint);
            h.setPadding(0, Ui.dpi(ctx, 2), 0, 0);
            b.addView(h);
        }
        if (w.button != null) {
            TextView button = Widgets.outline(ctx, w.button, Colors.ON_SURFACE, 48);
            button.setOnClickListener(v -> fix.run());
            LinearLayout.LayoutParams flp = Widgets.fill(ctx, 44);
            flp.topMargin = Ui.dpi(ctx, 10);
            b.addView(button, flp);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dpi(ctx, 12);
        b.setLayoutParams(lp);
        return b;
    }
}
