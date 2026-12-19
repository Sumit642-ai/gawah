#!/bin/bash
# Runs inside the CI emulator (debug build). Takes a screenshot of every screen, then runs the
# robustness tests from the brief: font scale 1.3, rotation, app stopped mid-way, camera
# permission refused, airplane mode, the hidden reading test, and a full phone (last).
# Results: shots/*.png, shots/log.txt (crashes and app log), shots/robustness.txt.
set -u
APK=app/build/outputs/apk/debug/app-debug.apk
PKG=com.gawah.app
mkdir -p shots
R=shots/robustness.txt
: > "$R"
note() { echo "$*" | tee -a "$R"; }

adb install -r "$APK"
adb shell settings put system font_scale 1.0
adb shell settings put system accelerometer_rotation 0
adb shell settings put secure anr_show_background 0
# Turn the screen: "wm user-rotation" on newer Android, the old setting as a fallback.
rotate() { adb shell wm user-rotation lock "$1" >/dev/null 2>&1 || adb shell settings put system user_rotation "$1"; }
rotate 0
# Warm up: on a just-booted emulator an early launch can open Home instead of the screen asked for.
adb shell am start -S -W -n $PKG/.MainActivity >/dev/null; sleep 20

# Screens that read the sample paper need time: the reader loads its model on each fresh start.
# In Hindi and Marathi the sample is a Hindi paper: both readers load their models, so wait longer.
# Waits until the app logs "read N of 5" after it was opened (up to 150 s), then lets the screen
# settle. A fixed wait was too short on a cold start of the emulator.
# If the log can't be read this way, it falls back to the old fixed waits for the rest of the run.
POLL=1
read_done() { [ -n "$SINCE" ] && adb logcat -d -T "$SINCE" -s Gawah:I 2>/dev/null | grep -q "read [0-9] of"; }
wait_for() {
  case "$1" in
    scan|confirm|confirm-*|result|result-*)
      if [ "$POLL" = 1 ]; then
        local t=0
        until read_done || [ $t -ge 150 ]; do sleep 3; t=$((t + 3)); done
        if [ $t -ge 150 ]; then echo "warning: $1 $2 not seen read after 150 s; fixed waits from now on"; POLL=0; fi
        sleep 6
      else
        case "$2" in hi|mr) sleep 100 ;; *) sleep 50 ;; esac
      fi ;;
    # Record reads the saved record first; the first starts after install are slow.
    record) sleep 12 ;;
    *) sleep 6 ;;
  esac
}
open_screen() { # screen lang
  local extra=""
  [ "$1" != home ] && extra="--es gawah.screen $1"
  # Quoted for the phone's shell too: the format has a space in it.
  SINCE=$(adb shell "date +'%m-%d %H:%M:%S.000'" | tr -d '\r')
  echo "open $1 $2 at [$SINCE]"
  adb shell am start -S -W -n $PKG/.MainActivity $extra --es gawah.lang "$2" >/dev/null
  wait_for "$1" "$2"
}
# The emulator's own home app sometimes hangs and its "isn't responding" box covered every
# screenshot: such boxes are turned off for apps in the background and closed before each shot.
shot() {
  adb shell am broadcast -a android.intent.action.CLOSE_SYSTEM_DIALOGS >/dev/null 2>&1
  adb exec-out screencap -p > "shots/$1.png"; echo "saved shots/$1.png"
}
crashes() { adb logcat -d -s AndroidRuntime:E | grep -c "FATAL EXCEPTION" || true; }

# ---- 1. Every screen, English and Hindi ----
for lang in en hi; do
  for screen in home record scan confirm confirm-loan confirm-price confirm-learned result result-how next parts lock words home-privacy; do
    open_screen $screen $lang; shot "$lang-$screen"
  done
done

# ---- 1b. The other Indian languages: Home and Result, to check every script draws ----
for lang in mr bn ta te kn ml; do
  open_screen home $lang; shot "$lang-home"
  open_screen result $lang; shot "$lang-result"
  open_screen record $lang; shot "$lang-record"   # the app lock switch must fit
  open_screen lock $lang; shot "$lang-lock"
  open_screen words $lang; shot "$lang-words"
  case $lang in ta|ml)  # longest words
    open_screen confirm-price $lang; shot "$lang-confirm-price"
    open_screen result-how $lang; shot "$lang-result-how"
    open_screen home-privacy $lang; shot "$lang-home-privacy" ;;
  esac
