#!/usr/bin/env bash
# Installs Rovian on the emulator, visits the main screens, screenshots them and fails on a crash.
set -u
OUT=android-preview
mkdir -p $OUT
APK=androidApp/build/outputs/apk/release/androidApp-release.apk
adb install -r "$APK" || exit 1
adb logcat -c
adb shell am start -W -n com.rovian.forma/.MainActivity
sleep 10
adb exec-out screencap -p > $OUT/00-onboarding.png
adb shell am start -W -n com.rovian.forma/.MainActivity --ez forma_demo true --es forma_route home
sleep 8
adb exec-out screencap -p > $OUT/01-home.png
for r in glance centre library search write themes icons settings; do
  adb shell am start -W -n com.rovian.forma/.MainActivity --es forma_route $r
  sleep 6
  adb exec-out screencap -p > $OUT/02-$r.png
done
adb shell input keyevent KEYCODE_BACK
sleep 2
adb logcat -d > $OUT/logcat.txt
grep -E "FATAL EXCEPTION|AndroidRuntime" -A 30 $OUT/logcat.txt > $OUT/crashes.txt || true
(cd $OUT && zip -q -r ../Rovian-Android-preview.zip .)
if grep -q "FATAL EXCEPTION" $OUT/logcat.txt; then echo "Rovian crashed"; cat $OUT/crashes.txt | head -80; exit 1; fi
echo "No crashes."
