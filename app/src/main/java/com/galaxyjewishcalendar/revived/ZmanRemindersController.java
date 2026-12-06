package com.galaxyjewishcalendar.revived;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.view.View;
import android.widget.FrameLayout;
import com.galaxyjewishcalendar.revived.calendar.MonthModel.Mode;
import com.galaxyjewishcalendar.revived.events.Reminders;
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

/** Owns the time-of-day reminders flow: the list, the edit screen, the time and day pickers, saving, deleting, scheduling, the notification permission. */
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
            @Override public void addNew() { openForm(fresh()); }
            @Override public void askNotifications() { requestNotifications(); }
        });
        form.setOnLeft(this::closeForm);
        form.setCallbacks(new ZmanReminderForm.Callbacks() {
            @Override public void pickZman(String currentKey, LocalDate day, Consumer<String> done) { pickZmanSheet(currentKey, day, done); }
            @Override public void pickDay(LocalDate current, Consumer<LocalDate> done) { dayPicker.show("יום התזכורת", mode.get(), current, Today.date(), done); }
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

    private void refreshList() { list.show(store.all(), place.get(), prefs.candleMinutes(), notificationsAllowed()); }

    // ---------- form ----------
    /** A new reminder (every day, not on Shabbat) that starts from the offset chosen last. */
    private ZmanReminder fresh() {
        ZmanOffset o = store.lastOffset();
        return new ZmanReminder(0, "tzeit", o.ringAfter(), o.ringMinutes(), ZmanReminder.EVERY_DAY, false, true);
    }

    private void deleteQuietly(ZmanReminder r) {
        store.delete(r.id);
        Reminders.cancelZman(activity, r.id);
    }

    private void openForm(ZmanReminder r) {
        formOpen = true;
        ZmanOffset last = store.lastOffset();
        form.open(r, place.get(), prefs.candleMinutes(), r.id > 0 ? ZmanOffset.of(r, last.minutes) : last);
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
    }

    private void save(ZmanReminder r) {
        ZmanReminder saved = store.save(r);
        Reminders.scheduleZman(activity, saved);
    }

    private void confirmDelete(ZmanReminder r) {
        choices.confirm("למחוק את התזכורת?", ZmanReminderText.summary(r), "ביטול", null, "מחק", true, () -> {
            deleteQuietly(r);
            closeForm();
            refreshList();
        });
    }

    /** The times of {@code day}, with "candle lighting" before sunset when Shabbat or a holiday starts that evening. */
    private void pickZmanSheet(String currentKey, LocalDate day, Consumer<String> done) {
        List<ZmanimRows.Row> rows = new ArrayList<>(ZmanimRows.of(day, place.get()));
        ZmanimRows.Row candles = ZmanimRows.candles(day, place.get(), prefs.candleMinutes());
        if (candles != null) {
            int at = 0;
            while (!rows.get(at).key.equals("shkia")) at++;
            rows.add(at, candles);
        }
        String when = ZmanReminderText.dayWord(day) + " ";
        List<ChoiceSheets.Item> items = new ArrayList<>();
        int selected = -1;
        for (int i = 0; i < rows.size(); i++) {
            ZmanimRows.Row r = rows.get(i);
            if (r.key.equals(currentKey)) selected = i;
            items.add(ChoiceSheets.Item.choice(i, ZmanReminderText.zmanName(r.key), (r.sub.isEmpty() ? "" : r.sub + " · ") + when + r.time));
        }
        choices.options("הזמן", items, selected, i -> done.accept(rows.get(i).key));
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

    /** The permission answer arrived: the banner may go. */
    void onPermissionResult() { if (listOpen) refreshList(); }
}
