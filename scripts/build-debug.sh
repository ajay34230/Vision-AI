#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mode="${1:-core}"
if [[ "$mode" != core && "$mode" != native ]]; then echo 'Usage: scripts/build-debug.sh [core|native]' >&2; exit 2; fi
command -v java >/dev/null || { echo 'JDK 17 required' >&2; exit 1; }
command -v gradle >/dev/null || { echo 'Gradle 8.9 required' >&2; exit 1; }
sdk="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
[[ -n "$sdk" && -f "$sdk/platforms/android-35/android.jar" && -x "$sdk/build-tools/35.0.0/apksigner" ]] || { echo 'Set ANDROID_HOME and install Android SDK platform 35 and build-tools 35.0.0' >&2; exit 1; }
bash scripts/test-core.sh
if [[ "$mode" == native ]]; then
  bash scripts/fetch-llama.sh
  bash scripts/fetch-sd.sh
  gradle --no-daemon :app:assembleDebug
else
  gradle --no-daemon -PwithoutNative :app:assembleDebug
fi
apk=app/build/outputs/apk/debug/app-debug.apk
"$sdk/build-tools/35.0.0/apksigner" verify --verbose "$apk"
if [[ "$mode" == native ]]; then unzip -Z1 "$apk" | grep -Fx 'lib/arm64-v8a/libvision_llama.so'; unzip -Z1 "$apk" | grep -Fx 'lib/arm64-v8a/libvision_sd.so'; fi
printf 'Verified debug APK: %s\n' "$apk"
