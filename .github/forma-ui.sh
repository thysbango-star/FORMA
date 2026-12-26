#!/usr/bin/env bash
# Forma's UI on the Android 8 emulator: first-run wallpaper setup, Home, swipe up to the App library, its Rovian
# tab (the installer), back, swipe down to the Control Centre, back, then Search. A screenshot at each step and a
# film of the whole walk. Taps go to text found on screen (uiautomator), so they follow the layout.
set -u
OUT=forma-ui
mkdir -p "$OUT"
PKG=com.rovian.forma
adb install -r -g Forma-debug.apk
{
  echo "Android $(adb shell getprop ro.build.version.release | tr -d '\r') (API $(adb shell getprop ro.build.version.sdk | tr -d '\r'))"
  adb shell wm size | tr -d '\r'
  adb shell wm density | tr -d '\r'
} > "$OUT/device.txt"
cat "$OUT/device.txt"
SIZE=$(adb shell wm size | tr -d '\r' | awk '{print $3}')
W=${SIZE%x*}; H=${SIZE#*x}
adb shell input keyevent 82 || true

shot() { sleep "${2:-2}"; adb exec-out screencap -p > "$OUT/$1.png"; echo "shot $1"; }
# Taps the centre of the first view whose text or description contains $1.
tap_text() {
  adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1
  adb pull /sdcard/ui.xml /tmp/ui.xml >/dev/null 2>&1
  local b
  b=$(python3 - "$1" <<'PY'
import re, sys
want = sys.argv[1]
xml = open('/tmp/ui.xml', encoding='utf-8', errors='replace').read()
for m in re.finditer(r'<node [^>]*>', xml):
    n = m.group(0)
    t = re.search(r' text="([^"]*)"', n); d = re.search(r'content-desc="([^"]*)"', n)
    if (t and want in t.group(1)) or (d and want in d.group(1)):
        x1, y1, x2, y2 = map(int, re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', n).groups())
        print((x1 + x2) // 2, (y1 + y2) // 2); break
PY
)
  if [ -n "$b" ]; then adb shell input tap $b; echo "tap '$1' at $b"; else echo "no '$1' on screen"; fi
}

adb shell cmd package set-home-activity "$PKG/.MainActivity" || true
adb logcat -c
adb shell screenrecord --time-limit 179 /sdcard/forma-ui.mp4 &
REC=$!
sleep 1
adb shell am start -W -n "$PKG/.MainActivity"
shot 01-wallpaper-setup 6
tap_text "Continue"
shot 02-home 4
adb shell input swipe $((W/2)) $((H*72/100)) $((W/2)) $((H*20/100)) 420
shot 03-library 3
tap_text "Rovian"
shot 04-library-rovian 3
# The installer: Get the first Rovian app that isn't installed, from its GitHub release.
tap_text "Get"
shot 04b-getting 3
shot 04c-getting-later 12
adb shell dumpsys window windows 2>/dev/null | grep -m1 mCurrentFocus | tr -d '\r' > "$OUT/focus-after-get.txt" || true
adb shell input keyevent 4
sleep 2
adb shell dumpsys window windows 2>/dev/null | grep -q "mCurrentFocus.*$PKG" || adb shell am start -n "$PKG/.MainActivity" >/dev/null
adb shell input keyevent 4
shot 05-back-home 2
adb shell input swipe $((W/2)) $((H*15/100)) $((W/2)) $((H*70/100)) 280
shot 06-control-centre 3
adb shell input keyevent 4
sleep 2
tap_text "Search"
shot 07-search 3
adb shell input text "Cal"
shot 08-search-typed 2
adb shell input keyevent 4
adb shell input keyevent 4
shot 09-home-again 3
adb shell input keyevent 3
shot 10-home-button 2
sleep 3
kill -INT "$REC" 2>/dev/null; wait "$REC" 2>/dev/null || true
sleep 2
adb pull /sdcard/forma-ui.mp4 "$OUT/forma-ui.mp4" || true
adb logcat -d -s AndroidRuntime:E RovianGlass:I HyperOH:I System.out:I > "$OUT/logcat.txt" || true
grep "FormaUI" "$OUT/logcat.txt" | head -80 || true
echo "---- crashes"
grep -A 30 "FATAL EXCEPTION" "$OUT/logcat.txt" | head -60 || true
