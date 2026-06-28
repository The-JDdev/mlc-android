#!/usr/bin/env bash
# Build, install, and launch the app on a connected device.
#
# Usage:
#   ./install-and-run.sh        # debug build
#   ./install-and-run.sh release
#
# Requires adb on PATH (Android platform-tools) and a connected device.

set -euo pipefail

BUILD_TYPE="${1:-debug}"
PKG="com.jdx.videoplayer"

if [ "$BUILD_TYPE" = "debug" ]; then
    APP_ID="${PKG}.debug"
    APK="./app/build/outputs/apk/debug/app-debug.apk"
else
    APP_ID="$PKG"
    APK="./app/build/outputs/apk/release/app-release-unsigned.apk"
fi

echo "=== Building $BUILD_TYPE APK… ==="
./gradlew "assemble${BUILD_TYPE^}"

echo ""
echo "=== Installing on connected device… ==="
adb install -r "$APK"

echo ""
echo "=== Launching $APP_ID/.MainActivity ==="
adb shell am start -n "$APP_ID/com.jdx.videoplayer.ui.MainActivity"

echo ""
echo "=== Tailing logcat (filter: mlc) ==="
adb logcat -s mlc:V MPVLib:V MLCApp:V PlayerActivity:V
