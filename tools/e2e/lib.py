"""Tiny adb + uiautomator driver. Finds views by text / content-description, so tests need no screenshots."""
import os, re, subprocess, time, xml.etree.ElementTree as ET

PKG = "com.galaxyjewishcalendar.revived.debug"
ADB = os.environ.get("ADB", os.path.expandvars(r"%LOCALAPPDATA%\Android\Sdk\platform-tools\adb.exe"))
OUT = os.path.join(os.path.dirname(__file__), "out")
os.makedirs(OUT, exist_ok=True)


def adb(*args, check=False, timeout=60):
    r = subprocess.run([ADB, *args], capture_output=True, timeout=timeout)
    if check and r.returncode:
        raise RuntimeError(r.stderr.decode("utf8", "replace"))
    return r.stdout.decode("utf8", "replace")


def sh(cmd, **kw):
    return adb("shell", cmd, **kw)


class Fail(AssertionError):
    pass


class Node:
    def __init__(self, e):
        self.text = e.get("text", "")
        self.desc = e.get("content-desc", "")
        self.clickable = e.get("clickable") == "true"
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", e.get("bounds", "0,0,0,0")))
        self.box = (x1, y1, x2, y2)
        self.cx, self.cy = (x1 + x2) // 2, (y1 + y2) // 2

    def matches(self, label, exact):
        return any((s == label) if exact else (label in s) for s in (self.text, self.desc) if s)

    def __repr__(self):
        return f"{'*' if self.clickable else ' '} {self.text!r} | {self.desc!r} @{self.cx},{self.cy}"


_cache = [0.0, None]
_dirty = [True]


def touch():
    """Something may have changed on screen: the next read must be a fresh dump."""
    _dirty[0] = True


def screen(max_age=0):
    """All nodes that carry text or a description. A dump costs ~2 s, so repeated reads with no action in between (max_age>0) reuse the last one."""
    if max_age and not _dirty[0] and _cache[1] is not None and time.time() - _cache[0] < max_age:
        return _cache[1]
    for _ in range(3):
        raw = adb("exec-out", "uiautomator", "dump", "/dev/tty")
        i, j = raw.find("<?xml"), raw.rfind("</hierarchy>")
        if i >= 0 and j > i:
            root = ET.fromstring(raw[i:j + len("</hierarchy>")])
            nodes = [n for n in map(Node, root.iter("node")) if n.text or n.desc]
            _cache[:] = [time.time(), nodes]
            _dirty[0] = False
            return nodes
        time.sleep(0.5)
    raise Fail("could not dump the screen")


def find(label, exact=False):
    return [n for n in screen(3) if n.matches(label, exact)]


def has(label, exact=False):
    return bool(find(label, exact))


def wait(label, timeout=6, exact=False, gone=False):
    end = time.time() + timeout
    while True:
        present = any(n.matches(label, exact) for n in screen())
        if present != gone:
            return
        if time.time() > end:
            raise Fail(f"{'still showing' if gone else 'not showing'}: {label!r}")
        time.sleep(0.4)


def focus():
    return sh("dumpsys window | grep mCurrentFocus").strip()


def require_app():
    """Never click or type unless the app itself is the focused window."""
    f = focus()
    if PKG not in f:
        raise Fail(f"app is not in the foreground, refusing to click: {f}")


def wait_nodes(label, timeout=6):
    """Like wait() but returns the very dump that showed the label, so a short-lived bar can be tapped without another slow dump."""
    end = time.time() + timeout
    while True:
        nodes = screen()
        if any(n.matches(label, False) for n in nodes):
            return nodes
        if time.time() > end:
            raise Fail(f"not showing: {label!r}")


def tap_xy(x, y):
    require_app()
    touch()
    sh(f"input tap {x} {y}")
    time.sleep(0.3)


