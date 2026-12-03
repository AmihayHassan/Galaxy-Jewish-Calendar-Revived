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
import com.galaxyjewishcalendar.revived.ui.SettingsScreen;
import java.time.LocalDate;
import com.galaxyjewishcalendar.revived.ui.TimesScreen;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;

/** Single activity: the month screen now, sheets and other screens are added in the next phases. */
public class MainActivity extends Activity implements HomeScreen.Host {
    private HomeScreen home;
    private TimesScreen times;
    private SettingsScreen settings;
    private Prefs prefs;
    private EventsController events;
    private com.galaxyjewishcalendar.revived.place.PlaceProvider place;
    private FrameLayout root;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        getWindow().getDecorView().setBackgroundColor(Colors.BG);

        root = new FrameLayout(this) {
            /** Screen readers should see only the top layer (and the snack), not the screens under it. */
            @Override public void addChildrenForAccessibility(java.util.ArrayList<View> out) {
                boolean top = false;
                for (int i = getChildCount() - 1; i >= 0; i--) {
                    View c = getChildAt(i);
                    if (c.getVisibility() != VISIBLE) continue;
                    if (c instanceof com.galaxyjewishcalendar.revived.ui.Snack) out.add(0, c);
                    else if (!top) { out.add(0, c); top = true; }
                }
            }
        };
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL); // Hebrew app: always right to left
        prefs = new Prefs(this);
        home = new HomeScreen(this, prefs);
        home.setHost(this);
        root.addView(home, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        times = new TimesScreen(this);
        times.setVisibility(View.GONE);
        if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0 && getIntent().hasExtra("fakeNowMin")) {
            int m = getIntent().getIntExtra("fakeNowMin", 0);
            times.fakeNow = java.time.LocalTime.of(m / 60 % 24, m % 60);
        }
        times.setOnBack(this::closeTimes);
        root.addView(times, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        settings = new SettingsScreen(this, prefs);
        settings.setVisibility(View.GONE);
        settings.setOnBack(this::closeSettings);
        settings.setOnChange(() -> home.render(0));
        root.addView(settings, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        place = new com.galaxyjewishcalendar.revived.place.PlaceProvider(this, prefs);
        home.setPlace(place.current());
        if (!place.hasPermission() && !prefs.askedLocation()) { prefs.setAskedLocation(); place.requestPermission(this); }
        events = new EventsController(this, root, home);
        com.galaxyjewishcalendar.revived.events.Reminders.ensureChannel(this);
        com.galaxyjewishcalendar.revived.events.Reminders.scheduleAll(this);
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
        place.refresh(home::setPlace);
    }

    @Override protected void onActivityResult(int request, int result, android.content.Intent data) {
        if (!events.onActivityResult(request, result, data)) super.onActivityResult(request, result, data);
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (code == com.galaxyjewishcalendar.revived.place.PlaceProvider.REQUEST_CODE) place.refresh(home::setPlace);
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
        if (events.onBack()) return;
        if (settings.getVisibility() == View.VISIBLE) closeSettings();
        else if (times.getVisibility() == View.VISIBLE) closeTimes();
        else super.onBackPressed();
    }
    @Override public java.util.List<com.galaxyjewishcalendar.revived.events.Event> allEvents() { return events == null ? java.util.Collections.emptyList() : events.allEvents(); }
    @Override public java.util.List<com.galaxyjewishcalendar.revived.events.Event> eventsOn(LocalDate d) { return events == null ? java.util.Collections.emptyList() : events.eventsOn(d); }
    @Override public void openEvents() { events.openDay(home.selectedDate()); }
    @Override public void openMenu() {
        events.openMenu(this::openPicker, this::openSettings);
    }

    private void openSettings() {
        settings.show(home.tier(), home.mode(), place.current(), home.selectedDate());
        slideIn(settings);
    }

    private void closeSettings() { slideOut(settings); }

    private void slideIn(View v) { Motion.slideIn(this, v, root.getWidth()); }

    private void slideOut(View v) { Motion.slideOut(this, v, root.getWidth()); }

    @Override public void openNew() { events.openNew(home.selectedDate()); }
    @Override public void openPicker() { events.openPicker(home.mode(), home.selectedDate(), LocalDate.now(), home::goTo); }
}
