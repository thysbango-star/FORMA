#!/usr/bin/env bash
# The glass lab on the Android 8 emulator: opens it in each mode, films the frosted one, and keeps the frame times
# each run logs (one RESULT line per mode). Nothing here changes the emulator's settings or wallpaper.
set -u
OUT=glass-lab
mkdir -p "$OUT"
# -g grants the permissions the app asks for, so the lab can read the emulator's own wallpaper (storage, from 8.1).
adb install -r -g Glass-lab.apk
{
  echo "Android $(adb shell getprop ro.build.version.release | tr -d '\r') (API $(adb shell getprop ro.build.version.sdk | tr -d '\r'))"
  adb shell wm size | tr -d '\r'
  adb shell wm density | tr -d '\r'
  adb shell cat /proc/meminfo | head -1 | tr -d '\r'
} > "$OUT/device.txt"
cat "$OUT/device.txt"
adb shell input keyevent 82 || true
for mode in plain tint frosted; do
  adb logcat -c
  adb shell am start -W -n com.rovian.forma.lab/com.rovian.forma.GlassLabActivity --es mode "$mode" --ei seconds 12
  REC=""
  if [ "$mode" = frosted ]; then
    adb shell screenrecord --time-limit 14 /sdcard/glass-frosted.mp4 &
    REC=$!
  fi
  sleep 7
  adb exec-out screencap -p > "$OUT/$mode.png"
  sleep 11
  adb logcat -d -s GlassLab:I RovianGlass:I HyperOH:I AndroidRuntime:E > "$OUT/$mode.log"
  if [ -n "$REC" ]; then wait "$REC" || true; fi
done
adb pull /sdcard/glass-frosted.mp4 "$OUT/glass-frosted.mp4" || true
grep -h "RESULT" "$OUT"/*.log | sed 's/.*RESULT //' > "$OUT/results.jsonl" || true
echo "---- results"
cat "$OUT/results.jsonl"
grep -h "AndroidRuntime" "$OUT"/*.log | head -40 || true
