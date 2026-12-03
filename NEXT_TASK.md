# NEXT_TASK.md

Reread `CLAUDE_MASTER.md` before every micro-phase.

## Exact next phase
Phase 03 — complete download manager. Already present in ModelDownloads: pause/resume/cancel, trusted-host redirects,
200/206/416 handling, Content-Range validation, truncation checks, Wi-Fi-only default + cellular opt-in, persisted
ledger. Next micro-phases in order:
(03.09 retry and 03.15–03.17 speed/ETA/states are DONE.)
(03.07 ETag/If-Range DONE; `TransferSupport.Identity` superseded → delete with the remaining unused helpers.)
(03.13/03.14 DONE.)
(03.19–03.21 DONE, device-unverified.)
(03.01 queue DONE.) 5. 03.22: review test coverage list for network change/interruption/process death; transfer history view belongs to Phase 08.11/12.07.
6. Delete still-unused helpers: TransferSupport.Hosts/Ranges/Lengths/Identity, TransferAdvanced.Checkpoint/AtomicInstall (if unused).
Delete any helper that is still unused after its phase.

## Phase 05 status
- 05.01–05.04, 05.13, 05.16, 05.20 DONE; host evidence for 05.21 recorded (device run still blocked). Next unblocked: 05.14/05.15 memory estimates incl. KV cache (connect
  `ModelCatalogueAudit.fitsWithOverhead` or replace it), 05.16 unify inference limits Java/native
  (`validateInferenceSettings` vs EmbeddedEngine.configure vs JNI), 05.05 newer llama.cpp for qwen35 (needs NDK build:
  try installing `ndk;27.2.12479018` + `cmake;3.22.1` here and run the native assemble).

## Carried follow-ups
- 04.04 visible "Cancel import" control (cancellation implemented and tested; UI arrives with the import screen).
- 01.19 device check of process death during SAF picker.

## Commands
- JVM: `bash scripts/test-core.sh`
- Syntax: `java scripts/ParseJava.java app/src/main/java`
- Android compile: `ANDROID_HOME=/opt/android/sdk /opt/android/gradle-8.9/bin/gradle --no-daemon -PwithoutNative :app:assembleDebug`
  (reinstall SDK in a fresh container; see BUILD_LOG.md)

## Current branch
`vision-completion`
