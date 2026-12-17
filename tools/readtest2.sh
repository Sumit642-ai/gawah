#!/bin/bash
# Runs inside the CI emulator (debug build): the big reading test, made-up papers in
# app/src/debug/assets/testset2. The app writes one line per paper to files/readtest2.txt in
# its private folder; this script reads it with run-as (debug builds allow that).
# Results: shots2/readtest2.txt, shots2/end.png, shots2/logcat.txt, shots2/crashes.txt
set -u
APK=app/build/outputs/apk/debug/app-debug.apk
PKG=com.gawah.app
mkdir -p shots2
adb install -r "$APK"
adb shell am start -S -W -n $PKG/.MainActivity --es gawah.screen readtest2 --es gawah.lang en >/dev/null
result() { adb shell run-as $PKG cat files/readtest2.txt 2>/dev/null; }
for i in $(seq 1 200); do
  r=$(result)
  echo "$r" | grep -qE "readtest2 (DONE|FAILED)" && break
  [ $((i % 6)) -eq 0 ] && echo "after $((i / 6)) min: $(echo "$r" | grep -c '\.jpg') papers"
  sleep 10
done
result > shots2/readtest2.txt
echo "papers read: $(grep -c '\.jpg' shots2/readtest2.txt)" >> shots2/readtest2.txt
adb shell run-as $PKG cat files/readtest2-ocr.txt > shots2/readtest2-ocr.txt 2>/dev/null || true

# The original 20 papers too, so the parser can be tested on all of them on a computer.
adb shell am start -S -W -n $PKG/.MainActivity --es gawah.screen readtest --es gawah.lang en >/dev/null
for i in $(seq 1 60); do
  adb shell run-as $PKG cat files/readtest.txt 2>/dev/null | grep -qE "readtest (DONE|FAILED)" && break
  sleep 10
done
adb shell run-as $PKG cat files/readtest.txt > shots2/readtest.txt 2>/dev/null || true
adb shell run-as $PKG cat files/readtest-ocr.txt > shots2/readtest-ocr.txt 2>/dev/null || true
echo "ocr dumps: $(grep -c '^P' shots2/readtest2-ocr.txt) + $(grep -c '^P' shots2/readtest-ocr.txt) papers"
adb exec-out screencap -p > shots2/end.png
{ echo "Gawah log:"; adb logcat -d -s Gawah:I AndroidRuntime:E | tail -400; } > shots2/logcat.txt
{ echo "Crashes (FATAL EXCEPTION count):"; adb logcat -d -s AndroidRuntime:E | grep -c "FATAL EXCEPTION" || true; } > shots2/crashes.txt
tail -3 shots2/readtest2.txt
