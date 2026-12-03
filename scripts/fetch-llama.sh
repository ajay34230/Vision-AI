#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p third_party app/src/main/assets/licenses
if [[ ! -d third_party/llama.cpp/.git ]]; then
 git clone --depth 1 --branch b10000 https://github.com/ggml-org/llama.cpp.git third_party/llama.cpp
fi
[[ "$(git -C third_party/llama.cpp rev-parse HEAD)" == 47a39665e7081dc482feec169961acc09750a5c4 ]] || { echo 'Unexpected llama.cpp commit' >&2; exit 1; }
cp third_party/llama.cpp/LICENSE app/src/main/assets/licenses/llama.cpp-LICENSE.txt
