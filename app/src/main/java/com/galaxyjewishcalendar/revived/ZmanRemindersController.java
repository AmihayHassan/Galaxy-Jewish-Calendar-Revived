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
import com.galaxyjewishcalendar.revived.ui.TimeSheet;
import com.galaxyjewishcalendar.revived.zmanim.ZmanReminderTimes;
import com.galaxyjewishcalendar.revived.ui.DatePickerSheet;
import com.galaxyjewishcalendar.revived.ui.Motion;
import com.galaxyjewishcalendar.revived.ui.OmerScreen;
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
    private final TimeSheet timeSheet;
    private boolean listOpen, formOpen, fromOmerCard;
    private Runnable onChange = () -> { }; // the Omer card shows the pair too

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
        timeSheet = new TimeSheet(a, sheet);
        list.setCallbacks(new ZmanReminderList.Callbacks() {
            @Override public void open(ZmanReminder r) { openForm(r); }
            @Override public void toggle(ZmanReminder r, boolean on) { turn(r, on); }
            @Override public void addNew() { openForm(fresh("tzeit")); }
            @Override public void fix(RingWarning w) { fixWarning(w); }
        });
        form.setOnLeft(this::closeForm);
        form.setCallbacks(new ZmanReminderForm.Callbacks() {
            @Override public void pickZman(long id, String currentKey, Consumer<String> done) { pickZmanSheet(id, currentKey, done); }
            @Override public void pickRepeat(List<ChoiceSheets.Item> items, int selected, java.util.function.IntConsumer done) { choices.options("חזרה", items, selected, done::accept); }
            @Override public void pickDay(String key, LocalDate current, Consumer<LocalDate> done) {
                if (key.equals(ZmanimRows.CANDLES)) pickEveSheet(current, done);
                else dayPicker.show("יום התזכורת", mode.get(), current, Today.date(), done);
            }
            @Override public void showRings(ChoiceSheets.Pager rings) {
                choices.pages("התזכורות הבאות", "לפי המקום השמור והבחירות הנוכחיות", rings, 10, "להציג עוד", "אין עוד תזכורות");
            }
            @Override public boolean hebrewFirst() { return mode.get() == Mode.HEBREW; }
            @Override public void confirmShabbat(Runnable allow) {
                choices.confirmShabbat(allow);
            }
            @Override public void save(ZmanReminder r, ZmanOffset offset) { saveFromForm(r, offset); }
            @Override public void delete(ZmanReminder r) { confirmDelete(r); }
            @Override public void leave(boolean dirty) {
                if (!dirty) { form.leaveNow(); return; }
                choices.confirm("לצאת בלי לשמור?", "השינויים לא יישמרו.", "להמשיך לערוך", null, "לצאת בלי לשמור", true, form::leaveNow);
            }
        });
    }

    // ---------- entry points ----------
    void openList() {
        refreshList();
        listOpen = true;
        Motion.slideIn(activity, list, root.getWidth());
    }

    /** The Omer card's two reminders: the same ones the list shows, edited on the same form (which returns to the card). */
    OmerScreen.Reminders forOmerCard(Runnable changed) {
        onChange = changed;
        return new OmerScreen.Reminders() {
            @Override public ZmanReminder omer(long id) { return store.omer(id); }
            @Override public void open(ZmanReminder r) { openForm(r); fromOmerCard = true; }
            @Override public void toggle(ZmanReminder r, boolean on) { turn(r, on); }
            @Override public void counted(long day) {
                com.galaxyjewishcalendar.revived.events.ReminderReceiver.skipMorning(activity, day);
                onChange.run();
            }
            @Override public RingWarning omerWarning() { return store.omer(ZmanReminder.OMER_EVENING).on || store.omer(ZmanReminder.OMER_MORNING).on ? warning() : null; }
            @Override public void fix(RingWarning w) { fixWarning(w); }
        };
    }

    private void turn(ZmanReminder r, boolean on) {
        save(r.omer() ? r.withOn(on).withSkip(store.omer(r.id).date) : r.withOn(on)); // the switch leaves "already counted" as it is
        refreshList();
        onChange.run();
        if (on && r.omer()) askNotifications(); // switched on from a card, with no save button to ask at; last, so its answer finds the rows drawn (a second redraw would cut the slide)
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
    }

    private RingWarning shownWarning; // as last drawn: coming back to the app redraws only when it changed

    private void refreshList() {
        List<ZmanReminder> all = new ArrayList<>();
        all.add(store.omer(ZmanReminder.OMER_EVENING));
        all.add(store.omer(ZmanReminder.OMER_MORNING));
        for (ZmanReminder r : store.all()) if (!r.omer()) all.add(r);
        list.show(all, place.get(), prefs.candleMinutes(), shownWarning = warning());
    }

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
        fromOmerCard = false;
        form.open(r, place.get(), prefs.candleMinutes(), start);
        Motion.riseIn(activity, form, root.getHeight());
    }

    private void closeForm() {
        formOpen = false;
        Motion.riseOut(activity, form, root.getHeight());
    }

    private void saveFromForm(ZmanReminder r, ZmanOffset offset) {
        if (r.omer()) r = r.withOn(true).withSkip(store.omer(r.id).date); // setting up one of the pair turns it on; its times stay out of the remembered offset
        else store.rememberOffset(offset);
        save(r);
        if (r.on || r.id <= 0) askNotifications();
        closeForm();
        refreshList();
        onChange.run();
        if (!listOpen && !fromOmerCard) openList(); // started from the times card: the list shows what was just set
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
    private void pickZmanSheet(long id, String currentKey, Consumer<String> done) {
        List<ZmanimRows.Row> rows = new ArrayList<>(ZmanimRows.of(Today.date(), place.get()));
        boolean omer = id == ZmanReminder.OMER_EVENING || id == ZmanReminder.OMER_MORNING;
        if (id == ZmanReminder.OMER_EVENING) rows.removeIf(r -> !r.key.startsWith("tzeit")); // only once the stars are out
        if (id == ZmanReminder.OMER_MORNING) { // the daytime, when a missed night can still be counted
            int from = 0, to = 0;
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).key.equals("netz")) from = i;
                if (rows.get(i).key.equals("shkia")) to = i;
            }
            rows = new ArrayList<>(rows.subList(from, to));
        }
        List<LocalDate> eve = omer ? java.util.Collections.emptyList() : eves(1);
        if (!eve.isEmpty()) {
            int at = 0;
            while (!rows.get(at).key.equals("shkia")) at++;
            rows.add(at, ZmanimRows.candles(eve.get(0), place.get(), prefs.candleMinutes()));
        }
        List<ChoiceSheets.Item> items = new ArrayList<>();
        int selected = -1;
        List<ZmanimRows.Row> offered = rows;
        for (int i = 0; i < offered.size(); i++) {
            ZmanimRows.Row r = offered.get(i);
            if (r.key.equals(currentKey)) selected = i;
            String when = ZmanReminderText.dayWord(r.key.equals(ZmanimRows.CANDLES) ? eve.get(0) : Today.date()) + " " + r.time;
            items.add(ChoiceSheets.Item.choice(i, ZmanReminderText.zmanName(r.key), (r.sub.isEmpty() ? "" : r.sub + " · ") + when));
        }
        int[] window = omer ? ZmanReminderTimes.clockWindow(id, Today.date(), place.get()) : null;
        if (window != null) { // or an hour of the user's own, first in the list
            int now = ZmanReminder.clock(currentKey);
            int start = now >= 0 ? now : id == ZmanReminder.OMER_EVENING ? 21 * 60 + 30 : 9 * 60;
            items.add(0, ChoiceSheets.Item.choice(offered.size(), "שעה קבועה", now >= 0 ? ZmanReminderText.hour(now) : ""));
            if (now >= 0) selected = offered.size();
            choices.options("הזמן", items, selected, i -> {
                if (i == offered.size()) timeSheet.show("שעה קבועה", start, window[0], window[1], ZmanReminderText.clockLine(id, window), m -> done.accept(ZmanReminder.clockKey(m)));
                else done.accept(offered.get(i).key);
            });
            return;
        }
        choices.options("הזמן", items, selected, i -> done.accept(offered.get(i).key));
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

    private long shownSkip;

    /** "Already counted" may have been pressed in the notification shade while the card or the list was up. */
    void focused() {
        long skip = store.omer(ZmanReminder.OMER_MORNING).date;
        if (skip == shownSkip) return;
        shownSkip = skip;
        if (listOpen) refreshList();
        onChange.run();
    }

    /** The permission answer arrived, or the user is back from the system settings: the banner is drawn again if it changed. */
    void refresh() {
        long skip = store.omer(ZmanReminder.OMER_MORNING).date;
        if (listOpen && (warning() != shownWarning || skip != shownSkip)) refreshList();
        shownSkip = skip; // so the focus that follows does not draw it again and cut the glow short
        onChange.run();
    }
}
