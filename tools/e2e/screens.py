"""Retakes the README screenshots (docs/screenshots/*.png) on a connected phone with the debug APK installed.

  python tools/e2e/screens.py

The app is told it is Hanukkah (debug-only `fakeDate`); the settings preview is taken in Chol HaMoed Pesach, in the Omer.

Privacy rules (CONTRIBUTING.md): the phone's real place and time never appear.
 - Location permission is withheld, so the app shows its default place, Jerusalem.
 - The "now" line uses the debug-only `fakeNowMin` extra (08:30).
 - The status bar and navigation bar are cropped away.
 - Events are made-up Hebrew samples written straight into the app's database (adb cannot type Hebrew).
Wipes the debug app's data on the phone. Needs Pillow (pip install pillow).
"""
import datetime, json, os, sqlite3, struct, subprocess, sys, tempfile, time
from xml.sax.saxutils import escape
import lib
from lib import PKG, ADB, adb, sh, tap, wait, has, back, find

OUT = os.environ.get("SHOTS_DIR") or os.path.join(os.path.dirname(__file__), "..", "..", "docs", "screenshots")  # SHOTS_DIR: a scratch folder for before/after comparisons
MONTHS = ["ינואר", "פברואר", "מרץ", "אפריל", "מאי", "יוני", "יולי", "אוגוסט", "ספטמבר", "אוקטובר", "נובמבר", "דצמבר"]
TOP, BOTTOM = 140, 131  # status bar and navigation bar, in screen pixels (phone 1272x2772 at density 476)
CARD_TOP = 120  # a card reaches up to the status bar: keep a sliver of the dark band above it (the clock text ends above this line) so its rounded top shows
FAKE_NOW_MIN = 8 * 60 + 30  # early in the list, so the "now" line shows on the first screen
TODAY = datetime.date(2026, 12, 7)  # Hanukkah
OMER_TODAY = datetime.date(2027, 4, 27)  # the preview week 25 April - 1 May 2027: Chol HaMoed Pesach, counting the Omer
LEARNING = "bavli,yerushalmi,mishna,nach,rambam1,chofetz_chaim,tanya,tehillim"

# title, start minute, end minute, repeat (0 once, 2 weekly), reminder (3 = 15 min before, 4 = 1 hour before)
SAMPLES = [("הליכת בוקר בטיילת", 8 * 60, 9 * 60, 2, 3), ("פגישה עם רופא המשפחה", 9 * 60 + 30, 10 * 60 + 15, 0, 3), ("ארוחת שישי אצל סבתא", 18 * 60, 21 * 60, 2, 4)]

# time-of-day reminders (the app's own JSON): key, before/after, minutes, weekday bits (Sunday = bit 0), silent on Shabbat, on, once, date, title
REMINDERS = [
    {"id": 1, "key": "candles", "after": False, "min": 10, "days": 127, "shabbat": False, "on": True, "once": False, "date": 0, "note": ""},
    {"id": 2, "key": "tzeit", "after": True, "min": 5, "days": 127, "shabbat": False, "on": True, "once": False, "date": 0, "note": "תפילת ערבית"},
    # the built-in Omer pair (fixed ids): the evening one on, on Shabbat too; the morning make-up off
    {"id": 0x20000001, "key": "tzeit", "after": True, "min": 0, "days": 127, "shabbat": True, "on": True, "once": False, "date": 0, "note": ""},
    {"id": 0x20000002, "key": "netz", "after": True, "min": 120, "days": 127, "shabbat": False, "on": False, "once": False, "date": 0, "note": ""},
]


def shot(name, top=TOP):
    time.sleep(0.9)
    raw = subprocess.run([ADB, "exec-out", "screencap", "-p"], capture_output=True).stdout
    from PIL import Image
    import io
    im = Image.open(io.BytesIO(raw)).convert("RGB")
    im = im.crop((0, top, im.width, im.height - BOTTOM))
    im = im.resize((540, round(im.height * 540 / im.width)), Image.LANCZOS)
    im.save(os.path.join(OUT, name + ".png"), optimize=True)
    print("saved", name, im.size)


def launch(day=TODAY):
    extra = f"--es fakeDate {day}T08:30 --ei fakeNowMin {FAKE_NOW_MIN}"
    sh("input keyevent KEYCODE_WAKEUP")  # the phone must already be unlocked: a lock screen cannot be passed from here
    sh(f"am force-stop {PKG}")
    sh(f"am start -n {PKG}/com.galaxyjewishcalendar.revived.MainActivity {extra}")
    time.sleep(1.5)


def put_prefs(tmp, name, entries):
    """Adds entries (XML text) to the app's shared_prefs/<name>.xml."""
    xml = subprocess.run([ADB, "exec-out", "run-as", PKG, "cat", f"shared_prefs/{name}.xml"], capture_output=True).stdout.decode("utf8", "replace")
    if "<map" not in xml:
        xml = "<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map>\n</map>\n"
    local = os.path.join(tmp, name + ".xml")
    open(local, "w", encoding="utf8").write(xml.replace("</map>", entries + "</map>"))
    adb("push", local, f"/data/local/tmp/{name}.xml")
    sh(f"run-as {PKG} cp /data/local/tmp/{name}.xml shared_prefs/{name}.xml")
    sh(f"rm /data/local/tmp/{name}.xml")


