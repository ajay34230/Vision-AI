#!/usr/bin/env bash
# Chat evidence with real local models (known-answer questions, follow-up, greeting). Usage: scripts/host-chat-test.sh <models-dir> <threads> <new|old> <id>...
set -euo pipefail
cd "$(dirname "$0")/.."
[[ -f third_party/llama.cpp/include/llama.h ]] || bash scripts/fetch-llama.sh
BUILD=${LLAMA_HOST_BUILD:-$(mktemp -d)/host}; OUT=$(mktemp -d); trap 'rm -rf "$OUT"' EXIT
cmake -S scripts/host-native -B "$BUILD" -G Ninja -DCMAKE_BUILD_TYPE=Release -DLLAMA_SRC="$PWD/third_party/llama.cpp" >/dev/null
cmake --build "$BUILD" --target vision_llama -j"$(nproc)" >/dev/null
src=$(sed -n 6p scripts/test-core.sh | grep -o '{[^}]*}')
eval "javac --release 17 -d \"$OUT\" app/src/main/java/dev/vision/mobile/$src.java tests/HostChatTest.java"
java -Djava.library.path="$BUILD" -cp "$OUT" dev.vision.mobile.HostChatTest "$@"
