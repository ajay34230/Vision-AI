# NEXT_TASK.md

Reread `CLAUDE_MASTER.md` before every micro-phase.

## Exact next phase
Phase 02 — connect disconnected transfer modules. 02.13/02.14/02.15 are done. Next: 02.02–02.04
(one app-owned TransferRepository, created once per process, consumed by ModelDownloads and ModelImport so that
every download/import has a persisted operation with real progress), then 02.05–02.12, 02.16–02.17.
Caller table: `docs/engineering/BASELINE_2026-12-03.md`.

## Remaining Phase 01 follow-ups (UI-level, carried into Phase 04/08)
- 04.04: explicit "Cancel import" control. Cancellation is implemented (`ModelVault.Cancel`, tested) and is
  triggered when the Activity finishes; a visible button arrives with the dedicated import screen.
- 01.19 device check: process death while the SAF picker is open (state saved in `onSaveInstanceState`) — needs a device.

## Commands
- JVM: `bash scripts/test-core.sh` (host JDK 17+).
- Syntax: `java scripts/ParseJava.java app/src/main/java`.
- Android compile (cloud session): `ANDROID_HOME=/opt/android/sdk /opt/android/gradle-8.9/bin/gradle --no-daemon -PwithoutNative :app:assembleDebug`
  (SDK must be reinstalled in a fresh container; see BUILD_LOG.md).

## Current branch
`vision-completion`
