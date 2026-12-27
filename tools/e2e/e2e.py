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


def clear_field(label, value, index=0, select_all=False):
    """select_all: the field selects all its text when tapped (time fields), so typing replaces it. Deleting there would also trip the
    "backspace in an empty minute field goes back to the hour" rule."""
    tap(label, exact=True, index=index)
    if not select_all:
        sh("input keyevent KEYCODE_MOVE_END")
        sh("input keyevent " + " ".join(["KEYCODE_DEL"] * 12))
    type_text(value)


def set_time(row_label, hh, mm):
    tap(row_label + ", ")  # the box says its time after the name
    wait("אישור")
    clear_field("שעה", f"{hh:02d}", select_all=True)
    clear_field("דקות", f"{mm:02d}", select_all=True)
    hide_keyboard()
    tap("אישור", exact=True)
    time.sleep(0.5)


def clear_snack():
    """A message bar swallows taps under it. Wait for it to go (3 s) instead of tapping its close button: a dump takes 2 s, so the bar may be gone by then and the tap would hit what is under it."""
    if any(n.desc == "סגור הודעה" for n in screen(1)):
        wait("סגור הודעה", gone=True, timeout=8)


def new_event(title, repeat=None, reminder=None, save=True):
    """repeat: label start e.g. 'יומי'; reminder: label e.g. 'שעה לפני'."""
    clear_snack()
    tap("אירוע חדש")
    wait("שמירה")
    time.sleep(0.8)
    if title:
        tap("הקלדת כותרת")
        type_text(title)
    hide_keyboard()
    if repeat:
        tap("חד-פעמי", exact=True)
        wait("לפי לוח עברי")
        if not has(repeat):  # inside a collapsed group: the Hebrew one
            tap("לפי לוח עברי")
            time.sleep(0.6)
        tap(repeat)
        time.sleep(0.5)
        if has("חזרה", exact=True) and has("לפי לוח לועזי"):  # sheet still open (calendar-specific rows)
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
    if any(n.desc == "היום הקודם" for n in screen(1)):
        return  # already open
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


def settings(page):
    tap("עוד", exact=True)
    tap("הגדרות", exact=True)
    tap(page + ", ")
    time.sleep(0.5)


# ---------- tests ----------
@test()
def t01_launch():
    start(clear=True)
    for l in ("זמני היום", "אירועי היום", "עוד", "חודש קדימה", "אירוע חדש"):
        ok(has(l), f"home is missing {l!r}")
    lib.today_cell()


@test()
def t01b_week_portion_pill():
    """The week's Torah portion is a pill at the top of the home card: there on opening, not a button, and a swipe that starts on it still moves the day."""
    start(clear=True)
    pill = [n for n in screen() if n.text.startswith("שבוע פרשת")]
    ok(pill, "the week's portion pill is not on the home card")
    ok(not pill[0].clickable, "the portion pill must not be a button")
    ok(lib.today_cell(), "today is not selected")
    swipe(200, pill[0].cy, 900, pill[0].cy)  # a drag along the pill's row, outside the pill itself
    time.sleep(0.6)
    ok(not [n for n in screen() if "היום, נבחר" in n.desc], "swiping from the pill's row did not move the day")
    no_crash()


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
    headers = lambda: {n.text for n in screen() if n.clickable and n.text}  # the toggle, the month and the year
    hebrew = headers()
    tap("לועזי", exact=True)
    time.sleep(0.6)
    ok(find("דצמבר", exact=True), "Gregorian month name not shown as the header")
    tap("עברי", exact=True)
    time.sleep(0.6)
    ok(headers() == hebrew, "Hebrew month and year not back after switching back")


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
def t05b_times_card_now_line_and_pull_down():
    start(clear=True)
    tap("זמני היום", exact=True)
    wait("עכשיו", timeout=6)  # the card opens already scrolled to the now line
    ok(has("סגירה", exact=True), "close button missing")
    title = find("זמני היום", exact=True)
    ok(title, "card title missing")
    x, y = title[0].cx, title[0].cy
    swipe(x, y, x, y + 1400, 150)  # a pull down on the title closes the card
    wait("חודש קדימה")
    ok(not has("עכשיו"), "card still open after the pull")


