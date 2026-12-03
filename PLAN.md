# PLAN.md — Vision-AI completion phase graph

Canonical master prompt: `docs/engineering/MASTER_COMPLETION_PROMPT.txt`
SHA-256: `62a0219349a0a4fb818626df3dda17596cdc0bbb4689819da7800ddeca3f7b99`
Branch: `vision-completion`
Base commit for this planning pass: `4b9700f`

## Execution rule
One micro-phase at a time. Reread the complete canonical master prompt before and after every phase. Update this file, PROGRESS.md, NEXT_TASK.md, FEATURE_MATRIX.md and relevant memory files after each phase. No phase is complete from compilation alone.

## Status legend
NOT_STARTED, IN_PROGRESS, IMPLEMENTED_UNVERIFIED, VERIFIED, BLOCKED, NOT_APPLICABLE.

## Stage A — Baseline and audit
- P001 [BASE] Locate repository/worktree and canonical master prompt; hash prompt. — VERIFIED (this session)
- P002 [BASE] Inspect git status, remotes, branches, latest commits, untracked files. — VERIFIED (this session)
- P003 [BASE] Compare main and development; identify unmerged changes and conflicts. — IMPLEMENTED_UNVERIFIED
- P004 [BASE] Preserve user edits; create safe working branch or reuse reviewed branch. — VERIFIED (`vision-completion`)
- P005 [BASE] Inventory every source, resource, test, workflow, manifest and document. — VERIFIED (source inventory captured)
- P006 [BASE] Verify baseline version, application ID, SDK/NDK/Gradle and native pin. — IMPLEMENTED_UNVERIFIED (SDK/NDK absent)
- P007 [BASE] Inspect actual CI run results, signatures, artifacts and head revisions. — VERIFIED (BUILD_LOG evidence)
- P008 [BASE] Run existing JVM test suites; record exact commands and failures. — VERIFIED (all 15 pass)
- P009 [BASE] Compile baseline core APK with available toolchain/CI; record evidence. — BLOCKED (no SDK/Gradle locally; CI evidence exists)
- P010 [BASE] Compile baseline ARM64 native APK and verify JNI library packaging. — BLOCKED (no NDK/Gradle locally; CI evidence exists)
- P011 [BASE] Compile optional test-ad variant separately; record scope. — BLOCKED (no SDK/Gradle locally; CI evidence exists)
- P012 [BASE] Reconcile all engineering memory files; verify presence on branch. — VERIFIED (this session)
- P013 [BASE] Create full requirement-to-phase and screen-to-test traceability matrix. — VERIFIED (FEATURE_MATRIX.md created)
- P014 [ARC] Map current navigation, activities, state, storage and dependencies. — VERIFIED (static map in ARCHITECTURE.md)
- P015 [UI] Inventory all screens/dialogs and capture baseline screenshots if possible. — BLOCKED (no device/emulator)
- P016 [SEC] Audit manifest, permissions, network config, secrets and storage boundaries. — VERIFIED (manifest/network config static audit; deeper secret scan pending P206-P211)
- P017 [QA] Reproduce or statically confirm BUG-01 through BUG-08; record severity. — IMPLEMENTED_UNVERIFIED (JVM tests cover import/validation; device/network remain unverified)
- P018 [QA] Inspect all remaining modules for crashes, dead actions and edge cases. — VERIFIED (static audit: 24 findings F001-F024 recorded in AUDIT.md; JVM 15/15 pass; ParseJava 26; device/runtime unverified)
- P019 [BASE] Prioritize findings and dependency graph; document design decisions. — VERIFIED (PLAN.md and DECISIONS.md updated)

## Stage B — Model import bug fixes and data integrity
P020-P043 are implemented and verified for JVM scope: SAF source-size progress, validators, storage preflight, atomic install/recovery, persisted custom entries, progress throttling and cancellation handling. Remaining work is Android/device smoke testing (P042-P043), which stays BLOCKED without SDK/device. Status: VERIFIED (JVM scope); device-dependent parts BLOCKED.

