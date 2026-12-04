#!/usr/bin/env bash
# Fetches the pinned stable-diffusion.cpp (and only its ggml submodule) for the optional on-device image engine.
set -euo pipefail
cd "$(dirname "$0")/.."
SD_COMMIT=5fdf590e4aa44598bdaeec3fbfa956aaed98b609
GGML_COMMIT=a30080c041b263044264b4dac3d043b3cdf6653b
mkdir -p third_party app/src/main/assets/licenses
if [[ ! -d third_party/stable-diffusion.cpp/.git ]]; then
 git init -q third_party/stable-diffusion.cpp
 git -C third_party/stable-diffusion.cpp remote add origin https://github.com/leejet/stable-diffusion.cpp.git
 git -C third_party/stable-diffusion.cpp fetch -q --depth 1 origin "$SD_COMMIT"
 git -C third_party/stable-diffusion.cpp checkout -q FETCH_HEAD
fi
[[ "$(git -C third_party/stable-diffusion.cpp rev-parse HEAD)" == "$SD_COMMIT" ]] || { echo 'Unexpected stable-diffusion.cpp commit' >&2; exit 1; }
git -C third_party/stable-diffusion.cpp submodule update -q --init --depth 1 ggml
[[ "$(git -C third_party/stable-diffusion.cpp/ggml rev-parse HEAD)" == "$GGML_COMMIT" ]] || { echo 'Unexpected ggml commit for stable-diffusion.cpp' >&2; exit 1; }
cp third_party/stable-diffusion.cpp/LICENSE app/src/main/assets/licenses/stable-diffusion.cpp-LICENSE.txt
cp third_party/stable-diffusion.cpp/ggml/LICENSE app/src/main/assets/licenses/ggml-sd-LICENSE.txt
