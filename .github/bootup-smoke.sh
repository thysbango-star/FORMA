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
