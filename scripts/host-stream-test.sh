#!/usr/bin/env bash
# Streamed-model evidence on a Linux host: builds the JNI bridge + pinned llama.cpp, then runs HostStreamTest inside a
# cgroup-v1 memory limit (default 1.5 GiB) smaller than the model, so weights must be paged in from storage.
# Needs root and /sys/fs/cgroup/memory. Usage: scripts/host-stream-test.sh <model.gguf> [threads] [limit-bytes] [streamed]
set -euo pipefail
cd "$(dirname "$0")/.."
MODEL=${1:?model}; THREADS=${2:-4}; LIMIT=${3:-1610612736}; STREAMED=${4:-true}
[[ -f third_party/llama.cpp/include/llama.h ]] || bash scripts/fetch-llama.sh
BUILD=$(mktemp -d)/host; OUT=$(mktemp -d); trap 'rm -rf "$OUT"' EXIT
cmake -S scripts/host-native -B "$BUILD" -G Ninja -DCMAKE_BUILD_TYPE=Release -DLLAMA_SRC="$PWD/third_party/llama.cpp" >/dev/null
cmake --build "$BUILD" --target vision_llama -j"$(nproc)" >/dev/null
javac --release 17 -d "$OUT" app/src/main/java/dev/vision/mobile/{ImageGen,ModelCatalog,ModelCompat,EmbeddedEngine,NativeLlama,ProviderEndpoint}.java tests/HostStreamTest.java
CG=/sys/fs/cgroup/memory/vstream; mkdir -p $CG; echo "$LIMIT" > $CG/memory.limit_in_bytes; echo 0 > $CG/memory.max_usage_in_bytes || true
sync; echo 1 > /proc/sys/vm/drop_caches 2>/dev/null || true
bash -c "echo \$\$ > $CG/cgroup.procs; exec java -Xmx256m -Djava.library.path=$BUILD -cp $OUT dev.vision.mobile.HostStreamTest $MODEL $THREADS $STREAMED 48"
