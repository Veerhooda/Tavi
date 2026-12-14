#!/bin/bash
set -eu
cd "$(dirname "$0")/.."
export ANDROID_HOME="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
export JAVA_HOME="${JAVA_HOME:-$(/usr/libexec/java_home)}"
export PATH="$ANDROID_HOME/cmake/3.22.1/bin:$PATH"
# Android Studio's bundled runtime may lack JNI headers.
JDK="${RELAY_JDK:-$(/usr/libexec/java_home)}"
test -f "$JDK/include/jni.h" || { echo "Set RELAY_JDK to a local full JDK"; exit 1; }
bash scripts/deps.sh
cmake -G Ninja -S app/src/main/cpp -B build/host -DGGML_METAL=OFF -DGGML_ACCELERATE=ON -DRELAY_JDK="$JDK"
cmake --build build/host -j 4 --target relay
export RELAY_JNI="$PWD/build/host/librelay.dylib"
./gradlew testDebugUnitTest --tests '*LiveModelTest' --rerun-tasks