done

# ---- 2. Big text: every screen at font scale 1.3 ----
adb shell settings put system font_scale 1.3
for screen in home record scan confirm confirm-price confirm-learned result result-how next lock; do
  open_screen $screen en; shot "en-$screen-font130"
done
# The longest words at large text: the save button on Record must be whole.
for lang in ta ml te; do
  open_screen record $lang; shot "$lang-record-font130"
done
open_screen result-how ta; shot "ta-result-how-font130"
open_screen home-privacy ta; shot "ta-home-privacy-font130"
adb shell settings put system font_scale 1.0
note "font scale 1.3: screenshots en-*-font130.png, crashes so far: $(crashes)"

# ---- 3. Rotation ----
rotate 1
for screen in home record confirm result next; do
  open_screen $screen en; shot "land-$screen"
done
rotate 0
# Turn the phone while a result is open: the result must stay.
open_screen result en
rotate 1; sleep 5; shot "rotate-live-result-land"
rotate 0; sleep 5; shot "rotate-live-result-back"
note "rotation: land-*.png and rotate-live-result-*.png, crashes so far: $(crashes)"

# ---- 4. App stopped by Android mid-way, then reopened ----
open_screen result en
adb shell input keyevent KEYCODE_HOME; sleep 3
adb shell am kill $PKG; sleep 2
alive=$(adb shell pidof $PKG || true)
adb shell am start -W -n $PKG/.MainActivity >/dev/null; sleep 8
shot "process-death-reopened"
note "app stopped on Result (process left: '${alive}'), reopened: process-death-reopened.png should be Home. crashes so far: $(crashes)"

# ---- 5. Camera permission refused ----
adb shell pm revoke $PKG android.permission.CAMERA || true
adb shell pm clear-permission-flags $PKG android.permission.CAMERA user-set user-fixed 2>/dev/null || true
open_screen scanlive en; sleep 2; shot "camera-asking"
adb shell input keyevent KEYCODE_BACK; sleep 3; shot "camera-refused"
note "camera refused: camera-asking.png (system question), camera-refused.png (app explains, offers gallery and typing). crashes so far: $(crashes)"

# ---- 6. Airplane mode: the whole sample path works ----
adb shell cmd connectivity airplane-mode enable || true
sleep 3
open_screen result en; shot "airplane-result"
adb shell cmd connectivity airplane-mode disable || true
note "airplane mode: airplane-result.png. crashes so far: $(crashes)"

# ---- 7. Hidden reading test: all 20 made-up certificates. Wait for the DONE line (up to 25 minutes). ----
adb shell am start -S -W -n $PKG/.MainActivity --es gawah.screen readtest --es gawah.lang en >/dev/null
for i in $(seq 1 150); do
  adb logcat -d -s Gawah:I | grep -q "readtest DONE" && break
  sleep 10
done
shot en-readtest
adb logcat -d -s Gawah:I | grep readtest > shots/readtest.txt || true

# ---- 8. Launcher icon ----
adb shell input keyevent KEYCODE_HOME; sleep 2
adb shell input swipe 540 2000 540 600 300; sleep 3
shot launcher

# ---- 9. Full phone (last: it can upset the emulator) ----
# Clear the app first, so saving must create its database on a phone with no space left.
adb shell pm clear $PKG
adb shell "dd if=/dev/zero of=/data/local/tmp/fill bs=8388608 2>/dev/null; true"
note "storage: $(adb shell df -h /data | tail -1)"
open_screen recordsave en; sleep 1; shot "storage-full-record"
open_screen home en; shot "storage-full-home"
adb shell rm -f /data/local/tmp/fill
note "full phone: storage-full-record.png should say it could not save. crashes so far: $(crashes)"

adb logcat -d -s AndroidRuntime:E Gawah:* > shots/log.txt || true
note "total crashes (FATAL EXCEPTION): $(crashes)"
ls -la shots
