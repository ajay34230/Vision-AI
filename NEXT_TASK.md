# NEXT_TASK.md

Reread `CLAUDE_MASTER.md` before every micro-phase.

## Exact next phase
Phase 03 — complete download manager. Already present in ModelDownloads: pause/resume/cancel, trusted-host redirects,
200/206/416 handling, Content-Range validation, truncation checks, Wi-Fi-only default + cellular opt-in, persisted
ledger. Next micro-phases in order:
1. 03.09 bounded retry with backoff — connect `TransferAdvanced.Retry` into ModelDownloads.run (transient HTTP/IO).
2. 03.15/03.16 real speed + ETA — connect `TransferAdvanced.Metrics`, expose in `ModelDownloads.Snapshot`, show in UI.
3. 03.07 ETag/If-Range — persist ETag in the operation source, send If-Range, restart on change (`TransferSupport.Identity`).
4. 03.13 data-usage confirmation before large cellular downloads (`TransferSupport.requiresDataConfirmation`).
5. 03.14 pause (not fail) when the network violates policy; 03.01 queue; 03.19–03.21 foreground service + notifications.
Delete any helper that is still unused after its phase.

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
