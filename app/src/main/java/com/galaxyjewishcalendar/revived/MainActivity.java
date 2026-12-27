package com.galaxyjewishcalendar.revived;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.widget.FrameLayout;
import com.galaxyjewishcalendar.revived.ui.Colors;
import com.galaxyjewishcalendar.revived.ui.FocusRing;
import com.galaxyjewishcalendar.revived.ui.HomeScreen;
import com.galaxyjewishcalendar.revived.ui.Motion;
import com.galaxyjewishcalendar.revived.ui.SettingsScreen;
import java.time.LocalDate;
import com.galaxyjewishcalendar.revived.ui.TimesScreen;

/** Single activity: the month screen now, sheets and other screens are added in the next phases. */
public class MainActivity extends Activity implements HomeScreen.Host {
    private HomeScreen home;
    private TimesScreen times;
    private com.galaxyjewishcalendar.revived.ui.OmerScreen omer;
    private com.galaxyjewishcalendar.revived.ui.LearningSheet learning;
    private com.galaxyjewishcalendar.revived.ui.Sheet timesSheet;
    private SettingsScreen settings;
    private com.galaxyjewishcalendar.revived.ui.LearningCyclesScreen cycles;
    private com.galaxyjewishcalendar.revived.ui.AgendaScreen agenda;
    private int returnAt = -1; // home.moves() when a day was opened from the search page: Back returns there until another day is chosen
    private com.galaxyjewishcalendar.revived.ui.Sheet pageSheet; // above the pages: the "leave without saving?" question and the theme choice
    private boolean cyclesFromCard; // opened with the gear of the learning card: back goes to the card, not to the settings
    private Prefs prefs;
    private EventsController events;
    private ZmanRemindersController zmanReminders;
    private UpdateController updates;
    private com.galaxyjewishcalendar.revived.place.PlaceProvider place;
    private FrameLayout root;
    /** The intent action of a tap on an Omer reminder: open on the Omer card. */
    public static final String ACTION_OMER = "com.galaxyjewishcalendar.revived.OPEN_OMER";
    private static final String STATE_DAY = "day", STATE_SETTINGS = "settings_page", STATE_SCROLL = "settings_scroll";
    private static android.graphics.Bitmap lookGhost; // how the screen looked before a new look was chosen: it fades out over the rebuilt screen
    private boolean night, lookStale; // the phone's dark mode as the screen was built; a new one is still to be drawn

