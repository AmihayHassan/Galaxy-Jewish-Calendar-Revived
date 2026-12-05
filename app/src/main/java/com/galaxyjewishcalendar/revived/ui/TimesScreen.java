package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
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

/** "Times of day" card: one day, Or HaChaim only. Key moments have a muted tint and a dot; today has a "now" divider that moves with the clock. Lives in a {@link Sheet}. */
public final class TimesScreen {
    private final Context ctx;
    private final Sheet sheet;
    private final LinearLayout list;
    private final TextView dayLine, gregLine, placeLine;
    private final LinearLayout col;

    public TimesScreen(Context c, Sheet sheet) {
        ctx = c;
        this.sheet = sheet;
        col = new LinearLayout(c);
        col.setOrientation(LinearLayout.VERTICAL);
        LinearLayout head = new LinearLayout(c);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(Ui.dpi(c, 8), 0, Ui.dpi(c, 8), Ui.dpi(c, 12));
        dayLine = text(20, Colors.WHITE, Typeface.DEFAULT_BOLD);
        gregLine = text(15, Colors.GRAY, Typeface.DEFAULT);
        placeLine = text(14, Colors.GRAY, Typeface.DEFAULT);
        head.addView(dayLine);
        head.addView(gregLine);
        head.addView(placeLine);
        col.addView(head);
        list = new LinearLayout(c);
        list.setOrientation(LinearLayout.VERTICAL);
        col.addView(list);
    }

    /** The fixed title row: the title at the start (right) and a large close button at the end, where the old back arrow was. */
    private View titleBar() {
        LinearLayout bar = new LinearLayout(ctx);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(Ui.dpi(ctx, 20), 0, Ui.dpi(ctx, 12), Ui.dpi(ctx, 4));
        TextView title = text(20, Colors.WHITE, Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setText("זמני היום");
        Ui.heading(title);
        bar.addView(title, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        ImageView close = new ImageView(ctx);
        close.setImageResource(R.drawable.ic_close);
        close.setColorFilter(Colors.WHITE);
        close.setScaleType(ImageView.ScaleType.CENTER);
        close.setContentDescription("סגירה");
        close.setBackground(Ui.ripple(ctx, 0x00000000, 24));
        close.setClickable(true);
        close.setOnClickListener(v -> sheet.dismiss());
        bar.addView(close, new LinearLayout.LayoutParams(Ui.dpi(ctx, 48), Ui.dpi(ctx, 48)));
        return bar;
    }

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

    private LocalDate shownDay;
    private GeoLocation shownWhere;
    private boolean shownToday, ticking;

    public void show(LocalDate day, GeoLocation where, boolean isToday) {
        shownDay = day;
        shownWhere = where;
        shownToday = isToday;
        LinearLayout body = sheet.body();
        if (col.getParent() != null) ((android.view.ViewGroup) col.getParent()).removeView(col);
        sheet.header().addView(titleBar());
        body.addView(col);
        sheet.claim(this);
        build(true);
        sheet.show();
        if (isToday && !ticking) { ticking = true; sheet.postDelayed(tick, msToNextMinute()); }
    }

    /** The last row, "midnight", belongs to the end of the day but its clock reading is just after 00:00: count it as 24:xx so "now" can sit before it. */
    static int eff(ZmanimRows.Row r) { return r.kind.equals("dark") && r.minutes != -1 && r.minutes < 360 ? r.minutes + 1440 : r.minutes; }

    private static long msToNextMinute() { return 60_000L - (System.currentTimeMillis() % 60_000L) + 50; }

    /** Once a minute while this card is on show: the "now" line moves on and the rows that have passed dim, without moving the scroll position. */
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!sheet.isShowing(TimesScreen.this)) { ticking = false; return; }
            build(false);
            sheet.postDelayed(this, msToNextMinute());
        }
    };

    private void build(boolean scrollToNow) {
        LocalDate day = shownDay;
        GeoLocation where = shownWhere;
        boolean isToday = shownToday;
        dayLine.setText(MonthModel.dayName(day) + " · " + MonthModel.hebrewFull(day));
        gregLine.setText(MonthModel.gregorianFull(day));
        placeLine.setText(String.format(Locale.US, "%s · %.3f°, %.3f° · גובה %d מ׳", where.getLocationName(), where.getLatitude(),
                where.getLongitude(), Math.round(where.getElevation())));

        list.removeAllViews();
        List<ZmanimRows.Row> rows = ZmanimRows.of(day, where);
        LocalTime now = fakeNow != null ? fakeNow : LocalTime.ofInstant(java.time.Instant.ofEpochMilli(System.currentTimeMillis()), java.time.ZoneId.systemDefault());
        int nowMin = now.getHour() * 60 + now.getMinute();
        String hhmm = String.format(Locale.US, "%02d:%02d", now.getHour(), now.getMinute());
        boolean placed = false;
        View nowView = null;
        for (ZmanimRows.Row r : rows) {
            if (isToday && !placed && eff(r) > nowMin) {
                placed = true;
                nowView = nowDivider(hhmm);
                list.addView(nowView);
            }
            if (!r.section.isEmpty()) {
                TextView s = text(14, Colors.ACCENT, Typeface.create("sans-serif-medium", Typeface.BOLD));
                s.setText(r.section);
                Ui.heading(s);
                s.setPadding(Ui.dpi(ctx, 8), Ui.dpi(ctx, 14), Ui.dpi(ctx, 8), Ui.dpi(ctx, 4));
                list.addView(s);
            }
            list.addView(row(r, isToday && r.minutes != -1 && eff(r) <= nowMin));
        }
        if (isToday && !placed) { nowView = nowDivider(hhmm); list.addView(nowView); } // after every row (the last one has no time)
        if (!scrollToNow) return;
        if (isToday && nowView != null) {
            final View target = nowView;
            col.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() { // once the rows have their places
                @Override public void onGlobalLayout() {
                    col.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                    sheet.scrollBodyTo(Math.max(0, list.getTop() + target.getTop() - Ui.dpi(ctx, 160))); // instant, never smooth
                }
            });
        } else {
            sheet.scrollBodyTo(0);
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
        texts.setOrientation(LinearLayout.VERTICAL);
        boolean key = r.kind.equals("sun") || r.kind.equals("mid") || r.kind.equals("set");
        TextView name = text(17, Colors.WHITE, Typeface.create("sans-serif-medium", key ? Typeface.BOLD : Typeface.NORMAL));
        name.setText(r.name);
        texts.addView(name);
        if (!r.sub.isEmpty()) {
            TextView sub = text(14, Colors.DISABLED_TEXT, Typeface.DEFAULT);
            sub.setText(r.sub);
            texts.addView(sub);
        }
        row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView time = text(20, Colors.WHITE, Typeface.create("sans-serif-medium", key ? Typeface.BOLD : Typeface.NORMAL));
        time.setText(r.time);
        time.setTextDirection(View.TEXT_DIRECTION_LTR);
        time.setFontFeatureSettings("tnum");
        row.addView(time);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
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
