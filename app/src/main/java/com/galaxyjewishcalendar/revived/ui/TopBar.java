package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * The one title bar of the app: a round 48 dp button (close or back) at the start (right), then the title (20 sp bold), then optional
 * extras at the end. Pages use the filled bar, cards the same bar without its fill. 56 dp high everywhere.
 */
final class TopBar extends LinearLayout {
    private final TextView title;

    TopBar(Context c, int iconRes, String iconDescription, Runnable onIcon, boolean filled) {
        super(c);
        setGravity(Gravity.CENTER_VERTICAL);
        if (filled) setBackgroundColor(Colors.BAR);
        setPadding(Ui.dpi(c, 4), 0, Ui.dpi(c, 12), 0);
        ImageView icon = new ImageView(c);
        icon.setImageResource(iconRes);
        icon.setColorFilter(Colors.WHITE);
        icon.setScaleType(ImageView.ScaleType.CENTER);
        icon.setContentDescription(iconDescription);
        icon.setBackground(Ui.ripple(c, 0x00000000, 24));
        icon.setClickable(true);
        icon.setOnClickListener(v -> onIcon.run());
        addView(icon, new LayoutParams(Ui.dpi(c, 48), Ui.dpi(c, 48)));
        title = Widgets.text(c, 20, Colors.WHITE, Widgets.bold());
        title.setPadding(0, 0, Ui.dpi(c, 8), 0); // right = start (the screen is always right to left; setPaddingRelative came out mirrored)
        Ui.heading(title);
        addView(title, new LayoutParams(0, LayoutParams.WRAP_CONTENT, 1));
    }

    TextView title() { return title; }

    void setTitle(CharSequence s) { title.setText(s); }

    /** The size every bar asks for. */
    static LayoutParams size(Context c) { return new LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)); }
}