@test()
def t06_menu_and_settings():
    start(clear=True)
    tap("עוד", exact=True)
    for l in ("מעבר לתאריך", "הגדרות", "סדר יום וחיפוש", "לימוד יומי"):
        wait(l)
    tap("הגדרות", exact=True)
    tap("שבת וחג, ")
    wait("הדלקת נרות בערב שבת")
    back()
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
    time.sleep(0.3)
    open_day()
    tap("לחיצה לעריכה")  # the whole row, not the title text inside it
    wait("עריכת אירוע")
    clear_field("כותרת", "Edited", index=1)  # [0] is the label above the field
    hide_keyboard()
    tap("שמירה", exact=True)
    time.sleep(1)
    ok(has("Edited") and not has("E2Etest"), "title was not changed")


@test()
def t12_delete_and_undo():
    start(clear=True)
    new_event("E2Etest")
    time.sleep(0.3)
    open_day()
    tap("מחק את E2Etest")
    nodes = lib.wait_nodes("נמחק")  # one dump only: the bar is short-lived
    ok(any("אין אירועים ביום זה" in n.text for n in nodes), "day sheet did not show the empty state")
    undo = [n for n in nodes if n.text == "ביטול"]
    ok(undo, "no undo button")
    tap_xy(undo[-1].cx, undo[-1].cy)
    time.sleep(0.8)
    ok(has("E2Etest"), "undo did not bring the event back")


@test()
def t13_snack_swipe_dismiss():
    start(clear=True)
    new_event("E2Etest")
    time.sleep(0.3)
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
    time.sleep(0.3)
    open_day()
    tap("אירוע חדש")
    wait("שמירה")
    tap("הקלדת כותרת")
    type_text("E2Etwo")
    hide_keyboard()
    tap("שמירה", exact=True)
    time.sleep(1)
    if not has("מחק את כל האירועים"):
        open_day()
    ok(has("E2Eone") and has("E2Etwo"), "two events not listed")
    tap("מחק את כל האירועים")
    wait("למחוק את כל")
    tap("מחק הכל")
    nodes = lib.wait_nodes("נמחקו")
    ok(any("אין אירועים ביום זה" in n.text for n in nodes), "events left after delete-all")
    undo = [n for n in nodes if n.text == "ביטול"]
    ok(undo, "no undo button after delete-all")
    tap_xy(undo[-1].cx, undo[-1].cy)
    time.sleep(0.8)
    ok(has("E2Eone") and has("E2Etwo"), "undo of delete-all did not restore both")


@test()
def t15_repeat_daily_shows_tomorrow():
    start(clear=True)
    new_event("E2Edaily", repeat="יומי")
    time.sleep(0.3)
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
    hide_keyboard()
    tap("חד-פעמי", exact=True)
    for l in ("יומי", "שבועי", "לפי לוח עברי", "לפי לוח לועזי"):
        wait(l)
    for group in ("לפי לוח עברי", "לפי לוח לועזי"):
        tap(group)
        time.sleep(0.6)
        ok(has("מדי חודש") and has("מדי שנה"), f"monthly/yearly options not shown under {group}")
    tap("שבועי")
    time.sleep(0.5)
    ok(has("שבועי"), "chosen repeat not shown on the form")


@test()
def t17_reminder_sheet():
    start(clear=True)
    tap("אירוע חדש")
    wait("שמירה")
    time.sleep(0.8)
    hide_keyboard()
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
    hide_keyboard()
    start_time = lambda: [n.desc for n in screen() if n.desc.startswith("שעת התחלה, ")][0][-5:]
    before = start_time()
    tap("שעת התחלה, ")
    wait("אישור")
    tap("+שעה")
    tap("אישור", exact=True)
    time.sleep(0.5)
    after = start_time()
    h = (int(before[:2]) + 1) % 24
    ok(after == f"{h:02d}{before[2:]}", f"start time {before} -> {after}, expected hour {h:02d}")


