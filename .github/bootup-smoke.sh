#!/usr/bin/env bash
# BootUp on an Android 8.0 emulator. Its screens, then a real restart: Android boots with its own boot animation,
# and only after that does BootUp show the Rovian startup. Fails if BootUp crashes.
set -u
OUT=bootup-preview
PKG=com.rovian.bootup
mkdir -p $OUT
shot() { adb exec-out screencap -p > "$OUT/$1.png"; }
adb install -r Rovian-BootUp.apk || exit 1
adb logcat -c
adb shell am start -W -n $PKG/.MainActivity
sleep 6; shot 01-startup-tab
adb shell am start -W -n $PKG/.MainActivity --es ci_tab OVERVIEW
sleep 3; shot 02-overview
adb shell am start -W -n $PKG/.MainActivity --es ci_tab OPTIMISE
sleep 3; shot 03-optimise
adb shell am start -W -n $PKG/.MainActivity --es ci_tab STARTUP --ez ci_enable true
sleep 3; shot 04-startup-on
adb logcat -d > $OUT/logcat-before.txt

# A real restart.
adb reboot
adb wait-for-device
for i in $(seq 1 120); do [ "$(adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ] && break; sleep 2; done
echo "Android finished starting after the restart" > $OUT/restart.txt
adb shell wm dismiss-keyguard 2>/dev/null || adb shell input keyevent 82
adb shell screenrecord --time-limit 16 /sdcard/startup.mp4 &
REC=$!
for i in $(seq -w 1 14); do sleep 1; shot "after-boot-$i"; done
wait $REC 2>/dev/null
sleep 1
adb pull /sdcard/startup.mp4 $OUT/startup-after-restart.mp4 || true
adb logcat -d > $OUT/logcat.txt
grep -E "BootUp" $OUT/logcat.txt > $OUT/bootup-log.txt || true
cat $OUT/bootup-log.txt
grep -E "FATAL EXCEPTION" -A 30 $OUT/logcat.txt > $OUT/crashes.txt || true
if grep -q "Process: $PKG" $OUT/crashes.txt; then echo "BootUp crashed"; head -60 $OUT/crashes.txt; exit 1; fi
echo "No crashes."

# Rovian Workspace on Android 8: open it, let the web app load, and show what a person sees.
if [ -f Rovian-Workspace.apk ]; then
  WS=com.rovian.workspace
  adb install -r Rovian-Workspace.apk > $OUT/workspace-install.txt 2>&1 || cat $OUT/workspace-install.txt
  adb shell dumpsys package com.google.android.webview | grep -m1 versionName > $OUT/workspace-webview.txt || true
  adb logcat -c
  adb shell am start -W -n $WS/.MainActivity
  sleep 3; shot workspace-01-opening
  sleep 20; shot workspace-02-loaded
  # On an emulator with the old built-in web engine the app offers the update: try anyway, to see the page itself.
  adb shell uiautomator dump /sdcard/ws.xml >/dev/null 2>&1 && adb pull /sdcard/ws.xml $OUT/workspace-screen.xml >/dev/null 2>&1
  XY=$(python3 - "$OUT/workspace-screen.xml" <<'PY'
import re, sys
try:
    s = open(sys.argv[1]).read()
except OSError:
    s = ""
m = re.search(r'text="Try anyway"[^>]*bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', s)
print(f"{(int(m[1]) + int(m[3])) // 2} {(int(m[2]) + int(m[4])) // 2}" if m else "")
PY
)
  if [ -n "$XY" ]; then adb shell input tap $XY; sleep 20; shot workspace-03-anyway; fi
  adb logcat -d > $OUT/workspace-logcat.txt
  grep -E "FATAL EXCEPTION" -A 30 $OUT/workspace-logcat.txt > $OUT/workspace-crashes.txt || true
  if grep -q "Process: $WS" $OUT/workspace-crashes.txt; then echo "Rovian Workspace crashed"; head -60 $OUT/workspace-crashes.txt; exit 1; fi
  echo "Rovian Workspace: no crashes."
fi
