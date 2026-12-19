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
# Up to 60 minutes (240 papers at about 5 s each need about 20). Stop early if the app has died.
for i in $(seq 1 360); do
  r=$(result)
  echo "$r" | grep -qE "readtest2 (DONE|FAILED)" && break
  # A just-booted emulator can open the app without starting the test: start it again.
  if [ $((i % 12)) -eq 0 ] && [ "$i" -le 36 ] && ! echo "$r" | grep -q "readtest2 START"; then
    echo "::warning title=Big reading test::not started after $((i / 6)) min, starting it again"
    adb shell am start -S -W -n $PKG/.MainActivity --es gawah.screen readtest2 --es gawah.lang en >/dev/null
  fi
  [ $((i % 6)) -eq 0 ] && echo "after $((i / 6)) min: $(echo "$r" | grep -c '\.jpg') papers"
  if [ "$i" -gt 6 ] && [ -z "$(adb shell pidof $PKG 2>/dev/null | tr -d '\r')" ]; then
    echo "::warning title=Big reading test::the app is not running after $((i / 6)) min"
    break
  fi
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
# The Hindi and Marathi papers (app/src/debug/assets/testset3), read with both readers.
adb shell am start -S -W -n $PKG/.MainActivity --es gawah.screen readtest3 --es gawah.lang en >/dev/null
for i in $(seq 1 120); do
  adb shell run-as $PKG cat files/readtest3.txt 2>/dev/null | grep -qE "readtest3 (DONE|FAILED)" && break
  if [ "$i" -gt 6 ] && [ -z "$(adb shell pidof $PKG 2>/dev/null | tr -d '\r')" ]; then
    echo "::warning title=Hindi reading test::the app is not running"; break
  fi
  sleep 10
done
adb shell run-as $PKG cat files/readtest3.txt > shots2/readtest3.txt 2>/dev/null || true
adb shell run-as $PKG cat files/readtest3-ocr.txt > shots2/readtest3-ocr.txt 2>/dev/null || true
adb shell run-as $PKG cat files/readtest3-dev-ocr.txt > shots2/readtest3-dev-ocr.txt 2>/dev/null || true
echo "ocr dumps: $(grep -c '^P' shots2/readtest2-ocr.txt) + $(grep -c '^P' shots2/readtest-ocr.txt) papers"
adb exec-out screencap -p > shots2/end.png
{ echo "Gawah log:"; adb logcat -d -s Gawah:I AndroidRuntime:E | tail -400; } > shots2/logcat.txt
{ echo "Crashes (FATAL EXCEPTION count):"; adb logcat -d -s AndroidRuntime:E | grep -c "FATAL EXCEPTION" || true; } > shots2/crashes.txt
tail -3 shots2/readtest2.txt
echo "::notice title=Big reading test::$(grep -c '\.jpg' shots2/readtest2.txt) papers read; $(grep -E 'readtest2 (DONE|FAILED)' shots2/readtest2.txt | head -1)"
echo "::notice title=Hindi and Marathi::$(grep -E 'readtest3 (DONE|FAILED)' shots2/readtest3.txt | head -1)"
echo "::notice title=Original 20::$(grep -E 'readtest (DONE|FAILED)' shots2/readtest.txt | head -1)"
echo "::notice title=Crashes::$(tail -1 shots2/crashes.txt); last log lines: $(grep -E 'FATAL|Exception' shots2/logcat.txt | head -3 | tr '\n' ' ')"
# GitHub refuses empty files in a release.
find shots2 -type f -empty -print -delete
