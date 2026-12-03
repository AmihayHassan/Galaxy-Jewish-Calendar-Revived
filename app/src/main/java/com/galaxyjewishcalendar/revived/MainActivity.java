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
import com.galaxyjewishcalendar.revived.ui.DatePickerSheet;
import com.galaxyjewishcalendar.revived.ui.SettingsScreen;
import com.galaxyjewishcalendar.revived.ui.Sheet;
import java.time.LocalDate;
import com.galaxyjewishcalendar.revived.ui.TimesScreen;
import android.app.AlertDialog;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

/** Single activity: the month screen now, sheets and other screens are added in the next phases. */
public class MainActivity extends Activity implements HomeScreen.Host {
    private HomeScreen home;
    private TimesScreen times;
    private SettingsScreen settings;
    private Prefs prefs;
    private Sheet sheet;
    private DatePickerSheet picker;
    private FrameLayout root;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        getWindow().getDecorView().setBackgroundColor(Colors.BG);

        root = new FrameLayout(this);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); // Hebrew app: always right to left
        prefs = new Prefs(this);
        home = new HomeScreen(this, prefs);
        home.setHost(this);
        root.addView(home, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        times = new TimesScreen(this);
        times.setVisibility(View.GONE);
        times.setOnBack(this::closeTimes);
        root.addView(times, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        settings = new SettingsScreen(this, prefs);
        settings.setVisibility(View.GONE);
        settings.setOnBack(this::closeSettings);
        settings.setOnChange(() -> home.render(0));
        root.addView(settings, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        sheet = new Sheet(this);
        picker = new DatePickerSheet(this, sheet);
        root.addView(sheet, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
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
        if (sheet.isShowing()) sheet.dismiss();
        else if (settings.getVisibility() == View.VISIBLE) closeSettings();
        else if (times.getVisibility() == View.VISIBLE) closeTimes();
        else super.onBackPressed();
    }
    @Override public void openEvents() { soon("אירועים"); }
    @Override public void openMenu() {
        // temporary plain menu; the designed popover comes with the sheets
        new AlertDialog.Builder(this).setItems(new CharSequence[] {"מעבר לתאריך", "הגדרות"}, (d, which) -> {
            if (which == 0) openPicker(); else openSettings();
        }).show();
    }

    private void openSettings() {
        settings.show(home.tier(), home.mode());
        slideIn(settings);
    }

    private void closeSettings() { slideOut(settings); }

    private void slideIn(View v) {
        v.setVisibility(View.VISIBLE);
        v.animate().cancel();
        if (!Motion.enabled(this)) { v.setTranslationX(0); v.setAlpha(1); return; }
        v.setTranslationX(root.getWidth() * Motion.SHIFT_SCREEN); // RTL: forward moves in from the right edge
        v.setAlpha(0f);
        v.animate().translationX(0).alpha(1f).setDuration(Motion.SCREEN).setInterpolator(new DecelerateInterpolator()).start();
    }

    private void slideOut(View v) {
        v.animate().cancel();
        if (!Motion.enabled(this)) { v.setVisibility(View.GONE); return; }
        v.animate().translationX(root.getWidth() * Motion.SHIFT_SCREEN).alpha(0f).setDuration(Motion.SCREEN_BACK)
                .setInterpolator(new AccelerateInterpolator()).withEndAction(() -> v.setVisibility(View.GONE)).start();
    }
    @Override public void openNew() { soon("אירוע חדש"); }
    @Override public void openPicker() { picker.show(home.mode(), home.selectedDate(), LocalDate.now(), home::goTo); }
}
