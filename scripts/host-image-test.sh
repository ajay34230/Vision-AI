#!/usr/bin/env bash
# Evidence run on a desktop host: builds the image engine's JNI bridge + pinned stable-diffusion.cpp natively, then
# HostImageTest verifies the SDXS file against the catalogue SHA-256, generates a still, a keyframe animation (GIF),
# checks seed determinism and cancellation. Not a substitute for on-phone testing.
# Usage: scripts/host-image-test.sh <sdxs.gguf> <out-dir> [threads]
set -euo pipefail
cd "$(dirname "$0")/.."
MODEL=${1:?SDXS gguf path}; DEST=${2:?output dir}; THREADS=${3:-4}
[[ -f third_party/stable-diffusion.cpp/include/stable-diffusion.h ]] || bash scripts/fetch-sd.sh
BUILD=${SD_HOST_BUILD:-$(mktemp -d)/host-sd}; OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
cmake -S scripts/host-sd -B "$BUILD" -G Ninja -DCMAKE_BUILD_TYPE=Release >/dev/null
cmake --build "$BUILD" --target vision_sd -j"$(nproc)" >/dev/null
LIB=$(find "$BUILD" -name libvision_sd.so | head -1)
if nm -D --defined-only "$LIB" | grep -q ' ggml_'; then echo 'libvision_sd.so exports ggml symbols' >&2; exit 1; fi
src=$(sed -n 6p scripts/test-core.sh | grep -o '{[^}]*}')
eval "javac --release 17 -d \"$OUT\" app/src/main/java/dev/vision/mobile/$src.java tests/HostImageTest.java"
java -Djava.library.path="$(dirname "$LIB")" -cp "$OUT" dev.vision.mobile.HostImageTest "$MODEL" "$DEST" "$THREADS"
