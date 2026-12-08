package com.galaxyjewishcalendar.revived.ui;

import com.galaxyjewishcalendar.revived.Today;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.events.RingWarning;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;
import com.galaxyjewishcalendar.revived.zmanim.ZmanReminderTimes;
import com.kosherjava.zmanim.util.GeoLocation;
import java.util.List;

/** The time-of-day reminders: one card per reminder with its switch, a banner when they may not ring on time (notifications off, battery saving), and "new reminder". */
public final class ZmanReminderList extends LinearLayout {
    public interface Callbacks {
        void open(ZmanReminder r);
        void toggle(ZmanReminder r, boolean on);
        void addNew();
        void fix(RingWarning w);
    }

    private final Context ctx;
    private final LinearLayout body;
    private Callbacks cb;

    public ZmanReminderList(Context c, Runnable onBack) {
        super(c);
        ctx = c;
        setOrientation(VERTICAL);
        setBackgroundColor(Colors.BG);
        TopBar bar = new TopBar(c, R.drawable.ic_chev_right, "חזרה", onBack, true);
        bar.setTitle("תזכורות לזמני היום");
        addView(bar, TopBar.size(c));
        ScrollView scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        body = Widgets.column(c);
        body.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 16), Ui.dpi(c, 16), Ui.dpi(c, 16));
        scroll.addView(body, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));
        LinearLayout foot = Widgets.column(c);
        foot.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 12), Ui.dpi(c, 16), Ui.dpi(c, 20));
        TextView add = Widgets.primary(c, "תזכורת חדשה", 56);
        add.setTextSize(17);
        add.setOnClickListener(v -> { if (cb != null) cb.addNew(); });
        foot.addView(add, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)));
        addView(foot, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    public void setCallbacks(Callbacks c) { cb = c; }

    private final java.util.Map<Long, Boolean> shown = new java.util.HashMap<>(); // each reminder's switch as last drawn

    /** {@code warning}: why they may not ring on time, or null. */
    public void show(List<ZmanReminder> list, GeoLocation place, int candleMinutes, RingWarning warning) {
        body.removeAllViews();
        if (warning != null) body.addView(banner(warning));
        if (list.isEmpty()) {
            body.addView(empty());
            return;
        }
        for (ZmanReminder r : list) {
            body.addView(rowFor(r, place, candleMinutes));
            Widgets.gap(ctx, body, 12);
        }
    }

    private View banner(RingWarning w) {
        LinearLayout b = Widgets.column(ctx);
        b.setBackground(Widgets.ring(ctx, Colors.CARD, Widgets.ERROR, 16));
        b.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 14), Ui.dpi(ctx, 16), Ui.dpi(ctx, 14));
        TextView t = Widgets.text(ctx, 16, Colors.WHITE, Widgets.bold());
        t.setText(w.title);
        b.addView(t);
        if (w.hint != null) {
            TextView h = Widgets.text(ctx, 14, Colors.MUTED, Typeface.DEFAULT);
            h.setText(w.hint);
            h.setPadding(0, Ui.dpi(ctx, 2), 0, 0);
            b.addView(h);
        }
        if (w.button != null) {
            TextView fix = Widgets.outline(ctx, w.button, Colors.WHITE, 44);
            fix.setOnClickListener(v -> { if (cb != null) cb.fix(w); });
            LinearLayout.LayoutParams flp = Widgets.fill(ctx, 44);
            flp.topMargin = Ui.dpi(ctx, 10);
            b.addView(fix, flp);
        }
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dpi(ctx, 12);
        b.setLayoutParams(lp);
        return b;
    }

    private View empty() {
        LinearLayout e = Widgets.column(ctx);
        e.setGravity(Gravity.CENTER_HORIZONTAL);
        e.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 48), Ui.dpi(ctx, 16), Ui.dpi(ctx, 16));
        e.addView(Widgets.icon(ctx, R.drawable.ic_bell, Colors.DISABLED_TEXT, 48));
        TextView t = Widgets.text(ctx, 20, Colors.WHITE, Widgets.bold());
        t.setText("אין תזכורות");
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dpi(ctx, 12), 0, Ui.dpi(ctx, 6));
        e.addView(t);
        TextView h = Widgets.text(ctx, 16, Colors.MUTED, Typeface.DEFAULT);
        h.setText("אפשר לקבל התראה כל יום, למשל 5 דקות אחרי צאת הכוכבים");
        h.setGravity(Gravity.CENTER);
        h.setLineSpacing(0, 1.15f);
        e.addView(h);
        return e;
    }

    private View rowFor(ZmanReminder r, GeoLocation place, int candleMinutes) {
        LinearLayout card = Widgets.row(ctx);
        card.setBackground(Ui.ripple(ctx, Colors.CARD, 20));
        card.setMinimumHeight(Ui.dpi(ctx, 88));
        card.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 14), Ui.dpi(ctx, 16), Ui.dpi(ctx, 14));
        card.setClickable(true);
        card.setOnClickListener(v -> { if (cb != null) cb.open(r); });
        LinearLayout texts = Widgets.column(ctx);
        TextView title = Widgets.text(ctx, 18, r.on ? Colors.WHITE : Colors.DISABLED_TEXT, Widgets.bold());
        title.setText(ZmanReminderText.title(r));
        texts.addView(title);
        TextView days = Widgets.text(ctx, 14, Colors.MUTED, Typeface.DEFAULT);
        days.setText(ZmanReminderText.detail(r));
        texts.addView(days);
        TextView next = Widgets.text(ctx, 14, Colors.ACCENT, Widgets.bold());
        long at = r.on ? ZmanReminderTimes.next(r, Today.millis(), place, candleMinutes) : -1;
        next.setText(!r.on ? "כבויה" : at < 0 ? "אין תזכורת קרובה" : "הבאה: " + ZmanReminderText.when(at, place.getZoneId()));
        if (!r.on || at < 0) next.setTextColor(Colors.DISABLED_TEXT);
        next.setPadding(0, Ui.dpi(ctx, 4), 0, 0);
        texts.addView(next);
        card.addView(texts, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
        SwitchView sv = new SwitchView(ctx);
        Boolean was = shown.put(r.id, r.on);
        sv.setOn(was == null ? r.on : was, false);
        if (was != null && was != r.on) sv.setOn(r.on, true); // eases from what the list showed before
        sv.setClickable(true);
        sv.setOnClickListener(v -> { if (cb != null) cb.toggle(r, !r.on); });
        card.addView(sv);
        String said = ZmanReminderText.title(r) + ", " + ZmanReminderText.detail(r);
        card.setContentDescription(said);
        sv.setContentDescription((r.on ? "כיבוי" : "הפעלה") + ": " + ZmanReminderText.title(r));
        sv.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
        sv.setAccessibilityDelegate(new AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, android.view.accessibility.AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Switch");
                info.setCheckable(true);
                info.setChecked(r.on);
            }
        });
        return card;
    }
}
