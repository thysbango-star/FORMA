#!/usr/bin/env bash
# Installs Rovian on the emulator, visits the main screens, screenshots them and fails on a crash.
set -u
OUT=android-preview
mkdir -p $OUT
# The emulator's own launcher sometimes goes "not responding" in the background; its dialog would cover a
# screenshot, so wait it out (Back chooses Wait) before taking one.
calm() { for i in 1 2 3; do adb shell dumpsys window windows | grep -q "Application Not Responding" && { adb shell input keyevent 4; sleep 2; }; done; }
APK=androidApp/build/outputs/apk/release/androidApp-release.apk
adb install -r "$APK" || exit 1
adb logcat -c
adb shell am start -W -n com.rovian.forma/.MainActivity
sleep 10
adb exec-out screencap -p > $OUT/00-onboarding.png
adb shell am start -W -n com.rovian.forma/.MainActivity --ez forma_demo true --es forma_route home
sleep 8
adb exec-out screencap -p > $OUT/01-home.png
for r in glance centre library search write themes icons settings wallpaper motion; do
  adb shell am start -W -n com.rovian.forma/.MainActivity --es forma_route $r
  sleep 6
  adb exec-out screencap -p > $OUT/02-$r.png
done
# Soreno comes with Forma: Settings › Apps offers it; fetch and check the real release (no install), then look again.
adb shell am start -W -n com.rovian.forma/.MainActivity --es forma_route apps
sleep 4
adb exec-out screencap -p > $OUT/05-soreno-offer.png
adb shell am start -W -n com.rovian.forma/.MainActivity --es forma_route apps --ez forma_fetch_soreno true
sleep 45
adb exec-out screencap -p > $OUT/06-soreno-fetched.png
adb shell su 0 ls -l /data/data/com.rovian.forma/cache/apps/ > $OUT/soreno-cache.txt 2>&1 || true
# EXO: install real Rovian apps the way people do (downloaded from GitHub, not from Soreno) and check EXO finds them.
for spec in "thysbango-star/Nude RovianDefender.apk" "thysbango-star/Soreno Soreno.apk" "thysbango-star/nebula Nebula.apk"; do
  set -- $spec
  url=$(curl -s ${GH_TOKEN:+-H "Authorization: Bearer $GH_TOKEN"} "https://api.github.com/repos/$1/releases?per_page=5" | jq -r --arg n "$2" '[.[] | .assets[] | select(.name == $n)][0].browser_download_url // empty')
  [ -n "$url" ] && curl -sL -o "/tmp/$2" "$url" && adb install -r "/tmp/$2" > "$OUT/exo-install-$2.txt" 2>&1 || true
done
adb shell am start -W -n com.rovian.forma/.MainActivity --es forma_route exo
sleep 5
# Installing apps can leave the emulator's own launcher "not responding" in the background; its dialog would cover
# the screenshot, so wait it out (Back chooses Wait).
for i in 1 2 3; do adb shell dumpsys window windows | grep -q "Application Not Responding" && { adb shell input keyevent 4; sleep 2; }; done
adb exec-out screencap -p > $OUT/09-exo.png
adb shell input swipe 540 1700 540 700 400
sleep 2
adb exec-out screencap -p > $OUT/09-exo-more.png
# Laptop features: Ctrl Space opens Search (Android 13+ can inject key combinations), and on a tablet the menu
# bar's Apps menu.
adb shell am start -W -n com.rovian.forma/.MainActivity --es forma_route home
sleep 3; calm
if [ "$(adb shell getprop ro.build.version.sdk | tr -d '\r')" -ge 33 ]; then
  adb shell input keycombination 113 62 && sleep 2 && adb exec-out screencap -p > $OUT/10-ctrl-space.png
  adb shell input keyevent 111; sleep 1; adb shell input keyevent 111; sleep 2   # the first Esc closes the on-screen keyboard
