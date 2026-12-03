
## Local cloud-session build (2026-12-03) — SUCCESS (core, no native)
- Installed commandlinetools-linux-11076708, `platforms;android-35`, `build-tools;35.0.0` under /opt/android/sdk; Gradle 8.9.
- `ANDROID_HOME=/opt/android/sdk gradle --no-daemon -PwithoutNative :app:assembleDebug` → app-debug.apk built (Phase 01 sources).
- First attempt hit a transient Maven Central HTTP 429; retry succeeded.

## GitHub Actions Build (2026-12-03) — SUCCESS
- Run ID: 47048868798
- Run URL: https://github.com/ajay34230/Vision-AI/actions/runs/47048868798
- Core APK: vision-core-debug-apk (142,556 bytes, artifact ID 15690839250)
- Native APK: vision-native-debug-apk (2,327,493 bytes, artifact ID 15691641883)
- Both jobs passed: core-apk and native-apk
- APK signature verified by CI (apksigner)
- Native library (lib/arm64-v8a/libvision_llama.so) verified in native APK
- All 13 JVM test suites passed in CI

## GitHub Actions Ad-Test Build (2026-12-03) — SUCCESS
- Run ID: 47049476484
- Run URL: https://github.com/ajay34230/Vision-AI/actions/runs/47049476484
- Artifact: vision-adtest-debug-apk (6,755,550 bytes)
- Build flags: -PwithoutNative -PwithTestAds
- AndroidX enabled via gradle.properties (android.useAndroidX=true)
