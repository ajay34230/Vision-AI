# TEST_REPORT.md

## 2026-12-04 release APK (Aurora redesign)
`gradle :app:assembleRelease` with native engines (lint steps skipped: Maven Central returned HTTP 429 for lint's own dependencies), zipaligned (16 KB) and signed with a test key kept outside the repository. Result: Vision-0.16.0-release.apk, 53.4 MB, arm64-v8a (libvision_llama.so 3.5 MB, libvision_sd.so 49.4 MB), targetSdk 35, not debuggable, SHA-256 421eab0c315b9277ef0365939a62abe73e89b401c8e03f3ac3279ea177cd096e. Not yet installed on a phone.

## 2026-12-04 run (Stage T complete on the host: T01–T11)
`bash scripts/test-core.sh`: 48 suites pass, incl. ApkTestingTest 51, ApkInspectorTest 24, ArtifactDownloadTest 11, TestingWiringTest 12. Robolectric ScreenshotTest: all tests pass (every page incl. Testing, a result with issues). `gradle -PwithoutNative :app:assembleDebug`: debug APK builds (Shizuku 13.1.5). Not run: anything on a real phone, real Shizuku, real CI artifact download — see DEVICE_TEST_PLAN.md › Stage T.

## 2026-12-04 run (Stage T: T01–T09)
All host suites pass (`bash scripts/test-core.sh`), including ApkTestingTest 51 (simulated device: policy, UI analysis, diagnostics, explorer, report, emergency stop) and ApkInspectorTest 24. Debug APK assembles with Shizuku 13.1.5. Robolectric screenshots of Projects › Testing (status, target, result with issues). Not run: any real-device test (Shizuku, accessibility, installs) — see DEVICE_TEST_PLAN.md.

## 2026-12-03 run (05.05 b10000, 05.14–05.19, reasoning blocks)
29/29 JVM suites pass (MemoryEstimateTest 45, StreamingTest 38, TruncationTest 28, ModelCompatTest 34). Native ARM64
debug APK assembled against llama.cpp b10000 (`libvision_llama.so` 11.0 MB). Host native run on b10000: 7 catalogue
models ≤ 2B (incl. Qwen3.5 0.8B/2B) load, stream, cancel and answer; shapes match files (MODEL_COMPATIBILITY.md).
Not run: on-device (B2); Qwen2.5-Coder 3B/7B inference (size).

## 2026-12-03 run (05.20 + host inference)
26/26 JVM suites pass (new TruncationTest 19 checks). Native ARM64 debug APK assembled (8.2 MB, includes
lib/arm64-v8a/libvision_llama.so 7.98 MB). Host native run (`scripts/host-native-test.sh`): Qwen2.5-Coder 0.5B/1.5B,
Gemma-3-1B, LFM2-1.2B complete and correct; DeepSeek-R1-Distill-1.5B truncated at 256 tokens and reported as such.
Not run: on-device inference (B2).

## 2026-12-03 run (Phase 02)
22/22 suites pass. New TransferIntegrationTest 35 checks (real ModelDownloads/ModelImport → persisted records:
migration, resume to INSTALLED with verified bytes, hash mismatch FAILED and visible after restart, cancel reset,
process-death recovery, corrupt store, bounded history, import INSTALLED/FAILED/READY, download refused during import).
TransferSupportTest 25 and TransferAdvancedTest 21 after removing obsolete helpers. Android compile OK.

## 2026-12-03 run (Phase 01)
Command: `bash scripts/test-core.sh` (host OpenJDK 21, `--release 17`). Result: 21/21 suites pass.
New: ModelImportTest 73 checks — failed/truncated/invalid/cancelled replacement preserves original; source retained;
stream closure on early failures; small unknown-size import with 200 MB free; mid-copy storage exhaustion;
progress denominator/indeterminate/throttling; cross-instance locking; recovery of .previous/orphan staging/legacy
part files while keeping download partials; pending custom commit/withdraw; weights vs registration removal;
local-only download refusal; custom input validation; shared validator on JSON and legacy paths.
Phase 02 additions: TransferAdvancedTest 29 checks (checksum required, unverified import FAILED/not registered), UploadExportSupportTest 17 checks (source retained, spec-based transition QA).
ParseJava: 30 sources. Android: `gradle -PwithoutNative :app:assembleDebug` compiled locally (no device run).

## Latest JVM run
Command:
`export JAVA_HOME=/tmp/jdk/jdk-17.0.13+11 && export PATH=$JAVA_HOME/bin:$PATH && bash scripts/test-core.sh`

Result: all 15 suites pass:
- import allowlist/path rejection
- save/read/listing/traversal
- 13 agent checks
- 39 batch checks
- OfflineCoreTest 33
- EmbeddedCoreTest 31
- ProjectToolsTest 60
- AndroidBuildKitTest 62
- GithubHistoryTest 66
- StudioUiTest 92
- MonetizationTest 34
- ReleaseAuditTest 23
- PremiumCoreTest 40
- ModelDownloadsTest 46
- ModelCatalogTest 22

Java syntax:
`javac --release 17 scripts/ParseJava.java -d /tmp/parseout && java -cp /tmp/parseout ParseJava app/src`
Result: 26 Android source files parsed.

## Not run
- Android unit/instrumentation tests (no SDK).
- Device tests (no device/emulator).
- Native build (no NDK/Gradle).
- Real network/model tests.