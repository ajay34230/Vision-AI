#!/usr/bin/env bash
# Evidence run on a desktop host for the Images page models (SDXS, SD-Turbo, SD 1.5, Wan 2.1 video): builds the JNI
# bridge + pinned stable-diffusion.cpp natively, verifies each file's pinned SHA-256 and generates with the model's
# defaults. Not a substitute for on-phone testing.
# Usage: scripts/host-image-models-test.sh <files-dir> <out-dir> <threads> <model-id> [side frames steps maxRamGiB]
set -euo pipefail
cd "$(dirname "$0")/.."
[[ -f third_party/stable-diffusion.cpp/include/stable-diffusion.h ]] || bash scripts/fetch-sd.sh
BUILD=${SD_HOST_BUILD:-$(mktemp -d)/host-sd}; OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
cmake -S scripts/host-sd -B "$BUILD" -G Ninja -DCMAKE_BUILD_TYPE=Release >/dev/null
cmake --build "$BUILD" --target vision_sd -j"$(nproc)" >/dev/null
LIB=$(find "$BUILD" -name libvision_sd.so | head -1)
src=$(sed -n 6p scripts/test-core.sh | grep -o '{[^}]*}')
eval "javac --release 17 -d \"$OUT\" app/src/main/java/dev/vision/mobile/$src.java tests/HostImageModelsTest.java"
java -Djava.library.path="$(dirname "$LIB")" -cp "$OUT" dev.vision.mobile.HostImageModelsTest "$@"
