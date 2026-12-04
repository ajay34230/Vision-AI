#!/usr/bin/env bash
# Evidence run on a desktop host (x86_64/arm64 Linux): builds the APK's JNI bridge + pinned llama.cpp natively, then
# HostInferenceTest downloads catalogue models with the production ModelDownloads (pinned URL, exact size, SHA-256),
# loads them through EmbeddedEngine/NativeLlama and generates text. Not a substitute for on-phone testing.
# Usage: scripts/host-native-test.sh <model-cache-dir> [catalogue-id ...]
set -euo pipefail
cd "$(dirname "$0")/.."
CACHE=${1:?model cache dir}; shift || true
# LLAMA_SRC=<dir> evaluates a candidate llama.cpp revision with the same bridge (05.05); default is the pinned one.
if [[ -z "${LLAMA_SRC:-}" ]]; then [[ -f third_party/llama.cpp/include/llama.h ]] || bash scripts/fetch-llama.sh; LLAMA_SRC=$PWD/third_party/llama.cpp; fi
BUILD=$(mktemp -d)/host; OUT=$(mktemp -d)
trap 'rm -rf "$OUT"' EXIT
cmake -S scripts/host-native -B "$BUILD" -G Ninja -DCMAKE_BUILD_TYPE=Release -DLLAMA_SRC="$LLAMA_SRC" >/dev/null
cmake --build "$BUILD" --target vision_llama -j"$(nproc)" >/dev/null
javac --release 17 -d "$OUT" app/src/main/java/dev/vision/mobile/{ImageGen,ModelCatalog,ModelVault,ModelDownloads,ModelCompat,ModelCatalogueAudit,TransferRepository,TransferSupport,TransferAdvanced,EmbeddedEngine,NativeLlama,ProviderEndpoint}.java tests/HostInferenceTest.java
java -Djava.library.path="$BUILD" -cp "$OUT" dev.vision.mobile.HostInferenceTest "$CACHE" "$@"
