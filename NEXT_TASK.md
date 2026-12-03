# NEXT_TASK.md

## Exact next phase
P046 [DL] Migrate existing partial files and legacy DownloadManager records safely.

## Immediate actions
1. Reread complete canonical master prompt from `docs/engineering/MASTER_COMPLETION_PROMPT.txt` before starting P044.
2. Read PLAN.md, PROGRESS.md, NEXT_TASK.md, FEATURE_MATRIX.md, AUDIT.md, DECISIONS.md, TEST_REPORT.md, BLOCKERS.md and relevant source.
3. Execute Stage C durable transfer/import/upload work one micro-phase at a time, updating memory files after each.
4. Run `export JAVA_HOME=/tmp/jdk/jdk-17.0.13+11 && export PATH=$JAVA_HOME/bin:$PATH && bash scripts/test-core.sh` and ParseJava after any change.

## Completed in this session
- P020-P043 verified for JVM scope; P042-P043 device smoke tests remain BLOCKED.
- P044 verified: transfer domain schema and transition table documented.
- P045 verified: durable transfer repository and stable operation IDs (23 JVM checks).
- Additional hardening: Vault stream closure, orphan `.previous` recovery, import progress denominator, ModelVault source closure.
- All 15 JVM suites pass; ParseJava reports 26 sources.

## Open blockers
- Android SDK/NDK/Gradle/adb unavailable locally.
- No physical iQOO 7 or emulator available.
- Device, model, network, voice and release verification remain BLOCKED.

## Current branch/commit
- Branch: `vision-completion`
- Commit: (update after push)
