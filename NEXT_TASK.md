# NEXT_TASK.md

## Exact next phase
P076 [MODEL] Inspect actual native backend compatibility with all architectures (BLOCKED locally); next JVM-actionable gate P217 [QA].

## Immediate actions
1. Reread complete canonical master prompt from `docs/engineering/MASTER_COMPLETION_PROMPT.txt` before starting P044.
2. Read PLAN.md, PROGRESS.md, NEXT_TASK.md, FEATURE_MATRIX.md, AUDIT.md, DECISIONS.md, TEST_REPORT.md, BLOCKERS.md and relevant source.
3. Execute Stage C durable transfer/import/upload work one micro-phase at a time, updating memory files after each.
4. Run `export JAVA_HOME=/tmp/jdk/jdk-17.0.13+11 && export PATH=$JAVA_HOME/bin:$PATH && bash scripts/test-core.sh` and ParseJava after any change.

## Completed in this session
- P020-P043 verified for JVM scope; P042-P043 device smoke tests remain BLOCKED.
- P044 verified: transfer domain schema and transition table documented.
- P045 verified: durable transfer repository and stable operation IDs (23 JVM checks).
- P046-P056 verified for JVM scope: migration, conflict locking, transport policy, data confirmation, network handling, HTTPS validation, Range/Content-Range, identity, length/disk handling, pause/resume/cancel (32 TransferSupport checks).
- P057-P060 and P065 verified for JVM scope: retry/backoff, atomic install, metrics/ETA, checkpoints, import bridge (22 TransferAdvanced checks).
- P066-P071 verified for JVM scope: endpoint audit, outbound progress, consent, cancellation/retry, model exchange, transfer QA (15 UploadExportSupport checks).
- P073-P075, P086-P088 and P094 verified for JVM scope: model catalogue audit, classification, fit estimates, inference settings validation (10 ModelCatalogueAudit checks).
- P076-P085, P089-P093 and most Stage E-J phases remain BLOCKED on native build, Android device/runtime or signing.
- P061-P064 and P072 remain BLOCKED on Android background, notifications and device runtime.
- Additional hardening: Vault stream closure, orphan `.previous` recovery, import progress denominator, ModelVault source closure.
- All 15 JVM suites pass; ParseJava reports 26 sources.

## Open blockers
- Android SDK/NDK/Gradle/adb unavailable locally.
- No physical iQOO 7 or emulator available.
- Device, model, network, voice and release verification remain BLOCKED.

## Current branch/commit
- Branch: `vision-completion`
- Commit: (update after push)
