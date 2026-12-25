package com.galaxyjewishcalendar.revived.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.AnimatorSet;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Typeface;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;

/**
 * "ימים ב, ה בשעה 22:36" with a slot of its own for every day. A day that is chosen opens its slot and its letter rises into it from
 * below; one that is dropped sinks out, and then its slot closes. The words around the letters stay as they are; the comma before a
 * letter is a slot of its own (there is none before the first chosen day), so nothing jumps when the first day changes.
 * <p>
 * The line always follows the days as one target state, so it can be turned round at any moment: one day reads "יום ב"; every day folds
 * all the letters away and the first word rolls to "כל יום"; Sunday to Thursday folds ב ג ד away while a dash opens before ה.
 */
final class DaysLine extends LinearLayout {
    // ms: the slot opens, the letter rises (a little later), the letter sinks, and then the slot closes
    private static final int OPEN = 120, RISE = 130, LATE = 40, SINK = 90, CLOSE = 120;
    // ms: the first word rolls, the slots follow it (or it follows them), and each slot starts a little after the one before
    private static final int ROLL = 170, FOLLOW = 60, STAGGER = 10;
    private static final String ALL = "כל יום", ONE = "יום ", MANY = "ימים ";
    private static final int RANGE_END = 4; // Sunday to Thursday: ה is the day after the dash

    private final Word lead;
    private final Reveal[] commas = new Reveal[7], letters = new Reveal[7];
    private final Reveal dash;
    private final Reveal at; // what follows the days: it opens and closes like a day when it comes or goes

    /** In the text size and colour of the line it stands in. */
    DaysLine(Context c, int sp, int color) {
        super(c);
        setOrientation(HORIZONTAL);
        lead = new Word(c, sp, color);
        addView(lead);
        Reveal dashSlot = null;
        for (int i = 0; i < 7; i++) {
            commas[i] = new Reveal(c, ", ", false, sp, color);
            letters[i] = new Reveal(c, ZmanReminderText.dayLetter(i), true, sp, color);
            addView(commas[i]);
            if (i == RANGE_END) {
                dashSlot = new Reveal(c, "–", false, sp, color);
                addView(dashSlot);
            }
            addView(letters[i]);
        }
        dash = dashSlot;
        at = new Reveal(c, "", false, sp, color);
        addView(at);
    }

    private static TextView word(Context c, String s, int sp, int color) {
        TextView t = Widgets.text(c, sp, color, Typeface.DEFAULT);
        t.setText(s);
        return t;
    }

    /** The first word the line shows (or is rolling to): "ימים ", "יום " or "כל יום". */
    String lead() { return lead.target; }

    /** The days (Sunday = bit 0) between the first word and what follows them ("{@code tail}", with its own space); {@code animate} false puts everything in place at once. */
    void set(int days, String tail, boolean animate) {
        boolean all = days == ZmanReminder.EVERY_DAY, range = days == ZmanReminder.WEEKDAYS;
        boolean wasAll = lead.target.equals(ALL);
        lead.to(all ? ALL : Integer.bitCount(days) == 1 ? ONE : MANY, animate, all && !wasAll ? FOLLOW : 0);
        int base = wasAll && !all ? FOLLOW : 0; // the slots wait for the word to roll back
        boolean earlier = false;
        for (int i = 0; i < 7; i++) {
            boolean on = !all && (range ? i == 0 || i == RANGE_END : (days >> i & 1) != 0);
            commas[i].set(on && earlier && !(range && i == RANGE_END), animate, base + i * STAGGER);
            letters[i].set(on, animate, base + i * STAGGER);
            earlier |= on;
        }
        dash.set(range, animate, base + RANGE_END * STAGGER);
        if (!tail.isEmpty()) at.text.setText(tail); // while it closes it keeps its words
        at.set(!tail.isEmpty(), animate, all && !wasAll ? FOLLOW + ROLL / 2 : 0);
        setContentDescription(ZmanReminderText.dayList(days) + tail);
        for (int i = 0; i < getChildCount(); i++) getChildAt(i).setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
    }

    /**
     * The first word: it shows one word and rolls to another (the old one sinks and fades while the new one rises), and its slot grows or
     * shrinks from the width of the one to the width of the other. A roll that is turned round goes on from the word that is stronger then.
     */
    private static final class Word extends FrameLayout {
        private final TextView shown, coming;
        private String target = "";
        private float p; // 0: only the shown word; 1: only the coming one
        private ValueAnimator roll;

