#!/bin/bash
set -eu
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
get vendor/kleidiai-v1.32.0-src.tar.gz https://github.com/ARM-software/kleidiai/releases/download/v1.32.0/kleidiai-v1.32.0-src.tar.gz
get app/src/main/assets/detect.tflite https://storage.googleapis.com/download.tensorflow.org/models/tflite/task_library/object_detection/android/lite-model_efficientdet_lite0_detection_metadata_1.tflite
get models/nanbeige.gguf https://huggingface.co/Nanbeige/Nanbeige4.3-3B-GGUF/resolve/fe50591c889c2beeb957f0bc39a9bec23783846f/Nanbeige4.3-3B-Q4_K_M.gguf
get models/whisper-small.bin https://huggingface.co/ggerganov/whisper.cpp/resolve/5359861c739e955e79d9a303bcbc70fb988958b1/ggml-small.bin
shasum -a 256 -c scripts/checksums
extract() {
    if [ ! -f "$2/.ready" ]; then
        mkdir -p "$2"
        tar xzf "$1" --strip-components=1 -C "$2"
        touch "$2/.ready"
    fi
}
extract vendor/llama.cpp-v1.1.1.tar.gz vendor/llama.cpp-v1.1.1
extract vendor/whisper.cpp-v1.9.6.tar.gz vendor/whisper.cpp-v1.9.6
extract vendor/kleidiai-v1.32.0-src.tar.gz vendor/kleidiai-v1.32.0