@test()
def t19_end_before_start_rolls_to_next_day():
    start(clear=True)
    tap("אירוע חדש")
    wait("שמירה")
    time.sleep(0.8)
    tap("הקלדת כותרת")
    type_text("E2Ebad")
    hide_keyboard()
    set_time("שעת התחלה", 10, 0)
    set_time("שעת סיום", 9, 0)
    wait("למחרת", timeout=3)           # 10:00 to 09:00 means 09:00 the next day, so the form never holds an end before the start
    set_time("שעת סיום", 11, 0)
    wait("למחרת", gone=True, timeout=3)  # a later time on the same day again


@test()
def t20_persists_after_restart():
    start(clear=True)
    new_event("E2Epersist")
    time.sleep(0.3)
    start(clear=False)
    time.sleep(1)
    ok(has("E2Epersist"), "event gone after restarting the app")


@test()
def t21_alarm_scheduled():
    start(clear=True)
    new_event("E2Ealarm", repeat="יומי", reminder="5 דקות לפני")
    time.sleep(0.3)
    out = sh("dumpsys alarm")
    ok(PKG in out, "no alarm registered for the app after saving an event with a reminder")


@test()
def t22_export_empty_and_repeat_dialog():
    start(clear=True)
    settings("גיבוי ושחזור אירועים")
    tap("ייצוא אירועים")
    wait("אין אירועים לייצוא", timeout=3)
    time.sleep(0.3)
    back()
    back()
    new_event("E2Eheb", repeat="מדי חודש")  # first match = Hebrew monthly
    time.sleep(0.3)
    settings("גיבוי ושחזור אירועים")
    tap("ייצוא אירועים")
    time.sleep(1)
    ok(has("חזרה לפי לוח עברי"), "Hebrew-repeat export explanation missing")
    ok(has("30 חודשים") and has("10 שנים"), "horizon options missing")
    tap("ביטול", exact=True)
    back()
    back()
    wait("חודש קדימה")


@test()
def t23_export_import_open_picker():
    start(clear=True)
    new_event("E2Eexp")
    time.sleep(0.3)
    for item in ("ייצוא אירועים", "ייבוא אירועים"):
        settings("גיבוי ושחזור אירועים")
        tap(item)
        time.sleep(1)
        if item == "ייצוא אירועים":
            tap("ייצוא", exact=True)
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
    settings("תצוגה")
    wait("תצוגת הלוח")
    for l in ("הצג גם את התאריך הלועזי", "הצג גם את התאריך העברי", "נקודה", "לא להציג", "השם כתוב בתוך היום"):
        if has(l):
            tap(l)
            time.sleep(0.3)
    back()
    back()
    wait("חודש קדימה")
    no_crash()


SHORT_HE = "פגישה עם רופא המשפחה"
LONG_HE = "ארוחת ערב משפחתית גדולה לכבוד יום הולדת שמונים של סבתא רחל בבית הוריי בירושלים עם כל הדודים הדודות בני הדודים והילדים ואחרי זה עוגה וקפה ושירים " * 2
NO_SPACES = "א" * 600
MIXED = "Meeting עם John בשעה 15:30 ✓ (חשוב!) 😀"


def seed_names():
    lib.seed([(SHORT_HE, 600, 660, 0, 0), (LONG_HE, 700, 760, 0, 0), (NO_SPACES, 800, 860, 0, 0), (MIXED, 900, 960, 0, 1)])
    # a fixed morning: after nightfall the app is already on the next day, without these events
    start(clear=False, extra=f"--es fakeDate {datetime.date.today()}T09:00")


def on_screen(label_part=""):
    bad = [n for n in screen() if (label_part in n.text or label_part in n.desc) and (n.box[0] < -5 or n.box[2] > 1277 or n.box[3] > 2777)]
    ok(not bad, f"view sticks out of the screen: {bad[:2]}")