        Word(Context c, int sp, int color) {
            super(c);
            shown = DaysLine.word(c, "", sp, color);
            coming = DaysLine.word(c, "", sp, color);
            addView(shown, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
            addView(coming, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
            put(0);
        }

        @Override protected void onMeasure(int w, int h) {
            shown.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
            coming.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
            float width = shown.getMeasuredWidth() + (coming.getMeasuredWidth() - shown.getMeasuredWidth()) * p;
            setMeasuredDimension(Math.round(width), Math.max(shown.getMeasuredHeight(), coming.getMeasuredHeight()));
        }

        private void put(float to) {
            p = to;
            float drop = 0.6f * Math.max(shown.getMeasuredHeight(), 1);
            shown.setTranslationY(p * drop);
            shown.setAlpha(1 - Math.min(1, p / 0.5f));
            coming.setTranslationY((1 - p) * drop);
            coming.setAlpha(Math.max(0, (p - 0.25f) / 0.75f));
            requestLayout();
        }

        void to(String s, boolean animate, int delay) {
            if (s.equals(target)) return;
            boolean first = target.isEmpty();
            if (roll != null) {
                roll.removeAllListeners();
                roll.cancel();
                roll = null;
                if (p >= 0.5f) shown.setText(coming.getText());
                put(0);
            }
            target = s;
            if (first || !animate || !Motion.enabled(getContext())) { shown.setText(s); put(0); return; }
            coming.setText(s);
            roll = ValueAnimator.ofFloat(0, 1).setDuration(ROLL);
            roll.setStartDelay(delay);
            roll.setInterpolator(Motion.STANDARD);
            roll.addUpdateListener(a -> put((float) a.getAnimatedValue()));
            roll.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator a) {
                    shown.setText(coming.getText());
                    roll = null;
                    put(0);
                }
            });
            roll.start();
        }
    }

    /** A piece of text in a slot as wide as the text times {@code open} (0 to 1), cut off at the slot's edge; the right edge stays still. */
    private static final class Reveal extends FrameLayout {
        private final TextView text;
        private final boolean rises;
        private float open, lift; // how far the slot is open, and how far the letter has risen into it
        private boolean on;
        private AnimatorSet running;

        Reveal(Context c, String s, boolean rises, int sp, int color) {
            super(c);
            this.rises = rises;
            text = DaysLine.word(c, s, sp, color);
            addView(text, new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
            apply(0, 0);
        }

        @Override protected void onMeasure(int w, int h) {
            text.measure(MeasureSpec.UNSPECIFIED, MeasureSpec.UNSPECIFIED);
            setMeasuredDimension(Math.round(text.getMeasuredWidth() * open), text.getMeasuredHeight());
        }

        private void apply(float openTo, float liftTo) {
            open = openTo;
            lift = liftTo;
            if (rises) {
                text.setTranslationY((1 - lift) * text.getHeight());
                text.setAlpha(lift);
            }
            requestLayout();
        }

        void set(boolean now, boolean animate, int delay) {
            if (now == on) return;
            on = now;
            if (running != null) running.cancel();
            float to = now ? 1 : 0;
            if (!animate || !Motion.enabled(getContext())) { apply(to, to); return; }
            ValueAnimator width = ValueAnimator.ofFloat(open, to).setDuration(now ? OPEN : CLOSE);
            width.addUpdateListener(a -> apply((float) a.getAnimatedValue(), lift));
            AnimatorSet set = new AnimatorSet();
            if (!rises) {
                width.setInterpolator(now ? Motion.EMPHASIZED_DECELERATE : Motion.STANDARD);
                width.setStartDelay(now ? 0 : SINK);
                set.play(width);
            } else {
                ValueAnimator rise = ValueAnimator.ofFloat(lift, to).setDuration(now ? RISE : SINK);
                rise.addUpdateListener(a -> apply(open, (float) a.getAnimatedValue()));
                if (now) { // the slot opens, and the letter rises into it a moment later
                    width.setInterpolator(Motion.EMPHASIZED_DECELERATE);
                    rise.setInterpolator(Motion.EMPHASIZED_DECELERATE);
                    rise.setStartDelay(open == 0 ? LATE : 0);
                    set.playTogether(width, rise);
                } else { // the letter sinks out, and then the slot closes
                    width.setInterpolator(Motion.STANDARD);
                    rise.setInterpolator(Motion.EMPHASIZED_ACCELERATE);
                    set.playSequentially(rise, width);
                }
            }
            set.setStartDelay(delay);
            set.addListener(new AnimatorListenerAdapter() {
                @Override public void onAnimationEnd(Animator a) { if (running == set) running = null; }
            });
            running = set;
            set.start();
        }
    }
}
