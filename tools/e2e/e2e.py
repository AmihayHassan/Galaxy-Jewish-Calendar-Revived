"""On-device end-to-end tests. Needs one phone on adb with the debug APK installed.

  python tools/e2e/e2e.py              all quick tests
  python tools/e2e/e2e.py t06 t12      only those
  python tools/e2e/e2e.py --slow       also the slow ones (reminder fires, monkey)
  python tools/e2e/e2e.py --list

Prints one PASS/FAIL line per test. A failing test leaves out/<id>.png and out/<id>.txt (screen dump). Exit code 1 on any failure.
Titles typed into the app are ASCII (adb limitation).
"""
import datetime, json, sys, time, traceback
import lib
from lib import (tap, tap_xy, wait, has, find, screen, back, start, type_text, hide_keyboard, swipe, sh, adb, Fail, PKG)

TESTS = []


def test(slow=False):
    def deco(fn):
        TESTS.append((fn.__name__, fn, slow))
        return fn
    return deco


def ok(cond, msg):
    if not cond:
        raise Fail(msg)


# ---------- helpers ----------
GREG_MONTHS = ["ינואר", "פברואר", "מרץ", "אפריל", "מאי", "יוני", "יולי", "אוגוסט", "ספטמבר", "אוקטובר", "נובמבר", "דצמבר"]


def cell_label(d):
    return f"{d.day} ב{GREG_MONTHS[d.month - 1]} {d.year}"


def clear_field(label, value):
    tap(label, exact=True)
    sh("input keyevent KEYCODE_MOVE_END")
    sh("input keyevent " + " ".join(["KEYCODE_DEL"] * 12))
    type_text(value)


def set_time(row_label, hh, mm):
    tap(row_label, exact=True)
    wait("אישור")
    clear_field("שעה", f"{hh:02d}")
    clear_field("דקות", f"{mm:02d}")
    hide_keyboard()
    tap("אישור", exact=True)
    time.sleep(0.5)


def new_event(title, repeat=None, reminder=None, save=True):
    """repeat: label start e.g. 'יומי'; reminder: label e.g. 'שעה לפני'."""
    tap("אירוע חדש")
    wait("שמירה")
    time.sleep(0.8)
    if title:
        tap("הקלדת כותרת")
        type_text(title)
        hide_keyboard()
    if repeat:
        tap("חד-פעמי", exact=True)
        wait("מדי שנה")
        tap(repeat)
        time.sleep(0.5)
        if has("חזרה", exact=True) and has("מדי שנה"):  # sheet still open (calendar-specific rows)
            back()
    if reminder:
        tap("בזמן האירוע", exact=True)
        time.sleep(0.5)
        tap(reminder)
        time.sleep(0.5)
    if save:
        tap("שמירה", exact=True)
        time.sleep(0.8)


def open_day():
    tap("אירועי היום", exact=True)
    time.sleep(0.9)


def close_day():
    if has("סגירה"):
        tap("סגירה")
    else:
        back()
    time.sleep(0.5)


def no_crash():
    c = lib.crashes()
    ok(not c, "app crashed:\n" + c[-600:])
    ok(lib.alive(), "app process is gone")


# ---------- tests ----------
@test()
def t01_launch():
    start(clear=True)
    for l in ("זמני היום", "אירועי היום", "עוד", "חודש קדימה", "אירוע חדש"):
        ok(has(l), f"home is missing {l!r}")
    lib.today_cell()


@test()
def t02_month_year_nav():
    start(clear=True)
    tap("חודש קדימה")
    ok(not has(", היום"), "today still visible one month ahead")
    tap("חזרה להיום")
    lib.today_cell()
    tap("שנה אחורה")
    ok(not has(", היום"), "today visible a year back")
    tap("חזרה להיום")
    lib.today_cell()
    tap("שנה קדימה")
    tap("חזרה להיום")
    lib.today_cell()


@test()
def t03_month_swipe():
    start(clear=True)
    before = {n.desc for n in screen() if "2026" in n.desc}
    swipe(200, 1300, 1000, 1300)
    after = {n.desc for n in screen() if "20" in n.desc and "," in n.desc}
    ok(before != after, "grid did not change after swiping sideways")
    swipe(1000, 1300, 200, 1300)
    swipe(1000, 1300, 200, 1300)
    ok({n.desc for n in screen() if "," in n.desc} != after, "grid did not change after swiping back")