@test()
def t26_hebrew_and_long_titles_home_and_day_sheet():
    start(clear=True)
    seed_names()
    on_screen()
    ok(has("לחיצה לפתיחת כל האירועים"), "next-event row missing")
    open_day()
    for t in (SHORT_HE, MIXED):
        ok(has(t), f"title not shown in the day sheet: {t[:15]}")
    ok(len([n for n in screen() if "לחיצה לעריכה" in n.desc]) == 4, "expected 4 event rows in the day sheet")
    on_screen()
    ok(has("אירוע חדש"), "new-event button pushed off the sheet by long titles")


@test()
def t27_long_title_edit_form():
    start(clear=True)
    seed_names()
    open_day()
    tap("א" * 20)  # the unbreakable one (row description starts with the title)
    wait("עריכת אירוע")
    hide_keyboard()
    on_screen()
    ok(has("שמירה", exact=True), "save button missing with a very long title")
    tap("שמירה", exact=True)
    time.sleep(1)
    ok(not has("עריכת אירוע"), "could not save an event with a very long title")


@test()
def t28_long_title_snack_fits_and_closes():
    start(clear=True)
    seed_names()
    open_day()
    tap("מחק את " + "א" * 20)
    nodes = screen()
    ok(any("נמחק" in n.text for n in nodes), "no delete message")
    ok(any(n.desc == "סגור הודעה" for n in nodes), "snack has no close button")
    ok(all(n.box[2] <= 1277 and n.box[0] >= -5 for n in nodes if "נמחק" in n.text), "snack text sticks out of the screen")
    snack_btn = [n for n in nodes if n.desc == "סגור הודעה"][0]
    ok(snack_btn.box[3] - snack_btn.box[1] >= 120, f"close button too small: {snack_btn.box}")
    tap_xy(snack_btn.cx, snack_btn.cy)
    wait("נמחק", gone=True, timeout=2)
    ok(has("אירוע חדש"), "sheet closed together with the snack")


@test()
def t29_saved_snack_close_button():
    start(clear=True)
    new_event("E2Etest")
    nodes = screen()
    close = [n for n in nodes if n.desc == "סגור הודעה"]
    ok(close and any("האירוע נשמר" in n.text for n in nodes), "saved message or its close button missing")
    tap_xy(close[0].cx, close[0].cy)
    wait("האירוע נשמר", gone=True, timeout=2)


@test()
def t30_typed_title_is_capped():
    start(clear=True)
    tap("אירוע חדש")
    wait("שמירה")
    tap("הקלדת כותרת")
    for _ in range(3):
        type_text("x" * 100)
    hide_keyboard()
    tap("שמירה", exact=True)
    time.sleep(1.5)
    open_day()
    n = [n for n in screen() if n.desc.endswith("לחיצה לעריכה")][0]
    ok(n.desc.count("x") == 200, f"title kept {n.desc.count('x')} letters, expected the 200 cap")


@test()
def t31_settings_preview_follows_choices():
    start(clear=True)
    settings("תצוגה")
    wait("תצוגת הלוח")
    ok(has("תצוגה מקדימה של שבוע"), "preview strip missing")
    for choice in ("לא להציג", "נקודה"):
        if has(choice):
            tap(choice, exact=True)
            time.sleep(0.4)
            ok(has("תצוגה מקדימה"), f"preview vanished after choosing {choice!r}")
    back()
    tap("שבת וחג, ")
    wait("בשישי הקרוב")

    def candle_line():
        return [n.desc for n in screen() if "בשישי הקרוב" in n.desc]  # the line's description says the time
    tap("18 דקות")
    time.sleep(0.6)
    line18 = candle_line()
    tap("40 דקות")
    time.sleep(0.6)
    line40 = candle_line()
    ok(line18 and line40 and line18 != line40, f"candle time did not change with the minutes: {line18} / {line40}")
    back()
    back()
    wait("חודש קדימה")


