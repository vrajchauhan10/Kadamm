#!/bin/bash
# Runs the sync tests on the phone in the separate "Kadamm TEST" app, then removes it. Never use Gradle's
# connectedAndroidTest without -Pstress: it would install over the real app and uninstall it, with its data, afterwards.
set -e; cd "$(dirname "$0")/.."; T="$PWD/tools/android-build"; A="$T/sdk/platform-tools/adb"; P=com.stride.run.stress
export JAVA_HOME="$T/jdk/jdk-17.0.20.1+1/Contents/Home" ANDROID_HOME="$T/sdk" ANDROID_SDK_ROOT="$T/sdk" GRADLE_USER_HOME="$T/gradle-home"
"$T/gradle-8.9/bin/gradle" $GRADLE_ARGS -Pstress :app:assembleDebug :app:assembleDebugAndroidTest -q
"$A" install -r -t app/build/outputs/apk/debug/app-debug.apk; "$A" install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
"$A" shell cmd deviceidle whitelist +$P >/dev/null   # goes when the app is removed
# vivo freezes an app with no window after about 5 seconds, which looks like a hanging test: keep the test app thawed.
( while sleep 1.5; do "$A" shell am unfreeze --sticky $P >/dev/null 2>&1 || true; done ) & U=$!; trap 'kill $U 2>/dev/null' EXIT
"$A" shell am instrument -w "$@" $P.test/androidx.test.runner.AndroidJUnitRunner
[ -n "$KEEP" ] || { "$A" uninstall $P.test; "$A" uninstall $P; }