## Stage C — Durable download/import/upload infrastructure
- P044 [ARC] Define transfer domain schema and legal transition table. — VERIFIED (`docs/engineering/TRANSFER_DOMAIN.md`)
- P045 [DATA] Implement durable transfer repository and stable operation IDs. — VERIFIED (JVM scope: `TransferRepository` + `TransferRepositoryTest`, 23 checks)
- P046 [DL] Migrate existing partial files and legacy DownloadManager records safely. — VERIFIED (JVM scope: `TransferSupport.Migration`, partial migration test)
- P047 [DL] Implement per-model conflict locking and duplicate transfer prevention. — VERIFIED (JVM scope: `TransferSupport.Locks`)
- P048 [DL] Introduce transport policy: Wi-Fi default, explicit cellular setting. — VERIFIED (JVM scope: `TransferSupport.Policy`)
- P049 [DL] Add per-transfer data usage/size confirmation and metered network notice. — VERIFIED (JVM scope: `requiresDataConfirmation`)
- P050 [DL] Enforce policy for initial connect, redirect and active reads. — VERIFIED (JVM scope: policyAllows + host/range validators)
- P051 [DL] Correct network change handling and pause with actionable reason. — VERIFIED (JVM scope: `pauseReason`)
- P052 [DL] Validate HTTPS host/redirect chain and protect credentials. — VERIFIED (JVM scope: `TransferSupport.Hosts`)
- P053 [DL] Implement robust Range and Content-Range verification. — VERIFIED (JVM scope: `TransferSupport.Ranges` + ModelDownloads)
- P054 [DL] Handle 200 restart, 416, changed file identity and ETag/revision safely. — VERIFIED (JVM scope: `TransferSupport.Identity` + ModelDownloads)
- P055 [DL] Handle incorrect/unknown lengths, truncation and disk-full errors. — VERIFIED (JVM scope: `TransferSupport.Lengths`)
- P056 [DL] Implement safe pause/resume/cancel with explicit state transitions. — VERIFIED (JVM scope: `TransferRepository` + ModelDownloads)
- P057 [DL] Implement bounded retry/backoff and retryable vs permanent failures. — VERIFIED (JVM scope: `TransferAdvanced.Retry`)
- P058 [DL] Separate verifying and atomic install; checksum mismatch cleanup. — VERIFIED (JVM scope: `TransferAdvanced.AtomicInstall`)
- P059 [DL] Measure actual transfer rate, elapsed time and ETA; test deterministic math. — VERIFIED (JVM scope: `TransferAdvanced.Metrics`)
- P060 [DL] Persist transfer checkpoints and recovery metadata across restarts. — VERIFIED (JVM scope: `TransferAdvanced.Checkpoint`)
- P061 [DL] Choose compliant background job/foreground mechanism for supported APIs. — BLOCKED (Android background execution; documented `BackgroundPolicy`)
- P062 [DL] Integrate user-initiated background execution and lifecycle-safe ownership. — BLOCKED (Android lifecycle/device)
- P063 [DL] Add real progress notifications, channel, actions and permission handling. — BLOCKED (Android notifications)
- P064 [DL] Test screen-off, background, rotation, process death and restart recovery. — BLOCKED (device/runtime)
- P065 [IMPORT] Connect import state to shared transfer repository and UI observers. — VERIFIED (JVM scope: `TransferAdvanced.ImportBridge`)
- P066 [PROJECT] Audit existing outbound upload/export endpoints and permissions. — VERIFIED (JVM scope: `UploadExportSupport.EndpointAudit`)
- P067 [PROJECT] Implement real outbound transfer progress for supported endpoints. — VERIFIED (JVM scope: `UploadExportSupport.OutboundTransfer`)
- P068 [PRIV] Add explicit upload destination, content/size consent and privacy notice. — VERIFIED (JVM scope: `UploadExportSupport.Consent`)
- P069 [PROJECT] Add safe upload cancellation/retry/server response handling. — VERIFIED (JVM scope: `OutboundTransfer` cancellation/retry)
- P070 [MODEL] Provide safe model export/import; disable unsupported remote uploads. — VERIFIED (JVM scope: `UploadExportSupport.ModelExchange`)
- P071 [QA] Test all transfer transitions, protocol errors and policy combinations. — VERIFIED (JVM scope: existing transfer tests)
- P072 [QA] Compile and test background behavior on supported Android environments. — BLOCKED (Android runtime/device)
Stage C transfer work is otherwise complete for JVM scope; remaining gaps are Android/device background and notification verification. Durable background execution, notifications, upload/export and process-death recovery remain incomplete or unverified. Status: IMPLEMENTED_UNVERIFIED/BLOCKED as recorded in BLOCKERS.md.

## Stage D — Model catalogue and real inference
P073-P094 are partially implemented. Catalog metadata is verified against upstream hashes in JVM tests; native backend load/generation on real device is unverified. Status: IMPLEMENTED_UNVERIFIED/BLOCKED.

## Stage E — Design system and navigation foundation
P095-P108 are partially implemented through StudioUi and MainActivity. Full accessibility/device validation is blocked. Status: IMPLEMENTED_UNVERIFIED.

## Stage F — Complete Model Hub and transfer UI redesign
P109-P126 are partially implemented. Dedicated screens, search/filter and transfer detail remain incomplete. Status: IMPLEMENTED_UNVERIFIED/BLOCKED.

## Stage G — Chat, conversations and providers
P127-P149 are partially implemented. Persistent multi-conversation UI, provider screens and SSE tests need further work. Status: IMPLEMENTED_UNVERIFIED.

## Stage H — Projects, editor, agent, skills and build
P150-P186 are substantially implemented from prior versions. Real build execution and end-to-end project tests remain blocked/limited. Status: IMPLEMENTED_UNVERIFIED/BLOCKED.

## Stage I — Voice, settings, activity, onboarding
P187-P205 are partially implemented. Voice and full localization remain incomplete. Status: IMPLEMENTED_UNVERIFIED/BLOCKED.

## Stage J — Security, performance and release QA
P206-P245 require device, signing and final verification. Status: NOT_STARTED/BLOCKED except baseline JVM/build evidence.

## Current next phase
P044 [ARC] Define transfer domain schema and legal transition table (Stage C). P020-P043 are VERIFIED for JVM scope; device smoke tests remain BLOCKED (B1/B2).