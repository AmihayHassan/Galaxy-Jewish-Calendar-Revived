package com.galaxyjewishcalendar.revived;

import android.app.Activity;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.View;
import android.widget.FrameLayout;
import com.galaxyjewishcalendar.revived.calendar.MonthModel.Mode;
import com.galaxyjewishcalendar.revived.events.Reminders;
import com.galaxyjewishcalendar.revived.events.RingWarning;
import com.galaxyjewishcalendar.revived.events.ZmanOffset;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.galaxyjewishcalendar.revived.events.ZmanReminderStore;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;
import com.galaxyjewishcalendar.revived.ui.ChoiceSheets;
import com.galaxyjewishcalendar.revived.ui.DatePickerSheet;
import com.galaxyjewishcalendar.revived.ui.Motion;
import com.galaxyjewishcalendar.revived.ui.Sheet;
import com.galaxyjewishcalendar.revived.ui.ZmanReminderForm;
import com.galaxyjewishcalendar.revived.ui.ZmanReminderList;
import com.galaxyjewishcalendar.revived.zmanim.ZmanimRows;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Owns the time-of-day reminders flow: the list, the edit screen, the time and day pickers, saving, deleting, scheduling, the notification permission and the may-ring-late warning. */
final class ZmanRemindersController {
    private final Activity activity;
    private final FrameLayout root;
    private final Supplier<GeoLocation> place;
    private final Supplier<Mode> mode;
    private final Prefs prefs;
    private final ZmanReminderStore store;
    private final ZmanReminderList list;
    private final ZmanReminderForm form;
    private final Sheet sheet;
    private final ChoiceSheets choices;
    private final DatePickerSheet dayPicker;
    private boolean listOpen, formOpen;
    private Runnable onListClosed = () -> { };

