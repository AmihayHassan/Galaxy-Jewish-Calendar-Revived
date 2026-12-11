package com.galaxyjewishcalendar.revived;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.widget.FrameLayout;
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
    private com.galaxyjewishcalendar.revived.ui.LearningSheet learning;
    private com.galaxyjewishcalendar.revived.ui.Sheet timesSheet;
    private SettingsScreen settings;
    private Prefs prefs;
    private EventsController events;
    private ZmanRemindersController zmanReminders;
    private UpdateController updates;
    private com.galaxyjewishcalendar.revived.place.PlaceProvider place;
    private FrameLayout root;
    private static final String STATE_DAY = "day";

    /** A screen 600 dp wide or more (the usual tablet limit) may rotate; narrower ones stay portrait. */
    public static boolean mayRotate(int smallestWidthDp) { return smallestWidthDp >= 600; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        // phones stay portrait (the manifest says so, and the month grid has no room sideways); a tablet or an unfolded foldable may rotate
        if (mayRotate(getResources().getConfiguration().smallestScreenWidthDp)) setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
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
        timesSheet = new com.galaxyjewishcalendar.revived.ui.Sheet(this);
        times = new TimesScreen(this, timesSheet);
        if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0 && getIntent().hasExtra("fakeNowMin")) {
            int m = getIntent().getIntExtra("fakeNowMin", 0);
            times.fakeNow = java.time.LocalTime.of(m / 60 % 24, m % 60);
        }
        root.addView(timesSheet, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        // the daily-learning card shares the times card's sheet (one card at a time); its tables are read once, in the background
        com.galaxyjewishcalendar.revived.calendar.DailyLearning tables = new com.galaxyjewishcalendar.revived.calendar.DailyLearning(name -> getAssets().open("learning/" + name));
        learning = new com.galaxyjewishcalendar.revived.ui.LearningSheet(this, timesSheet, tables, prefs);
        learning.setOnChoose(this::openSettings);
        Thread warm = new Thread(() -> tables.of(Today.date(), java.util.EnumSet.allOf(com.galaxyjewishcalendar.revived.calendar.DailyLearning.Cycle.class)), "learning");
        warm.setDaemon(true);
        warm.setPriority(Thread.MIN_PRIORITY);
        warm.start();
        settings = new SettingsScreen(this, prefs);
        settings.setVisibility(View.GONE);
        settings.setOnBack(this::closeSettings);
        settings.setOnChange(() -> { home.render(0); com.galaxyjewishcalendar.revived.events.Reminders.scheduleAllZman(this); }); // candle minutes move those reminders
        root.addView(settings, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        place = new com.galaxyjewishcalendar.revived.place.PlaceProvider(this, prefs);
        home.setPlace(place.current());
        if (savedInstanceState != null && savedInstanceState.containsKey(STATE_DAY)) home.goTo(LocalDate.ofEpochDay(savedInstanceState.getLong(STATE_DAY))); // a font or dark-mode change recreates the screen: stay on the day
        if (!place.hasPermission() && !prefs.askedLocation()) { prefs.setAskedLocation(); place.requestPermission(this); }
        events = new EventsController(this, root, home);
        zmanReminders = new ZmanRemindersController(this, root, place::current, home::mode, prefs);
        settings.setReminders(zmanReminders::openList, zmanReminders::summary);
        updates = new UpdateController(this, root, prefs);
        settings.setUpdates(updates::checkNow, updates::status);
        updates.setOnStatus(settings::rebuild);
        times.setOnReminders(zmanReminders::openList);
        times.setOnNewReminder(zmanReminders::openNew);
        zmanReminders.setOnListClosed(settings::rebuild);
        com.galaxyjewishcalendar.revived.events.Reminders.ensureChannel(this);
        // the damaged-entry check comes first: setting the alarms rewrites the list and would hide the loss
        boolean damaged = new com.galaxyjewishcalendar.revived.events.ZmanReminderStore(this).dropUnreadable() > 0;
        boolean armed = com.galaxyjewishcalendar.revived.events.Reminders.scheduleAll(this);
        if (damaged) events.showMessage("תזכורת לזמני היום נפגמה ולא נטענה");
        else if (!armed) events.showMessage("חלק מהתזכורות לא נקבעו (יותר מדי תזכורות)");
        // edge to edge: keep content clear of the system bars
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom());
            return insets;
        });
        setContentView(root);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (!home.isSelectedToday()) out.putLong(STATE_DAY, home.selectedDate().toEpochDay()); // on today: the next start opens on today, even if that is a later day
    }

    @Override protected void onResume() {
        super.onResume();
        home.refreshToday();
        place.refresh(this::placeFound);
        updates.checkOnOpen();
        zmanReminders.refresh(); // back from the system settings: the warning on the reminders list may have gone
    }

    /** A new place moves the time-of-day reminders too. */
    private void placeFound(com.kosherjava.zmanim.util.GeoLocation g) {
        home.setPlace(g);
        com.galaxyjewishcalendar.revived.events.Reminders.scheduleAllZman(this);
    }

    @Override protected void onActivityResult(int request, int result, android.content.Intent data) {
        if (!events.onActivityResult(request, result, data)) super.onActivityResult(request, result, data);
    }

    @Override public void onRequestPermissionsResult(int code, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(code, permissions, results);
        if (java.util.Arrays.asList(permissions).contains(android.Manifest.permission.POST_NOTIFICATIONS)) prefs.setAskedNotifications();
        zmanReminders.refresh();
        if (code == com.galaxyjewishcalendar.revived.place.PlaceProvider.REQUEST_CODE) place.refresh(this::placeFound);
    }

    @Override public void openTimes() { times.show(home.selectedDate(), home.place(), home.isSelectedToday()); }

    @Override public void onBackPressed() {
        if (events.onBack() || zmanReminders.onBack()) return;
        if (settings.getVisibility() == View.VISIBLE) closeSettings();
        else if (timesSheet.isShowing()) timesSheet.dismiss();
        else super.onBackPressed();
    }
    @Override public java.util.List<com.galaxyjewishcalendar.revived.events.Event> allEvents() { return events == null ? java.util.Collections.emptyList() : events.allEvents(); }
    @Override public java.util.List<com.galaxyjewishcalendar.revived.events.Event> eventsOn(LocalDate d) { return events == null ? java.util.Collections.emptyList() : events.eventsOn(d); }
    @Override public void openEvents() { events.openDay(home.selectedDate()); }
    @Override public void openMenu() {
        events.openMenu(this::openLearning, this::openPicker, this::openSettings);
    }

    private void openLearning() { learning.show(home.selectedDate()); }

    private void openSettings() {
        settings.show(home.tier(), home.mode(), place.current(), home.selectedDate());
        slideIn(settings);
    }

    private void closeSettings() { slideOut(settings); }

    private void slideIn(View v) { Motion.slideIn(this, v, root.getWidth()); }

    private void slideOut(View v) { Motion.slideOut(this, v, root.getWidth()); }

    @Override public void openNew() { events.openNew(home.selectedDate()); }
    @Override public void openPicker() { events.openPicker(home.mode(), home.selectedDate(), Today.date(), home::goTo); }
}
