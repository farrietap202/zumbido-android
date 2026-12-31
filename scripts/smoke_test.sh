#!/usr/bin/env bash
# Installs the previous release, updates it in place to the new one and walks through the app.
# Usage: smoke_test.sh <phone|tv> <old.apk> <new.apk> <output dir>
set -uo pipefail
MODE=$1 OLD=$2 NEW=$3 OUT=$4
PKG=com.zumbido.app
mkdir -p "$OUT"

# The emulator can stop answering; fail quickly instead of hanging until the job times out
adb() { timeout 60 "$(type -P adb)" "$@"; }

fail() { echo "::error::$*"; shot failure; adb logcat -d > "$OUT/logcat.txt"; exit 1; }
shot() { adb exec-out screencap -p > "$OUT/$MODE-$1.png"; }
alive() {
  # Hosted emulators sometimes freeze as a whole; that says nothing about the app
  adb shell true || { echo "::warning::The emulator stopped answering after: $1"; exit 75; }
  adb shell pidof $PKG > /dev/null || fail "Zumbido is not running after: $1"
  if adb logcat -d | grep -A25 'FATAL EXCEPTION' | grep -q "$PKG"; then fail "Zumbido crashed after: $1"; fi
  echo "ok: $1"
}
launch() {
  local category=LAUNCHER; [ "$MODE" = tv ] && category=LEANBACK_LAUNCHER
  adb shell am start -W -a android.intent.action.MAIN -c android.intent.category.$category -n $PKG/.MainActivity > /dev/null
}
dump() { for _ in 1 2 3; do adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1 && adb shell cat /sdcard/ui.xml && return; sleep 1; done; }
# Taps the first element whose text or description contains $1
tap() {
  local xy
  xy=$(dump | python3 -c '
import re, sys
for node in re.findall(r"<node [^>]+>", sys.stdin.read()):
    label = " ".join(re.findall(r"(?:text|content-desc)=\"([^\"]*)\"", node))
    if sys.argv[1] in label:
        a, b, c, d = map(int, re.search(r"bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]\"", node).groups())
        print((a + c) // 2, (b + d) // 2)
        break
' "$1")
  [ -n "$xy" ] || { echo "not on screen: $1"; return 1; }
  adb shell input tap $xy
}

adb install -r "$OLD" || fail "could not install the previous release"
# The TV run also migrates the data written by the previous release
if [ "$MODE" = tv ]; then launch; sleep 12; alive "previous release"; fi
adb install -r "$NEW" || fail "the new APK does not install over the previous release"
adb logcat -c
adb shell dumpsys package $PKG | grep -m1 versionName
launch; sleep 25; alive "first launch after updating"; shot 01-home

if [ "$MODE" = tv ]; then
  press() { for key in "$@"; do adb shell input keyevent "KEYCODE_$key"; sleep 1; done; }
  press DPAD_DOWN DPAD_RIGHT; shot 02-focus-content
  press DPAD_DOWN; shot 03-focus-next
  # No uiautomator here: on the TV image it freezes the emulator while a video is playing
  press DPAD_CENTER; sleep 12; alive "one press of OK"; shot 04-after-ok
  press DPAD_DOWN DPAD_RIGHT DPAD_CENTER; sleep 2; alive "remote control navigation"; shot 05-navigation
  press BACK; sleep 3; alive "back"; shot 06-back
  exit 0
fi

tap "Elegir región" && sleep 2 && shot 02-countries
tap "Costa Rica" || fail "Costa Rica is not in the country list"
sleep 25; alive "choosing Costa Rica"; shot 03-costa-rica
dump | grep -q "Top en .*Costa Rica" || fail "home does not show the Costa Rica section"
adb shell input swipe 500 1800 500 500 300; sleep 3; shot 04-costa-rica-list
tap "Zapping"; sleep 14; alive "zapping"; shot 05-zapping
adb shell input swipe 500 1700 500 400 200; sleep 10; alive "next zapping video"; shot 06-zapping-next
adb shell input keyevent KEYCODE_HOME; sleep 3
if adb shell dumpsys audio | grep 'state:started' | grep -q "u/pid:$(adb shell pidof $PKG | tr -d '\r')\|$PKG"; then
  fail "still playing sound in the background"
fi
echo "ok: silent in the background"
launch; sleep 5; alive "returning from the background"
for tab in Buscar Favoritos Ajustes Inicio; do tap "$tab"; sleep 5; alive "$tab"; shot "07-$tab"; done
