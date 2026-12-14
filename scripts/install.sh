#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
if [ -d "/Applications/Android Studio.app/Contents/jbr/Contents/Home" ]; then export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"; fi
if [ -n "${1:-}" ]; then export ANDROID_SERIAL="$1"; fi
if [ "${OFFLINE:-0}" != "1" ]; then
    bash scripts/deps.sh
    ./gradlew :app:assembleDebug
else
    shasum -a 256 -c scripts/checksums
    ./gradlew :app:assembleDebug --offline
fi
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am force-stop dev.relay
adb shell mkdir -p /sdcard/Download/Tavi
for f in nanbeige.gguf whisper-small.bin; do
    digest=$(awk -v name="models/$f" '$2==name {print $1}' scripts/checksums)
    test -n "$digest"
    if ! adb shell sha256sum "/sdcard/Download/Tavi/$f" 2>/dev/null | grep -q "^$digest "; then
        adb push "models/$f" "/sdcard/Download/Tavi/$f.part"
        adb shell sha256sum "/sdcard/Download/Tavi/$f.part" | grep "^$digest "
        adb shell mv "/sdcard/Download/Tavi/$f.part" "/sdcard/Download/Tavi/$f"
    else
        echo "$f already verified in /sdcard/Download/Tavi"
    fi
    if adb shell run-as dev.relay sha256sum "files/$f" 2>/dev/null | grep -q "^$digest "; then
        echo "$f already verified in app storage"
        continue
    fi
    if ! adb shell -T "run-as dev.relay sh -c 'mkdir -p files && cat > files/$f.part'" < "models/$f" 2>/dev/null; then
        echo "Note: run-as unavailable on this ROM; use Menu -> Import offline models or grant Storage access to load from /sdcard/Download/Tavi/$f"
        continue
    fi
    adb shell run-as dev.relay sha256sum "files/$f.part" | grep "^$digest "
    adb shell run-as dev.relay mv "files/$f.part" "files/$f"
done
adb shell am start -n dev.relay/.MainActivity
