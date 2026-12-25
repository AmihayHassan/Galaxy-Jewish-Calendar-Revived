package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityNodeInfo.AccessibilityAction;
import android.widget.ImageView;
import android.widget.LinearLayout;
import com.galaxyjewishcalendar.revived.R;
import com.galaxyjewishcalendar.revived.calendar.Omer;

/** The Omer on the home card, in the corner under the "+": an ear of wheat (always the same) and the day's number in digits. Plain, no fill, so it is not mistaken for a button or a notification count; a tap opens the times at the Omer card. It comes out from under the "+" and goes back there, and each digit rolls on its own. */
final class OmerBadge extends LinearLayout {
    private final LinearLayout inner; // what moves; the badge itself stays put and clips it at its top edge, the foot of the "+"
    private final SlideLabel tens, ones;
    private int last; // the day the digits read, 0 = none yet
    private boolean out; // whether the badge is, or is coming, out

    OmerBadge(Context c, Runnable onTap) {
        super(c);
        setGravity(Gravity.CENTER);
        setVisibility(INVISIBLE);
        setMinimumHeight(Ui.dpi(c, 48)); // a full touch target
        setClickable(true);
        int trim = Ui.dpi(c, 3); // the press highlight stops short of the "+", as far as one time card is from the next
        setBackground(new android.graphics.drawable.InsetDrawable(Ui.ripple(c, 0x00000000, 16), 0, trim, 0, trim));
        setPadding(0, 0, 0, 0); // an inset background brings padding with it
        setOnClickListener(v -> onTap.run());
        setAccessibilityDelegate(new AccessibilityDelegate() { // a button that says what it does
            @Override public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
                super.onInitializeAccessibilityNodeInfo(host, info);
                info.setClassName("android.widget.Button");
                info.addAction(new AccessibilityAction(AccessibilityNodeInfo.ACTION_CLICK, "פתיחת ספירת העומר"));
            }
        });
        inner = new LinearLayout(c);
        inner.setGravity(Gravity.CENTER_VERTICAL);
        inner.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS); // the badge speaks the day as one
        addView(inner);
        ImageView wheat = new ImageView(c);
        wheat.setImageResource(R.drawable.ic_wheat);
        wheat.setColorFilter(Colors.OMER);
        int size = c.getResources().getConfiguration().fontScale >= 1.5f ? 18 : 20; // the number must still fit beside it in 56 dp
        inner.addView(wheat, new LayoutParams(Ui.dpi(c, size), Ui.dpi(c, size)));
        LinearLayout number = new LinearLayout(c);
        number.setLayoutDirection(LAYOUT_DIRECTION_LTR); // digits read left to right
        number.setPadding(0, 0, Ui.dpi(c, 4), 0); // right-to-left: the wheat is at the start, the number after it
        number.addView(tens = digit(c));
        number.addView(ones = digit(c));
        inner.addView(number);
    }

    private static SlideLabel digit(Context c) {
        return new SlideLabel(c, Type.BODY, Colors.ON_SURFACE_VARIANT).face(Typeface.create("sans-serif-medium", Typeface.NORMAL)).vertical().wrapping().quick().uncut();
    }

    /**
     * The date's own number, 1 to 49; anything else puts the badge away (its place stays, so nothing else moves). With {@code animate}
     * the badge slides out of or back under the "+", and a digit that changed rolls up (a later day) or down.
     */
    void set(int day, boolean animate) {
        day = Math.max(day, 0);
        if (day > 0) {
            int dir = animate && getVisibility() == VISIBLE ? Integer.signum(day - last) : 0; // still on screen on its way out counts too
            tens.set(day > 9 ? String.valueOf(day / 10) : "", dir);
            ones.set(String.valueOf(day % 10), dir);
            setContentDescription("ספירת העומר, " + Omer.spoken(day));
        }
        if ((day > 0) != out) slide(day > 0, animate && Motion.enabled(getContext()));
        out = day > 0;
        if (out) last = day;
    }

    private void slide(boolean in, boolean animate) {
        inner.animate().cancel(); // a reversal goes on from where it is; a cancelled move does not run its end action
        float away = -(getHeight() > 0 ? getHeight() : Ui.dp(getContext(), 48));
        if (!animate) {
            inner.setTranslationY(0);
            inner.setAlpha(1f);
            setVisibility(in ? VISIBLE : INVISIBLE);
            return;
        }
        if (in && getVisibility() != VISIBLE) {
            inner.setTranslationY(away);
            inner.setAlpha(0f);
        }
        setVisibility(VISIBLE);
        inner.animate().translationY(in ? 0 : away).alpha(in ? 1f : 0f).setDuration(in ? Motion.ROW_IN : Motion.ROW_OUT)
                .setInterpolator(in ? Motion.EMPHASIZED_DECELERATE : Motion.EMPHASIZED_ACCELERATE)
                .withEndAction(in ? null : () -> setVisibility(INVISIBLE)).start();
    }
}
