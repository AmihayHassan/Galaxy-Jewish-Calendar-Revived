package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.R;

/**
 * The frame of a full-page form (the event and the time-of-day reminder): a title bar with X and a red "מחק" (hidden until there is
 * something to delete), a scrolling padded body, and a fixed footer with the 56 dp save button.
 */
abstract class FormPage extends LinearLayout {
    protected final Context ctx;
    protected final TextView heading, deleteBtn, saveBtn;
    protected final LinearLayout body;
    protected Runnable onLeft;

    FormPage(Context c) {
        super(c);
        ctx = c;
        setOrientation(VERTICAL);
        setBackgroundColor(Colors.SURFACE);
        TopBar bar = new TopBar(c, R.drawable.ic_close, "סגירה", this::requestLeave, true);
        heading = bar.title();
        addView(bar, TopBar.size(c));
        deleteBtn = Widgets.text(c, Type.TITLE, Colors.DANGER, Widgets.bold());
        deleteBtn.setText("מחק");
        deleteBtn.setGravity(Gravity.CENTER);
        deleteBtn.setCompoundDrawablePadding(Ui.dpi(c, 6));
        deleteBtn.setPadding(Ui.dpi(c, 14), 0, Ui.dpi(c, 14), 0);
        deleteBtn.setBackground(Ui.ripple(c, 0x00000000, 24));
        deleteBtn.setClickable(true);
        deleteBtn.setOnClickListener(v -> delete());
        bar.addView(deleteBtn, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, Ui.dpi(c, 48)));

        ScrollView scroll = new ScrollView(c);
        scroll.setVerticalScrollBarEnabled(false);
        addView(scroll, new LayoutParams(LayoutParams.MATCH_PARENT, 0, 1));
        body = Widgets.column(c);
        body.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 16), Ui.dpi(c, 16), Ui.dpi(c, 8));
        scroll.addView(body, new ScrollView.LayoutParams(ScrollView.LayoutParams.MATCH_PARENT, ScrollView.LayoutParams.WRAP_CONTENT));

        LinearLayout foot = Widgets.column(c);
        foot.setBackgroundColor(Colors.SURFACE);
        foot.setPadding(Ui.dpi(c, 16), Ui.dpi(c, 12), Ui.dpi(c, 16), Ui.dpi(c, 20));
        saveBtn = Widgets.primary(c, "שמירה", 56);
        saveBtn.setTextSize(Type.TITLE);
        saveBtn.setOnClickListener(v -> save());
        foot.addView(saveBtn, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Ui.dpi(c, 56)));
        addView(foot, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT));
    }

    /** A line of text changes (it settles in, unless it is the first look). */
    static void set(TextView t, String s, boolean animate) { if (animate) Motion.swap(t, s); else t.setText(s); }

    /** A part of the form appears or goes (the rows below glide); the first look is drawn as it is. */
    static void show(android.view.View v, boolean on, boolean animate) {
        if (animate) Motion.reveal(v, on); else v.setVisibility(on ? VISIBLE : GONE);
    }

    /** The red "מחק" in the title bar was tapped. */
    abstract void delete();

    /** The save button was tapped. */
    abstract void save();

    /** The X or back: the host asks about discarding when something changed, then calls {@link #leaveNow}. */
    public abstract void requestLeave();

    /** Called by the host after the user confirmed leaving (or when nothing changed). */
    public void leaveNow() { if (onLeft != null) onLeft.run(); }

    public void setOnLeft(Runnable r) { onLeft = r; }
}
