#!/bin/bash
# Install and drive the Outlook mail app on an emulator.
# Installs the APK, puts three images in the gallery for the attachment picker, launches the app
# and hands over to ci/drive.py, which walks the PIN, the notification, the exports, the search,
# the duplicate check and the backup/restore while checking for crashes after every step.
set -u
APK="$1"; PKG=com.registry.mail; ACT=com.registry.mail/.MainActivity
OUT=smoke-out; mkdir -p "$OUT"
fail() {
  echo "SMOKE FAIL: $1"
  adb logcat -d > "$OUT/logcat.txt" 2>&1
  adb exec-out screencap -p > "$OUT/screen.png" 2>/dev/null
  echo "RESULT=FAIL: $1" > "$OUT/result.txt"
  exit 1
}

adb wait-for-device
adb install -r -g "$APK" || fail "install failed"
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell dumpsys package $PKG > "$OUT/package.txt" 2>&1

SDK="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-/usr/local/lib/android/sdk}}"
AAPT2=$(find "$SDK/build-tools" -name aapt2 | sort | tail -1)
"$AAPT2" dump badging "$APK" > "$OUT/badging.txt" 2>&1
grep -E "^package:|^application-label:|^launchable-activity:" "$OUT/badging.txt" | tee "$OUT/label.txt"
grep -q "^application-label:'Outlook mail'$" "$OUT/badging.txt" || fail "launcher label is not exactly 'Outlook mail'"

# three solid-colour images in the gallery, so the photo picker has something to select
mkdir -p img
python3 - <<'PY'
import struct, zlib
def png(path, rgb, w=480, h=480):
    raw = b"".join(b"\x00" + bytes(rgb) * w for _ in range(h))
    def chunk(t, d):
        c = t + d
        return struct.pack(">I", len(d)) + c + struct.pack(">I", zlib.crc32(c) & 0xFFFFFFFF)
    ihdr = struct.pack(">IIBBBBB", w, h, 8, 2, 0, 0, 0)
    open(path, "wb").write(b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) +
                           chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
png("img/registry-1.png", (200, 40, 40))
png("img/registry-2.png", (40, 150, 60))
png("img/registry-3.png", (40, 80, 200))
PY
for i in 1 2 3; do
  adb push "img/registry-$i.png" "/sdcard/Pictures/registry-$i.png" || fail "could not push image $i"
  adb shell am broadcast -a android.intent.action.MEDIA_SCANNER_SCAN_FILE \
    -d "file:///sdcard/Pictures/registry-$i.png" >/dev/null 2>&1
done
adb shell ls -l /sdcard/Pictures/ | tee "$OUT/gallery-files.txt"

adb logcat -c
adb shell am start -W -n "$ACT" > "$OUT/start.txt" 2>&1
cat "$OUT/start.txt"
grep -q 'Status: ok' "$OUT/start.txt" || fail "am start did not report Status: ok"
sleep 6
PID=$(adb shell pidof "$PKG" | tr -d '\r')
[ -n "$PID" ] || fail "process $PKG is not alive after launch"
echo "process alive, pid $PID"

python3 ci/drive.py || { echo "SMOKE FAIL: app drive failed"; cat "$OUT/result.txt" 2>/dev/null; exit 1; }
cat "$OUT/result.txt"