fi
SIZE=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1)
if [ "${SIZE%%x*}" -ge 1600 ] 2>/dev/null; then
  adb shell uiautomator dump /sdcard/home.xml >/dev/null 2>&1 && adb pull /sdcard/home.xml $OUT/home-tree.xml >/dev/null 2>&1
  XY=$(python3 - "$OUT/home-tree.xml" <<'PY'
import re, sys
try: s = open(sys.argv[1]).read()
except OSError: s = ""
m = re.search(r'text="Apps"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s)
print(f"{(int(m[1]) + int(m[3])) // 2} {(int(m[2]) + int(m[4])) // 2}" if m else "")
PY
)
  adb exec-out screencap -p > $OUT/10-menu-bar.png
  if [ -n "$XY" ]; then adb shell input tap $XY; sleep 2; adb exec-out screencap -p > $OUT/10-menu-bar-apps.png; adb shell input keyevent 4; sleep 1; fi
fi
# The app drawer: swipe sideways from "All apps" to the next categories.
adb shell am start -W -n com.rovian.forma/.MainActivity --es forma_route library
sleep 4
for i in 1 2 3; do
  adb shell input swipe 900 1300 150 1300 220
  sleep 2
  adb exec-out screencap -p > $OUT/03-drawer-$i.png
done
adb shell input keyevent KEYCODE_BACK
sleep 2
# HyperOH benchmark: rapid sideways swipes through the drawer's categories (there and back), then opening another
# app and coming back. Measured with gfxinfo. On this emulator (software GPU) it's a report; the targets for real
# Android 8 phones are in the HyperOH spec. An ANR fails the run.
adb shell am start -W -n com.rovian.forma/.MainActivity --es forma_route library
sleep 3
adb shell dumpsys gfxinfo com.rovian.forma reset > /dev/null
for i in 1 2 3 4 5; do adb shell input swipe 900 1300 150 1300 160; sleep 0.5; done
for i in 1 2 3 4 5; do adb shell input swipe 150 1300 900 1300 160; sleep 0.5; done
adb shell dumpsys gfxinfo com.rovian.forma > $OUT/hyperoh-swipes.txt
# Then finger-speed drags (400 ms each, like a person), filmed so the motion can be checked frame by frame.
adb shell screenrecord --time-limit 9 /sdcard/drawer-swipes.mp4 &
REC=$!
sleep 1
for i in 1 2 3; do adb shell input swipe 900 1300 150 1300 400; sleep 0.7; done
for i in 1 2 3; do adb shell input swipe 150 1300 900 1300 400; sleep 0.7; done
wait $REC 2>/dev/null; sleep 1
adb pull /sdcard/drawer-swipes.mp4 $OUT/drawer-swipes.mp4 > /dev/null 2>&1 || true
adb shell am start -W -a android.settings.SETTINGS > $OUT/hyperoh-launch.txt
sleep 2
adb shell dumpsys gfxinfo com.rovian.forma reset > /dev/null
adb shell am start -W -n com.rovian.forma/.MainActivity --es forma_route home >> $OUT/hyperoh-launch.txt
sleep 3
adb shell dumpsys gfxinfo com.rovian.forma > $OUT/hyperoh-return.txt
adb logcat -d -s HyperOH > $OUT/hyperoh-log.txt || true
python3 - "$OUT" <<'PY' || true
import re, sys, os
out = sys.argv[1]
def stats(name):
    t = open(os.path.join(out, name), errors="replace").read()
    g = lambda pat: (re.search(pat, t) or [None, "?"])[1]
    return {"frames": g(r"Total frames rendered: (\d+)"), "janky": g(r"Janky frames: \d+ \(([\d.]+)%\)"),
            "p50": g(r"50th percentile: (\d+)ms"), "p90": g(r"90th percentile: (\d+)ms"),
            "p95": g(r"95th percentile: (\d+)ms"), "p99": g(r"99th percentile: (\d+)ms"),
            "missed_vsync": g(r"Number Missed Vsync: (\d+)"), "slow_ui": g(r"Number Slow UI thread: (\d+)"),
            "high_input_latency": g(r"Number High input latency: (\d+)")}
lines = ["HyperOH emulator report (software GPU: compare runs, not against phone targets)"]
for label, f in [("Drawer swipes x10", "hyperoh-swipes.txt"), ("Return from another app", "hyperoh-return.txt")]:
    s = stats(f)
    lines.append(f"{label}: frames {s['frames']}, janky {s['janky']}%, p50 {s['p50']} ms, p90 {s['p90']} ms, p95 {s['p95']} ms, p99 {s['p99']} ms, "
                 f"missed vsync {s['missed_vsync']}, slow UI thread {s['slow_ui']}, high input latency {s['high_input_latency']}")
for l in open(os.path.join(out, "hyperoh-launch.txt"), errors="replace"):
    if l.startswith(("TotalTime", "WaitTime", "ThisTime")): lines.append("Launch " + l.strip())
open(os.path.join(out, "hyperoh-report.txt"), "w").write("\n".join(lines) + "\n")
print("\n".join(lines))
PY
if adb logcat -d | grep -q "ANR in com.rovian.forma"; then echo "Forma stopped responding (ANR)"; adb logcat -d | grep -A20 "ANR in com.rovian.forma" > $OUT/anr.txt; exit 1; fi
# Home in the Liquid Glass looks, then in Graphite (dark), then back to how it was.
for v in DEFAULT:AUTO CLEAR:LIGHT TINTED:DARK DARK:AUTO; do
  adb shell am start -W -n com.rovian.forma/.MainActivity --es forma_route home --es forma_liquid $v
  sleep 6; calm
  adb exec-out screencap -p > "$OUT/07-liquid-${v%%:*}-${v##*:}.png"
done
adb shell am start -W -n com.rovian.forma/.MainActivity --es forma_route home --es forma_theme graphite --es forma_liquid DEFAULT:AUTO
sleep 6; calm
adb exec-out screencap -p > $OUT/08-graphite-liquid.png
adb shell am start -W -n com.rovian.forma/.MainActivity --es forma_route centre
sleep 5
adb exec-out screencap -p > $OUT/08-graphite-centre.png
adb shell am start -W -n com.rovian.forma/.MainActivity --es forma_route home --es forma_theme warm-white --es forma_liquid off
sleep 4
# The phone's own wallpaper should now match Rovian's: check the lock screen and Android's record.
adb shell dumpsys wallpaper > $OUT/wallpaper.txt 2>&1 || true
adb shell input keyevent KEYCODE_SLEEP
sleep 2
adb shell input keyevent KEYCODE_WAKEUP
sleep 3
adb exec-out screencap -p > $OUT/04-lock-screen.png
adb shell wm dismiss-keyguard || true
sleep 2
adb logcat -d > $OUT/logcat.txt
grep -E "FATAL EXCEPTION|AndroidRuntime" -A 30 $OUT/logcat.txt > $OUT/crashes.txt || true
(cd $OUT && zip -q -r ../Rovian-Android-preview.zip .)
if grep -q "FATAL EXCEPTION" $OUT/logcat.txt; then echo "Rovian crashed"; cat $OUT/crashes.txt | head -80; exit 1; fi
echo "No crashes."
