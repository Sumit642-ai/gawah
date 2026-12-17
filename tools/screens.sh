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
adb logcat -d -s AndroidRuntime:E Gawah:* > shots/log.txt || true
ls -la shots
