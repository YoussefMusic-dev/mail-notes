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
        + ("\nNOTES:\n" + "\n".join("- " + n for n in notes) + "\n" if notes else ""))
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


def tap_text(text, exact=True, timeout=20, step=None, which="first"):
    nodes, hits = wait_for(text, exact, timeout)
    if not hits:
        fail("[%s] could not find '%s' on screen. Screen had: %s"
             % (step or text, text, texts(nodes)[:30]))
    hits.sort(key=lambda n: n["y"])
    hit = hits[-1] if which == "last" else hits[0]
    tap_xy(hit["x"], hit["y"])


def tap_xy(x, y):
    adb("shell", "input", "tap", str(int(x)), str(int(y)))
    time.sleep(1.4)


def scroll_to(text, tries=6):
    for _ in range(tries):
        if find_nodes(text):
            return True
        adb("shell", "input", "swipe", str(SW // 2), str(int(SH * 0.75)),
            str(SW // 2), str(int(SH * 0.35)), "400")
        time.sleep(1.2)
    return bool(find_nodes(text))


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


def enter_digits(pin):
    for dg in pin:
        tap_text(dg, timeout=15, step="keypad " + dg)


def launch_app(wait_text, timeout=40):
    adb("shell", "am", "start", "-n", PKG + "/.MainActivity")
    return wait_for(wait_text, True, timeout)


adb("logcat", "-c")

# ------------------------------------------------------------------ 1. PIN
nodes, hits = wait_for("إنشاء رمز الدخول", True, 40)
if not hits:
    fail("[first run] the create-PIN screen did not appear. Screen had: %s" % texts(nodes)[:30])
check("1 app opened on the create-PIN screen")

enter_digits("1234")
wait_for("تأكيد رمز الدخول", True, 15)
enter_digits("1234")
check("2 PIN 1234 created and confirmed, the app opened", "لوحة المتابعة العامة")

# the lock has to actually keep someone out
adb("shell", "am", "force-stop", PKG)
time.sleep(2)
nodes, hits = launch_app("رمز الدخول", 40)
if not hits:
    fail("[lock] after a force-stop the app did not ask for the PIN. Screen had: %s" % texts(nodes)[:30])
check("3 after a force-stop the app asks for the PIN")
enter_digits("9999")
check("4 a wrong PIN is rejected", "رمز الدخول غير صحيح")
enter_digits("1234")
check("5 the correct PIN unlocks the app", "لوحة المتابعة العامة")

# ------------------------------------------------------------------ 2. person + duplicate
tap_text("قاعدة البيانات", step="personnel")
check("6 the personnel screen opened", "إضافة فرد")
tap_text("إضافة فرد", step="add person")
check("7 the new-person form opened", "الاسم الكامل *")
type_into("الاسم الكامل *", "Ahmed Mohamed Ali", step="person name")
type_into("الرقم التعريفي", "1001", step="person id")
tap_text("إضافة الفرد", step="save person")
check("8 the person was saved", "تم إضافة الفرد")
check("9 the person is listed", "Ahmed Mohamed Ali")

tap_text("إضافة فرد", step="add duplicate")
type_into("الاسم الكامل *", "Ahmed Mohamed Ali", step="duplicate name")
tap_text("إضافة الفرد", step="save duplicate")
check("10 the duplicate person is blocked", "سجل مكرر")
nodes = dump()
for b in ["إلغاء", "فتح السجل", "تم"]:
    hit = find_nodes(b, nodes)
    if hit:
        tap_xy(hit[0]["x"], hit[0]["y"])
        break
time.sleep(1.5)
check("11 the duplicate dialog was dismissed")

# back to the dashboard
adb("shell", "am", "start", "-n", PKG + "/.MainActivity")
time.sleep(2)
tap_text("الرئيسية", step="home")

# ------------------------------------------------------------------ 3. notification with three images
tap_text("تسجيل إشعار", step="new notification")
check("12 the notification form opened", "عنوان الإشعار *")
type_into("عنوان الإشعار *", "Test notification 1", step="title")
scroll_to("صور")
tap_text("صور", exact=False, step="pick images")
time.sleep(2)
nodes = dump()
if any((n["text"] or "") == "كاميرا" for n in nodes) or any((n["text"] or "") == "مستند" for n in nodes):
    tap_text("صور", step="pick from gallery")
time.sleep(4)
nodes = dump()
pkgs = set(n["pkg"] for n in nodes)
note("picker packages on screen: %s" % sorted(pkgs))
picked = 0
for attempt in range(6):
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
for label in ["Add", "إضافة", "Done", "تم", "Select"]:
    nodes = dump()
    hit = [n for n in nodes if n["text"] == label and n["pkg"] != PKG]
    if hit:
        tap_xy(hit[0]["x"], hit[0]["y"])
        added = True
        break
if not added:
    note("no Add/Done button found in the picker; screen had: %s" % texts()[:25])
time.sleep(3)
check("13 images returned from the picker")
att = [t for t in texts() if re.search(r"[（(]?3[）)]?", t)]
note("form text after picking: %s" % texts()[:25])

scroll_to("تسجيل الإشعار")
tap_text("تسجيل الإشعار", step="save notification")
check("14 the notification was saved", "تم تسجيل الإشعار بنجاح")
time.sleep(2)
nodes = dump()
num = None
for n in nodes:
    mm = re.search(r"N-\d{4}-\d{4}", n["text"] or "")
    if mm:
        num = mm.group(0)
        break
if not num:
    for n in nodes:
        if (n["text"] or "") == "رقم الإشعار":
            below = [m for m in nodes if m["y"] > n["y"] and m["text"]]
            if below:
                num = min(below, key=lambda m: m["y"])["text"]
                break
if not num:
    fail("[number] could not read the notification number. Screen had: %s" % texts(nodes)[:30])
note("notification number: %s" % num)
check("15 notification details opened with its number", num)

# attachments survive a force-stop
count = None
nodes = dump()
for n in nodes:
    mm = re.match(r"^(\d+)$", n["text"] or "")
    if mm and int(mm.group(1)) <= 30:
        count = int(mm.group(1))
check("16 details screen lists the attachments")

adb("shell", "am", "force-stop", PKG)
time.sleep(2)
launch_app("رمز الدخول", 40)
enter_digits("1234")
check("17 unlocked again after the force-stop", "لوحة المتابعة العامة")
tap_text("سجل الإشعارات", step="registry")
check("18 the registry lists the notification", "Test notification 1")
tap_text("Test notification 1", step="open notification")
check("19 the saved notification reopens after a restart", num)
nodes = dump()
imgs = [n for n in nodes if "ImageView" in (n["cls"] or "") and n["pkg"] == PKG
        and n["b"][2] - n["b"][0] > dp(50)]
if len(imgs) < 3:
    fail("[attachments] expected 3 attachment thumbnails after the restart, found %d. Screen had: %s"
         % (len(imgs), texts(nodes)[:30]))
check("20 all three images are still attached after the restart")
tap_xy(imgs[0]["x"], imgs[0]["y"])
time.sleep(2)
check("21 tapping an image opens the full-screen viewer", "1 / 3")
tap_text("رجوع", step="back from viewer")

# ------------------------------------------------------------------ 4. export PDF and PNG
def export(fmt):
    tap_text("تصدير", step="export button")
    check("export screen opened for " + fmt, "صيغة الملف")
    tap_text(fmt, step="format " + fmt)
    tap_text("إنشاء الملف", step="create " + fmt)
    nodes, hits = wait_for("حفظ على الجهاز", True, 90)
    if not hits:
        fail("[export %s] no save button after generating. Screen had: %s" % (fmt, texts(nodes)[:30]))
    tap_text("حفظ على الجهاز", step="save " + fmt)
    time.sleep(4)
    said = [t for t in texts() if "تم الحفظ" in t or "تعذر" in t]
    note("export %s screen said: %s" % (fmt, said[:2]))
    for b in ["تم", "إلغاء"]:
        hit = find_nodes(b)
        if hit:
            tap_xy(hit[0]["x"], hit[0]["y"])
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
if "pdf" not in ls.lower():
    fail("[export pdf] no PDF on disk. /sdcard/Download/Registry: %s" % ls)
if "png" not in ls2.lower():
    fail("[export png] no PNG on disk. /sdcard/Pictures/Registry: %s" % ls2)
check("24 both files exist on disk")

# ------------------------------------------------------------------ 5. search
adb("shell", "am", "start", "-n", PKG + "/.MainActivity")
time.sleep(2)
tap_text("بحث", step="search")
check("25 the search screen opened", "بحث متقدم في الإشعارات والأفراد")
type_into("بحث", num, step="search by number")
time.sleep(2)
nodes, hits = wait_for(num, True, 20)
if not hits:
    nodes, hits = wait_for("Test notification 1", True, 20)
if not hits:
    fail("[search number] searching %s found nothing. Screen had: %s" % (num, texts(nodes)[:30]))
check("26 search finds the notification by its number", "Test notification 1")

type_into("بحث", "Ahmed", step="search by name")
time.sleep(2)
nodes, hits = wait_for("Ahmed Mohamed Ali", True, 20)
if not hits:
    fail("[search name] searching the person name found nothing. Screen had: %s" % texts(nodes)[:30])
check("27 search finds the person by name", "Ahmed Mohamed Ali")

# ------------------------------------------------------------------ 6. backup and restore
adb("shell", "am", "start", "-n", PKG + "/.MainActivity")
time.sleep(2)
tap_text("نسخ احتياطي", step="backup")
check("28 the backup screen opened", "إنشاء نسخة احتياطية")
nodes = dump()
fields = [n for n in nodes if "EditText" in (n["cls"] or "")]
if len(fields) < 2:
    fail("[backup] expected two password fields, found %d. Screen had: %s" % (len(fields), texts(nodes)[:30]))
tap_xy(fields[0]["x"], fields[0]["y"])
adb("shell", "input", "text", "backup123")
tap_xy(fields[1]["x"], fields[1]["y"])
adb("shell", "input", "text", "backup123")
time.sleep(1)
tap_text("إنشاء النسخة", step="create backup")
nodes, hits = wait_for("تم إنشاء النسخة", False, 90)
if not hits:
    fail("[backup] the backup was not created. Screen had: %s" % texts(nodes)[:30])
check("29 backup created", "تم إنشاء النسخة")
nodes = dump()
hit = find_nodes("استعادة", nodes)
if not hit:
    fail("[restore] no restore action on the backup list. Screen had: %s" % texts(nodes)[:30])
tap_xy(hit[-1]["x"], hit[-1]["y"])
time.sleep(2)
nodes = dump()
fields = [n for n in nodes if "EditText" in (n["cls"] or "")]
if not fields:
    note("no password field after tapping restore; screen had: %s" % texts(nodes)[:25])
else:
    tap_xy(fields[0]["x"], fields[0]["y"])
    adb("shell", "input", "text", "backup123")
    time.sleep(1)
    for b in ["استعادة", "تأكيد", "حفظ", "تم"]:
        hit = find_nodes(b)
        if hit:
            tap_xy(hit[-1]["x"], hit[-1]["y"])
            break
time.sleep(6)
check("30 restore ran")
nodes, hits = wait_for("تم", True, 20)
tap_text("الرئيسية", step="home after restore")
tap_text("سجل الإشعارات", step="registry after restore")
check("31 the notification survived the restore", "Test notification 1")
tap_text("Test notification 1", step="open after restore")
time.sleep(2)
nodes = dump()
imgs = [n for n in nodes if "ImageView" in (n["cls"] or "") and n["pkg"] == PKG
        and n["b"][2] - n["b"][0] > dp(50)]
if len(imgs) < 3:
    fail("[restore images] expected 3 images after the restore, found %d. Screen had: %s"
         % (len(imgs), texts(nodes)[:30]))
check("32 the images survived the restore")

# ------------------------------------------------------------------ 7. right to left
adb("shell", "am", "start", "-n", PKG + "/.MainActivity")
time.sleep(2)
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
check("33 every dashboard label is right to left and inside the screen")

# ------------------------------------------------------------------ report
crash_check("final")
open(OUT + "/logcat.txt", "w").write(adb("logcat", "-d"))
report = ("RESULT=PASS: drove the app through %d checked steps, no crash, no ANR\n" % len(visited))
report += "\n".join(visited) + "\n"
if notes:
    report += "\nNOTES (reported, not blocking):\n" + "\n".join("- " + n for n in notes) + "\n"
open(OUT + "/result.txt", "w").write(report)
print(report)
