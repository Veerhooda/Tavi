#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
export PATH="$ANDROID_HOME/platform-tools:$PATH"
if [ -d "/Applications/Android Studio.app/Contents/jbr/Contents/Home" ]; then export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"; fi
if [ -n "${1:-}" ]; then export ANDROID_SERIAL="$1"; fi
bash scripts/deps.sh
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am force-stop dev.relay
for f in qwen3.5-4b.gguf whisper-small.bin; do
    digest=$(awk -v name="models/$f" '$2==name {print $1}' scripts/checksums)
    test -n "$digest"
    if adb shell run-as dev.relay sha256sum "files/$f" 2>/dev/null | grep -q "^$digest "; then
        echo "$f already verified"
        continue
    fi
    adb shell -T "run-as dev.relay sh -c 'mkdir -p files && cat > files/$f.part'" < "models/$f"
    adb shell run-as dev.relay sha256sum "files/$f.part" | grep "^$digest "
    adb shell run-as dev.relay mv "files/$f.part" "files/$f"
done
adb shell am start -n dev.relay/.MainActivity
