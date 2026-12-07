#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p third_party app/src/main/assets/licenses
if [[ ! -d third_party/llama.cpp/.git ]]; then
 git clone --depth 1 --branch b11157 https://github.com/ggml-org/llama.cpp.git third_party/llama.cpp
fi
[[ "$(git -C third_party/llama.cpp rev-parse HEAD)" == 53ed051ce5e8193652e449f43216ca3859454f49 ]] || { echo 'Unexpected llama.cpp commit' >&2; exit 1; }
cp third_party/llama.cpp/LICENSE app/src/main/assets/licenses/llama.cpp-LICENSE.txt
