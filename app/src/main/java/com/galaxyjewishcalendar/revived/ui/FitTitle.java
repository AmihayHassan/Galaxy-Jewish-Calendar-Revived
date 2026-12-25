package com.galaxyjewishcalendar.revived.ui;

import android.content.Context;
import android.widget.TextView;

/** A one-line title with a short stand-in: shows the long text while it fits the width it is given, else the short one (a big font must not wrap or cut it). */
final class FitTitle extends TextView {
    private String preferred = "", fallback = "";

    FitTitle(Context c) {
        super(c);
        setMaxLines(1);
    }

    void set(String preferred, String fallback) {
        this.preferred = preferred;
        this.fallback = fallback;
        setText(preferred);
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int room = MeasureSpec.getSize(widthSpec) - getPaddingLeft() - getPaddingRight();
        String t = MeasureSpec.getMode(widthSpec) == MeasureSpec.UNSPECIFIED || getPaint().measureText(preferred) <= room ? preferred : fallback;
        if (!t.contentEquals(getText())) setText(t);
        super.onMeasure(widthSpec, heightSpec);
    }
}