    ZmanRemindersController(Activity a, FrameLayout root, Supplier<GeoLocation> place, Supplier<Mode> mode, Prefs prefs) {
        activity = a;
        this.root = root;
        this.place = place;
        this.mode = mode;
        this.prefs = prefs;
        store = new ZmanReminderStore(a);
        list = new ZmanReminderList(a, this::closeList);
        list.setVisibility(View.GONE);
        form = new ZmanReminderForm(a);
        form.setVisibility(View.GONE);
        root.addView(list, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(form, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        sheet = new Sheet(a);
        root.addView(sheet, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        choices = new ChoiceSheets(a, sheet);
        dayPicker = new DatePickerSheet(a, sheet);
        list.setCallbacks(new ZmanReminderList.Callbacks() {
            @Override public void open(ZmanReminder r) { openForm(r); }
            @Override public void toggle(ZmanReminder r, boolean on) { save(r.withOn(on)); refreshList(); }
            @Override public void addNew() { openForm(fresh("tzeit")); }
            @Override public void fix(RingWarning w) { fixWarning(w); }
        });
        form.setOnLeft(this::closeForm);
        form.setCallbacks(new ZmanReminderForm.Callbacks() {
            @Override public void pickZman(String currentKey, Consumer<String> done) { pickZmanSheet(currentKey, done); }
            @Override public void pickDay(String key, LocalDate current, Consumer<LocalDate> done) {
                if (key.equals(ZmanimRows.CANDLES)) pickEveSheet(current, done);
                else dayPicker.show("יום התזכורת", mode.get(), current, Today.date(), done);
            }
            @Override public void showRings(ChoiceSheets.Pager rings) {
                choices.pages("התזכורות הבאות", "לפי המקום השמור והבחירות הנוכחיות", rings, 10, "להציג עוד", "אין עוד תזכורות");
            }
            @Override public boolean hebrewFirst() { return mode.get() == Mode.HEBREW; }
            @Override public void confirmShabbat(Runnable allow) {
                choices.confirm("להתריע גם בשבת ובחג?", "התזכורת תצלצל גם בשבת וביום טוב. אם אתם שומרים שבת, כדאי להשאיר אותה כבויה בימים האלה.",
                        "להישאר בלי התראה בשבת", null, "להתריע גם בשבת", true, allow);
            }
            @Override public void save(ZmanReminder r, ZmanOffset offset) { saveFromForm(r, offset); }
            @Override public void delete(ZmanReminder r) { confirmDelete(r); }
            @Override public void leave(boolean dirty) {
                if (!dirty) { form.leaveNow(); return; }
                choices.confirm("לצאת בלי לשמור?", "השינויים לא יישמרו.", "להמשיך לערוך", null, "לצאת בלי לשמור", true, form::leaveNow);
            }
        });
    }

    void setOnListClosed(Runnable r) { onListClosed = r; }

    /** One line for the settings row. */
    String summary() {
        int on = 0, all = 0;
        for (ZmanReminder r : store.all()) { all++; if (r.on) on++; }
        return all == 0 ? "אין תזכורות" : on == all ? (all == 1 ? "תזכורת אחת פעילה" : all + " תזכורות פעילות") : on + " מתוך " + all + " פעילות";
    }

    // ---------- entry points ----------
    void openList() {
        refreshList();
        listOpen = true;
        Motion.slideIn(activity, list, root.getWidth());
    }

    /** Back key: true when it was used here. */
    boolean onBack() {
        if (sheet.isShowing()) { sheet.dismiss(); return true; }
        if (formOpen) { form.requestLeave(); return true; }
        if (listOpen) { closeList(); return true; }
        return false;
    }

    // ---------- list ----------
    private void closeList() {
        listOpen = false;
        Motion.slideOut(activity, list, root.getWidth());
        onListClosed.run();
    }

    private RingWarning shownWarning; // as last drawn: coming back to the app redraws only when it changed

    private void refreshList() { list.show(store.all(), place.get(), prefs.candleMinutes(), shownWarning = warning()); }

    // ---------- form ----------
    /** A new reminder of this time (every day, not on Shabbat) that starts from the offset chosen last. */
    private ZmanReminder fresh(String key) {
        ZmanOffset o = store.lastOffset();
        return new ZmanReminder(0, key, o.ringAfter(), o.ringMinutes(), ZmanReminder.EVERY_DAY, false, true);
    }

    /** A new reminder of the given time, from a long press on it in the times card: it starts exactly at the time (the last minutes stay remembered). */
    void openNew(String key) {
        ZmanOffset last = store.lastOffset();
        openForm(new ZmanReminder(0, key, true, 0, ZmanReminder.EVERY_DAY, false, true), last.withExact(true));
    }

    private void deleteQuietly(ZmanReminder r) {
        store.delete(r.id);
        Reminders.cancelZman(activity, r.id);
    }

    private void openForm(ZmanReminder r) {
        ZmanOffset last = store.lastOffset();
        openForm(r, r.id > 0 ? ZmanOffset.of(r, last.minutes) : last);
    }

    private void openForm(ZmanReminder r, ZmanOffset start) {
        formOpen = true;
        form.open(r, place.get(), prefs.candleMinutes(), start);
        Motion.riseIn(activity, form, root.getHeight());
    }

    private void closeForm() {
        formOpen = false;
        Motion.riseOut(activity, form, root.getHeight());
    }

    private void saveFromForm(ZmanReminder r, ZmanOffset offset) {
        store.rememberOffset(offset);
        save(r);
        if (r.on || r.id <= 0) askNotifications();
        closeForm();
        refreshList();
        if (!listOpen) openList(); // started from the times card: the list shows what was just set
    }

    private void save(ZmanReminder r) {
        ZmanReminder saved = store.save(r);
        Reminders.scheduleZman(activity, saved);
    }

    private void confirmDelete(ZmanReminder r) {
        choices.confirm("למחוק את התזכורת?", ZmanReminderText.title(r), "ביטול", null, "מחק", true, () -> {
            deleteQuietly(r);
            closeForm();
            refreshList();
        });
    }

    /** The next {@code n} evenings on which Shabbat or a holiday starts, from today. */
    private List<LocalDate> eves(int n) {
        List<LocalDate> out = new ArrayList<>();
        for (int i = 0; out.size() < n && i < 120; i++) {
            LocalDate d = Today.date().plusDays(i);
            if (ZmanimRows.candles(d, place.get(), prefs.candleMinutes()) != null) out.add(d);
        }
        return out;
    }

    /** Today's times, with "candle lighting" (of the coming evening that has it) before sunset. */
    private void pickZmanSheet(String currentKey, Consumer<String> done) {
        List<ZmanimRows.Row> rows = new ArrayList<>(ZmanimRows.of(Today.date(), place.get()));
        List<LocalDate> eve = eves(1);
        if (!eve.isEmpty()) {
            int at = 0;
            while (!rows.get(at).key.equals("shkia")) at++;
            rows.add(at, ZmanimRows.candles(eve.get(0), place.get(), prefs.candleMinutes()));
        }
        List<ChoiceSheets.Item> items = new ArrayList<>();
        int selected = -1;
        for (int i = 0; i < rows.size(); i++) {
            ZmanimRows.Row r = rows.get(i);
            if (r.key.equals(currentKey)) selected = i;
            String when = ZmanReminderText.dayWord(r.key.equals(ZmanimRows.CANDLES) ? eve.get(0) : Today.date()) + " " + r.time;
            items.add(ChoiceSheets.Item.choice(i, ZmanReminderText.zmanName(r.key), (r.sub.isEmpty() ? "" : r.sub + " · ") + when));
        }
        choices.options("הזמן", items, selected, i -> done.accept(rows.get(i).key));
    }

    /** The evenings candle lighting can be set for (it is not a time of every day). */
    private void pickEveSheet(LocalDate current, Consumer<LocalDate> done) {
        List<LocalDate> eves = eves(10);
        List<ChoiceSheets.Item> items = new ArrayList<>();
        for (int i = 0; i < eves.size(); i++) {
            ZmanimRows.Row r = ZmanimRows.candles(eves.get(i), place.get(), prefs.candleMinutes());
            items.add(ChoiceSheets.Item.choice(i, ZmanReminderText.dayWord(eves.get(i)), r.sub + " · " + r.time));
        }
        choices.options("הדלקת נרות", items, eves.indexOf(current), i -> done.accept(eves.get(i)));
    }

    // ---------- notification permission (Android 13+) ----------
    private boolean notificationsAllowed() {
        return android.os.Build.VERSION.SDK_INT < 33 || activity.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    private void askNotifications() {
        Reminders.ensureZmanChannel(activity);
        if (!notificationsAllowed()) requestNotifications();
    }

    private void requestNotifications() {
        if (android.os.Build.VERSION.SDK_INT >= 33) activity.requestPermissions(new String[] {android.Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    /** What may keep the reminders from ringing on time, or null (also when none is on: nothing to hold back). */
    private RingWarning warning() {
        if (store.all().stream().noneMatch(r -> r.on)) return null;
        NotificationManager nm = activity.getSystemService(NotificationManager.class);
        NotificationChannel ch = nm.getNotificationChannel(Reminders.ZMAN_CHANNEL);
        boolean blocked = !notificationsAllowed() || !nm.areNotificationsEnabled() || ch != null && ch.getImportance() == NotificationManager.IMPORTANCE_NONE;
        return RingWarning.pick(blocked, Reminders.canRingExactly(activity), activity.getSystemService(PowerManager.class).isPowerSaveMode());
    }

    /** The banner's button: the permission question while Android still shows it, otherwise the system setting that turns the problem off. */
    private void fixWarning(RingWarning w) {
        if (w == RingWarning.BLOCKED && Build.VERSION.SDK_INT >= 33 && !notificationsAllowed() // Android shows the question only while never asked or not yet refused twice
                && (!prefs.askedNotifications() || activity.shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS))) { requestNotifications(); return; }
        String pkg = activity.getPackageName();
        Intent i = w == RingWarning.SAVER ? new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS) // battery saver on: "unrestricted" keeps the alarms on time
                : new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg);
        if (Build.VERSION.SDK_INT >= 31 && w == RingWarning.NOT_EXACT) i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + pkg)); // NOT_EXACT happens on 31+ only
        try { activity.startActivity(i); } catch (ActivityNotFoundException ignored) { /* a phone without that screen */ }
    }

    /** The permission answer arrived, or the user is back from the system settings: the banner is drawn again if it changed. */
    void refresh() { if (listOpen && warning() != shownWarning) refreshList(); }
}
