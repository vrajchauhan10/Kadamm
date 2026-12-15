#!/bin/bash
# Builds the APK people install (release build, same signing key) and copies it to releases/kadamm-v<version>.apk.
# Pass "install" to also install it on a USB-connected phone, or "debug" to build and install the debuggable one instead
# (slow; only for looking at the app's data with run-as; nothing goes to releases/). Also builds the Wear OS app (releases/kadamm-wear-v<version>.apk);
# install that on a watch with: adb -s <watch> install -r releases/kadamm-wear-v<version>.apk
set -e
cd "$(dirname "$0")"
T="$PWD/tools/android-build"
export JAVA_HOME="$T/jdk/jdk-17.0.20.1+1/Contents/Home" ANDROID_HOME="$T/sdk" ANDROID_SDK_ROOT="$T/sdk" GRADLE_USER_HOME="$T/gradle-home"
if [ "$1" = "debug" ]; then "$T/gradle-8.9/bin/gradle" --offline :app:assembleDebug -q; "$T/sdk/platform-tools/adb" install -r app/build/outputs/apk/debug/app-debug.apk; exit 0; fi
"$T/gradle-8.9/bin/gradle" --offline :app:assembleRelease :wear:assembleDebug -q
VERSION=$(grep versionName version.properties | cut -d= -f2)
cp app/build/outputs/apk/release/app-release.apk "releases/kadamm-v$VERSION.apk"
echo "Built releases/kadamm-v$VERSION.apk"
if [ -f wear/build/outputs/apk/debug/wear-debug.apk ]; then cp wear/build/outputs/apk/debug/wear-debug.apk "releases/kadamm-wear-v$VERSION.apk"; echo "Built releases/kadamm-wear-v$VERSION.apk (Wear OS)"; fi
if [ "$1" = "install" ]; then "$T/sdk/platform-tools/adb" install -r "releases/kadamm-v$VERSION.apk"; fi
