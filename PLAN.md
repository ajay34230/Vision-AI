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
- P063 [DL] Add real progress notifications, channel, actions and permission handling. — IMPLEMENTED (03.19–03.21: `TransferService` dataSync foreground service, channel, Pause/Cancel actions, POST_NOTIFICATIONS request); device behaviour UNVERIFIED (B2)
- P064 [DL] Test screen-off, background, rotation, process death and restart recovery. — BLOCKED (device/runtime)
- P065 [IMPORT] Connect import state to shared transfer repository and UI observers. — VERIFIED (`ModelImport.Ledger` used by MainActivity imports; TransferIntegrationTest). `ImportBridge` was a disconnected helper and was removed
- P066 [PROJECT] Audit existing outbound upload/export endpoints and permissions. — DONE as audit: the app's only outbound endpoints are provider chat (ProviderTransport), read-only GitHub REST and model downloads; there is no upload. `UploadExportSupport` was never called by the app and was deleted (2026-12-03)
- P067 [PROJECT] Implement real outbound transfer progress for supported endpoints. — NOT APPLICABLE today (no upload feature). Previous "VERIFIED" referred to a disconnected helper (deleted)
- P068 [PRIV] Add explicit upload destination, content/size consent and privacy notice. — NOT APPLICABLE today; provider sends already require the per-request "Send conversation?" consent dialog. Disconnected helper deleted
- P069 [PROJECT] Add safe upload cancellation/retry/server response handling. — NOT APPLICABLE today (no upload). Disconnected helper deleted
- P070 [MODEL] Provide safe model export/import; disable unsupported remote uploads. — PARTIAL: import is real (ModelImport, SAF, staged + verified); model export is NOT implemented; no remote upload exists. Disconnected `ModelExchange` deleted
- P071 [QA] Test all transfer transitions, protocol errors and policy combinations. — VERIFIED (JVM scope: existing transfer tests)
- P072 [QA] Compile and test background behavior on supported Android environments. — BLOCKED (Android runtime/device)
Stage C transfer work is otherwise complete for JVM scope; remaining gaps are Android/device background and notification verification. Durable background execution, notifications, upload/export and process-death recovery remain incomplete or unverified. Status: IMPLEMENTED_UNVERIFIED/BLOCKED as recorded in BLOCKERS.md.

## Stage D — Model catalogue and real inference
- P073 [MODEL] Audit all nine existing records against official upstream metadata. — VERIFIED (JVM scope: `ModelCatalogueAudit.auditCatalog`)
- P074 [MODEL] Pin revisions and verify exact filenames, sizes, hashes and licenses. — VERIFIED (JVM scope: metadata match against `ModelCatalog`)
- P075 [MODEL] Classify research-only, custom, unsupported and verified models. — VERIFIED (JVM scope: `ModelCatalogueAudit.classify`)
- P076 [MODEL] Inspect actual native backend compatibility with all architectures. — BLOCKED (no NDK/device)
- P077 [MODEL] Select compatible reviewed llama.cpp revision; record rationale. — BLOCKED (native build unavailable)
- P078 [MODEL] Adapt CMake/NDK/JNI incrementally and preserve native ABI support. — BLOCKED (no NDK)
- P079 [MODEL] Compile native backend; verify packaging, signatures and license assets. — BLOCKED (no NDK/Gradle)
- P080 [MODEL] Test actual small Qwen model download/import/load/generation. — BLOCKED (device/model/runtime)
- P081 [MODEL] Test Qwen3.5 0.8B and 2B separately (split into children). — BLOCKED (device/model/runtime)
- P082 [MODEL] Test LFM2 1.2B load/generation and supported templates. — BLOCKED (device/model/runtime)
- P083 [MODEL] Test Gemma 3 1B load/generation and applicable license. — BLOCKED (device/model/runtime)
- P084 [MODEL] Test DeepSeek distill load/generation and output handling. — BLOCKED (device/model/runtime)
- P085 [MODEL] Test remaining allowed built-ins individually; research-only handling. — BLOCKED (device/model/runtime)
- P086 [MODEL] Test valid custom architecture and reject unsupported architecture. — VERIFIED (JVM scope: custom entry validation + audit classification)
- P087 [MODEL] Improve fit estimates using physical RAM, context and runtime overhead. — VERIFIED (JVM scope: `fitsWithOverhead`)
- P088 [MODEL] Validate inference settings, memory constraints and context bounds. — VERIFIED (JVM scope: `validateInferenceSettings`)
- P089 [MODEL] Improve native model load/unload/switch state and error recovery. — BLOCKED (native runtime)
- P090 [MODEL] Add real native token streaming without unsafe partial source edits. — BLOCKED (native runtime)
- P091 [MODEL] Test stop/cancel, truncation, Unicode and repeated generation. — BLOCKED (device/model/runtime)
- P092 [MODEL] Benchmark token/s, latency, peak memory and thermal behavior on target. — BLOCKED (device)
- P093 [QA] Verify airplane-mode inference; prove strict offline/no fallback behavior. — BLOCKED (device/network)
- P094 [MODEL] Update compatibility matrix based on evidence, not model metadata alone. — VERIFIED (JVM scope: `compatibilityStatus`; native evidence pending)

## Stage E — Design system and navigation foundation
P095-P108 require Android UI/device validation and are not JVM-verifiable. Status: BLOCKED/IMPLEMENTED_UNVERIFIED.

