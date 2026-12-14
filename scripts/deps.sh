#!/bin/bash
set -euo pipefail
case "${1:-}" in
    ""|--build-only) ;;
    *) echo "Usage: bash scripts/deps.sh [--build-only]" >&2; exit 2 ;;
esac
cd "$(dirname "$0")/.."
mkdir -p vendor models app/src/main/assets
get() {
    if [ ! -s "$1" ]; then
        curl --retry 3 -fsSL "$2" -o "$1.part"
        mv "$1.part" "$1"
    fi
}
get vendor/llama.cpp-v1.1.1.tar.gz https://codeload.github.com/ggml-org/llama.cpp/tar.gz/refs/tags/v1.1.1
get vendor/whisper.cpp-v1.9.6.tar.gz https://codeload.github.com/ggml-org/whisper.cpp/tar.gz/refs/tags/v1.9.6
get app/src/main/assets/detect.tflite https://storage.googleapis.com/download.tensorflow.org/models/tflite/task_library/object_detection/android/lite-model_efficientdet_lite0_detection_metadata_1.tflite
if [ "${1:-}" = --build-only ]; then
    grep -v '  models/' scripts/checksums | shasum -a 256 -c -
else
    get models/nanbeige.gguf https://huggingface.co/Nanbeige/Nanbeige4.3-3B-GGUF/resolve/fe50591c889c2beeb957f0bc39a9bec23783846f/Nanbeige4.3-3B-Q4_K_M.gguf
    get models/whisper-small.bin https://huggingface.co/ggerganov/whisper.cpp/resolve/5359861c739e955e79d9a303bcbc70fb988958b1/ggml-small.bin
    shasum -a 256 -c scripts/checksums
fi
for dir in vendor/llama.cpp-v1.1.1 vendor/whisper.cpp-v1.9.6; do
    if [ ! -f "$dir/.ready" ]; then
        mkdir -p "$dir"
        tar xzf "$dir.tar.gz" --strip-components=1 -C "$dir"
        touch "$dir/.ready"
    fi
done
