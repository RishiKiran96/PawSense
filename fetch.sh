#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
mkdir -p deps assets
download() {
 local url="$1" dst="$2" sum="$3"
 if [ -f "$dst" ] && printf '%s  %s\n' "$sum" "$dst" | sha256sum -c --status; then return; fi
 curl -fLsS --retry 2 --max-time 90 "$url" -o "$dst.tmp"
 printf '%s  %s\n' "$sum" "$dst.tmp" | sha256sum -c
 mv "$dst.tmp" "$dst"
}
m=https://dl.google.com/dl/android/maven2/com/google/ai/edge/litert
download "$m/litert/1.4.1/litert-1.4.1.aar" deps/litert.aar 815ef39f7d40f579adda1c7bcb7ce090685fb286777ffd8283f33202f67da1b4
download "$m/litert-api/1.4.1/litert-api-1.4.1.aar" deps/litert-api.aar ce5f6cc1924f0b9eb0fc339e0d3a3e6c9d041b9deb5e99f800fd6a42150f1875
download 'https://storage.googleapis.com/mediapipe-models/image_embedder/mobilenet_v3_small/float32/latest/mobilenet_v3_small.tflite' assets/vision.tflite bbbb4c51a55a53905af1daec995ca1aae355046f8839bb8c9f5ce9271394bc40
download 'https://storage.googleapis.com/download.tensorflow.org/models/tflite/task_library/audio_classification/android/lite-model_yamnet_classification_tflite_1.tflite' assets/audio.tflite 10c95ea3eb9a7bb4cb8bddf6feb023250381008177ac162ce169694d05c317de
unzip -p assets/audio.tflite yamnet_label_list.txt > assets/sound-labels.txt
unzip -p deps/litert.aar LICENSE > assets/LiteRT-LICENSE.txt