@test()
def t04_gregorian_toggle():
    start(clear=True)
    tap("לועזי", exact=True)
    time.sleep(0.6)
    ok(find("דצמבר", exact=True), "Gregorian month name not shown as the header")
    tap("עברי", exact=True)
    time.sleep(0.6)
    ok(find("כסלו", exact=True), "Hebrew month name not shown after switching back")


@test()
def t05_times_screen():
    start(clear=True)
    tap("זמני היום", exact=True)
    wait("חודש קדימה", gone=True)
    time.sleep(0.8)
    ok(len(screen()) > 8, "times screen looks empty")
    back()
    wait("חודש קדימה")


@test()
def t06_menu_and_settings():
    start(clear=True)
    tap("עוד", exact=True)
    for l in ("מעבר לתאריך", "הגדרות", "ייצוא אירועים", "ייבוא אירועים"):
        wait(l)
    tap("הגדרות", exact=True)
    wait("תצוגת הלוח")
    ok(has("הדלקת נרות בערב שבת"), "candle lighting setting missing")
    back()
    wait("חודש קדימה")


@test()
def t07_go_to_date():
    start(clear=True)
    tap("עוד", exact=True)
    tap("מעבר לתאריך")
    time.sleep(0.8)
    ok(len(screen()) > 5, "date picker looks empty")
    back()
    wait("חודש קדימה")


@test()
def t08_create_event_and_next_row():
    start(clear=True)
    new_event("E2Etest")
    wait("האירוע נשמר", timeout=3)
    time.sleep(3.5)
    ok(has("האירוע הבא: E2Etest"), "next-event row not shown on home")
    open_day()
    ok(has("E2Etest"), "event missing from the day sheet")
    ok(has("לחיצה לעריכה"), "event row not tappable")


@test()
def t09_title_required():
    start(clear=True)
    new_event("", save=True)
    wait("נדרשת כותרת", timeout=3)


@test()
def t10_discard_prompt():
    start(clear=True)
    tap("אירוע חדש")
    wait("שמירה")
    tap("הקלדת כותרת")
    type_text("zzz")
    hide_keyboard()
    tap("סגירה")
    wait("האירוע החדש לא יישמר")
    tap("המשך עריכה")
    wait("שמירה")
    tap("סגירה")
    wait("בטל שינויים")
    tap("בטל שינויים")
    wait("שמירה", gone=True)
    open_day()
    ok(has("אין אירועים ביום זה"), "discarded event was saved anyway")


@test()
def t11_edit_event():
    start(clear=True)
    new_event("E2Etest")
    time.sleep(3.5)
    open_day()
    tap("E2Etest")
    wait("עריכת אירוע")
    clear_field("הקלדת כותרת", "Edited")
    hide_keyboard()
    tap("שמירה", exact=True)
    time.sleep(1)
    ok(has("Edited") and not has("E2Etest"), "title was not changed")


@test()
def t12_delete_and_undo():
    start(clear=True)
    new_event("E2Etest")
    time.sleep(3.5)
    open_day()
    tap("מחק את E2Etest")
    wait("נמחק")
    ok(has("אין אירועים ביום זה"), "day sheet did not show the empty state")
    tap("ביטול", exact=True)
    time.sleep(0.8)
    ok(has("E2Etest"), "undo did not bring the event back")


@test()
def t13_snack_swipe_dismiss():
    start(clear=True)
    new_event("E2Etest")
    time.sleep(3.5)
    open_day()
    tap("מחק את E2Etest")
    n = [n for n in find("נמחק") if n.text][0]
    swipe(900, n.cy, 100, n.cy, 150)
    wait("נמחק", gone=True, timeout=2)
    ok(has("אין אירועים ביום זה"), "sheet closed together with the snack")


@test()
def t14_delete_all():
    start(clear=True)
    new_event("E2Eone")
    time.sleep(3.5)
    open_day()
    tap("אירוע חדש")
    wait("שמירה")
    tap("הקלדת כותרת")
    type_text("E2Etwo")
    hide_keyboard()
    tap("שמירה", exact=True)
    time.sleep(1)
    ok(has("E2Eone") and has("E2Etwo"), "two events not listed")
    tap("מחק את כל האירועים")
    wait("למחוק את כל")
    tap("מחק הכל")
    wait("נמחקו")
    ok(has("אין אירועים ביום זה"), "events left after delete-all")
    tap("ביטול", exact=True)
    time.sleep(0.8)
    ok(has("E2Eone") and has("E2Etwo"), "undo of delete-all did not restore both")


