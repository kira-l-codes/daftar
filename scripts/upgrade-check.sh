#!/usr/bin/env bash
# Runs inside an emulator. Usage: upgrade-check.sh OLD.apk NEW.apk
# 1) install OLD, open it, install NEW over it (what the in-app updater does), open it
# 2) uninstall, fresh install NEW, open it
# Exits non-zero when the app is not alive afterwards or the log shows a fatal exception.
set -u
OLD=$1; NEW=$2
PKG=com.kiralcodes.daftar

alive() {
  sleep 10
  PID=$(adb shell pidof $PKG | tr -d '\r')
  adb logcat -d > "logcat-$1.txt"
  echo "== $1: pid '$PID'"
  grep -E "FATAL EXCEPTION|Process: $PKG|Unable to get provider|NoSuchMethod|ClassNotFound" "logcat-$1.txt" | head -30
  if [ -z "$PID" ] || grep -q "FATAL EXCEPTION" "logcat-$1.txt"; then echo "CRASH in step $1"; exit 1; fi
}

adb install "$OLD" || exit 2
# Since 1.13.0 the first start asks for the notification permission; that system dialog would stay on top of the app and hide the check, so grant it first.
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS 2>/dev/null || true
adb shell am start -W -n $PKG/.MainActivity
sleep 6
echo "== old version running: pid $(adb shell pidof $PKG)"
adb logcat -c
adb install -r "$NEW" || exit 3
adb shell am start -W -n $PKG/.MainActivity
alive upgrade

adb uninstall $PKG
adb logcat -c
adb install "$NEW" || exit 4
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS 2>/dev/null || true
adb shell am start -W -n $PKG/.MainActivity
alive fresh
echo "OK: app alive after upgrade and after fresh install"
