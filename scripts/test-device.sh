#!/usr/bin/env bash
# Run on one dedicated ARM64 test device. No model downloads or personal accounts.
set -euo pipefail
cd "$(dirname "$0")/.."
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
if [[ -n "${1:-}" ]]; then export ANDROID_SERIAL="$1"; fi
adb get-state >/dev/null
adb shell getprop ro.product.cpu.abilist | grep -q arm64-v8a || {
    echo 'Use an arm64-v8a Android test device.' >&2
    exit 1
}
bash scripts/deps.sh --build-only
./gradlew :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
mkdir -p build/reports
report=build/reports/device-tests.txt
adb shell am instrument -w -e class dev.relay.LabDeviceTest,dev.relay.DeviceTest#scanLabel \
    dev.relay.test/androidx.test.runner.AndroidJUnitRunner | tee "$report"
# adb can return zero even when an assertion fails or the runner crashes.
grep -Eq '^OK \([1-9][0-9]* tests?\)' "$report"