@test()
def t15_repeat_daily_shows_tomorrow():
    start(clear=True)
    new_event("E2Edaily", repeat="יומי")
    time.sleep(3.5)
    tomorrow = datetime.date.today() + datetime.timedelta(days=1)
    tap(cell_label(tomorrow))
    time.sleep(0.5)
    open_day()
    ok(has("E2Edaily"), "daily event missing tomorrow")
    ok(has("חוזר מדי יום"), "repeat text missing in the day sheet")


@test()
def t16_repeat_sheet_all_options():
    start(clear=True)
    tap("אירוע חדש")
    wait("שמירה")
    time.sleep(0.8)
    tap("חד-פעמי", exact=True)
    for l in ("יומי", "שבועי", "לפי לוח עברי", "לפי לוח לועזי"):
        wait(l)
    ok(len(find("מדי חודש")) == 2 and len(find("מדי שנה")) == 2, "monthly/yearly options not shown for both calendars")
    tap("שבועי")
    time.sleep(0.5)
    ok(has("שבועי"), "chosen repeat not shown on the form")


@test()
def t17_reminder_sheet():
    start(clear=True)
    tap("אירוע חדש")
    wait("שמירה")
    time.sleep(0.8)
    tap("בזמן האירוע", exact=True)
    for l in ("ללא", "5 דקות לפני", "15 דקות לפני", "שעה לפני", "יום לפני", "שבוע לפני"):
        wait(l)
    tap("שעה לפני")
    time.sleep(0.5)
    ok(has("שעה לפני", exact=True), "chosen reminder not shown on the form")


@test()
def t18_time_sheet_plus_hour():
    start(clear=True)
    tap("אירוע חדש")
    wait("שמירה")
    time.sleep(0.8)
    before = [n.text for n in screen() if n.desc == "שעת התחלה"][0]
    tap("שעת התחלה", exact=True)
    wait("אישור")
    tap("+שעה")
    tap("אישור", exact=True)
    time.sleep(0.5)
    after = [n.text for n in screen() if n.desc == "שעת התחלה"][0]
    h = (int(before[:2]) + 1) % 24
    ok(after == f"{h:02d}{before[2:]}", f"start time {before} -> {after}, expected hour {h:02d}")


@test()
def t19_end_before_start_rejected():
    start(clear=True)
    tap("אירוע חדש")
    wait("שמירה")
    time.sleep(0.8)
    tap("הקלדת כותרת")
    type_text("E2Ebad")
    hide_keyboard()
    set_time("שעת התחלה", 10, 0)
    set_time("שעת סיום", 9, 0)
    tap("שמירה", exact=True)
    wait("שעת הסיום מוקדמת מההתחלה", timeout=3)


@test()
def t20_persists_after_restart():
    start(clear=True)
    new_event("E2Epersist")
    time.sleep(3.5)
    start(clear=False)
    time.sleep(1)
    ok(has("E2Epersist"), "event gone after restarting the app")


@test()
def t21_alarm_scheduled():
    start(clear=True)
    new_event("E2Ealarm", repeat="יומי", reminder="5 דקות לפני")
    time.sleep(3.5)
    out = sh("dumpsys alarm")
    ok(PKG in out, "no alarm registered for the app after saving an event with a reminder")


@test()
def t22_export_empty_and_repeat_dialog():
    start(clear=True)
    tap("עוד", exact=True)
    tap("ייצוא אירועים")
    wait("אין אירועים לייצוא", timeout=3)
    time.sleep(3.5)
    new_event("E2Eheb", repeat="מדי חודש")  # first match = Hebrew monthly
    time.sleep(3.5)
    tap("עוד", exact=True)
    tap("ייצוא אירועים")
    time.sleep(1)
    ok(has("חזרה לפי לוח עברי"), "Hebrew-repeat export explanation missing")
    ok(has("30 חודשים") and has("10 שנים"), "horizon options missing")
    tap("ביטול", exact=True)
    wait("חודש קדימה")


