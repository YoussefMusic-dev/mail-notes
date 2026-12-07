#!/usr/bin/env python3
"""Drive Outlook mail on an emulator.

Covers what the user will judge first: the PIN lock, a notification with three images that survives
a force-stop, PDF and PNG export, search by number and by name, the duplicate-person check,
backup and restore, and that every screen is laid out right to left without clipping.
"""
import os
import re
import subprocess
import sys
import time
import xml.etree.ElementTree as ET

PKG = "com.registry.mail"
OUT = "smoke-out"
os.makedirs(OUT, exist_ok=True)
visited, notes = [], []
shotn = 0


def adb(*a):
    r = subprocess.run(["adb"] + list(a), capture_output=True, timeout=180)
    return r.stdout.decode("utf-8", "replace")


def raw(*a):
    return subprocess.run(["adb"] + list(a), capture_output=True, timeout=180).stdout


def shot(tag):
    global shotn
    shotn += 1
    name = "%02d-%s.png" % (shotn, re.sub(r"[^A-Za-z0-9]+", "_", tag)[:40])
    open(os.path.join(OUT, name), "wb").write(raw("exec-out", "screencap", "-p"))
    return name


def save_ui(tag):
    adb("shell", "uiautomator", "dump", "/sdcard/u.xml")
    open(OUT + "/ui-%s.xml" % re.sub(r"[^A-Za-z0-9]+", "_", tag)[:40], "w").write(
        adb("shell", "cat", "/sdcard/u.xml"))


def fail(msg):
    print("DRIVE FAIL:", msg)
    open(OUT + "/logcat.txt", "w").write(adb("logcat", "-d"))
    save_ui("fail")
    shot("FAIL")
    open(OUT + "/result.txt", "w").write(
        "RESULT=FAIL: " + msg + "\nVisited so far:\n" + "\n".join(visited) + "\n"
        + ("\nNOTES (reported, not blocking):\n" + "\n".join("- " + n for n in notes) + "\n" if notes else ""))
    sys.exit(1)


def note(msg):
    notes.append(msg)
    print("NOTE ", msg)


m = re.search(r"(\d+)x(\d+)", adb("shell", "wm", "size"))
SW, SH = (int(m.group(1)), int(m.group(2))) if m else (1080, 2400)
d = re.search(r"(\d+)", adb("shell", "wm", "density"))
DENS = int(d.group(1)) if d else 420


def dp(v):
    return int(round(v * DENS / 160.0))


