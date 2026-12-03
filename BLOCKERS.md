# BLOCKERS.md

## B1 Android toolchain unavailable
- Missing: Android SDK, NDK, Gradle, adb.
- Impact: P009-P011, P015, P043, P072, P079-P094, P108, P126, P148-P149, P183-P186, P194, P218-P245.
- Workaround: JVM tests and syntax parsing; CI evidence from remote.
- Update 2026-12-03: SDK 35 + Gradle 8.9 install and core `assembleDebug` work in the cloud session (not persisted between containers). NDK/native build and adb/device still unavailable.

## B2 Physical device unavailable
- Missing: iQOO 7 / Android 14 / emulator.
- Impact: all device/model/voice/UI acceptance phases.

## B3 External services/credentials
- Real provider/model/network tests require authorized user credentials and consent.

## B4 Native build verification
- NDK and device required for JNI compile and inference.