# NEXT_TASK.md

## Exact next phase
P019 [BASE] Prioritize findings and dependency graph; document design decisions.

## Immediate actions
1. Reread complete canonical master prompt from `docs/engineering/MASTER_COMPLETION_PROMPT.txt` before starting P019.
2. Read PLAN.md, PROGRESS.md, NEXT_TASK.md, FEATURE_MATRIX.md, AUDIT.md, DECISIONS.md, TEST_REPORT.md, BLOCKERS.md and relevant source.
3. Triage P018 findings F001-F024 plus BUG-01..BUG-08 into a prioritized fix order and dependency graph; update DECISIONS.md and PLAN.md.
4. Run `export JAVA_HOME=/tmp/jdk/jdk-17.0.13+11 && export PATH=$JAVA_HOME/bin:$PATH && bash scripts/test-core.sh` and ParseJava after any change.

## Open blockers
- Android SDK/NDK/Gradle/adb unavailable locally.
- No physical iQOO 7 or emulator available.
- Device, model, network, voice and release verification remain BLOCKED.

## Current branch/commit
- Branch: `vision-completion`
- Commit: `d2e26ce` (P018 static audit updated in this session)