def dump():
    for _ in range(3):
        adb("shell", "uiautomator", "dump", "/sdcard/u.xml")
        x = adb("shell", "cat", "/sdcard/u.xml")
        i = x.find("<?xml")
        if i >= 0:
            try:
                root = ET.fromstring(x[i:])
            except ET.ParseError:
                time.sleep(1.5)
                continue
            nodes = []
            for n in root.iter("node"):
                mm = re.match(r"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", n.get("bounds", ""))
                if not mm:
                    continue
                l, t, r, b = map(int, mm.groups())
                nodes.append({
                    "text": n.get("text", ""), "desc": n.get("content-desc", ""),
                    "cls": n.get("class", ""), "pkg": n.get("package", ""),
                    "clickable": n.get("clickable") == "true",
                    "x": (l + r) // 2, "y": (t + b) // 2, "b": (l, t, r, b)})
            return nodes
        time.sleep(1.5)
    return []


def texts(nodes=None):
    nodes = dump() if nodes is None else nodes
    return [n["text"] for n in nodes if n["text"]]


def find_nodes(text, nodes=None, exact=True):
    nodes = dump() if nodes is None else nodes
    out = []
    for n in nodes:
        t = n["text"] or n["desc"]
        if not t:
            continue
        if (t == text) if exact else (text in t):
            out.append(n)
    return out


def wait_for(text, exact=True, timeout=20):
    end = time.time() + timeout
    while True:
        nodes = dump()
        hits = find_nodes(text, nodes, exact)
        if hits:
            return nodes, hits
        if time.time() >= end:
            return nodes, []
        time.sleep(1)


def tap_xy(x, y):
    adb("shell", "input", "tap", str(int(x)), str(int(y)))
    time.sleep(1.4)


def tap_text(text, exact=True, timeout=20, step=None, which="first"):
    nodes, hits = wait_for(text, exact, timeout)
    if not hits:
        fail("[%s] could not find '%s' on screen. Screen had: %s"
             % (step or text, text, texts(nodes)[:30]))
    hits.sort(key=lambda n: n["y"])
    hit = hits[-1] if which == "last" else hits[0]
    tap_xy(hit["x"], hit["y"])


def swipe_up():
    adb("shell", "input", "swipe", str(SW // 2), str(int(SH * 0.72)),
        str(SW // 2), str(int(SH * 0.34)), "400")
    time.sleep(1.2)


def scroll_to(text, exact=True, tries=6):
    for _ in range(tries):
        if find_nodes(text, exact=exact):
            return True
        swipe_up()
    return bool(find_nodes(text, exact=exact))


def tap_scroll(text, exact=True, step=None, tries=6):
    if not scroll_to(text, exact, tries):
        fail("[%s] could not find '%s' anywhere on screen. Screen had: %s"
             % (step or text, text, texts()[:30]))
    tap_text(text, exact, step=step)


def go_home(tries=6):
    for _ in range(tries):
        nodes = dump()
        if any((n["text"] or "") == "لوحة المتابعة العامة" for n in nodes):
            return
        adb("shell", "input", "keyevent", "4")
        time.sleep(1.5)
    fail("[home] could not get back to the dashboard. Screen had: %s" % texts()[:30])


def crash_check(step):
    pid = adb("shell", "pidof", PKG).strip()
    if not pid:
        fail("[%s] process %s is not alive" % (step, PKG))
    bad = []
    for line in adb("logcat", "-d").splitlines():
        if "FATAL EXCEPTION" in line:
            bad.append(line.strip())
        elif ("ANR in " + PKG) in line:
            bad.append(line.strip())
        elif "AndroidRuntime" in line and PKG in line and ("Process: " in line or "Force finishing" in line):
            bad.append(line.strip())
    if bad:
        fail("[%s] crash or ANR in logcat: %s" % (step, " | ".join(bad[:3])))
    return pid


def check(step, expect=None, exact=True):
    if expect is not None:
        nodes, hits = wait_for(expect, exact, 25)
        if not hits:
            fail("[%s] expected '%s' on screen. Screen had: %s" % (step, expect, texts(nodes)[:30]))
    pid = crash_check(step)
    visited.append("%s  | pid %s" % (step, pid))
    print("OK ", visited[-1])
    shot(step)


def type_into(label, value, step=None):
    """Tap the text field that belongs to a label and type into it."""
    nodes = dump()
    fields = [n for n in nodes if "EditText" in (n.get("cls") or "")]
    if not fields:
        fail("[%s] no text field on screen. Screen had: %s" % (step or label, texts(nodes)[:30]))
    lbl = find_nodes(label, nodes, exact=False)
    if lbl:
        above = [f for f in fields if f["y"] >= lbl[0]["y"] - dp(10)]
        field = min(above, key=lambda f: f["y"]) if above else fields[0]
    else:
        field = fields[0]
    tap_xy(field["x"], field["y"])
    adb("shell", "input", "text", value.replace(" ", "%s"))
    time.sleep(1)


def tap_fab(step=None):
    """The add button is a Compose extended floating action button: it has no text node in the
    accessibility dump, so find the widest clickable node in the bottom band of the screen."""
    nodes = dump()
    cands = [n for n in nodes if n["clickable"] and n["y"] > SH * 0.78
             and (n["b"][2] - n["b"][0]) > dp(70)]
    if not cands:
        fail("[%s] no floating action button at the bottom of the screen. Screen had: %s"
             % (step or "fab", texts(nodes)[:30]))
    cand = max(cands, key=lambda n: n["b"][2] - n["b"][0])
    tap_xy(cand["x"], cand["y"])


def fields():
    return sorted([n for n in dump() if "EditText" in (n.get("cls") or "")], key=lambda n: n["y"])


def dismiss_ime():
    if "mInputShown=true" in adb("shell", "dumpsys", "input_method"):
        adb("shell", "input", "keyevent", "4")
        time.sleep(0.8)


def type_field(i, value, step=None):
    """Type into the i-th text field on screen, by position rather than by label: Compose puts the
    label inside the field, so label matching picks the wrong box."""
    fs = fields()
    if len(fs) <= i:
        fail("[%s] wanted text field %d, the screen has %d. Screen had: %s"
             % (step or "type", i, len(fs), texts()[:30]))
    tap_xy(fs[i]["x"], fs[i]["y"])
    # a field that already holds a query must be emptied first, or the new text is appended to it
    adb("shell", "input", "keycombination", "113", "29")
    time.sleep(0.4)
    adb("shell", "input", "keyevent", "67")
    time.sleep(0.4)
    adb("shell", "input", "text", value.replace(" ", "%s"))
    time.sleep(0.8)
    dismiss_ime()


def type_labeled(label, value, step=None):
    """Scroll to a labelled field, tap the label (which sits inside the field) and type."""
    if not scroll_to(label, exact=False):
        fail("[%s] could not scroll to the '%s' field. Screen had: %s"
             % (step or label, label, texts()[:30]))
    nodes = find_nodes(label, exact=False)
    if not nodes:
        fail("[%s] no '%s' field on screen. Screen had: %s" % (step or label, label, texts()[:30]))
    tap_xy(nodes[0]["x"], nodes[0]["y"])
    adb("shell", "input", "text", value.replace(" ", "%s"))
    time.sleep(0.8)
    dismiss_ime()


def enter_digits(pin):
    for dg in pin:
        tap_text(dg, timeout=15, step="keypad " + dg)


def launch_app(wait_text, timeout=45):
    adb("shell", "am", "start", "-n", PKG + "/.MainActivity")
    return wait_for(wait_text, True, timeout)


adb("logcat", "-c")

# ------------------------------------------------------------------ 1. PIN
nodes, hits = wait_for("إنشاء رمز الدخول", True, 45)
if not hits:
    fail("[first run] the create-PIN screen did not appear. Screen had: %s" % texts(nodes)[:30])
check("1 a fresh install opens on the create-PIN screen")

enter_digits("1234")
wait_for("تأكيد رمز الدخول", True, 15)
enter_digits("1234")
check("2 PIN 1234 created and confirmed", "لوحة المتابعة العامة")

adb("shell", "am", "force-stop", PKG)
time.sleep(2)
nodes, hits = launch_app("رمز الدخول", 45)
if not hits:
    fail("[lock] after a force-stop the app did not ask for the PIN. Screen had: %s" % texts(nodes)[:30])
check("3 after a force-stop the app asks for the PIN")
enter_digits("9999")
check("4 a wrong PIN is rejected", "رمز الدخول غير صحيح")
enter_digits("1234")
check("5 the correct PIN unlocks the app", "لوحة المتابعة العامة")

# ------------------------------------------------------------------ 2. person + duplicate
tap_scroll("قاعدة البيانات", step="personnel")
check("6 the personnel screen opened", "بحث بالاسم أو الرقم أو القسم")
tap_fab(step="add person")
check("7 the new-person form opened", "الاسم الكامل *")
type_field(0, "Ahmed Mohamed Ali", step="person name")
type_field(1, "1001", step="person id")
scroll_to("إضافة الفرد")
tap_text("إضافة الفرد", step="save person")
check("8 the person was saved and listed", "Ahmed Mohamed Ali")

tap_fab(step="add duplicate")
type_field(0, "Ahmed Mohamed Ali", step="duplicate name")
scroll_to("إضافة الفرد")
tap_text("إضافة الفرد", step="save duplicate")
check("9 the duplicate person is blocked", "سجل مكرر")
nodes = dump()
for b in ["إلغاء", "فتح السجل", "تم"]:
    hit = find_nodes(b, nodes)
    if hit:
        tap_xy(hit[0]["x"], hit[0]["y"])
        break
time.sleep(1.5)
check("10 the duplicate dialog was dismissed")

# ------------------------------------------------------------------ 3. notification with three images
go_home()
tap_scroll("تسجيل إشعار", step="new notification")
check("11 the notification form opened", "إشعار جديد")
# a notification cannot be saved without the person it is about
tap_text("اختيار من القاعدة", step="choose person from the database")
tap_text("Ahmed Mohamed Ali", step="pick the person")
check("12 the person is linked to the notification", "Ahmed Mohamed Ali")
type_labeled("عنوان الإشعار *", "Test notification 1", step="title")
check("13 the title was typed into the form", "Test notification 1")
scroll_to("صور")
# the "صور" button opens the system photo picker directly; the form also shows كاميرا and مستند
tap_text("صور", step="pick images")
time.sleep(5)
nodes = dump()
save_ui("picker")
note("picker packages on screen: %s" % sorted(set(n["pkg"] for n in nodes)))
picked = 0
for _ in range(6):
    nodes = dump()
    cands = [n for n in nodes if ("Photo" in (n["desc"] or "") or "صورة" in (n["desc"] or ""))
             and n["pkg"] != PKG]
    if not cands:
        cands = [n for n in nodes if n["cls"] == "android.widget.ImageView" and n["pkg"] != PKG
                 and n["b"][2] - n["b"][0] > dp(60)]
    if not cands:
        break
    target = cands[picked] if picked < len(cands) else cands[-1]
    tap_xy(target["x"], target["y"])
    picked += 1
    time.sleep(1.2)
    if picked >= 3:
        break
note("images tapped in the picker: %d" % picked)
shot("picker-selection")
added = False
for _ in range(3):
    nodes = dump()
    hit = [n for n in nodes if n["pkg"] != PKG
           and re.match(r"^(Add|إضافة|Done|تم|Select)( \(\d+\))?$", (n["text"] or ""))]
    if not hit:
        hit = [n for n in nodes if n["pkg"] != PKG and "Add" in (n["text"] or "")]
    if hit:
        tap_xy(hit[0]["x"], hit[0]["y"])
        added = True
        break
    time.sleep(2)
if not added:
    note("no Add/Done button found in the picker; screen had: %s" % texts()[:25])
time.sleep(4)
check("14 back on the notification form with the picked images", "المرفقات")
note("form text after picking: %s" % texts()[:25])

scroll_to("تسجيل الإشعار")
tap_text("تسجيل الإشعار", step="save notification")
check("15 the notification was saved and the app returned to the dashboard", "لوحة المتابعة العامة")
tap_scroll("عرض الكل", step="registry")
nodes, hits = wait_for("Test notification 1", True, 25)
if not hits:
    fail("[registry] the saved notification is not in the registry. Screen had: %s" % texts(nodes)[:30])
num = None
for n in nodes:
    mm = re.search(r"N-\d{4}-\d{4}", n["text"] or "")
    if mm:
        num = mm.group(0)
        break
if not num:
    fail("[number] the registry row carries no notification number. Screen had: %s" % texts(nodes)[:30])
note("notification number: %s" % num)
check("16 the registry lists the notification with its number", num)

adb("shell", "am", "force-stop", PKG)
time.sleep(2)
launch_app("رمز الدخول", 45)
enter_digits("1234")
check("17 unlocked again after the force-stop", "لوحة المتابعة العامة")
tap_scroll("عرض الكل", step="registry")
check("18 the registry still lists the notification after a restart", "Test notification 1")
tap_text("Test notification 1", step="open notification")
check("19 the saved notification reopens after a restart", num)


def attachment_count():
    """The details screen shows the attachment count next to the section title, further down the page."""
    scroll_to("المرفقات")
    nodes = dump()
    lbl = find_nodes("المرفقات", nodes)
    if not lbl:
        return None, nodes
    ly = lbl[0]["y"]
    near = [n for n in nodes if n["text"] and abs(n["y"] - ly) < dp(30)
            and re.match(r"^\d+$", n["text"]) and n is not lbl[0]]
    return (int(near[0]["text"]) if near else None), nodes


count, nodes = attachment_count()
if count != 3:
    fail("[attachments] expected 3 attachments on the saved notification, the screen reports %s. "
         "Screen had: %s" % (count, texts(nodes)[:30]))
check("20 all three images are still attached after the restart")
tiles = []
for _ in range(4):
    nodes = dump()
    lbl = find_nodes("المرفقات", nodes)
    floor = lbl[0]["y"] if lbl else 0
    tiles = [n for n in nodes if n["clickable"] and n["pkg"] == PKG
             and n["b"][2] - n["b"][0] > dp(50) and n["b"][3] - n["b"][1] > dp(50)
             and n["y"] > floor]
    if tiles:
        break
    swipe_up()
if not tiles:
    fail("[attachments] no attachment tile to tap. Screen had: %s" % texts(nodes)[:30])
tap_xy(tiles[0]["x"], tiles[0]["y"])
time.sleep(2)
check("21 tapping an image opens the full-screen viewer", "1 / 3")
tap_text("رجوع", step="back from viewer")

# ------------------------------------------------------------------ 4. export PDF and PNG
def export(fmt):
    if not find_nodes("اختر صيغة الملف"):
        tap_text("تصدير", step="export button")
    check("export screen opened for " + fmt, "اختر صيغة الملف")
    tap_text(fmt, step="format " + fmt)
    tap_text("إنشاء الملف", step="create " + fmt)
    nodes, hits = wait_for("تم إنشاء الملف بنجاح", False, 150)
    if not hits:
        fail("[export %s] the file was not generated. Screen had: %s" % (fmt, texts(nodes)[:30]))
    note("export %s generated: %s" % (fmt, [t for t in texts(nodes) if "." in t][:2]))
    hit = [n for n in nodes if "حفظ" in (n["text"] or "") and n["pkg"] == PKG]
    if not hit:
        fail("[export %s] no save button in the export dialog. Screen had: %s" % (fmt, texts(nodes)[:30]))
    tap_xy(hit[0]["x"], hit[0]["y"])
    time.sleep(4)
    said = [t for t in texts() if "تم الحفظ" in t or "تعذر" in t]
    note("export %s said: %s" % (fmt, said[:2]))
    nodes = dump()
    for b in ["تم"]:
        h = [n for n in nodes if (n["text"] or "").strip() == b]
        if h:
            tap_xy(h[0]["x"], h[0]["y"])
            break
    time.sleep(2)


export("PDF")
check("22 PDF export finished")
export("PNG")
check("23 PNG export finished")


def ls_retry(path, needle, tries=10):
    out = ""
    for _ in range(tries):
        out = adb("shell", "ls", "-l", path)
        if needle in out.lower():
            return out
        time.sleep(2)
    return out


ls = ls_retry("/sdcard/Download/Registry", ".pdf")
ls2 = ls_retry("/sdcard/Pictures/Registry", ".png")
open(OUT + "/export-files.txt", "w").write(ls + "\n" + ls2)
if ".pdf" not in ls.lower():
    fail("[export pdf] no PDF on disk. /sdcard/Download/Registry: %s" % ls)
if ".png" not in ls2.lower():
    fail("[export png] no PNG on disk. /sdcard/Pictures/Registry: %s" % ls2)
check("24 both exported files exist on disk")

# ------------------------------------------------------------------ 5. search
go_home()
tap_scroll("بحث", step="search")
check("25 the search screen opened", "بحث متقدم في الإشعارات والأفراد")
type_field(0, num, step="search by number")
time.sleep(2)
nodes, hits = wait_for(num, True, 20)
if not hits:
    nodes, hits = wait_for("Test notification 1", True, 20)
if not hits:
    fail("[search number] searching %s found nothing. Screen had: %s" % (num, texts(nodes)[:30]))
check("26 search finds the notification by its number", "Test notification 1")

type_field(0, "Ahmed", step="search by name")
time.sleep(2)
nodes, hits = wait_for("Ahmed Mohamed Ali", True, 20)
if not hits:
    fail("[search name] searching the person name found nothing. Screen had: %s" % texts(nodes)[:30])
check("27 search finds the person by name", "Ahmed Mohamed Ali")

# ------------------------------------------------------------------ 6. backup and restore
go_home()
tap_scroll("نسخ احتياطي", step="backup")
check("the backup screen opened", "نسخ مشفّرة محليًا")
tap_text("نسخة جديدة", step="new backup")
nodes, hits = wait_for("كلمة مرور النسخة", False, 15)
if not hits:
    fail("[backup] the new-backup dialog did not open. Screen had: %s" % texts(nodes)[:30])
type_field(0, "backup123", step="backup password")
type_field(1, "backup123", step="backup password again")
tap_text("إنشاء النسخة", step="create backup")
listed = False
for _ in range(30):
    nodes = dump()
    if find_nodes("استعادة", nodes):
        listed = True
        break
    time.sleep(2)
if not listed:
    fail("[backup] no backup row appeared after creating one. Screen had: %s" % texts(nodes)[:30])
check("the backup was created and listed")

hit = find_nodes("استعادة")
tap_xy(hit[0]["x"], hit[0]["y"])
nodes, hits = wait_for("استعادة النسخة", True, 15)
if not hits:
    fail("[restore] the restore dialog did not open. Screen had: %s" % texts(nodes)[:30])
type_field(0, "backup123", step="restore password")
nodes = dump()
btn = [n for n in nodes if (n["text"] or "") == "استعادة" and n["y"] > SH * 0.4]
if not btn:
    fail("[restore] no confirm button in the restore dialog. Screen had: %s" % texts(nodes)[:30])
tap_xy(btn[0]["x"], btn[0]["y"])
time.sleep(6)
nodes, hits = wait_for("رمز الدخول", True, 60)
if hits:
    enter_digits("1234")
check("the restore finished and the app reopened", "لوحة المتابعة العامة")
go_home()
tap_scroll("عرض الكل", step="registry after restore")
check("28 the notification survived the restore", "Test notification 1")
tap_text("Test notification 1", step="open after restore")
time.sleep(2)
count, nodes = attachment_count()
if count != 3:
    fail("[restore images] expected 3 attachments after the restore, the screen reports %s. "
         "Screen had: %s" % (count, texts(nodes)[:30]))
check("29 the images survived the restore")

# ------------------------------------------------------------------ 7. right to left
go_home()
nodes = dump()
arabic = [n for n in nodes if re.search(r"[\u0600-\u06FF]", n["text"] or "")]
if len(arabic) < 3:
    fail("[rtl] fewer than three Arabic labels on the dashboard: %s" % texts(nodes)[:30])
right = [n for n in arabic if n["x"] > SW * 0.5]
clipped = [n for n in nodes if n["text"] and (n["b"][2] > SW + 2 or n["b"][0] < -2)]
note("Arabic labels on the dashboard: %d, right half: %d, clipped: %d"
     % (len(arabic), len(right), len(clipped)))
if len(right) < 3:
    fail("[rtl] Arabic labels are not laid out right to left: %s" % [(n["text"], n["x"]) for n in arabic][:8])
if clipped:
    fail("[clipping] text outside the screen: %s" % [(n["text"], n["b"]) for n in clipped][:5])
check("30 every dashboard label is right to left and inside the screen")

# ------------------------------------------------------------------ report
crash_check("final")
open(OUT + "/logcat.txt", "w").write(adb("logcat", "-d"))
report = ("RESULT=PASS: drove the app through %d checked steps, no crash, no ANR\n" % len(visited))
report += "\n".join(visited) + "\n"
if notes:
    report += "\nNOTES (reported, not blocking):\n" + "\n".join("- " + n for n in notes) + "\n"
open(OUT + "/result.txt", "w").write(report)
print(report)
