#!/usr/bin/env bash
# Installs the debug APK on the running emulator, seeds sample runs, drives the
# app through its screens and saves screenshots to ./screenshots.
set -uo pipefail
PKG=com.hill.stride
OUT=screenshots
mkdir -p "$OUT"
DEN=$(adb shell wm density | tr -dc '0-9\n' | tail -1)
SIZE=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1)
W=${SIZE%x*}; H=${SIZE#*x}
dp() { echo $(( $1 * DEN / 160 )); }
shot() { sleep "${2:-3}"; adb exec-out screencap -p > "$OUT/$1.png"; echo "saved $1"; }
geo() { adb emu geo fix "$2" "$1" >/dev/null; }   # geo LAT LON

adb shell settings put global sysui_demo_allowed 1
adb shell am broadcast -a com.android.systemui.demo -e command enter >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command clock -e hhmm 0730 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command battery -e level 86 -e plugged false >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command network -e wifi show -e level 4 >/dev/null
adb shell am broadcast -a com.android.systemui.demo -e command notifications -e visible false >/dev/null

adb install -r app/build/outputs/apk/debug/app-debug.apk
for p in ACCESS_FINE_LOCATION ACCESS_COARSE_LOCATION POST_NOTIFICATIONS; do
  adb shell pm grant $PKG android.permission.$p || true
done
adb shell dumpsys deviceidle whitelist +$PKG

python3 tools/screenshots/seed_db.py /tmp/runs.db
adb push /tmp/runs.db /data/local/tmp/runs.db
adb shell chmod 644 /data/local/tmp/runs.db
adb shell "run-as $PKG mkdir -p databases"
adb shell "run-as $PKG cp /data/local/tmp/runs.db databases/runs.db"

geo 40.7790 -73.9690
sleep 2
adb shell am start -n $PKG/.MainActivity
shot 1-run-ready 10

# Floating nav bar centre: bottom inset + 12dp + 34dp from the bottom edge.
NAV_Y=$(( H - $(dp 70) ))
SLOT=$(( (W - 2 * $(dp 30)) / 3 ))
NAV_X0=$(( $(dp 30) + SLOT / 2 ))
tap_nav() { adb shell input tap $(( NAV_X0 + $1 * SLOT )) $NAV_Y; }

tap_nav 1
shot 2-history 4
adb shell input tap $(( W / 2 )) $(dp 230)
shot 3-run-detail 9
adb shell input keyevent KEYCODE_BACK
sleep 2
tap_nav 2
shot 4-stats 4
adb shell input swipe $(( W / 2 )) $(( H * 3 / 4 )) $(( W / 2 )) $(( H / 4 )) 400
shot 5-stats-bests 3

# Live run: start, then walk the emulator along a path at ~3.6 m/s.
tap_nav 0
sleep 4
START_Y=$(( H - $(dp 24) - $(dp 100) - $(dp 22) - $(dp 65) ))
adb shell input tap $(( W / 2 )) $START_Y
LAT=40.7790; LON=-73.9690
for i in $(seq 1 110); do
  LAT=$(python3 -c "import math;print(f'{40.7790 + 0.00003*$i + 0.0004*math.sin($i/18):.6f}')")
  LON=$(python3 -c "import math;print(f'{-73.9690 + 0.00002*$i + 0.0003*(1-math.cos($i/22)):.6f}')")
  geo "$LAT" "$LON"
  sleep 1
done
shot 6-run-live 2
