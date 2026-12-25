package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction;
import android.widget.ImageView;
import android.widget.LinearLayout;
import com.galaxyjewishcalendar.revived.R;
import java.util.function.Function;

/**
 * A row that opens and closes details under it (the place card on the times card, the groups of daily-learning cycles): tapping the row
 * grows the details and fades them in while the chevron turns 180°. TalkBack gets a button with expand and collapse actions.
 * Collapsed to start with; the caller keeps the object while the app runs to keep the choice.
 */
public final class Collapsible {
    private final Context ctx;
    private final View row, details;
    private final ImageView chevron;
    private final Function<Boolean, String> description;
    private boolean expanded;

    /** The chevron for the end of the row. */
    public static ImageView chevron(Context c) {
        ImageView v = new ImageView(c);
        v.setImageResource(R.drawable.ic_chev_down);
        v.setColorFilter(Colors.ON_SURFACE_VARIANT);
        v.setScaleType(ImageView.ScaleType.FIT_CENTER); // the 24 dp symbol drawn at 32 dp, like the other chevrons
        v.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        v.setLayoutParams(new LinearLayout.LayoutParams(Ui.dpi(c, 32), Ui.dpi(c, 32)));
        return v;
    }

    /** {@code description} gives the row's TalkBack text for "open" (true) or "closed" (false); it ends with "מורחב" or "מכווץ". */
    public Collapsible(Context c, View row, ImageView chevron, View details, Function<Boolean, String> description) {
        ctx = c;
        this.row = row;
        this.chevron = chevron;
        this.details = details;
        this.description = description;
        details.setVisibility(View.GONE); // GONE, so TalkBack never lands on a hidden control
        row.setClickable(true);
        row.setFocusable(true);
        row.setOnClickListener(v -> set(!expanded, true));
        row.setAccessibilityDelegate(new View.AccessibilityDelegate() {
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
                info.addAction(expanded ? AccessibilityAction.ACTION_COLLAPSE : AccessibilityAction.ACTION_EXPAND);
            }

            @Override public boolean performAccessibilityAction(View host, int action, Bundle args) {
                if (action == AccessibilityNodeInfo.ACTION_EXPAND && !expanded) { set(true, true); return true; }
                if (action == AccessibilityNodeInfo.ACTION_COLLAPSE && expanded) { set(false, true); return true; }
                return super.performAccessibilityAction(host, action, args);
            }
        });
        describe();
    }

    public boolean isExpanded() { return expanded; }

    public void set(boolean open, boolean animate) {
        expanded = open;
        if (animate) {
            Motion.reveal(details, open);
            chevron.animate().cancel();
            chevron.animate().rotation(open ? 180f : 0f).setDuration(Motion.duration(ctx, Motion.CONTROL)).setInterpolator(Motion.STANDARD).start();
        } else {
            details.setVisibility(open ? View.VISIBLE : View.GONE);
            chevron.setRotation(open ? 180f : 0f);
        }
        describe();
        row.sendAccessibilityEvent(AccessibilityEvent.TYPE_VIEW_CLICKED);
    }

    /** Read the row's text again (something it says changed). */
    public void describe() { row.setContentDescription(description.apply(expanded)); }
}
