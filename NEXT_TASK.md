# NEXT_TASK.md

## Exact next phase
P014 [ARC] Map current navigation, activities, state, storage and dependencies.

## Immediate actions
1. Reread complete canonical master prompt from `docs/engineering/MASTER_COMPLETION_PROMPT.txt` before starting P014.
2. Read PLAN.md, PROGRESS.md, NEXT_TASK.md, FEATURE_MATRIX.md, AUDIT.md, DECISIONS.md, TEST_REPORT.md, BLOCKERS.md and relevant source.
3. Inspect `MainActivity.java`, `StudioUi.java`, `Workspace.java`, `ProjectTools.java`, `AgentEngine.java`, `ModelCatalog.java`, `ModelDownloads.java`, `ProviderEndpoint.java`, `ProviderTransport.java`, `WebPreview.java`, `Monetization.java`, `NativeLlama.java`.
4. Produce architecture map and update ARCHITECTURE.md, AUDIT.md and FEATURE_MATRIX.md.
5. Run `export JAVA_HOME=/tmp/jdk/jdk-17.0.13+11 && export PATH=$JAVA_HOME/bin:$PATH && bash scripts/test-core.sh` and ParseJava after any change.

## Open blockers
- Android SDK/NDK/Gradle/adb unavailable locally.
- No physical iQOO 7 or emulator available.
- Device, model, network, voice and release verification remain BLOCKED.
- Remote CI can build, but local device tests cannot run.

## Current branch/commit
- Branch: `vision-completion`
- Commit: `4b9700f` (plus uncommitted memory-file changes in this session)