## Stage F — Complete Model Hub and transfer UI redesign
P109-P126 require Android UI/device validation and are not JVM-verifiable. Status: BLOCKED/IMPLEMENTED_UNVERIFIED.

## Stage G — Chat, conversations and providers
P127-P149 are partially implemented; SSE parsing and provider transport have JVM coverage in existing tests, while UI/device/provider-live tests remain blocked. Status: IMPLEMENTED_UNVERIFIED/BLOCKED.

## Stage H — Projects, editor, agent, skills and build
P150-P186 are substantially implemented from prior versions; workspace/project/agent helpers have JVM coverage, while real build execution and end-to-end tests remain blocked/limited. Status: IMPLEMENTED_UNVERIFIED/BLOCKED.

## Stage I — Voice, settings, activity, onboarding
P187-P205 are partially implemented. Voice and full localization remain incomplete/blocked on device. Status: IMPLEMENTED_UNVERIFIED/BLOCKED.

## Stage J — Security, performance and release QA
P206-P245 require device, signing and final verification. P217 JVM suite execution is available and passing; native/device/release gates remain BLOCKED. Status: IMPLEMENTED_UNVERIFIED/BLOCKED.

## Current next phase
P076 [MODEL] Inspect actual native backend compatibility with all architectures. Blocked locally (no NDK/device); next JVM-actionable gate is P217 [QA] rerun all JVM suites and add missing edge-case regression coverage.
## Stage T — Autonomous APK testing & debugging engine (owner request 2026-12-04)
Read PLAN.md, PROGRESS.md, BUGS.md and TEST_REPORT.md before each T phase. No root, no PC: shell access comes from Shizuku (public UserService API, not the private newProcess); Accessibility is the fallback driver when Shizuku is not running.
- T01 [DOC] Plan, BUGS.md, TEST_REPORT section. — VERIFIED
- T02 [CORE] `ShellPolicy`: argv-only commands (no shell syntax), command/subcommand allowlist, target-package allowlist, destructive-command rules, timeouts. `DeviceShell` interface. — VERIFIED (host)
- T03 [CORE] `UiTree`: parse uiautomator XML; find actionable elements, overlaps, off-screen/too-small targets, unlabeled controls, screen signatures. — VERIFIED (host)
- T04 [CORE] `DeviceDiagnostics`: logcat crash/ANR/error parsing, stack-frame → source mapping, meminfo/gfxinfo/top parsing. — VERIFIED (host)
- T05 [CORE] `TestReport`: steps, issues, metrics, screenshots; Markdown + HTML + ZIP export. — VERIFIED (host)
- T06 [CORE] `DeviceTools` (install via stdin, launch, stop, clear, uninstall, screencap, UI dump, input, logcat, perf) and `AppExplorer` (screen graph exploration, forms, scrolling, back navigation, monkey stress, crash/ANR/unresponsive detection, budget + emergency stop). — VERIFIED (host, simulated device)
- T07 [ANDROID] Shizuku: dependency, provider, `ShellService` UserService over pipes, status/permission detection, `ShizukuShell`. Package-visibility queries. — IMPLEMENTED (compiles; needs a phone with Shizuku)
- T08 [ANDROID] Accessibility fallback driver (`VisionAccessibility`): UI tree, click/scroll/text/back, screenshot (API 30+). — IMPLEMENTED (compiles; needs a phone)
- T09 [UI] Testing dashboard page: status + permissions, target (import APK / installed app / project build), options, Start / Emergency stop, live progress, log, latest screenshot, pass/fail list, issues, report export (ZIP via SAF). Foreground work service. APK-only inspection (`ApkInspector`). Device console. — IMPLEMENTED (host tests + Robolectric screenshots; device run pending)
- T10 [AI] AI bug analysis with local/team models (Expert role, strict local mode respected, saved in the report); source mode maps stack frames to project files; Fix and retest: GitCoder fix on a branch + PR → CI build → artifact APK download (redirect host check, no token to storage) → reinstall (Shizuku or installer prompt) → retest and compare; repository chat command "test the app". — IMPLEMENTED (host tests; GitHub/device run pending)
- T11 [QA] Whole-project integration review, APK build, all host tests, screenshots, docs; list what needs a physical device. — DONE on the host (48 suites, all Robolectric screenshots, debug APK); device checklist in DEVICE_TEST_PLAN.md › Stage T not yet run

## Stage C — PrivateLM cluster integration (owner request 2026-12-07)
- C00 Inspect Vision and PrivateLM 1.0.7-cluster source; record verified protocol facts. — VERIFIED (docs/PRIVATELM_PROTOCOL.md)
- C01 Mode 2: external PrivateLM API over a trusted LAN as a separate provider mode. — IMPLEMENTED, HOST-TESTED (0.22.0); real-device test pending
- C02 RPC-7 native library (worker: ggml-cpu + ggml-rpc, own process). — NOT_STARTED
- C03 Mode 4: Vision as worker, opt-in, trusted LAN only, discovery TXT compatible. — NOT_STARTED
- C04 Mode 3: Vision as master, allocator (bandwidth split, RAM budgets), monitoring. — NOT_STARTED
- C05 Combined Brain / multi-agent device mode, routing, benchmarks, recovery, battery. — NOT_STARTED
- C06 Real-device tests with unmodified PrivateLM workers. — BLOCKED (needs owner devices)
