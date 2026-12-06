#!/usr/bin/env bash
set -euo pipefail

# Physical device / ADB smoke-test checklist for Lia AI (Play & Direct flavors)
echo "Checking connected ADB device..."
adb wait-for-device

PKG_PLAY="com.Lia.assistant"
PKG_DIRECT="com.Lia.assistant.direct"

echo "1. Install Play debug APK: adb install -r app/build/outputs/apk/play/debug/app-play-debug.apk"
echo "2. Cold launch Play flavor & verify no fatal crashes:"
echo "   adb shell am start -n $PKG_PLAY/.MainActivity"
echo "3. Verify Play merged manifest excludes restricted permissions:"
echo "   grep -E 'BIND_ACCESSIBILITY_SERVICE|SYSTEM_ALERT_WINDOW|QUERY_ALL_PACKAGES|SEND_SMS' app/build/intermediates/merged_manifest/playDebug/processPlayDebugManifest/AndroidManifest.xml && echo 'FAIL' || echo 'PASS: Clean'"
echo "4. Grant runtime permissions for smoke run if desired:"
echo "   adb shell pm grant $PKG_PLAY android.permission.RECORD_AUDIO"
echo "5. Install Direct debug APK: adb install -r app/build/outputs/apk/direct/debug/app-direct-debug.apk"
echo "   adb shell am start -n $PKG_DIRECT/.MainActivity"