def tap(label, exact=False, index=0, timeout=6):
    """Tap the view whose text or description matches. Exact matches win over partial ones."""
    end = time.time() + timeout
    first = True
    while True:
        nodes = screen(3 if first else 0)
        first = False
        hits = [n for n in nodes if n.matches(label, True)] or [n for n in nodes if n.matches(label, exact)]
        if hits and index < len(hits):
            tap_xy(hits[index].cx, hits[index].cy)
            return hits[index]
        if time.time() > end:
            raise Fail(f"nothing to tap: {label!r}")
        time.sleep(0.4)


def back():
    touch()
    sh("input keyevent KEYCODE_BACK")
    time.sleep(0.6)


def keyboard_shown():
    return "mInputShown=true" in sh("dumpsys input_method")


def hide_keyboard():
    if keyboard_shown():
        back()


def type_text(s):
    """ASCII only (adb limitation)."""
    require_app()
    touch()
    sh("input text " + s.replace(" ", "%s"))
    time.sleep(0.4)


def swipe(x1, y1, x2, y2, ms=200):
    require_app()
    touch()
    sh(f"input swipe {x1} {y1} {x2} {y2} {ms}")
    time.sleep(0.6)


def crashes():
    out = adb("logcat", "-d", "-b", "crash")
    return out if PKG in out else ""


def start(clear=False, extra_wait=0.6, extra=""):
    touch()
    sh("input keyevent KEYCODE_WAKEUP")
    sh(f"am force-stop {PKG}")
    if clear:
        sh(f"pm clear {PKG}")
        for p in ("ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION", "POST_NOTIFICATIONS"):
            sh(f"pm grant {PKG} android.permission.{p}")
    adb("logcat", "-c")
    sh(f"am start -n {PKG}/com.galaxyjewishcalendar.revived.MainActivity {extra}")
    time.sleep(extra_wait)
    wait("זמני היום", timeout=10)


def alive():
    return bool(sh("pidof " + PKG).strip())


def snap(name):
    with open(os.path.join(OUT, name + ".png"), "wb") as f:
        f.write(subprocess.run([ADB, "exec-out", "screencap", "-p"], capture_output=True).stdout)
    with open(os.path.join(OUT, name + ".txt"), "w", encoding="utf8") as f:
        try:
            f.write("\n".join(map(repr, screen())))
        except Exception as e:  # noqa
            f.write(f"(no dump: {e})")


def today_cell():
    c = [n for n in screen() if "היום, נבחר" in n.desc or ", היום" in n.desc]
    if not c:
        raise Fail("today cell not visible")
    return c[0]


def seed(events):
    """Put events straight into the app database (adb cannot type Hebrew). Each: (title, start_min, end_min, repeat_ordinal, reminder_index) on today's date.
    Needs the debug build (run-as). Leaves the app stopped; call start() after."""
    import datetime, sqlite3, tempfile
    day = (datetime.date.today() - datetime.date(1970, 1, 1)).days
    path = os.path.join(tempfile.mkdtemp(), "events.db")
    db = sqlite3.connect(path)
    db.execute("CREATE TABLE events (id INTEGER PRIMARY KEY AUTOINCREMENT, title TEXT NOT NULL, start_day INTEGER NOT NULL,"
               " end_day INTEGER NOT NULL, start_min INTEGER NOT NULL, end_min INTEGER NOT NULL, repeat INTEGER NOT NULL, reminder INTEGER NOT NULL)")
    for t, a, b, rep, rem in events:
        db.execute("INSERT INTO events (title,start_day,end_day,start_min,end_min,repeat,reminder) VALUES (?,?,?,?,?,?,?)", (t, day, day, a, b, rep, rem))
    db.execute("PRAGMA user_version=1")
    db.commit()
    db.close()
    sh(f"am force-stop {PKG}")
    adb("push", path, "/data/local/tmp/seed_events.db", check=True)
    sh(f"run-as {PKG} sh -c 'mkdir -p databases; rm -f databases/events.db*; cp /data/local/tmp/seed_events.db databases/events.db'", check=True)
    sh("rm /data/local/tmp/seed_events.db")
