package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.events.RingWarning;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;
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
        setBackgroundColor(Colors.SURFACE);
        TopBar bar = new TopBar(c, R.drawable.ic_back, "חזרה", onBack, true);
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
        add.setTextSize(Type.TITLE);
        add.setOnClickListener(v -> { if (cb != null) cb.addNew(); });
        foot.addView(add, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)));
        addView(foot, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    public void setCallbacks(Callbacks c) { cb = c; }

    private final java.util.Map<Long, TextView> shown = new java.util.HashMap<>(); // each reminder's state line as last drawn

    /** {@code list}: the two Omer reminders (always there) and the user's own, drawn in two headed groups, the user's first. {@code warning}: why they may not ring on time, or null. */
    public void show(List<ZmanReminder> list, GeoLocation place, int candleMinutes, RingWarning warning) {
        body.removeAllViews();
        if (warning != null) body.addView(ReminderViews.banner(ctx, warning, () -> { if (cb != null) cb.fix(warning); }));
        heading(OWN);
        int before = body.getChildCount();
        for (ZmanReminder r : list) if (!r.omer()) row(r, ZmanReminderText.title(r), place, candleMinutes);
        if (body.getChildCount() == before) body.addView(empty());
        heading(ZmanReminderText.OMER);
        for (ZmanReminder r : list) if (r.omer()) row(r, ZmanReminderText.omerName(r), place, candleMinutes);
    }

    private static final String OWN = "התזכורות שלי";

    private void row(ZmanReminder r, String title, GeoLocation place, int candleMinutes) {
        View row = ReminderViews.row(ctx, r, title, ZmanReminderText.detail(r), place, candleMinutes, shown, Colors.SURFACE_CONTAINER,
                r.omer() ? OmerScreen.wheat(ctx) : null, () -> { if (cb != null) cb.open(r); }, () -> { if (cb != null) cb.toggle(r, !r.on); });
        if (r.omer()) row.setContentDescription(ZmanReminderText.OMER + ", " + row.getContentDescription()); // heard out of its group too
        body.addView(row);
        Widgets.gap(ctx, body, 12);
    }

    private void heading(String s) {
        TextView t = Widgets.text(ctx, Type.TITLE, Colors.PRIMARY, Widgets.bold());
        t.setText(s);
        Ui.heading(t);
        t.setPadding(Ui.dpi(ctx, 4), body.getChildCount() > 0 ? Ui.dpi(ctx, 12) : 0, Ui.dpi(ctx, 4), Ui.dpi(ctx, 8));
        body.addView(t);
    }

    private View empty() {
        TextView t = Widgets.text(ctx, Type.TITLE, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        t.setText("עדיין אין תזכורות משלכם");
        t.setPadding(Ui.dpi(ctx, 4), 0, Ui.dpi(ctx, 4), Ui.dpi(ctx, 12));
        return t;
    }
}
