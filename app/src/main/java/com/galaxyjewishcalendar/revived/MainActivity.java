package com.galaxyjewishcalendar.revived;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
import android.widget.Toast;
import com.galaxyjewishcalendar.revived.ui.Colors;
import com.galaxyjewishcalendar.revived.ui.HomeScreen;
import com.galaxyjewishcalendar.revived.ui.Motion;
import com.galaxyjewishcalendar.revived.ui.TimesScreen;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

/** Single activity: the month screen now, sheets and other screens are added in the next phases. */
public class MainActivity extends Activity implements HomeScreen.Host {
    private HomeScreen home;
    private TimesScreen times;
    private FrameLayout root;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        getWindow().getDecorView().setBackgroundColor(Colors.BG);

        root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); // Hebrew app: always right to left
        home = new HomeScreen(this, new Prefs(this));
        home.setHost(this);
        root.addView(home, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        times = new TimesScreen(this);
        times.setVisibility(View.GONE);
        times.setOnBack(this::closeTimes);
        root.addView(times, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        // edge to edge: keep content clear of the system bars
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(root);
    }

    @Override protected void onResume() {
        super.onResume();
        home.refreshToday();
    }

    private void soon(String what) { Toast.makeText(this, what + " - בשלב הבא", Toast.LENGTH_SHORT).show(); }

    @Override public void openTimes() {
        times.show(home.selectedDate(), home.place(), home.isSelectedToday());
        times.setVisibility(View.VISIBLE);
        times.animate().cancel();
        if (!Motion.enabled(this)) { times.setTranslationX(0); times.setAlpha(1); return; }
        times.setTranslationX(root.getWidth() * Motion.SHIFT_SCREEN); // RTL: forward moves in from the right edge
        times.setAlpha(0f);
        times.animate().translationX(0).alpha(1f).setDuration(Motion.SCREEN).setInterpolator(new DecelerateInterpolator()).start();
    }

    private void closeTimes() {
        times.animate().cancel();
        if (!Motion.enabled(this)) { times.setVisibility(View.GONE); return; }
        times.animate().translationX(root.getWidth() * Motion.SHIFT_SCREEN).alpha(0f).setDuration(Motion.SCREEN_BACK)
                .setInterpolator(new AccelerateInterpolator()).withEndAction(() -> times.setVisibility(View.GONE)).start();
    }

    @Override public void onBackPressed() {
        if (times.getVisibility() == View.VISIBLE) closeTimes();
        else super.onBackPressed();
    }
    @Override public void openEvents() { soon("אירועים"); }
    @Override public void openMenu() { soon("תפריט"); }
    @Override public void openNew() { soon("אירוע חדש"); }
    @Override public void openPicker() { soon("מעבר לתאריך"); }
}