@test()
def t23_export_import_open_picker():
    start(clear=True)
    new_event("E2Eexp")
    time.sleep(3.5)
    for item in ("ייצוא אירועים", "ייבוא אירועים"):
        tap("עוד", exact=True)
        tap(item)
        time.sleep(2)
        focus = sh("dumpsys window | grep mCurrentFocus")
        ok("documentsui" in focus.lower() or "filepicker" in focus.lower() or PKG not in focus, f"{item}: no system file picker opened ({focus.strip()})")
        back()
        time.sleep(1)
        start(clear=False)


@test()
def t24_large_font_and_display():
    try:
        sh("settings put system font_scale 1.5")
        start(clear=True)
        tap("אירוע חדש")
        wait("שמירה")
        time.sleep(1)
        save = [n for n in screen() if n.text == "שמירה"][0]
        ok(0 <= save.box[0] and save.box[2] <= 1272 and 0 < save.box[3] <= 2772, f"Save button off screen at 150% font: {save.box}")
        back()
        time.sleep(0.5)
    finally:
        sh("settings put system font_scale 1.0")


@test()
def t25_settings_toggles_no_crash():
    start(clear=True)
    tap("עוד", exact=True)
    tap("הגדרות", exact=True)
    wait("תצוגת הלוח")
    for l in ("הצג גם את התאריך הלועזי", "הצג גם את התאריך העברי", "נקודה", "לא להציג", "השם כתוב בתוך היום"):
        if has(l):
            tap(l)
            time.sleep(0.3)
    back()
    wait("חודש קדימה")
    no_crash()


@test(slow=True)
def t90_reminder_fires():
    start(clear=True)
    now = datetime.datetime.now() + datetime.timedelta(minutes=2)
    tap("אירוע חדש")
    wait("שמירה")
    time.sleep(0.8)
    tap("הקלדת כותרת")
    type_text("E2Efire")
    hide_keyboard()
    set_time("שעת התחלה", now.hour, now.minute)
    set_time("שעת סיום", min(now.hour + 1, 23), now.minute)
    tap("שמירה", exact=True)
    time.sleep(2)
    sh("input keyevent KEYCODE_HOME")
    end = time.time() + 200
    while time.time() < end:
        if "E2Efire" in sh("dumpsys notification --noredact"):
            return
        time.sleep(10)
    raise Fail("no notification with the event title within ~3 minutes")


@test(slow=True)
def t91_monkey():
    start(clear=True)
    out = sh(f"monkey -p {PKG} --throttle 120 --pct-syskeys 0 --pct-appswitch 0 --pct-nav 0 --pct-majornav 0 -s 7 1500", timeout=300)
    start(clear=False)  # monkey may end outside the app; bring it back before anything else clicks
    no_crash()
    ok("Monkey finished" in out or "// Monkey" in out, "monkey did not finish: " + out[-200:])


# ---------- runner ----------
def main(argv):
    if "--list" in argv:
        for n, f, s in TESTS:
            print(n, "(slow)" if s else "")
        return 0
    slow = "--slow" in argv
    names = [a for a in argv if not a.startswith("--")]
    chosen = [(n, f) for n, f, s in TESTS if (names and any(n.startswith(x) for x in names)) or (not names and (slow or not s))]
    results = []
    for n, f in chosen:
        t0 = time.time()
        try:
            f()
            no_crash()
            results.append((n, "PASS", ""))
            print(f"PASS {n} ({time.time() - t0:.0f}s)")
        except Exception as e:  # noqa
            msg = (str(e) or e.__class__.__name__).strip().splitlines()[0][:200]
            if not isinstance(e, Fail):
                msg = f"{e.__class__.__name__}: {msg} @ {traceback.extract_tb(e.__traceback__)[-1].lineno}"
            try:
                lib.snap(n)
            except Exception:  # noqa
                pass
            results.append((n, "FAIL", msg))
            print(f"FAIL {n}: {msg}  [out/{n}.png, out/{n}.txt]")
    failed = [r for r in results if r[1] == "FAIL"]
    print(f"\n{len(results) - len(failed)}/{len(results)} passed")
    with open(lib.OUT + "/results.json", "w", encoding="utf8") as fh:
        json.dump(results, fh, ensure_ascii=False, indent=1)
    return 1 if failed else 0


if __name__ == "__main__":
    sys.stdout.reconfigure(encoding="utf8")
    sys.exit(main(sys.argv[1:]))
