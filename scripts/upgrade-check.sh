#!/usr/bin/env bash
# Runs inside the emulator job. Exit 1 when the app crashes after the upgrade.
set -u
PKG=com.kiralcodes.daftar
adb install apks/from.apk || exit 2
adb shell am start -W -n $PKG/.MainActivity
sleep 6
echo "== before upgrade: pid $(adb shell pidof $PKG)"
adb logcat -c
adb install -r apks/to.apk || exit 3
adb shell am start -W -n $PKG/.MainActivity
sleep 10
PID=$(adb shell pidof $PKG | tr -d '\r')
adb logcat -d > upgrade-logcat.txt
echo "== after upgrade: pid '$PID'"
grep -E "FATAL EXCEPTION|AndroidRuntime|Process: $PKG|Caused by|ClassNotFound|NoSuchMethod|ANR" upgrade-logcat.txt | head -60
if [ -z "$PID" ] || grep -q "FATAL EXCEPTION" upgrade-logcat.txt; then echo "CRASH after upgrade"; exit 1; fi
echo "OK: app alive after upgrade"
