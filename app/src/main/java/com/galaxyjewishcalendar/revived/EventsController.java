package com.galaxyjewishcalendar.revived;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Typeface;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.galaxyjewishcalendar.revived.events.Ics;
import com.galaxyjewishcalendar.revived.ui.Colors;
import com.galaxyjewishcalendar.revived.ui.Ui;
import com.galaxyjewishcalendar.revived.ui.Widgets;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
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
import com.galaxyjewishcalendar.revived.ui.Type;
import com.galaxyjewishcalendar.revived.zmanim.RestTimes;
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

            @Override public String silence(Event e, LocalDate d) {
                com.kosherjava.zmanim.util.GeoLocation where = home.place();
                return e.silentOn(d, Today.zone(), RestTimes.in(where)) ? RestTimes.name(e.alertMillis(d, Today.zone()), where) : "";
            }
        });
    }

    // ---------- entry points ----------
    java.util.List<Event> eventsOn(LocalDate d) { return store.on(d); }

    java.util.List<Event> allEvents() { return store.all(); }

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
        Motion.riseIn(activity, form, root.getHeight());
    }

    private void closeForm(LocalDate reopenDay) {
        formOpen = false;
        Motion.riseOut(activity, form, root.getHeight());
        if (reopenDay != null) day.show(reopenDay);
    }

    private final EventForm.Callbacks formCallbacks = new EventForm.Callbacks() {
        @Override public void pickDate(String title, LocalDate current, LocalDate min, Consumer<LocalDate> done) {
            picker.show(title, home.mode(), current, Today.date(), min, done);
        }

        @Override public void pickTime(String title, int minutes, java.util.function.IntConsumer done) { timeSheet.show(title, minutes, done); }

        @Override public void pickRepeat(Event e, int selected, java.util.function.IntConsumer done) {
            choices.options("חזרה", EventForm.repeatItems(e, hebrewFirst()), selected, done::accept);
        }

        @Override public com.kosherjava.zmanim.util.GeoLocation place() { return home.place(); }

        @Override public boolean hebrewFirst() { return home.mode() == Mode.HEBREW; }

        @Override public void showNext(ChoiceSheets.Pager next) {
            choices.pages("האירועים הבאים", "לפי הבחירות הנוכחיות", next, 10, "להציג עוד", "אין עוד אירועים");
        }

        @Override public void confirmShabbat(Runnable allow) { choices.confirmShabbat(allow); }

        @Override public void pickReminder(Event e, java.util.function.IntConsumer done) {
            choices.options("תזכורת", Event.REMINDER_LABEL, e.reminder, done::accept);
        }

        @Override public void save(Event e, boolean isNew) {
            if (isNew) store.insert(e); else store.update(e);
            boolean armed = Reminders.schedule(activity, e);
            askNotificationPermission(e);
            closeForm(null);
            returnToDay = null;
            if (isNew || e.repeat == Event.Repeat.ONCE) home.goTo(e.start.equals(home.civilDate()) ? home.selectedDate() : e.start); // an event for tonight keeps the card on tonight
            else home.render(0);
            snack.show(!armed ? "האירוע נשמר, אבל לא נקבעה לו תזכורת (יותר מדי תזכורות)"
                    : e.reminderMissed(Today.millis(), Today.zone()) ? "האירוע נשמר, אבל זמן התזכורת כבר עבר" : "האירוע נשמר", null);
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
        offerUndo("נמחק: " + label, () -> {
            store.restore(e);
            Reminders.schedule(activity, e);
            home.render(0);
        });
    }

    private static final int MAX_UNDO = 5;
    private static final long UNDO_MS = 30_000;

    private static final class Undo {
        final String msg;
        final Runnable restore;
        final long at = android.os.SystemClock.elapsedRealtime(); // monotonic: a changed phone clock must not keep or kill an undo
        Undo(String msg, Runnable restore) { this.msg = msg; this.restore = restore; }
    }

    private final java.util.ArrayDeque<Undo> undos = new java.util.ArrayDeque<>(); // newest first

    /** "Deleted" message with an Undo button. Earlier deletions stay undoable: after each undo the message of the one before comes back (up to 5, for 30 s). */
    private void offerUndo(String msg, Runnable restore) {
        undos.push(new Undo(msg, restore));
        while (undos.size() > MAX_UNDO) undos.removeLast();
        showUndo();
    }

    private Runnable onRestored = () -> { };

    /** Run when a deleted event is brought back. */
    void setOnRestored(Runnable r) { onRestored = r; }

    private void showUndo() {
        if (undos.isEmpty() || android.os.SystemClock.elapsedRealtime() - undos.peek().at > UNDO_MS) { undos.clear(); return; } // older ones are older still
        Undo u = undos.peek();
        snack.show(u.msg, () -> {
            undos.pop();
            u.restore.run();
            day.refresh();
            onRestored.run();
            showUndo();
        }, sheet.isShowing());
    }

    private void confirmDeleteAll(List<Event> events, LocalDate d) {
        boolean series = false;
        for (Event e : events) if (e.repeat != Event.Repeat.ONCE) series = true;
        String note = series ? "\u26A0\uFE0E אזהרה: גם אירועים חוזרים ימחקו!" : ""; // U+FE0E after the sign keeps it plain, not the colour emoji
        choices.confirm("למחוק את כל " + events.size() + " האירועים?", note, "ביטול", () -> day.show(d), "מחק הכל", true, () -> {
            for (Event e : events) { store.delete(e.id); Reminders.cancel(activity, e.id); }
            home.render(0);
            day.show(d);
            offerUndo("נמחקו " + events.size() + " אירועים", () -> {
                for (Event e : events) { store.restore(e); Reminders.schedule(activity, e); }
                home.render(0);
            });
        });
    }

    // ---------- ⋮ menu ----------
    void openMenu(Runnable agenda, Runnable learning, Runnable goToDate, Runnable settings) {
        LinearLayout b = sheet.body();
        b.removeAllViews();
        b.addView(menuRow(R.drawable.ic_search, "סדר יום וחיפוש", "חגים, פרשיות והאירועים שלי", () -> { sheet.dismiss(); agenda.run(); }));
        b.addView(menuRow(R.drawable.ic_book, "לימוד יומי", "דף יומי, משנה, רמב״ם ועוד, לפי היום שנבחר", () -> { sheet.dismiss(); learning.run(); }));
        b.addView(menuRow(R.drawable.ic_date, "מעבר לתאריך", null, () -> { sheet.dismiss(); goToDate.run(); }));
        b.addView(Widgets.divider(activity));
        b.addView(menuRow(R.drawable.ic_settings, "הגדרות", null, () -> { sheet.dismiss(); settings.run(); }));
        sheet.show();
    }

    private View menuRow(int icon, String label, String help, Runnable click) {
        LinearLayout r = Widgets.row(activity);
        r.setMinimumHeight(Ui.dpi(activity, 60));
        r.setPadding(Ui.dpi(activity, 8), Ui.dpi(activity, 6), Ui.dpi(activity, 8), Ui.dpi(activity, 6));
        r.setBackground(Ui.ripple(activity, 0x00000000, 16));
        r.setClickable(true);
        r.setOnClickListener(v -> click.run());
        r.addView(Widgets.icon(activity, icon, Colors.PRIMARY, 40));
        LinearLayout t = Widgets.column(activity);
        TextView l = Widgets.text(activity, Type.TITLE, Colors.ON_SURFACE, Widgets.bold());
        l.setText(label);
        t.addView(l);
        if (help != null) {
            TextView h = Widgets.text(activity, Type.SMALL, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
            h.setText(help);
            t.addView(h);
        }
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        tp.setMarginStart(Ui.dpi(activity, 8));
        r.addView(t, tp);
        r.setContentDescription(label + (help == null ? "" : ", " + help));
        return r;
    }

    // ---------- .ics export / import ----------
    private static final int REQ_EXPORT = 10, REQ_IMPORT = 11;
    /** An import reads at most this much, and keeps at most this many new events (a bigger file would freeze the phone). */
    private static final int MAX_IMPORT_BYTES = 8 * 1024 * 1024, MAX_IMPORT_EVENTS = 10000; // a Hebrew repeat exported for years is many separate events
    private String pendingExport;

    void startExport() {
        List<Event> all = store.all();
        if (all.isEmpty()) { snack.show("אין אירועים לייצוא", null); return; }
        exportSheet(all, 0, 10);
    }

    private static int horizonMonths(int choice, int years) { return choice == 0 ? 30 : choice == 1 ? 120 : years * 12; }

    private void exportSheet(List<Event> all, int choice, int years) {
        LinearLayout b = sheet.body();
        b.removeAllViews();
        TextView title = Widgets.text(activity, Type.HEADING, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
        title.setText("ייצוא אירועים");
        Ui.heading(title);
        b.addView(title);
        Widgets.gap(activity, b, 8);
        TextView n = Widgets.text(activity, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
        n.setText(all.size() == 1 ? "אירוע אחד" : all.size() + " אירועים");
        b.addView(n);
        if (Ics.hasHebrewRepeat(all)) {
            Widgets.gap(activity, b, 12);
            TextView why = Widgets.text(activity, Type.BODY, Colors.ON_SURFACE_VARIANT, Typeface.DEFAULT);
            why.setText("בלוחות שנה אחרים אין חזרה לפי לוח עברי. לכן כל חזרה כזו תיווצר כאירועים נפרדים, לתקופה שתבחר:");
            why.setLineSpacing(0, 1.15f);
            b.addView(why);
            Widgets.gap(activity, b, 8);
            b.addView(Widgets.optionRow(activity, "30 חודשים", "ברירת מחדל", choice == 0, () -> exportSheet(all, 0, years)));
            b.addView(Widgets.optionRow(activity, "10 שנים", "", choice == 1, () -> exportSheet(all, 1, years)));
            b.addView(Widgets.optionRow(activity, "מותאם אישית (1–100 שנים)", choice == 2 ? years + " שנים" : "", choice == 2, () -> exportSheet(all, 2, years)));
            if (choice == 2) b.addView(yearsStepper(all, years));
            Widgets.gap(activity, b, 10);
            int copies = Ics.totalCopies(all, horizonMonths(choice, years));
            TextView count = Widgets.text(activity, Type.BODY, Colors.PRIMARY, Widgets.bold());
            count.setText("ייווצרו " + copies + " אירועים נפרדים (לא חזרה אחת)");
            count.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            b.addView(count);
        }
        Widgets.gap(activity, b, 18);
        LinearLayout actions = Widgets.row(activity);
        TextView cancel = Widgets.outline(activity, "ביטול", Colors.ON_SURFACE, 52);
        cancel.setOnClickListener(v -> sheet.dismiss());
        actions.addView(cancel, Widgets.weight(activity, 1, 52, 5));
        TextView go = Widgets.primary(activity, "ייצוא", 52);
        go.setOnClickListener(v -> {
            pendingExport = Ics.write(all, horizonMonths(choice, years), java.time.Instant.now());
            sheet.dismiss();
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("text/calendar").putExtra(Intent.EXTRA_TITLE, "events.ics");
            activity.startActivityForResult(i, REQ_EXPORT);
        });
        actions.addView(go, Widgets.weight(activity, 1, 52, 5));
        b.addView(actions);
        sheet.show();
    }

    private View yearsStepper(List<Event> all, int years) {
        LinearLayout row = Widgets.row(activity);
        row.setPadding(Ui.dpi(activity, 4), Ui.dpi(activity, 4), Ui.dpi(activity, 4), Ui.dpi(activity, 4));
        int[] steps = {-5, -1, 1, 5};
        for (int i = 0; i < 4; i++) {
            if (i == 2) {
                TextView num = Widgets.text(activity, Type.LARGE, Colors.ON_SURFACE, Typeface.DEFAULT_BOLD);
                num.setText(String.valueOf(years));
                num.setGravity(android.view.Gravity.CENTER);
                num.setBackground(Ui.round(activity, Colors.SURFACE, 28));
                num.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
                LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(Ui.dpi(activity, 84), Ui.dpi(activity, 56));
                np.setMargins(Ui.dpi(activity, 4), 0, Ui.dpi(activity, 4), 0);
                row.addView(num, np);
            }
            int step = steps[i], target = Math.max(1, Math.min(100, years + step));
            TextView bt = Widgets.outline(activity, (step > 0 ? "+" : "−") + Math.abs(step), Colors.ON_SURFACE, 48);
            bt.setTextDirection(View.TEXT_DIRECTION_LTR);
            bt.setContentDescription((step > 0 ? "הוסף " : "הפחת ") + Math.abs(step) + (Math.abs(step) == 1 ? " שנה" : " שנים"));
            bt.setOnClickListener(v -> exportSheet(all, 2, target));
            row.addView(bt, Widgets.weight(activity, 1, 48, 2));
        }
        return row;
    }

    void startImport() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*")
                .putExtra(Intent.EXTRA_MIME_TYPES, new String[] {"text/calendar", "text/x-vcalendar", "application/ics", "application/octet-stream"});
        activity.startActivityForResult(i, REQ_IMPORT);
    }

    /** Result of the file pickers; true when handled here. */
    boolean onActivityResult(int request, int result, Intent data) {
        if (request != REQ_EXPORT && request != REQ_IMPORT) return false;
        if (result != Activity.RESULT_OK || data == null || data.getData() == null) { pendingExport = null; return true; }
        if (request == REQ_EXPORT && pendingExport == null) { snack.show("השמירה נכשלה", null); return true; } // the app restarted while the picker was open: nothing to write, and the file must not be emptied
        try {
            if (request == REQ_EXPORT) {
                try (OutputStream out = activity.getContentResolver().openOutputStream(data.getData(), "wt")) {
                    out.write(pendingExport.getBytes(StandardCharsets.UTF_8));
                }
                pendingExport = null;
                snack.show("הקובץ נשמר", null);
            } else {
                String text;
                boolean cut;
                try (InputStream in = activity.getContentResolver().openInputStream(data.getData())) {
                    java.io.ByteArrayOutputStream buf = new java.io.ByteArrayOutputStream();
                    byte[] chunk = new byte[8192];
                    int n;
                    while ((n = in.read(chunk)) > 0 && buf.size() < MAX_IMPORT_BYTES) buf.write(chunk, 0, n);
                    cut = buf.size() >= MAX_IMPORT_BYTES;
                    text = buf.toString("UTF-8");
                }
                importText(text, cut);
            }
        } catch (Exception ex) {
            snack.show(request == REQ_EXPORT ? "השמירה נכשלה" : "לא הצלחתי לקרוא את הקובץ", null);
        }
        return true;
    }

    /** What makes two events the same one when a file is imported twice. */
    private static String key(Event e) { return String.join("|", e.title, e.start.toString(), e.end.toString(), String.valueOf(e.startMin), String.valueOf(e.endMin), e.repeat.name(), String.valueOf(e.days)); }

    private void importText(String text, boolean cut) {
        Ics.Imported r = Ics.read(text, java.time.ZoneId.systemDefault());
        java.util.Set<String> known = new java.util.HashSet<>();
        for (Event x : store.all()) known.add(key(x));
        List<Event> fresh = new java.util.ArrayList<>();
        int dups = 0, over = 0;
        for (Event e : r.events) {
            if (fresh.size() >= MAX_IMPORT_EVENTS) { over++; continue; }
            if (!known.add(key(e))) { dups++; continue; }
            fresh.add(e);
        }
        store.insertAll(fresh);
        boolean armed = fresh.isEmpty() || Reminders.scheduleAll(activity); // one pass for all: the soonest are armed, the rest wait for the refill
        for (Event e : fresh) if (e.reminder > 0) { askNotificationPermission(e); break; }
        home.render(0);
        StringBuilder msg = new StringBuilder("יובאו " + fresh.size() + " אירועים");
        if (dups > 0) msg.append(" · ").append(dups).append(" כבר היו");
        if (r.simplifiedRepeats > 0) msg.append(" · ").append(r.simplifiedRepeats).append(" חזרות לא יובאו במדויק");
        if (r.skipped > 0) msg.append(" · ").append(r.skipped).append(" אירועים מבוטלים או משונים דולגו");
        if (r.unreadable > 0) msg.append(" · ").append(r.unreadable).append(" לא נקראו");
        if (over > 0) msg.append(" · ").append(over).append(" לא יובאו (מעל ").append(MAX_IMPORT_EVENTS).append(")");
        if (cut) msg.append(" · הקובץ גדול מדי, נקרא רק תחילתו");
        if (!armed) msg.append(" · לא לכל האירועים נקבעה תזכורת (יותר מדי)");
        snack.show(msg.toString(), null);
    }

    /** Shows a message on the bar (for other controllers' notices, such as reminders that could not be armed). */
    void showMessage(String text) { snack.show(text, null); }

    // ---------- notification permission (Android 13+) ----------
    private void askNotificationPermission(Event e) {
        if (e.reminder == 0) return;
        Reminders.ensureChannel(activity);
        if (android.os.Build.VERSION.SDK_INT >= 33 && activity.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            activity.requestPermissions(new String[] {android.Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }
}
