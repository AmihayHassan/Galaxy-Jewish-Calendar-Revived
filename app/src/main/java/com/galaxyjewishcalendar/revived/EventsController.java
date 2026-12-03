package com.galaxyjewishcalendar.revived;

import android.app.Activity;
import android.content.pm.PackageManager;
import android.view.View;
import android.widget.FrameLayout;
import com.galaxyjewishcalendar.revived.calendar.MonthModel.Mode;
import com.galaxyjewishcalendar.revived.events.Event;
import com.galaxyjewishcalendar.revived.events.EventStore;
import com.galaxyjewishcalendar.revived.events.Reminders;
import com.galaxyjewishcalendar.revived.ui.ChoiceSheets;
import com.galaxyjewishcalendar.revived.ui.DatePickerSheet;
import com.galaxyjewishcalendar.revived.ui.DayEventsSheet;
import com.galaxyjewishcalendar.revived.ui.EventForm;
import com.galaxyjewishcalendar.revived.ui.HomeScreen;
import com.galaxyjewishcalendar.revived.ui.Motion;
import com.galaxyjewishcalendar.revived.ui.Sheet;
import com.galaxyjewishcalendar.revived.ui.Snack;
import com.galaxyjewishcalendar.revived.ui.TimeSheet;
import java.time.LocalDate;
import java.util.List;
import java.util.function.Consumer;

/** Owns the event flow: day sheet, new/edit form, the sheets used by the form, delete with undo, reminders. */
final class EventsController {
    private final Activity activity;
    private final FrameLayout root;
    private final HomeScreen home;
    private final EventStore store;
    private final EventForm form;
    private final Sheet sheet;
    private final Snack snack;
    private final DatePickerSheet picker;
    private final TimeSheet timeSheet;
    private final ChoiceSheets choices;
    private final DayEventsSheet day;
    private boolean formOpen;
    private LocalDate returnToDay; // day sheet to bring back when the form closes (null = go back to the month)

    EventsController(Activity a, FrameLayout root, HomeScreen home) {
        activity = a;
        this.root = root;
        this.home = home;
        store = new EventStore(a);
        form = new EventForm(a);
        form.setVisibility(View.GONE);
        root.addView(form, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        sheet = new Sheet(a);
        root.addView(sheet, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        snack = new Snack(a);
        root.addView(snack, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        picker = new DatePickerSheet(a, sheet);
        timeSheet = new TimeSheet(a, sheet);
        choices = new ChoiceSheets(a, sheet);
        day = new DayEventsSheet(a, sheet, store, new DayEventsSheet.Callbacks() {
            @Override public void newEvent(LocalDate d) { openForm(null, d, true); }
            @Override public void edit(Event e, LocalDate d) { openForm(e, d, true); }
            @Override public void delete(Event e) { deleteWithUndo(e); day.refresh(); }
            @Override public void deleteAll(List<Event> events, LocalDate d) { confirmDeleteAll(events, d); }
        });
    }

    // ---------- entry points ----------
    java.util.List<Event> eventsOn(LocalDate d) { return store.on(d); }

    void openDay(LocalDate d) { day.show(d); }

    void openNew(LocalDate d) { openForm(null, d, false); }

    void openPicker(Mode mode, LocalDate date, LocalDate today, Consumer<LocalDate> onPick) { picker.show(mode, date, today, onPick); }

    /** Back button: true when it was used here. */
    boolean onBack() {
        if (sheet.isShowing()) { sheet.dismiss(); return true; }
        if (formOpen) { form.requestLeave(); return true; }
        return false;
    }

    // ---------- form ----------
    private void openForm(Event e, LocalDate d, boolean fromDay) {
        returnToDay = fromDay ? d : null;
        if (sheet.isShowing()) sheet.dismiss();
        formOpen = true;
        form.open(e, d, formCallbacks, () -> closeForm(returnToDay));
        Motion.slideIn(activity, form, root.getWidth());
    }

    private void closeForm(LocalDate reopenDay) {
        formOpen = false;
        Motion.slideOut(activity, form, root.getWidth());
        if (reopenDay != null) day.show(reopenDay);
    }

    private final EventForm.Callbacks formCallbacks = new EventForm.Callbacks() {
        @Override public void pickDate(String title, LocalDate current, Consumer<LocalDate> done) {
            picker.show(title, home.mode(), current, LocalDate.now(), done);
        }

        @Override public void pickTime(String title, int minutes, java.util.function.IntConsumer done) { timeSheet.show(title, minutes, done); }

        @Override public void pickRepeat(Event e, java.util.function.IntConsumer done) {
            choices.options("חזרה", EventForm.repeatItems(e, home.mode() == Mode.HEBREW), e.repeat.ordinal(), done::accept);
        }

        @Override public void pickReminder(Event e, java.util.function.IntConsumer done) {
            choices.options("תזכורת", Event.REMINDER_LABEL, e.reminder, done::accept);
        }

        @Override public void save(Event e, boolean isNew) {
            if (isNew) store.insert(e); else store.update(e);
            Reminders.schedule(activity, e);
            askNotificationPermission(e);
            closeForm(null);
            returnToDay = null;
            home.goTo(e.start);
            snack.show("האירוע נשמר", null);
        }

        @Override public void delete(Event e) {
            deleteWithUndo(e);
            closeForm(returnToDay);
        }

        @Override public void leave(boolean dirty) {
            if (!dirty) { form.leaveNow(); return; }
            choices.confirm("לבטל שינויים?", form.discardText(), "המשך עריכה", null, "בטל שינויים", false, form::leaveNow);
        }
    };

    // ---------- delete ----------
    private void deleteWithUndo(Event e) {
        store.delete(e.id);
        Reminders.cancel(activity, e.id);
        home.render(0);
        String label = (e.title.isEmpty() ? "ללא כותרת" : e.title) + (e.repeat == Event.Repeat.ONCE ? "" : " (כל החזרות)");
        snack.show("נמחק: " + label, () -> {
            store.restore(e);
            Reminders.schedule(activity, e);
            home.render(0);
            if (day != null && sheet.isShowing()) day.refresh();
        });
    }

    private void confirmDeleteAll(List<Event> events, LocalDate d) {
        boolean series = false;
        for (Event e : events) if (e.repeat != Event.Repeat.ONCE) series = true;
        String note = "לידיעתך: כל האירועים ביום זה ימחקו." + (series ? " אירועים חוזרים יימחקו מכל הימים." : "");
        choices.confirm("למחוק את כל " + events.size() + " האירועים?", note, "ביטול", () -> day.show(d), "מחק הכל", true, () -> {
            for (Event e : events) { store.delete(e.id); Reminders.cancel(activity, e.id); }
            home.render(0);
            day.show(d);
            snack.show("נמחקו " + events.size() + " אירועים", () -> {
                for (Event e : events) { store.restore(e); Reminders.schedule(activity, e); }
                home.render(0);
                if (sheet.isShowing()) day.refresh();
            });
        });
    }

    // ---------- notification permission (Android 13+) ----------
    private void askNotificationPermission(Event e) {
        if (e.reminder == 0) return;
        Reminders.ensureChannel(activity);
        if (android.os.Build.VERSION.SDK_INT >= 33 && activity.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[] {android.Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }
}
