package com.galaxyjewishcalendar.revived;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.view.View;
import android.widget.FrameLayout;
import com.galaxyjewishcalendar.revived.events.Reminders;
import com.galaxyjewishcalendar.revived.events.ZmanReminder;
import com.galaxyjewishcalendar.revived.events.ZmanReminderStore;
import com.galaxyjewishcalendar.revived.events.ZmanReminderText;
import com.galaxyjewishcalendar.revived.ui.ChoiceSheets;
import com.galaxyjewishcalendar.revived.ui.Motion;
import com.galaxyjewishcalendar.revived.ui.Sheet;
import com.galaxyjewishcalendar.revived.ui.Snack;
import com.galaxyjewishcalendar.revived.ui.ZmanReminderForm;
import com.galaxyjewishcalendar.revived.ui.ZmanReminderList;
import com.galaxyjewishcalendar.revived.zmanim.ZmanReminderTimes;
import com.galaxyjewishcalendar.revived.zmanim.ZmanimRows;
import com.kosherjava.zmanim.util.GeoLocation;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Owns the time-of-day reminders flow: the list, the edit screen, the time picker, saving, deleting, scheduling, the notification permission. */
final class ZmanRemindersController {
    private final Activity activity;
    private final FrameLayout root;
    private final Supplier<GeoLocation> place;
    private final ZmanReminderStore store;
    private final ZmanReminderList list;
    private final ZmanReminderForm form;
    private final Sheet sheet;
    private final ChoiceSheets choices;
    private final Snack snack;
    private boolean listOpen, formOpen;
    private Runnable onChanged = () -> { };
    private Runnable onListClosed = () -> { };

    ZmanRemindersController(Activity a, FrameLayout root, Supplier<GeoLocation> place) {
        activity = a;
        this.root = root;
        this.place = place;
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
        snack = new Snack(a);
        root.addView(snack, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        list.setCallbacks(new ZmanReminderList.Callbacks() {
            @Override public void open(ZmanReminder r) { openForm(r); }
            @Override public void toggle(ZmanReminder r, boolean on) { save(r.withOn(on)); changed(); }
            @Override public void addNew() { openForm(fresh("tzeit")); }
            @Override public void askNotifications() { requestNotifications(); }
        });
        form.setOnLeft(this::closeForm);
        form.setCallbacks(new ZmanReminderForm.Callbacks() {
            @Override public void pickZman(String currentKey, Consumer<String> done) { pickZmanSheet(currentKey, done); }
            @Override public void save(ZmanReminder r) { saveFromForm(r); }
            @Override public void delete(ZmanReminder r) { confirmDelete(r); }
            @Override public void leave(boolean dirty) {
                if (!dirty) { form.leaveNow(); return; }
                choices.confirm("לצאת בלי לשמור?", "השינויים לא יישמרו.", "להמשיך לערוך", null, "לצאת בלי לשמור", true, form::leaveNow);
            }
        });
    }

    void setOnListClosed(Runnable r) { onListClosed = r; }

    void setOnChanged(Runnable r) { onChanged = r; }

    /** What the times card does with reminders. */
    com.galaxyjewishcalendar.revived.ui.TimesScreen.Reminders forTimes() {
        return new com.galaxyjewishcalendar.revived.ui.TimesScreen.Reminders() {
            @Override public void openList() { ZmanRemindersController.this.openList(); }

            @Override public String labelFor(String key) {
                List<ZmanReminder> mine = new ArrayList<>();
                for (ZmanReminder r : store.all()) if (r.key.equals(key)) mine.add(r);
                if (mine.isEmpty()) return "";
                if (mine.size() > 1) return mine.size() + " תזכורות";
                ZmanReminder r = mine.get(0);
                return (r.on ? "תזכורת: " : "תזכורת כבויה: ") + ZmanReminderText.offset(r) + " · " + (!r.once && r.days == ZmanReminder.EVERY_DAY ? "כל יום" : ZmanReminderText.days(r));
            }

            @Override public int[] lastOffset() { return store.lastOffset(); }

            @Override public void create(String key, boolean after, int minutes, LocalDate onceDay) {
                ZmanReminder made = onceDay == null ? new ZmanReminder(0, key, after, minutes, ZmanReminder.EVERY_DAY, false, true)
                        : new ZmanReminder(0, key, after, minutes, ZmanReminder.EVERY_DAY, false, true, true, onceDay.toEpochDay());
                store.rememberOffset(after, minutes);
                ZmanReminder saved = store.save(made);
                Reminders.scheduleZman(activity, saved);
                askNotifications();
                changed();
                long next = ZmanReminderTimes.next(saved, System.currentTimeMillis(), place.get());
                String when = next < 0 ? "" : "\nהקרובה: " + ZmanReminderText.when(next, place.get().getTimeZone().toZoneId());
                snack.show("נקבעה תזכורת: " + ZmanReminderText.summary(saved) + " · " + ZmanReminderText.days(saved) + when, () -> { deleteQuietly(saved); changed(); });
            }

            @Override public void more(String key, boolean after, int minutes, LocalDate day) {
                openForm(new ZmanReminder(0, key, after, minutes, ZmanReminder.EVERY_DAY, false, true, false, day.toEpochDay()));
            }
        };
    }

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

    private void refreshList() { list.show(store.all(), place.get(), notificationsAllowed()); }

    // ---------- form ----------
    private ZmanReminder fresh(String key) {
        int[] last = store.lastOffset();
        return new ZmanReminder(0, key, last[0] == 1, last[1], ZmanReminder.EVERY_DAY, false, true);
    }

    private void changed() { refreshList(); onChanged.run(); }

    private void deleteQuietly(ZmanReminder r) {
        store.delete(r.id);
        Reminders.cancelZman(activity, r.id);
    }

    private void openForm(ZmanReminder r) {
        formOpen = true;
        form.open(r, place.get());
        Motion.riseIn(activity, form, root.getHeight());
    }

    private void closeForm() {
        formOpen = false;
        Motion.riseOut(activity, form, root.getHeight());
    }

    private void saveFromForm(ZmanReminder r) {
        if (r.id <= 0) store.rememberOffset(r.after, r.minutes);
        save(r);
        if (r.on || r.id <= 0) askNotifications();
        closeForm();
        changed();
    }

    private void save(ZmanReminder r) {
        ZmanReminder saved = store.save(r);
        Reminders.scheduleZman(activity, saved);
    }

    private void confirmDelete(ZmanReminder r) {
        choices.confirm("למחוק את התזכורת?", ZmanReminderText.summary(r), "ביטול", null, "מחק", true, () -> {
            deleteQuietly(r);
            closeForm();
            changed();
        });
    }

    private void pickZmanSheet(String currentKey, Consumer<String> done) {
        List<ZmanimRows.Row> rows = ZmanimRows.of(Today.date(), place.get());
        List<ChoiceSheets.Item> items = new ArrayList<>();
        int selected = -1;
        for (int i = 0; i < rows.size(); i++) {
            ZmanimRows.Row r = rows.get(i);
            if (r.key.equals(currentKey)) selected = i;
            items.add(ChoiceSheets.Item.choice(i, ZmanReminderText.zmanName(r.key), r.sub.isEmpty() ? "היום " + r.time : r.sub + " · היום " + r.time));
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