@test(slow=True)
def t90_reminder_fires():
    start(clear=True)
    now = datetime.datetime.strptime(sh("date +%H:%M").strip(), "%H:%M") + datetime.timedelta(minutes=2)  # the phone's clock, not this computer's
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
def t91_random_taps():
    """The stock monkey cannot open the input device on this phone, so: seeded random taps, swipes and back presses."""
    import random
    rnd = random.Random(7)
    start(clear=True)
    w, h = map(int, sh("wm size").split()[-1].split("x"))  # inside the screen, clear of the system's own swipe zones
    for i in range(200):
        if lib.PKG not in lib.focus():
            start(clear=False)
        r = rnd.random()
        if r < 0.7:
            sh(f"input tap {rnd.randint(20, w - 20)} {rnd.randint(150, h - 150)}")
        elif r < 0.9:
            sh(f"input swipe {rnd.randint(100, w - 100)} {rnd.randint(300, h - 400)} {rnd.randint(100, w - 100)} {rnd.randint(300, h - 400)} 150")
        else:
            sh("input keyevent KEYCODE_BACK")
        if i % 25 == 0:
            no_crash()
    start(clear=False)
    no_crash()


# ---------- runner ----------


def _field(desc):
    return ([n.text for n in screen() if n.desc == desc] or [""])[0]


def _wheel(prefix):
    return max((n for n in screen() if n.desc.startswith(prefix)), key=lambda n: n.box[3] - n.box[1])  # the wheel, not a date that starts the same way


@test()
def t32_time_wheel_drag_and_typing_rules():
    start(clear=True)
    tap("אירוע חדש")
    wait("שמירה")
    time.sleep(0.8)
    tap("שעת התחלה, ")
    wait("אישור")
    time.sleep(0.5)
    before = int(_field("שעה"))
    w = _wheel("שעות")
    row = (w.box[3] - w.box[1]) // 5
    swipe(w.cx, w.cy, w.cx, w.cy + 7 * row // 2, 400)      # finger down = earlier hours; half a row past 3, so a lost last pixel costs no step
    after = int(_field("שעה"))
    ok((before - after) % 24 in (3, 4, 5), f"hour wheel drag: {before} -> {after}, expected about 3 steps back")
    tap("שעה", exact=True)
    type_text("7")                                         # 7 can only be 07: fills the hour and moves on to the minutes
    ok(_field("שעה") == "07", f"typing 7 gave hour {_field('שעה')!r}, expected '07'")
    type_text("6")                                         # goes to the minutes, where 6 can only be 06
    ok(_field("שעה") == "07" and _field("דקות") == "06", f"typing 76 gave {_field('שעה')}:{_field('דקות')}, expected 07:06")


@test()
def t33_date_wheel_drag():
    start(clear=True)
    tap("עוד", exact=True)
    tap("מעבר לתאריך")
    time.sleep(0.8)
    w = _wheel("יום ")
    before = w.desc
    row = (w.box[3] - w.box[1]) // 5
    swipe(w.cx, w.cy, w.cx, w.cy + 2 * row, 400)
    ok(_wheel("יום ").desc != before, "day wheel did not move when dragged")
    back()
    wait("חודש קדימה")


@test()
def t34_event_dot_and_today_pill():
    lib.seed([("E2Edot", 9 * 60, 10 * 60, 0, 1)])
    start(clear=False)
    ok(any("יש אירועים" in n.desc for n in screen()), "no day cell reports having events")
    ok(not has("חזרה להיום"), "the today pill should be hidden while today is shown")
    cells = [n for n in screen() if n.desc.endswith(", נבחר") is False and n.clickable and n.desc and "," in n.desc and "היום" not in n.desc]
    ok(bool(cells), "no day cell to tap")
    tap_xy(cells[0].cx, cells[0].cy)
    wait("חזרה להיום", timeout=3)
    tap("חזרה להיום", exact=True)
    wait("חזרה להיום", gone=True, timeout=3)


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