def seed(friday):
    sh(f"am force-stop {PKG}")
    sh(f"pm clear {PKG}")
    sh(f"pm grant {PKG} android.permission.POST_NOTIFICATIONS")
    for p in ("ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION"):  # asked once by the app: refused for good, so no dialog and the default place (Jerusalem)
        sh(f"pm set-permission-flags {PKG} android.permission.{p} user-fixed")
    launch()  # creates the database
    sh(f"am force-stop {PKG}")
    tmp = tempfile.mkdtemp()
    local = os.path.join(tmp, "events.db")
    open(local, "wb").write(subprocess.run([ADB, "exec-out", "run-as", PKG, "cat", "databases/events.db"], capture_output=True).stdout)
    db = sqlite3.connect(local)
    day = (friday - datetime.date(1970, 1, 1)).days
    for title, a, b, rep, rem in SAMPLES:
        db.execute("INSERT INTO events (title, start_day, end_day, start_min, end_min, repeat, reminder) VALUES (?,?,?,?,?,?,?)", (title, day, day, a, b, rep, rem))
    db.commit()
    db.close()
    adb("push", local, "/data/local/tmp/events.db")
    sh(f"run-as {PKG} rm -f databases/events.db-wal databases/events.db-shm databases/events.db-journal")
    sh(f"run-as {PKG} cp /data/local/tmp/events.db databases/events.db")
    sh("rm /data/local/tmp/events.db")
    bits = lambda x: struct.unpack(">q", struct.pack(">d", x))[0]  # the app stores a double as its long bits
    # a saved place named plainly "ירושלים" (without a location permission the app would say "ירושלים (ברירת מחדל)"); the place lives in local.xml
    put_prefs(tmp, "local", f'<long name="lat" value="{bits(31.7683)}" />' + f'<long name="lon" value="{bits(35.2137)}" />'
              + '<float name="elev" value="780.0" /><string name="placeName">ירושלים</string>')
    put_prefs(tmp, "settings", f'<string name="zmanReminders">{escape(json.dumps(REMINDERS, ensure_ascii=False), {chr(34): "&quot;"})}</string>'
              + f'<long name="zmanReminderNextId" value="4" />' + f'<string name="learnShow">{LEARNING}</string>')


def main():
    sh("settings put global heads_up_notifications_enabled 0")  # a reminder dated before the phone's clock rings at once and would cover the screen
    try:
        retake()
    finally:
        sh("settings put global heads_up_notifications_enabled 1")


def retake():
    os.makedirs(OUT, exist_ok=True)
    today = TODAY
    friday = today - datetime.timedelta(days=(today.weekday() - 4) % 7)  # the Friday on or before today
    seed(friday)
    launch()
    wait("זמני היום", timeout=10)
    assert not has("מיקום", exact=True), "a permission dialog is on screen"
    tap(f"{friday.day} ב{MONTHS[friday.month - 1]} {friday.year}")  # select that Friday (its cell description holds the date)
    time.sleep(0.6)
    shot("home")
    tap("אירועי היום", exact=True)
    wait("אירוע חדש")
    shot("day", CARD_TOP)
    tap("הליכת בוקר בטיילת")
    wait("שמירה")
    shot("event")
    back()
    wait("אירוע חדש")
    back()
    wait("חודש קדימה")
    if has("היום", exact=True):  # back to today, so the times page has its "now" line
        tap("היום", exact=True)
    time.sleep(0.5)
    tap("זמני היום", exact=True)
    wait("עכשיו")
    greg = f"{MONTHS[today.month - 1]} {today.year}"  # the header's Gregorian date line sits just above the place line
    for _ in range(14):  # scroll up in small slow steps until the whole header is below the title bar (a fast pull at the very top would close the card)
        n = find(greg)
        if n and n[0].box[1] > 420:
            break
        lib.swipe(636, 900, 636, 1200, 600)
    n = find(greg)
    assert n and n[0].box[1] > 420 and has("חישוב לפי שיטת אור החיים"), "could not scroll to the header"
    shot("times", CARD_TOP)
    back()
    wait("חודש קדימה")
    tap("עוד", exact=True)
    tap("לימוד יומי", exact=True)
    wait("דף יומי בבלי")
    shot("learning", CARD_TOP)
    launch(OMER_TODAY)
    tap("עוד", exact=True)
    tap("הגדרות", exact=True)
    tap("תצוגה, ")  # the page with the live week preview
    wait("תצוגת הלוח")
    shot("settings")
    launch()  # back to Hanukkah
    tap("עוד", exact=True)
    tap("הגדרות", exact=True)
    tap("תזכורות לזמני היום, ")
    wait("תזכורת חדשה")
    shot("reminders")
    sh(f"am force-stop {PKG}")


if __name__ == "__main__":
    main()