    /** A screen 600 dp wide or more (the usual tablet limit) may rotate; narrower ones stay portrait. */
    public static boolean mayRotate(int smallestWidthDp) { return smallestWidthDp >= 600; }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        prefs = new Prefs(this);
        night = isNight(getResources().getConfiguration());
        Colors.apply(prefs.theme(), prefs.palette(), prefs.highContrast(), night); // before any view: every colour is read when its view is built
        setTheme(Colors.isLight() ? android.R.style.Theme_Material_Light_NoActionBar : android.R.style.Theme_Material_NoActionBar);
        super.onCreate(savedInstanceState);
        // phones stay portrait (the manifest says so, and the month grid has no room sideways); a tablet or an unfolded foldable may rotate
        if (mayRotate(getResources().getConfiguration().smallestScreenWidthDp)) setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        getWindow().setStatusBarColor(Color.TRANSPARENT);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        getWindow().getDecorView().setBackgroundColor(Colors.SURFACE);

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
        if ((getApplicationInfo().flags & android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0 && getIntent().hasExtra("fakeDate")) { // debug builds only (screenshots): open the app as if today were this date, "2027-06-05"
            String s = getIntent().getStringExtra("fakeDate"); // or with a time: "2027-06-05T20:30"
            java.time.LocalDateTime d = java.time.LocalDateTime.parse(s.contains("T") ? s : s + "T12:00");
            Today.use(java.time.Clock.fixed(d.atZone(java.time.ZoneId.of("Asia/Jerusalem")).toInstant(), java.time.ZoneId.of("Asia/Jerusalem")));
        }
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
        // the Omer and daily-learning cards share the times card's sheet (one card at a time)
        omer = new com.galaxyjewishcalendar.revived.ui.OmerScreen(this, timesSheet);
        learning = new com.galaxyjewishcalendar.revived.ui.LearningSheet(this, timesSheet, prefs);
        learning.setOnChoose(() -> openCycles(true));
        settings = new SettingsScreen(this, prefs, settingsHost());
        settings.setVisibility(View.GONE);
        root.addView(settings, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        cycles = new com.galaxyjewishcalendar.revived.ui.LearningCyclesScreen(this, prefs);
        cycles.setVisibility(View.GONE);
        cycles.setOnClose(this::closeCycles);
        root.addView(cycles, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        agenda = new com.galaxyjewishcalendar.revived.ui.AgendaScreen(this);
        agenda.setVisibility(View.GONE);
        agenda.setOnBack(this::closeAgenda);
        agenda.setOnDay((d, withEvents) -> { closeAgenda(); home.goTo(d); returnAt = home.moves(); if (withEvents) events.openDay(d); });
        root.addView(agenda, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        pageSheet = new com.galaxyjewishcalendar.revived.ui.Sheet(this);
        root.addView(pageSheet, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        cycles.setOnDiscard(leave -> new com.galaxyjewishcalendar.revived.ui.ChoiceSheets(this, pageSheet)
                .confirm("לצאת בלי לשמור?", "השינויים לא יישמרו.", "להמשיך לערוך", null, "לצאת בלי לשמור", true, leave));
        place = new com.galaxyjewishcalendar.revived.place.PlaceProvider(this, prefs);
        home.setPlace(place.current());
        boolean fromOmerReminder = savedInstanceState == null && ACTION_OMER.equals(getIntent().getAction()) // a tap on the reminder, not a rebuild of the screen
                && (getIntent().getFlags() & android.content.Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) == 0; // nor the old tap replayed from Recents
        if (savedInstanceState != null && savedInstanceState.containsKey(STATE_DAY)) home.goTo(LocalDate.ofEpochDay(savedInstanceState.getLong(STATE_DAY))); // a font or dark-mode change recreates the screen: stay on the day
        if (!place.hasPermission() && !prefs.askedLocation()) { prefs.setAskedLocation(); place.requestPermission(this); }
        events = new EventsController(this, root, home);
        events.setOnRestored(() -> { if (agenda.getVisibility() == View.VISIBLE) agenda.reload(events.allEvents()); }); // "ביטול" of a delete, over the search page
        zmanReminders = new ZmanRemindersController(this, root, place::current, home::mode, prefs);
        updates = new UpdateController(this, root, prefs);
        updates.setOnStatus(settings::rebuild);
        times.setCandleMinutes(prefs::candleMinutes);
        times.setOnReminders(zmanReminders::openList);
        omer.setReminders(zmanReminders.forOmerCard(omer::refresh));
        times.setOnOmer(this::openOmerFromTimes);
        times.setOnNewReminder(zmanReminders::openNew);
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
        FocusRing.install(root);
        root.getViewTreeObserver().addOnGlobalLayoutListener(this::redrawWhenFree); // whatever closes on top is a layout
        if (fromOmerReminder) openOmer();
        lightBars(Colors.isLight());
        if (lookGhost != null) { Motion.ghost(root, lookGhost, 0, Motion.PREVIEW, true, null); lookGhost = null; } // the old picture covers the rebuilt screen and fades away
        if (savedInstanceState != null && SettingsScreen.Page.named(savedInstanceState.getString(STATE_SETTINGS)) != null) { // recreated for a new look: back on the same Settings screen
            SettingsScreen.Page back = SettingsScreen.Page.named(savedInstanceState.getString(STATE_SETTINGS)); // a name that no longer exists: the month screen
            // after the first layout: only then does the home screen know its tier, which decides the options shown
            root.getViewTreeObserver().addOnGlobalLayoutListener(new android.view.ViewTreeObserver.OnGlobalLayoutListener() {
                @Override public void onGlobalLayout() {
                    root.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                    showSettings(back);
                    settings.restoreScroll(savedInstanceState.getInt(STATE_SCROLL)); // the same place in the list, not the top
                    settings.setVisibility(View.VISIBLE);
                }
            });
        }
    }

    private static boolean isNight(android.content.res.Configuration c) {
        return (c.uiMode & android.content.res.Configuration.UI_MODE_NIGHT_MASK) == android.content.res.Configuration.UI_MODE_NIGHT_YES;
    }

    /** The phone switched dark / light (the manifest keeps the screen alive for it): only the automatic theme has to be drawn again. */
    @Override public void onConfigurationChanged(android.content.res.Configuration c) {
        super.onConfigurationChanged(c);
        lookStale = prefs.theme() == Colors.SYSTEM && isNight(c) != night;
        redrawWhenFree();
    }

    /**
     * A new look waits until only the month or Settings shows (both come back as they were): anything on top of them, a form or
     * a sheet or the bar with "ביטול", would be lost by building the screen again.
     */
    private void redrawWhenFree() {
        if (!lookStale) return;
        for (int i = 0; i < root.getChildCount(); i++) {
            View v = root.getChildAt(i);
            if (v != home && v != settings && v.getVisibility() == View.VISIBLE) return;
        }
        lookStale = false;
        redraw();
    }

    /** The whole screen is built again with the new colours: it opens on the same place, under the old picture fading away. */
    private void redraw() {
        lookGhost = Motion.snapshot(root);
        recreate();
    }

    /** Dark icons on the status and navigation bars when the screen is light. */
    @SuppressWarnings("deprecation")
    private void lightBars(boolean light) {
        View d = getWindow().getDecorView();
        int bars = View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR | View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
        d.setSystemUiVisibility(light ? d.getSystemUiVisibility() | bars : d.getSystemUiVisibility() & ~bars);
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        if (settings.getVisibility() == View.VISIBLE) { out.putString(STATE_SETTINGS, settings.page().name()); out.putInt(STATE_SCROLL, settings.scrollY()); }
        if (!home.isSelectedToday()) out.putLong(STATE_DAY, home.selectedDate().toEpochDay()); // on today: the next start opens on today, even if that is a later day
    }

    @Override protected void onResume() {
        super.onResume();
        home.refreshToday();
        if (agenda.getVisibility() == View.VISIBLE) agenda.refresh(events.allEvents());
        place.refresh(this::placeFound);
        updates.checkOnOpen();
        zmanReminders.refresh(); // back from the system settings: the warning on the reminders list may have gone
        com.galaxyjewishcalendar.revived.events.ReminderReceiver.onCounted = zmanReminders::focused;
    }

    @Override protected void onPause() {
        com.galaxyjewishcalendar.revived.events.ReminderReceiver.onCounted = null;
        super.onPause();
    }

    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if (focused) zmanReminders.focused();
    }

    /** A new place moves the alerts too: the time-of-day reminders, and the event reminders that are silent on Shabbat. */
    private void placeFound(com.kosherjava.zmanim.util.GeoLocation g) {
        home.setPlace(g);
        com.galaxyjewishcalendar.revived.events.Reminders.scheduleAll(this);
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

    @Override public void openTimes() { times.show(home.civilDate(), home.hebrewDate(), home.place(), home.civilDate().equals(Today.date())); }
    @Override public void openOmer() { omer.show(home.hebrewDate(), home.place(), prefs.candleMinutes(), null); }

    /** In place of the times of day; going back returns to them, scrolled as they were. */
    private void openOmerFromTimes() {
        int y = timesSheet.scrollY();
        Runnable back = () -> timesSheet.replace(() -> times.showAt(home.civilDate(), home.hebrewDate(), home.place(), home.civilDate().equals(Today.date()), y));
        timesSheet.replace(() -> omer.show(home.hebrewDate(), home.place(), prefs.candleMinutes(), back)); // the times go down, the Omer comes up
    }

    @Override public void onBackPressed() {
        if (events.onBack() || zmanReminders.onBack()) return;
        if (pageSheet.isShowing()) pageSheet.onBack();
        else if (cycles.getVisibility() == View.VISIBLE) cycles.requestLeave();
        else if (agenda.getVisibility() == View.VISIBLE) closeAgenda();
        else if (settings.getVisibility() == View.VISIBLE) { if (!settings.back()) closeSettings(); }
        else if (timesSheet.isShowing()) { if (!omer.back()) timesSheet.dismiss(); }
        else if (returnAt == home.moves()) returnToAgenda();
        else super.onBackPressed();
    }
    @Override public java.util.List<com.galaxyjewishcalendar.revived.events.Event> allEvents() { return events == null ? java.util.Collections.emptyList() : events.allEvents(); }
    @Override public java.util.List<com.galaxyjewishcalendar.revived.events.Event> eventsOn(LocalDate d) { return events == null ? java.util.Collections.emptyList() : events.eventsOn(d); }
    @Override public void openEvents() { events.openDay(home.eventDay()); }
    @Override public void openMenu() {
        returnAt = -1; // on to something else
        events.openMenu(this::openAgenda, this::openLearning, this::openPicker, this::openSettings);
    }

    private void openAgenda() {
        agenda.show(events.allEvents(), home.mode() == com.galaxyjewishcalendar.revived.calendar.MonthModel.Mode.HEBREW);
        slideIn(agenda);
        agenda.requestFocus(); // once it is visible: else the field takes the focus
    }

    private void returnToAgenda() {
        returnAt = -1;
        slideIn(agenda);
        agenda.requestFocus();
        agenda.reload(events.allEvents());
    }

    private void closeAgenda() {
        agenda.hideKeyboard();
        slideOut(agenda);
    }

    private void openLearning() { learning.show(home.civilDate()); } // the day's learning turns at midnight

    /** What Settings asks of the app: the controllers are read when a row is used, after they exist. */
    private SettingsScreen.Host settingsHost() {
        return new SettingsScreen.Host() {
            @Override public void close() { closeSettings(); }
            @Override public void changed() { home.render(0); com.galaxyjewishcalendar.revived.events.Reminders.scheduleAllZman(MainActivity.this); } // candle minutes move those reminders
            @Override public void lookChanged() { redraw(); }
            @Override public com.galaxyjewishcalendar.revived.ui.Sheet sheet() { return pageSheet; }
            @Override public void openCycles() { MainActivity.this.openCycles(false); }
            @Override public void openReminders() { zmanReminders.openList(); }
            @Override public void exportEvents() { events.startExport(); }
            @Override public void importEvents() { events.startImport(); }
            @Override public void checkUpdate() { updates.checkNow(); }
            @Override public String updateStatus() { return updates.status(); }
            @Override public boolean updateWaiting() { return updates.waiting(); }
        };
    }

    private void showSettings(SettingsScreen.Page page) {
        settings.show(home.tier(), home.mode(), place.current(), home.selectedDate(), page);
    }

    private void openSettings() {
        showSettings(SettingsScreen.Page.HUB);
        slideIn(settings);
    }

    private void closeSettings() { slideOut(settings); }

    private void openCycles(boolean fromCard) {
        cyclesFromCard = fromCard;
        cycles.load();
        slideIn(cycles);
    }

    private void closeCycles() {
        slideOut(cycles);
        if (cyclesFromCard) learning.show(learning.day()); // back to the card, on the same day, with the new choice
    }

    private void slideIn(View v) { Motion.slideIn(this, v, root.getWidth()); }

    private void slideOut(View v) { Motion.slideOut(this, v, root.getWidth()); }

    @Override public void openNew() { events.openNew(home.civilDate()); }
    @Override public void openPicker() { events.openPicker(home.mode(), home.selectedDate(), home.markedToday(), home::goTo); }
}
