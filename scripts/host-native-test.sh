#!/usr/bin/env bash
# Evidence run on a desktop host (x86_64/arm64 Linux): builds the APK's JNI bridge + pinned llama.cpp natively, then
# HostInferenceTest downloads catalogue models with the production ModelDownloads (pinned URL, exact size, SHA-256),
# loads them through EmbeddedEngine/NativeLlama and generates text. Not a substitute for on-phone testing.
# Usage: scripts/host-native-test.sh <model-cache-dir> [catalogue-id ...]
set -euo pipefail
cd "$(dirname "$0")/.."
CACHE=${1:?model cache dir}; shift || true
[[ -f third_party/llama.cpp/include/llama.h ]] || bash scripts/fetch-llama.sh
BUILD=$(mktemp -d)/host; OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
cmake -S scripts/host-native -B "$BUILD" -G Ninja -DCMAKE_BUILD_TYPE=Release >/dev/null
cmake --build "$BUILD" --target vision_llama -j"$(nproc)" >/dev/null
javac --release 17 -d "$OUT" app/src/main/java/dev/vision/mobile/{ModelCatalog,ModelVault,ModelDownloads,ModelCompat,ModelCatalogueAudit,TransferRepository,TransferSupport,TransferAdvanced,EmbeddedEngine,NativeLlama,ProviderEndpoint}.java tests/HostInferenceTest.java
java -Djava.library.path="$BUILD" -cp "$OUT" dev.vision.mobile.HostInferenceTest "$CACHE" "$@"
