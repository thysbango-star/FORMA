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
  url=$(curl -s "https://api.github.com/repos/$1/releases?per_page=5" | jq -r --arg n "$2" '[.[] | .assets[] | select(.name == $n)][0].browser_download_url // empty')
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
# Home in the Liquid Glass looks, then in Graphite (dark), then back to how it was.
for v in DEFAULT:AUTO CLEAR:LIGHT TINTED:DARK DARK:AUTO; do
  adb shell am start -W -n com.rovian.forma/.MainActivity --es forma_route home --es forma_liquid $v
  sleep 6
  adb exec-out screencap -p > "$OUT/07-liquid-${v%%:*}-${v##*:}.png"
done
adb shell am start -W -n com.rovian.forma/.MainActivity --es forma_route home --es forma_theme graphite --es forma_liquid DEFAULT:AUTO
sleep 6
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
