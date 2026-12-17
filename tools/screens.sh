#!/bin/bash
# Runs inside the CI emulator: opens each screen of the sample path and saves a screenshot.
set -u
APK=app/build/outputs/apk/debug/app-debug.apk
mkdir -p shots
adb install -r "$APK"
adb shell settings put system font_scale 1.0
for lang in en hi; do
  for screen in home record scan confirm result next parts; do
    if [ "$screen" = home ]; then extra=""; else extra="--es gawah.screen $screen"; fi
    adb shell am start -S -W -n com.gawah.app/.MainActivity $extra --es gawah.lang $lang >/dev/null
    if [ "$screen" = scan ] || [ "$screen" = result ] || [ "$screen" = confirm ]; then sleep 40; else sleep 6; fi
    adb exec-out screencap -p > "shots/$lang-$screen.png"
    echo "saved shots/$lang-$screen.png"
  done
done
# Big text check: Home and Result at font scale 1.3
adb shell settings put system font_scale 1.3
for screen in home result; do
  if [ "$screen" = home ]; then extra=""; else extra="--es gawah.screen $screen"; fi
  adb shell am start -S -W -n com.gawah.app/.MainActivity $extra --es gawah.lang en >/dev/null
  sleep 40
  adb exec-out screencap -p > "shots/en-$screen-font130.png"
done
adb shell settings put system font_scale 1.0
# Hidden reading test: all 20 made-up certificates. Wait for the DONE line (up to 25 minutes).
adb shell am start -S -W -n com.gawah.app/.MainActivity --es gawah.screen readtest --es gawah.lang en >/dev/null
for i in $(seq 1 150); do
  adb logcat -d -s Gawah:I | grep -q "readtest DONE" && break
  sleep 10
done
adb exec-out screencap -p > shots/en-readtest.png
adb shell input swipe 500 1800 500 600 300
sleep 2
adb exec-out screencap -p > shots/en-readtest-2.png
adb logcat -d -s Gawah:I | grep readtest > shots/readtest.txt || true
adb logcat -d -s AndroidRuntime:E Gawah:* > shots/log.txt || true
ls -la shots
