package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.util.TypedValue;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.calendar.MonthModel;
import com.galaxyjewishcalendar.revived.zmanim.ZmanimRows;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Locale;

/** "Times of day" screen: one day, Or HaChaim only. Key moments have a muted tint and a dot; today has a "now" divider. */
public final class TimesScreen extends LinearLayout {
    private final Context ctx;
    private final LinearLayout list;
    private final ScrollView scroll;
    private final TextView dayLine, gregLine, placeLine;
    private Runnable onBack;

    public TimesScreen(Context c) {
        super(c);
        ctx = c;
        setOrientation(VERTICAL);
        setBackgroundColor(Colors.BG);

        LinearLayout bar = new LinearLayout(c);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setBackgroundColor(Colors.BAR);
        bar.setPadding(Ui.dpi(c, 4), 0, Ui.dpi(c, 12), 0);
        addView(bar, new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)));
        ImageView back = new ImageView(c);
        back.setImageResource(R.drawable.ic_chev_right);
        back.setColorFilter(Colors.WHITE);
        back.setScaleType(ImageView.ScaleType.CENTER);
        back.setContentDescription("חזרה");
        back.setBackground(Ui.ripple(c, 0x00000000, 24));
        back.setClickable(true);
        back.setOnClickListener(v -> { if (onBack != null) onBack.run(); });
        bar.addView(back, new LinearLayout.LayoutParams(Ui.dpi(c, 48), Ui.dpi(c, 48)));
        TextView title = text(20, Colors.WHITE, Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setText("זמני היום");
        title.setPadding(0, 0, Ui.dpi(c, 8), 0); // right = start (the screen is always right to left; setPaddingRelative came out mirrored)
        Ui.heading(title);
        bar.addView(title);

        scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        LinearLayout col = new LinearLayout(c);
        col.setOrientation(VERTICAL);
        col.setPadding(Ui.dpi(c, 12), Ui.dpi(c, 12), Ui.dpi(c, 12), Ui.dpi(c, 24));
        scroll.addView(col, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        LinearLayout head = new LinearLayout(c);
        head.setOrientation(VERTICAL);
        head.setPadding(Ui.dpi(c, 8), 0, Ui.dpi(c, 8), Ui.dpi(c, 12));
        dayLine = text(20, Colors.WHITE, Typeface.DEFAULT_BOLD);
        gregLine = text(15, Colors.GRAY, Typeface.DEFAULT);
        placeLine = text(14, Colors.GRAY, Typeface.DEFAULT);
        head.addView(dayLine);
        head.addView(gregLine);
        head.addView(placeLine);
        col.addView(head);
        list = new LinearLayout(c);
        list.setOrientation(VERTICAL);
        col.addView(list);
    }

    public void setOnBack(Runnable r) { onBack = r; }

    private TextView text(float sp, int color, Typeface face) {
        TextView t = new TextView(ctx);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        t.setTextColor(color);
        t.setTypeface(face);
        return t;
    }

    private static int tint(String kind) {
        switch (kind) {
            case "sun": return 0x21F5B93A;
            case "mid": return 0x2187CEEB;
            case "set": return 0x29D9603B;
            case "night": return 0x21B07CD6;
            case "night2": return 0x1A7846A0;
            case "dark": return 0x61000000;
            default: return 0x00000000;
        }
    }

    private static int dot(String kind) {
        switch (kind) {
            case "sun": return 0xFFF5B93A;
            case "mid": return 0xFF87CEEB;
            case "set": return 0xFFE8794A;
            case "night": return 0xFFB07CD6;
            case "night2": return 0xFF9468BC;
            case "dark": return 0xFF8A93A3;
            default: return 0xFF3D424D;
        }
    }

    /** Only set by debug builds (screenshots, tests): pretend it is this time of day. */
    public LocalTime fakeNow;

    public void show(LocalDate day, GeoLocation where, boolean isToday) {
        dayLine.setText(MonthModel.dayName(day) + " · " + MonthModel.hebrewFull(day));
        gregLine.setText(MonthModel.gregorianFull(day));
        placeLine.setText(String.format(Locale.US, "%s · %.3f°, %.3f° · גובה %d מ׳", where.getLocationName(), where.getLatitude(),
                where.getLongitude(), Math.round(where.getElevation())));

        list.removeAllViews();
        List<ZmanimRows.Row> rows = ZmanimRows.of(day, where);
        LocalTime now = fakeNow != null ? fakeNow : LocalTime.now();
        int nowMin = now.getHour() * 60 + now.getMinute();
        boolean placed = false;
        View nowView = null;
        for (ZmanimRows.Row r : rows) {
            if (isToday && !placed && r.minutes > nowMin) {
                placed = true;
                nowView = nowDivider(String.format(Locale.US, "%02d:%02d", now.getHour(), now.getMinute()));
                list.addView(nowView);
            }
            if (!r.section.isEmpty()) {
                TextView s = text(14, Colors.ACCENT, Typeface.create("sans-serif-medium", Typeface.BOLD));
                s.setText(r.section);
                Ui.heading(s);
                s.setPadding(Ui.dpi(ctx, 8), Ui.dpi(ctx, 14), Ui.dpi(ctx, 8), Ui.dpi(ctx, 4));
                list.addView(s);
            }
            list.addView(row(r, isToday && r.minutes != -1 && r.minutes <= nowMin));
        }
        if (isToday && nowView != null) {
            final View target = nowView;
            scroll.post(() -> scroll.scrollTo(0, Math.max(0, target.getTop() - Ui.dpi(ctx, 160)))); // instant, never smooth
        } else {
            scroll.scrollTo(0, 0);
        }
    }

    private View row(ZmanimRows.Row r, boolean past) {
        LinearLayout row = new LinearLayout(ctx);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(Ui.dpi(ctx, 56));
        row.setPadding(Ui.dpi(ctx, 16), Ui.dpi(ctx, 8), Ui.dpi(ctx, 16), Ui.dpi(ctx, 8));
        row.setBackground(Ui.round(ctx, tint(r.kind), 12));
        row.setAlpha(past ? 0.85f : 1f); // past rows are only slightly dimmer (weak eyesight)
        row.setFocusable(true);
        row.setContentDescription(r.name + (r.sub.isEmpty() ? "" : ", " + r.sub) + ", " + r.time);

        View dotView = new View(ctx);
        dotView.setBackground(Ui.round(ctx, dot(r.kind), 5));
        LinearLayout.LayoutParams dp = new LinearLayout.LayoutParams(Ui.dpi(ctx, 10), Ui.dpi(ctx, 10));
        dp.setMarginEnd(Ui.dpi(ctx, 14));
        row.addView(dotView, dp);

        LinearLayout texts = new LinearLayout(ctx);
        texts.setOrientation(VERTICAL);
        boolean key = r.kind.equals("sun") || r.kind.equals("mid") || r.kind.equals("set");
        TextView name = text(17, Colors.WHITE, Typeface.create("sans-serif-medium", key ? Typeface.BOLD : Typeface.NORMAL));
        name.setText(r.name);
        texts.addView(name);
        if (!r.sub.isEmpty()) {
            TextView sub = text(14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
            sub.setText(r.sub);
            texts.addView(sub);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));

        TextView time = text(20, Colors.WHITE, Typeface.create("sans-serif-medium", key ? Typeface.BOLD : Typeface.NORMAL));
        time.setText(r.time);
        time.setTextDirection(View.TEXT_DIRECTION_LTR);
        time.setFontFeatureSettings("tnum");
        row.addView(time);

        LayoutParams lp = new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dpi(ctx, 3);
        row.setLayoutParams(lp);
        return row;
    }

    private View nowDivider(String hhmm) {
        LinearLayout l = new LinearLayout(ctx);
        l.setGravity(Gravity.CENTER_VERTICAL);
        l.setPadding(Ui.dpi(ctx, 8), Ui.dpi(ctx, 8), Ui.dpi(ctx, 8), Ui.dpi(ctx, 8));
        l.setContentDescription("עכשיו, " + hhmm);
        l.setFocusable(true);
        View line = new View(ctx);
        line.setBackgroundColor(Colors.ACCENT);
        l.addView(line, new LinearLayout.LayoutParams(0, Ui.dpi(ctx, 2), 1));
        TextView t = text(14, Colors.ACCENT, Typeface.create("sans-serif-medium", Typeface.BOLD));
        t.setText("עכשיו " + hhmm);
        t.setPadding(Ui.dpi(ctx, 10), 0, 0, 0);
        t.setTextDirection(View.TEXT_DIRECTION_RTL);
        l.addView(t);
        return l;
    }
}
