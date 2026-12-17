#!/bin/bash
# Runs inside the CI emulator (debug build): the big reading test, made-up papers in
# app/src/debug/assets/testset2. Writes shots2/readtest2.txt (one line per paper, then DONE).
set -u
APK=app/build/outputs/apk/debug/app-debug.apk
PKG=com.gawah.app
mkdir -p shots2
adb install -r "$APK"
adb logcat -c
adb shell am start -S -W -n $PKG/.MainActivity --es gawah.screen readtest2 --es gawah.lang en >/dev/null
for i in $(seq 1 240); do
  adb logcat -d -s Gawah:I | grep -q "readtest2 DONE" && break
  sleep 10
done
adb logcat -d -s Gawah:I | grep "readtest2" | sed 's/^.*readtest2 /readtest2 /' > shots2/readtest2.txt || true
adb logcat -d -s AndroidRuntime:E > shots2/crashes.txt || true
tail -1 shots2/readtest2.txt
