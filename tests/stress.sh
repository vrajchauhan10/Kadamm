#!/bin/bash
# Tries a very long history without touching anyone's data: installs a separate app, "Kadamm TEST" (com.stride.run.stress),
# filled with made-up sessions, in the normal release build.   tests/stress.sh [sessions=20000]   |   update (newer code, same data)   |   remove
set -e; cd "$(dirname "$0")/.."; T="$PWD/tools/android-build"; A="$T/sdk/platform-tools/adb"; P=com.stride.run.stress
if [ "$1" = remove ]; then "$A" uninstall $P; exit 0; fi
export JAVA_HOME="$T/jdk/jdk-17.0.20.1+1/Contents/Home" ANDROID_HOME="$T/sdk" ANDROID_SDK_ROOT="$T/sdk" GRADLE_USER_HOME="$T/gradle-home"
if [ "$1" = update ]; then "$T/gradle-8.9/bin/gradle" --offline -Pstress :app:assembleRelease -q; "$A" install -r app/build/outputs/apk/release/app-release.apk; exit 0; fi
D="$(mktemp -d)"; python3 tests/stress_data.py "${1:-20000}" "$D"
"$T/gradle-8.9/bin/gradle" --offline -Pstress :app:assembleDebug :app:assembleRelease -q
"$A" uninstall $P >/dev/null 2>&1 || true; "$A" install -r app/build/outputs/apk/debug/app-debug.apk
"$A" shell run-as $P mkdir -p shared_prefs
for f in "$D"/*.xml; do "$A" push "$f" /data/local/tmp/kstress.xml >/dev/null; "$A" shell "cat /data/local/tmp/kstress.xml | run-as $P sh -c 'cat > shared_prefs/$(basename "$f")'"; done; "$A" shell rm /data/local/tmp/kstress.xml
# "check": stay on the debuggable build, let it move the sessions into its database and compare every one with the source.
if [ "$2" = check ]; then "$A" logcat -c; "$A" shell am start -n $P/com.stride.run.MainActivity >/dev/null; for i in $(seq 60); do "$A" logcat -d | grep -q 'sessions moved\|sessions can' && break; sleep 2; done; sleep 4; "$A" shell am force-stop $P
  "$A" logcat -d | grep -E 'sessions moved|sessions read|FATAL' | cut -c1-160
  for f in kadamm_sessions.db kadamm_sessions.db-wal; do "$A" exec-out run-as $P cat databases/$f > "$D/$f"; done; python3 tests/stress_check.py "$D"; fi
"$A" install -r app/build/outputs/apk/release/app-release.apk
