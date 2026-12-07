# Phase 1–2 prototype
- Native Java Android project scaffold created (API 26+, compile/target 35 provisional).
- Android document picker imports upstream ECC ZIP; Markdown resources only, no scripts executed.
- Selected resources form bounded copyable prompt context. No AI model connected yet.
- Pure Java importer tests passed on synthetic ZIP. Android build and device testing blocked: SDK and Gradle unavailable; direct GitHub clone blocked by DNS. Actual ECC archive not bundled or tested. No upstream code copied.
- Next: obtain actual ECC archive and license, verify real resource structure, improve import UX, connect inference, implement secure workspace/tool permissions, preview, builds, GitHub, opt-in monetization, release testing.

# Phase 3 / workspace foundation — v0.2.0
- Added opt-in HTTPS OpenAI-compatible chat completion client, session-only key and bounded response; not provider-tested.
- Added private workspace text-file open/save/list and manual AI response transfer to editor. No automatic execution or editing.
- Added GitHub Actions debug APK workflow; not executed. Direct GitHub access still fails DNS and no Android SDK/Gradle available locally.
- Pure Java importer and workspace tests passed. Android UI, networking and build remain unverified.
- Actual ECC archive still unavailable; no upstream files bundled. Next: real archive validation, agent tool loop with approvals, offline inference, model catalogue, preview, builds and monetization.

## v0.3.0 — Guided agent engine
- Added bounded planning and one-file proposals, keyword-ranked skill selection, explicit approval, backups and persistent edit journal.
- Model output is not executed; provider calls require consent. No autonomous multi-file loop, compiler or offline inference yet.
- JVM tests cover mock provider, path restrictions, proposal parsing, backups and journal. Android SDK unavailable; APK and live provider not tested.

## v0.4.0 — Bounded multi-file agent
- Added batch task planning and sequential generation for up to 12 explicitly approved relative paths. Prior completed source excerpts are limited to 12,000 characters. No model-generated paths or executable commands are accepted.
- Added persistent task, plan, provider identity, file queue and next-index checkpoint. Original files and proposed contents are preserved in private `.vision/batches/` storage. Hash checks detect conflicting edits and make the write/checkpoint crash window recoverable. Progress report is `.vision/BATCH_PROGRESS.md`.
- One retry for malformed file-block syntax; provider failures stop rather than repeatedly charging the user. Pause takes effect between requests or before applying staged writes; resume requires matching endpoint/model and user confirmation. Discard removes checkpoint, not completed changes.
- Added 39 mock-provider batch assertions, including malformed reply, paused/staged resume, conflict detection, interrupted write recovery and scope restrictions. All prior JVM suites pass. Added reproducible test script and CI core tests.
- Limitations: no automatic compilation or execution of generated projects; user supplies file paths/order; no whole-batch transaction or rollback UI; no actual ECC resources bundled; no live AI, Android runtime or APK build verification. Offline model engine and catalogue are next. Do not present this as a production-ready Android agent.

## v0.5.0 — offline connection and curated model library
- Implemented: ProviderEndpoint local-only validation, proxy-free loopback HTTP transport, no redirect/cloud fallback; all guided/batch/chat calls use chosen mode.
- Implemented: Android network security config for loopback only; model library with two official Apache-2.0 Qwen GGUF entries and published SHA-256; streamed checksum verification through SAF; hardware heuristics (physical RAM, free RAM, internal storage, ARM64); browser download links and explicit user approval; local test prompt with wall time.
- Tests: all previous 62 core checks and 33 new offline checks passed (95 total); all Android Java sources parsed for syntax; manifest and network config XML parsed. No Android type-check/build or device execution.
- Decisions: external on-device runtime first because SDK/NDK and native build dependencies are unavailable; no automatic native executable downloads; no research-licensed 3B Qwen entry; no claim that any model works on specific phones. Browser handles model file download, storage and deletion. No managed storage or integrated llama.cpp yet. No ECC archive bundled.
- Next: actual native runtime integration, managed model storage, Android build and physical-device validation, then preview/build/debug tooling and release features.

## v0.6.0 — native inference source integration
- Added C++ JNI bridge with pinned llama.cpp b6500 API, CPU-only model loading, per-request context, chat template/tokenization, bounded generation, abort callback and UTF-8 transfer. No network in embedded provider route; existing loopback and HTTPS routes remain.
- Added private ModelVault import/reverify/delete; transactionally installs only checksum-matching catalogue weights. Added local model load/unload, context/output/thread settings, cancellation and elapsed-time/output-token statistics. Fail closed on context overflow or incomplete generation.
- Added Android NDK/CMake/ARM64 build wiring and exact commit fetch/license script; CI workflow updated. Network dependency and APK compilation remain unverified because GitHub clone fails DNS and SDK/NDK/Gradle are absent here.
- Tests: 31 new JVM checks with fake inference backend and synthetic GGUF; 126 total across six suites (95 prior + 31). No native or Android runtime tests; no ECC archive or model weights bundled. Native dependency source must be fetched during build. No claim of production readiness.
- Decisions: CPU-only and conservative generation limits for first native prototype; no direct executable downloads; preserve external-server route. Next: real CI build, Android smoke tests and secure preview/build/test pipeline before further monetization.

## v0.7.0 — Project tools
- Implemented bounded selected-file snapshots, resource MIME allowlist, virtual HTTPS routing, heuristic static web reference checks and Android project layout checks.
- Added restricted WebView preview with opt-in JavaScript, local-only policy, no native JS bridge and bounded console diagnostics; Android behavior unverified.
- Added user-approved ZIP export through Storage Access Framework and a guided repair prompt handoff to the existing agent. No automatic code execution or automatic APK build.
- Excluded hidden files, agent state, common credentials and build directories from snapshots; selection still requires manual secret review.
- All seven JVM test suites pass; 60 new checks (186 cumulative reported checks), 14 Java files parsed. See TESTS.txt. Native build, real model inference, device preview, SAF export and original ECC import remain unverified.
- Next: actual Android CI build, instrumented preview tests, safe build backend for generated projects, end-to-end compilation and debugging, then UI redesign and monetization.

## v0.8.0 — Android build handoff
- Added AndroidBuildKit: validated Java/Kotlin starter creation under a separate workspace folder, no overwrite, staged creation, project-scoped selected file export. Template uses AGP 8.7.3, Kotlin 2.0.21 (optional), SDK 35, JDK 17 and Gradle 8.9. These are fixed prototype versions, not a current Play Store eligibility guarantee.
- Added manual build-kit export through SAF, including a fixed GitHub Actions workflow to assemble debug APK and bundle release AAB. It uses hosted runners, read-only contents permission, no persisted checkout credentials, no Gradle action cache, no automatic dispatch, no signing secrets. This is a reviewed source handoff, not a secure sandbox for hostile Gradle scripts. User must review all code and dependencies and use an isolated repository without secrets. No automatic upload, build execution, artifact retrieval or release signing.
- Added local build log triage with limited excerpts, heuristic credential redaction and guided AI repair via existing diagnostics task. Redaction is incomplete; review before sharing. No automatic build retry or agent execution.
- Tests: 62 new JVM assertions; eight suites pass (248 cumulative reported checks). Fixed initial test failure for Hindi combining marks. Parsed all 15 Android Java files and XML resources. Android SDK/NDK/Gradle unavailable; generated templates and CI workflow not actually built. Original ECC archive remains unbundled; native AI/device UI unverified.
- Next: get an actual APK build from reviewed CI, run on-device smoke tests, implement isolated build execution or artifact retrieval only with explicit authorization, then improve UI and monetization.

## v0.9.0 — GitHub build monitoring and local history
- Added read-only GitHub REST integration for repository details, first-page workflow runs, job status, artifact listing and bounded individual job log retrieval. Session-only separate token; explicit online consent; fixed API host; no API credential sent to signed download host. Logs triaged locally, not automatically sent to an AI. Redirect hosts restricted to HTTPS Azure blob or githubusercontent subdomains; other hosts require browser fallback. Live API and Android UI not verified.
- Added browser handoff to reviewed repositories, manual Actions dispatch, workflow run and artifact pages. Browser login and read permissions required for downloads. No automatic repository creation, clone, push, dispatch, or in-app artifact transfer; no actual user repository modified. GitHub Actions usage limits/costs may apply.
- Added private named ZIP checkpoints for explicitly selected files, listing and inspection, conflict-checked one-file UTF-8 restoration with pre-restore backup, and confirmed deletion. Bounded to 30 checkpoints and previous snapshot size limits. Not a Git implementation; no branches/merges/whole-project rollback. Backup/restore is not a multi-file transaction.
- Hardened the main app's own CI to manual-only, contents read-only and no persisted checkout credential. Reviewed builds still execute code and require isolation from secrets. No Android SDK, NDK or Gradle in current environment, so actual APK/AAB build is blocked; original ECC archive still not bundled.
- Tests: nine JVM suites pass; 66 new GitHub/history checks; 314 cumulative reported checks using prior count convention. 17 Android Java files parsed for syntax only; XML/YAML parsed. No real-network test, device test or APK compilation.
- Next: obtain an actual reviewed CI build; premium UI/navigation redesign and animations; then consent-aware AdMob integration and opt-in generated-app monetization.

## v0.10.0 — Native studio UI

- [x] Reorganized existing functionality into eight native UI pages with responsive navigation.
- [x] Persistent light/dark palette, button feedback and brief page fade (respects animator setting).
- [x] Status header with batch progress and latest-result shortcut.
- [x] Source file browser, monospace editor, unsaved-text warning and overwrite review.
- [x] Searchable/paginated ECC skill library.
- [x] 10 host JVM suites passed, including 39 new display-helper checks. Parsed 18 Android Java sources and XML/YAML.
- [ ] Compile Android resources and Java against SDK; run UI/rotation/insets/keyboard/accessibility acceptance tests.
- [ ] Native inference and actual APK/AAB builds; actual ECC import.
- [ ] Ads, generated-app monetization and release preparation.

Decision: use dependency-free platform widgets, keep model dialog and single latest-result pane instead of claiming a streaming chat interface. No external repo changed. Android SDK/NDK/Gradle not available locally; UI implementation is not device-verified. Next: consent-aware ad placement infrastructure, generated app monetization options, then actual build and device test.

## v0.11.0 — Monetization foundation
- Added opt-in demo banner source with consent gating and lifecycle cleanup; only Home, online, foreground, non-busy, non-local mode. No automatic request loop, maximum three explicit requests per activity, two-minute interval, 60-second display limit. No production ads.
- Standard build excludes the ad SDK. Optional debug build uses separate package suffix, Google sample IDs, legacy GMA 25.5.0 and UMP 4.0.0; release disabled for this variant. Manual CI job compiles without native inference if run by the developer. No SDK, consent, merged manifest, or actual APK verified locally.
- Added generated-app monetization guide with ad-free default and opt-in publisher-owned IDs; syntax and prefix checks are not publisher verification. No code injection, live ads or revenue sharing. Deferred billing, rewarded/native ad placement, automated app monetization and payouts until real build and policy review.
- 11 JVM suites pass, 33 new checks (386 cumulative reported). Parsed 21 Java sources; no Android API type checking. Prior core source preserved. No external repo changed; no APK generated; ECC archive and actual model execution remain unverified.
- Next priority: actual Android CI build and device smoke tests, then integrate reviewed production monetization and generated-app test templates only after validation.

## v0.12.0 — First APK readiness / targeted audit
- [x] Rechecked build environment: Java present, Gradle/Android SDK/NDK absent; SDK download host resolution failed.
- [x] Fixed stale guided-edit approvals and rejected control-character paths.
- [x] Bounded total ECC ZIP expansion including excluded resources; rejected unsafe paths and duplicate resource names; accepted root-level resources.
- [x] Added strict online completion termination guard (finish_reason=stop).
- [x] Separated core and ARM64 native debug build jobs, with signature/artifact verification; added local build preflight script and device acceptance checklist.
- [x] 12 JVM suites pass, 23 new checks; 22 Android Java files syntax-parsed, five XML and two workflow YAML parsed; shell syntax verified.
- [ ] Actual Gradle compilation: blocked (Gradle 8.9 and SDK absent). CI workflow not executed; no repo modified or APK generated.
- [ ] Device tests, real ECC archive import, provider interoperability, actual native inference, actual ads and full release/dependency audit.
Decision: prioritize the core build separately from native and ads to isolate build failures. Keep production monetization deferred. No native runtime or actual ECC archive bundled. This is not a release-ready product. Next milestone: execute CI on a developer-owned repository, resolve build errors and install the first debug APK.

## v0.13.0 — Premium native UI (user priority before compilation)
- [x] Midnight/mint design system and updated light theme; vector launcher mark.
- [x] Gradient dashboard, draft composer, four quick-start prompt templates, live configuration/status card, six workspace tiles.
- [x] Phone bottom navigation with More menu; tablet side rail; selected-route state, in-session scroll restoration, reduced-motion-aware transitions and touch feedback.
- [x] Grouped cards across agent, files, models, build, GitHub, skills and results. Agent mirrors latest output without claiming streaming or persistent conversation history.
- [x] Searchable source explorer, editor statistics and unsaved-state display, exit confirmation for unsaved editor contents.
- [x] Redesigned model library dialog with hardware and compatibility cards; existing verify/download/load/delete logic retained.
- [x] 12 JVM suites passed; 91 UI helper checks, 52 new; Java and XML syntax validated. Core agent and provider files unchanged.
- [ ] Android build, device UI rendering, screen reader/large text, actual inference, actual ads, ECC integration and Play release still unverified.
Decision: no new UI dependencies; preserve explicit network/file approvals, avoid adding live ads, preserve existing build flavors. Next milestone: actual core APK build, install, device UI smoke test and fix rendering/interaction issues.

## v0.14.0 — Sequential premium UX and conversation upgrade
1. Added bounded private single-conversation history (24 successful turns, atomic persistence, full turn viewer, deletion and persistent storage opt-out). Previous turns are included only with user opt-in and a bounded context budget. No credentials stored in history by the application; text itself may contain secrets.
2. Added optional SSE HTTP streaming, throttled partial display, strict completion termination and no automatic retry/fallback. Embedded inference remains non-streaming. Agent file edits still use completed non-streaming responses and existing approvals.
3. Added lightweight syntax highlighting, visible line-number gutter, bounded editor display; highlighting is heuristic and disabled on very large files. Expand/collapse project folder tree and search, with unsaved-edit confirmation before opening files.
4. Added real batch progress timeline based on saved files, not fabricated compilation completion. Three-step first-run onboarding and replay in Settings.
5. Added Settings workspace, session-only recent activity centre, persistent English/Hindi selection for navigation and common labels, and system splash resources for Android 12+. Remaining technical messages/dialogs are English; not a complete translation or system notification centre.
6. Added Wi-Fi-only managed official model downloads, DownloadManager progress/status, persisted download IDs, explicit cancel/remove and checksum-verified private import. Download is not verification; user must import and load separately. No cloud AI fallback, no production ads added.
7. All 13 JVM test suites pass including 40 new PremiumCore checks, plus existing UI navigation tests updated. Java/XML/YAML and shell syntax checked. Native UI, Android API type checking, real streaming, DownloadManager and device behavior not verified. Android tooling remains unavailable; no APK generated, ECC archive not bundled, no GitHub repo modified.
Decision: preserve current lightweight Java UI and existing secure file-edit/build workflows. Prioritize actual Android CI compile and device acceptance testing before release.

## v0.15.0 — 2026-12-03
Implemented external agent directory (9 entries), model hardware estimates, four catalog records (3 managed / 1 research-only external), selection-triggered download prompt, Wi-Fi-bound resumable HTTP downloader, pause/resume/cancel/retry, partial-file persistence, SHA-256 verification and atomic private install. Prior model-import path preserved including migration from legacy download records. 14 JVM suites pass; new ModelDownloadsTest 46 checks. No APK produced. Real network/Android/device tests still outstanding. No third-party apps or model weights bundled; external app execution and iPad native port not implemented.

## Baseline Setup (2026-12-03)
- Extracted Vision Developer v0.15.0 ZIP (SHA-256: 4b68b0c1f8456571ca60d5a5557ba9e83dedd237c53a20ad9f1b8b95b2e150da)
- 63 files, 24 Android Java sources, 15 test suites
- All 13 JVM test suites PASS (466+ checks)
- Java syntax: 24 files parsed (ParseJava.java)
- XML: 7 files valid; YAML: 2 workflows valid; Shell: 3 scripts valid
- JDK 17 (Temurin 17.0.13) installed manually (no root for apt)
- No Gradle/SDK/NDK/adb available
- Git initialized, baseline committed (e9efc59), pushed to https://github.com/ajay34230/Vision-AI (main)
- Original ZIP preserved as Vision-Developer-v0.15.0.zip (gitignored)
- Memory files created: PLAN.md, AUDIT.md, FEATURE_MATRIX.md, ARCHITECTURE.md, DECISIONS.md, TEST_REPORT.md, BUILD_LOG.md, SECURITY.md, MODEL_COMPATIBILITY.md, TOOLS_USED.md, RELEASE_CHECKLIST.md, NEXT_TASK.md
- Note: Baseline is v0.15.0, not v0.16.0 (master prompt references v0.16.0). v0.16.0 features (expanded model catalog, custom GGUF import, provider discovery) are NOT present.

## v0.16.0 completion — model catalog expansion and custom GGUF import (2026-12-03)

### Completed
- Expanded ModelCatalog from 4 to 9 verified entries: added Qwen3.5 0.8B, Qwen3.5 2B, Liquid AI LFM2 1.2B, Gemma 3 1B IT, DeepSeek R1 Distill Qwen 1.5B. All SHA-256 verified from HuggingFace LFS metadata.
- Refactored Entry class to support arbitrary model families (general-purpose constructor).
- Updated researchOnly() to evaluate per-model license (only Qwen Research is research-only; Gemma, LFM2, Apache-2.0 models are not).
- Updated recommend() to return largest fitting model (by bytes) instead of last in list order.
- Implemented custom GGUF import: user-provided trusted checksum, licence acknowledgment, safe private storage, persistence via SharedPreferences.
- ModelCatalog.serializeCustom()/deserializeCustom() for persistence.
- ModelVault.install() updated to handle custom entries (bytes=0 → 8GB default max).
- UI: "Import custom GGUF with trusted checksum" button in Model Hub with dialog for model ID, SHA-256, RAM, licence acknowledgment.
- Updated tests: OfflineCoreTest (recommend behavior), ModelDownloadsTest (9 model records).
- All 14 JVM test suites pass (466+ checks).
- CI builds: android debug (run 47057943293) success on vision-completion branch.

### Branch
- vision-completion, HEAD: 2d9fa92
- Pushed to https://github.com/ajay34230/Vision-AI

### Blockers
- v0.16.0 archive (SHA-256: d435be...) still not available — reconstructed features from verified sources.
- Device testing: no Android device/emulator available.
- Native inference: no NDK/device for testing.

## 2026-12-03 (this session) — R1 + U3/U4 progress
- ModelCatalog: find searches custom; validated addCustomEntry (dup/collision/delimiter/negative/overflow); content-addressed custom filenames; JSON serialization with legacy fallback; quant field; recommend excludes zero-byte pending; verify uses actual size + 32MB.
- ModelVault: canonical path confinement; sufficient storage reservation (max+64MB+existing); progress callbacks; atomic replace preserving old copy.
- ModelDownloads: removed hardcoded Wi-Fi-only guard from connect/start; policy-based network check.
- MainActivity: cellular opt-in setting; custom import uses content-addressed names, actual size persistence, progress status; custom card hides fake remote controls and shows actual quant/size; fixed group heading placement.
- Tests: ModelCatalogTest (22 checks) added; all suites pass (488+ checks).
- Version bumped to 0.16.0 (versionCode 16).

## Build evidence (this session)
- Run 47062249502 (Android debug build): success. Artifacts: vision-core-debug-apk (146,648 bytes), vision-native-debug-apk (2,342,815 bytes).
- Run 47062253011 (Android demo advertisement build): success. Artifact: vision-adtest-debug-apk (6,763,839 bytes).
- Tests: 15 suites pass (488+ checks including ModelCatalogTest 22).
- Commit: 4129148 on vision-completion.

## 2026-12-03 — U1 premium design system (partial)
- Extended StudioUi.Palette with elevated surface (surface2), soft accent (accentSoft), and semantic status colors (success, warning, danger, info) for both dark and light themes.
- Added design-system scale constants (RADIUS_SM/MD/LG/XL, SPACE_XS/SM/MD/LG/XL, ELEVATION_*) to StudioUi.
- All 15 JVM test suites pass; Android Java syntax parsed (26 sources). No Android SDK/device verification.
- U2 (partial): chat composer bubbles and Model Hub download status now use the new design tokens (accentSoft, surface2, semantic colors, radius scale). Android UI rendering still unverified without SDK/device.

## 2026-12-03 — Master prompt execution baseline
- Saved canonical master prompt at docs/engineering/MASTER_COMPLETION_PROMPT.txt (SHA-256 62a0219349a0a4fb818626df3dda17596cdc0bbb4689819da7800ddeca3f7b99).
- Created/reconciled required engineering memory files: PLAN.md, NEXT_TASK.md, FEATURE_MATRIX.md, AUDIT.md, ARCHITECTURE.md, DECISIONS.md, TEST_REPORT.md, SECURITY.md, MODEL_COMPATIBILITY.md, TOOLS_USED.md, RELEASE_CHECKLIST.md, BLOCKERS.md, UI_SCREEN_MATRIX.md, CHANGELOG.md.
- Ran JVM suite: all 15 pass. ParseJava: 26 sources pass.
- Android SDK/NDK/Gradle/device remain unavailable; device-dependent phases recorded BLOCKED.
- Next phase: P014 architecture map, then P016/P017/P018/P019.

## 2026-12-03 — P018 static module audit
- Inspected all 24 Android Java modules plus tests/scripts.
- Recorded 24 findings (F001-F024) in AUDIT.md: 6 MEDIUM crash/data-integrity, 18 LOW edge/dead-action.
- No CRITICAL/HIGH beyond tracked BUG-01..BUG-08.
- Verification: 15/15 JVM suites pass; ParseJava 26 sources. Device/runtime remain BLOCKED (B1/B2).
- Status: P018 VERIFIED (static scope); P019 next.

## 2026-12-03 — P020-P043 import/data-integrity closure (this session)
- Verified Stage B import/data-integrity work for JVM scope: source-size progress, validators, storage preflight, atomic install/recovery, persisted custom entries, progress throttling/cancellation handling.
- Additional hardening: Vault stream closure, orphan `.previous` recovery, import progress denominator uses actual trusted size.
- Updated PLAN.md, NEXT_TASK.md, AUDIT.md statuses; P042-P043 device smoke tests remain BLOCKED (B1/B2).
- Verification: all 15 JVM suites pass; ParseJava reports 26 Android sources.

## 2026-12-03 — P044 transfer domain schema (this session)
- Created `docs/engineering/TRANSFER_DOMAIN.md` defining the versioned transfer operation schema, states, legal transition table, invariants and error classes.
- Updated PLAN.md and NEXT_TASK.md; next phase is P045.
- Verification: all 15 JVM suites pass; ParseJava reports 26 sources.

## 2026-12-03 — P045 durable transfer repository (this session)
- Added `TransferRepository` with durable JSON persistence, stable UUID operation IDs, legal transition validation, progress reconciliation, failure/cancel/install handling and remove/clear APIs.
- Added `TransferRepositoryTest` (23 checks) and registered it in `scripts/test-core.sh`.
- Updated PLAN.md and NEXT_TASK.md; next phase is P046.
- Verification: all 16 JVM suites pass including new test; ParseJava reports 27 sources.

## 2026-12-03 — P046-P056 transfer support closure (this session)
- Added `TransferSupport` with migration, per-model locks, transport policy, data-usage confirmation, HTTPS host/redirect validation, Range/Content-Range validation, ETag/revision identity checks, length/truncation/disk-space validation and network pause reasons.
- Extended `TransferRepository.create` with an initial-state parameter for migrated/paused operations.
- Added `TransferSupportTest` (32 checks) and registered it in `scripts/test-core.sh`.
- Updated PLAN.md and NEXT_TASK.md; next phase is P057.
- Verification: all 17 JVM suites pass; ParseJava reports 28 sources.

## 2026-12-03 — P057-P065 transfer advanced closure (this session)
- Added `TransferAdvanced` with retry classification/backoff, deterministic transfer metrics/ETA, checkpoint save/load, atomic install with checksum cleanup, and import bridge integration.
- Made `ModelCatalog.Entry` constructors public to support custom import tests.
- Added `TransferAdvancedTest` (22 checks) and registered it in `scripts/test-core.sh`.
- Updated PLAN.md and NEXT_TASK.md; P061-P064 remain BLOCKED on Android background/notifications/device.
- Verification: all 18 JVM suites pass; ParseJava reports 29 sources.

## 2026-12-03 — P066-P072 upload/export transfer closure (this session)
- Added `UploadExportSupport` with endpoint audit, outbound transfer progress, consent/privacy handling, cancellation/retry, safe model export/import and disabled remote uploads.
- Added `UploadExportSupportTest` (15 checks) and registered it in `scripts/test-core.sh`.
- Updated PLAN.md and NEXT_TASK.md; P061-P064 and P072 remain BLOCKED on Android background/notifications/device.
- Verification: all 19 JVM suites pass; ParseJava reports 30 sources.

## 2026-12-03 — Stage D-J status reconciliation (this session)
- Added `ModelCatalogueAudit` with catalogue audit, classification, fit-with-overhead and inference settings validation.
- Added `ModelCatalogueAuditTest` (10 checks) and registered it in `scripts/test-core.sh`.
- Reconciled PLAN.md/NEXT_TASK.md statuses for P073-P245: JVM-verifiable items marked VERIFIED; native/Android/device/release items marked BLOCKED or IMPLEMENTED_UNVERIFIED.
- Verification: all 20 JVM suites pass; ParseJava reports 31 sources.


## 2026-12-03 — Revision prompt: Phase 00 baseline + Phase 01 data-loss fixes
- Saved compact master as `CLAUDE_MASTER.md`; baseline and bug list in `docs/engineering/BASELINE_2026-12-03.md`.
- 01.01–01.03 FIXED+TESTED: failed/cancelled/truncated replacement import no longer deletes the installed verified model
  (MainActivity no longer calls `vault().remove` on failure; orchestration moved to JVM-tested `ModelImport`).
- 01.04–01.08 FIXED+TESTED: unique staging files (`<file>.<32hex>.vimport`), GGUF header + exact SAF size + SHA-256
  before an atomic commit with backup restore; recovery restores `.previous`, removes orphan staging files (incl. old
  `model-*.part`) and never touches resumable `.download.part` files or active imports.
- 01.09 FIXED+TESTED: lock and in-flight set shared by every ModelVault for the same directory; remove/parallel import refused during import.
- 01.10–01.11 FIXED+TESTED: source stream always closed; source file only read.
- 01.12–01.17 FIXED (+JVM tests for vault side): SAF `OpenableColumns.SIZE`, reservation = known size + 64 MiB
  (no 16 GiB), space rechecked every 32 MiB, total=-1 means indeterminate, progress throttled to ≤ ~7/s.
- 01.18–01.19 IMPLEMENTED (device-unverified): pending picker target/custom entry saved in `onSaveInstanceState`;
  rotation already handled by `configChanges`; import cancelled when the Activity finishes.
- 01.20–01.21 FIXED+TESTED: `ModelCatalog.customFromInput` (overflow-safe RAM, ID ≤ 52 + suffix) and one `validateCustom`
  used by add, replace, JSON and legacy deserialization (also rejects built-in SHA duplicates).
- 01.22–01.23 FIXED+TESTED: "Delete installed weights" vs "Remove custom model from library"; local-only models never offer Download, `ModelDownloads.start` refuses them.
- Tests: 21/21 JVM suites pass (new ModelImportTest: 73 checks). Local Android `assembleDebug -PwithoutNative` succeeds.

## 2026-12-03 — Phase 02 (partial): unsafe transfer helpers
- 02.13 FIXED+TESTED: `AtomicInstall.install` refuses a missing/malformed SHA-256 and never overwrites a destination.
- 02.14 FIXED+TESTED: `ImportBridge.complete` verifies size + SHA-256 before INSTALLED; on mismatch the operation is
  FAILED and the model is not registered; registration and INSTALLED are committed together with rollback.
- 02.15 FIXED+TESTED: `TransferQa.allTransitionsCovered()` now compares `legalTransition` against an independent
  specification table for every state pair (`mismatches()`), instead of returning a hardcoded `true`.
- 01.11 follow-up: `ModelExchange.importModel` copied-then-installed instead of moving the user's source file.
- Still OPEN (02.01–02.12, 02.16–02.17): these helpers remain disconnected from MainActivity/ModelDownloads.

## 2026-12-03 — Phase 02 complete (JVM + Android compile)
- 02.02/02.09: `TransferRepository.shared(dir)` — one process-wide instance per directory, owned by the app's single
  `ModelDownloads` (`models/.transfers/transfers.json`); MainActivity imports use the same instance.
- 02.03: ModelDownloads records DOWNLOADING (throttled ≤1 write/s real byte progress), PAUSING/PAUSED, VERIFYING,
  INSTALLED (only after SHA-256 + atomic move, with verified bytes), FAILED (with reason), READY on cancel.
  Persisted failures are shown after restart.
- 02.04/02.07: ModelImport records MODEL_IMPORT operations with source URI, size and SHA-256 (copy → VERIFYING →
  INSTALLED after catalogue commit; FAILED on mismatch; READY on cancel).
- 02.05: a download is refused while the same model is importing (ModelVault in-flight set).
- 02.06: pre-existing `.download.part` files become PAUSED records with their real size (idempotent).
- 02.08: store written with fsync before atomic rename. 02.10: corrupt store set aside; finished history bounded (200).
- 02.11/02.12: INSTALLED only after verification; catalogue commit precedes INSTALLED.
- 03.18 (part): stale active records after process death → downloads PAUSED, imports/verification FAILED("interrupted").
- 02.16: removed obsolete `TransferAdvanced.ImportBridge`, `TransferSupport.Migration`, `TransferSupport.Locks`
  (superseded by the integrated paths). Remaining helpers (Retry, Metrics, policy, Identity, Hosts, Checkpoint,
  BackgroundPolicy, UploadExportSupport, ModelCatalogueAudit) are still not runtime-connected → Phases 03/04/05.
- 02.17: new TransferIntegrationTest (35 checks) drives real ModelDownloads/ModelImport and asserts persisted records.
- Tests: 22/22 JVM suites pass; `assembleDebug -PwithoutNative` compiles.

## 2026-12-03 — Phase 03.09 / 03.15–03.17
- 03.09 CONNECTED+TESTED: `TransferAdvanced.Retry` drives ModelDownloads — transient HTTP 408/429/5xx and I/O errors are
  retried with exponential backoff (2 s → 30 s, ≤5 consecutive failures, reset on progress); permanent errors (4xx,
  checksum, invalid range) fail immediately; pause/cancel interrupt the backoff wait. Retry notice shown in status.
- 03.15/03.16 CONNECTED+TESTED: speed measured from bytes written per ≥1 s window (`TransferAdvanced.Metrics`, smoothed);
  ETA only from a measured rate; nothing shown before a measurement.
- 03.17: status line distinguishes Downloading / Verifying SHA-256 / Installed and verified (`ModelDownloads.describe`, used by Model Hub cards).
- run() split into readable `transferChunk`; Content-Range length now also checked against the declared total.
- Tests: TransferIntegrationTest 51 checks (retry then verified install, bounded retries, 404 not retried, live
  rate/ETA on a throttled source). 22/22 suites; Android compile OK.

## 2026-12-03 — Phase 03.07 ETag / If-Range
- CONNECTED+TESTED: strong ETag from 200/206 persisted in the operation (`TransferRepository.updateIdentity`); resumes send
  `If-Range`; a 200 on resume rewrites from byte 0; a 206 carrying a different ETag is never spliced — partial discarded,
  restart from 0 (max 2 restarts); weak ETags are ignored. TransferIntegrationTest 64 checks.

## 2026-12-03 — Phase 03.11–03.14
- 03.11/03.12 (existing, now via `TransferSupport.policyAllows`): Wi-Fi/Ethernet allowed; cellular only with the opt-in switch.
- 03.13 CONNECTED: before starting/resuming on a metered network, a dialog shows the remaining download size
  (`ModelDownloads.remaining`) and requires "Use mobile data"; automatic resumes on metered data are blocked by
  `resumeGate` unless confirmed (JVM-tested gate; dialog device-unverified).
- 03.14 CONNECTED+TESTED: policy violation (Wi-Fi lost, cellular not allowed, toggle switched off) pauses instead of
  failing (`PolicyPause`, ledger PAUSED, note "waiting for Wi-Fi…"); a platform `NetworkCallback` and the policy switch
  call `networkChanged()`, which resumes from the partial when allowed. User pause cancels automatic resume.
- TransferIntegrationTest 81 checks; Android compile OK. Device verification of NetworkCallback pending (B2).

## 2026-12-03 — Phase 03.19–03.21 background transfers
- New `TransferService` (foreground service, type dataSync, not exported): started when the user starts a download,
  shows an ongoing low-importance notification on channel `vision-transfers` (from `TransferAdvanced.BackgroundPolicy`)
  with real progress/speed/ETA text from `ModelDownloads.describe`, and working Pause / Cancel actions. Stops itself
  when `ModelDownloads.hasWork()` is false; stays while a transfer waits for an allowed network.
- 03.21: `onTimeout` (Android 15 dataSync limit) pauses the transfer resumably; START_NOT_STICKY + persisted PAUSED record
  after process death; start failures (background-start restrictions) are tolerated while the UI is visible.
- Manifest: FOREGROUND_SERVICE, FOREGROUND_SERVICE_DATA_SYNC, POST_NOTIFICATIONS (requested once on Android 13+; downloads
  work if denied).
- Verified: Android compile, JVM checks for hasWork/current (TransferIntegrationTest 83). Device behaviour unverified (B2).

## 2026-12-03 — Phase 03.01 download queue
- CONNECTED+TESTED: `ModelDownloads.enqueue` starts immediately when idle on an allowed network, otherwise queues
  (persisted atomically in `models/.transfers/queue.txt`, max 50). The next queued model starts when the current one
  finishes, fails, is cancelled or paused, and when an allowed network returns (respecting the metered gate).
  Snapshot state QUEUED with position; cancel removes from queue. Model Hub: "Add to queue" / "Queued" /
  "Remove from queue". TransferIntegrationTest 95 checks; Android compile OK.

## 2026-12-03 — 03.04 + 05.01–05.04 + 05.13 (catalogue audit and runtime compatibility)
- `scripts/audit-catalog.py` fetches independent upstream metadata; all 9 SHA-256 match. Fixed 5 inexact sizes (2 wrong
  by 39–82 MB), DeepSeek licence → MIT, pinned every download to its audited commit. `CatalogPinTest` (55 checks).
- Sizes are now exact: ModelVault and ModelDownloads reject any other length (no +32 MiB tolerance).
- 05.02: removed `ModelCatalogueAudit.auditCatalog/metadataMatches` (compared the catalogue with itself).
- 05.04/05.13: `ModelCompat` reads `general.architecture` (bounded GGUF parser) and refuses architectures the pinned
  llama.cpp b6500 cannot load; Qwen3.5 (`qwen35`) is labelled "NEEDS NEWER NATIVE RUNTIME", not downloadable, never
  recommended. `ModelCompatTest` (16 checks). 24/24 suites; Android compile OK.

## 2026-12-03 — 05.16 unified inference limits, 12.17 (part) persisted
- `EmbeddedEngine` constants are the single Java source of limits; `InferenceLimitsTest` parses vision_llama.cpp and
  fails if native limits drift. Removed `ModelCatalogueAudit.validateInferenceSettings` (dead, contradictory limits and
  a temperature the greedy sampler never used).
- Settings dialog shows current values, offers Defaults, validates with the shared rules, and persists/restores the
  limits across restarts. 25/25 suites; Android compile OK.

## 2026-12-03 — 05.20 honest truncation + host inference evidence
- Native `nGenerate` no longer throws away output at the token limit: it returns `"<tokens> <1|0>\n<text>"`;
  `NativeLlama.parse` validates the header strictly; `EmbeddedEngine.Result.truncated`.
- Chat (`ModelClient.chat`, embedded) shows partial text with an explicit "[Incomplete: stopped at the N-token output
  limit …]" notice; agents/code edits (`ModelClient.complete`) fail closed via `EmbeddedEngine.requireFinished`
  ("nothing was applied"), mirroring `CompletionGuard` for providers. `TruncationTest` (19 checks); 26/26 suites.
- Host run (x86_64, production JNI + b6500) of 5 catalogue models: 4 complete correct answers, DeepSeek-R1 reported as
  truncated at 256 tokens instead of an error. Table in MODEL_COMPATIBILITY.md. `scripts/host-native-test.sh` committed.

## 2026-12-03 — 05.14 physical RAM + 05.15 KV-cache/runtime estimates
- `ModelCatalog.physicalRam` (advertisedMem or rounded totalMem) replaces raw `totalMem` in the Model Hub and load gate.
- `ModelCompat.shape` reads block_count, per-layer kv heads, key/value length and vocab from GGUF; catalogue shape table
  re-verified against real files by `host-native-test.sh`. `estimateBytes`/`estimateText`/`memoryRefusal`;
  `ModelCatalog.requiredAvailable` and context-aware `fits`/`recommend`. Model Hub shows the estimate breakdown per
  model at the configured context; loading refuses when available RAM is below max(minimum, estimate) for the real file.
- Removed unused `ModelCatalogueAudit.fitsWithOverhead`. `MemoryEstimateTest` 42 checks; 27/27 suites; Android compile OK.

## 2026-12-03 — 05.17 streaming, 05.18 stop, 05.19 load/unload/switch
- Native publishes the text generated so far after every token (separate `partial_lock`, readable while `nGenerate`
  holds `model_lock`); `NativeLlama.partial()` decodes whole UTF-8 characters only. `EmbeddedEngine.complete(...,
  Consumer)` polls every 150 ms, deduplicates, and stops delivering when the call ends. Local chat streams when
  "stream" is on. Host evidence (production JNI): Gemma-3-1B 28 updates / 4.6 s, DeepSeek 126 / 19.3 s, monotonic.
- "Stop reply" in chat: cancels local generation (native abort callback) or stops a streaming provider reply at the
  next chunk; a non-streaming provider reply is discarded when it arrives. Partial text stays visible marked
  "Stopped by you • partial reply not saved"; nothing partial is stored in history.
- Model Hub: loaded model is marked; "Unload (free memory)" releases native weights/context; load/switch/unload are
  refused while generating (model kept). `StreamingTest` 38 checks; 28/28 suites.

## 2026-12-03 — 05.05 native runtime b6500 → b10000 (Qwen3.5 enabled)
- Bisected upstream: `qwen35` first at b8126; chose b10000 (47a39665, 2026-07-14): API-compatible with the bridge,
  ~5 months of Qwen3.5 fixes; b11000+ removes `use_mmap` (would need a bridge rewrite).
- `fetch-llama.sh` pin, `ModelCompat.RUNTIME`/`SUPPORTED` regenerated (111 archs), Qwen3.5 shapes (hybrid KV layers),
  host harness accepts `LLAMA_SRC`. Host run: all 7 catalogue models ≤ 2B load, stream, cancel and answer correctly.
  ModelCompatTest now checks every catalogue entry is loadable and the gate still refuses unknown architectures.

## 2026-12-03 — 03.22 cleanup of disconnected transfer helpers
- Deleted `UploadExportSupport` (never called by the app) and its test, `TransferSupport.Hosts/Ranges/Lengths/Identity`
  and `TransferAdvanced.Checkpoint/AtomicInstall` (superseded by ModelDownloads/ModelVault). PLAN.md P063/P065–P070
  corrected: earlier "VERIFIED (JVM scope)" entries described disconnected helpers, not app features.
- Remaining helpers are all called from production code (Retry, Metrics, BackgroundPolicy, sha256, Policy,
  NetworkState, policyAllows, requiresDataConfirmation, pauseReason). 28/28 suites.

## 2026-12-03 — 04.01–04.04 import screen
- `ImportDialog` (new, separate from MainActivity) renders `ModelImport.Session`: source name/size from SAF, expected
  size and SHA-256 (short form), real copy progress bar with measured speed and time left, a "Verifying size and
  SHA-256" phase, and the verified result. Non-dismissable while working; Cancel works during copy and during SHA-256
  verification (`ModelVault.cancellable`); Retry after failure/cancel (re-registers a withdrawn custom entry, maps a
  lost SAF grant to "choose the file again"); Close when done.
- Removed now-unused `ModelImport.progressText`. `ImportScreenTest` 23 checks (state machine, real import, cancel during
  verification leaves no staging and keeps the previous copy byte-for-byte, retry). Android compile OK; on-screen
  check blocked (no device/KVM, B2).

## 2026-12-03 — 04.05 model export, 04.06/04.07 project ZIP import, 04.08–04.11 review
- 04.05: "Export installed weights" (installed models) → system save dialog → `ModelVault.export` streams the private
  copy with progress, Cancel, SHA-256 computed while copying and compared with the catalogue; the model is marked busy
  (no delete/replace mid-export); failed/cancelled exports delete the partial document (or say it could not). Process
  death during the picker keeps the target. Same import screen in "Export model" mode.
- 04.06/04.07: "Import project ZIP (preview first)": `ProjectTools.readArchive` validates without extracting (paths via
  `permitted`: no traversal/absolute/hidden/secret/keystore files; ≤ 5000 entries, ≤ 500 text files, ≤ 1 MB each,
  ≤ 24 MB text, 64 MB expansion cap, compression-ratio check; binaries skipped with reasons; GitHub wrapper folder
  removed). A dialog lists counts, replaced files and skipped entries; `apply` writes through `Workspace.write`
  (atomic per file, symlink-safe) and reports partial progress on error. ECC ZIP import (SkillStore) was already
  in-memory and bounded.
- 04.08–04.11: no upload feature exists. Outbound traffic is provider chat (per-request consent dialog naming the
  endpoint, content and history count), read-only GitHub REST and pinned model downloads; responses are validated
  (finish_reason, JSON, Content-Range/size/SHA-256). Nothing further to disable. ImportScreenTest 33, ProjectArchiveTest
  15; 30/30 suites; Android compile OK.

## 2026-12-03 — 06.08/06.10 primary navigation + Activity screen
- Primary navigation is now Chat | Projects | Models | Activity | Settings on phone and tablet (no "More" menu).
  Existing sections are grouped: Chat = chat + agent; Projects = Start, Files, Build, GitHub, Output; Settings =
  Settings, Skills. Destinations with several sections show a tab row; the last tab per destination is remembered;
  Back returns to Chat; the app opens on Chat. Output badge moved to Projects.
- New Activity screen: saved model download/import history from the transfer ledger (newest first, state, bytes,
  time, error) plus this session's notices (replaces the Settings pop-up). StudioUiTest 121; Android compile OK.

## 2026-12-03 — Phase 08 Model Hub screen
- The "Offline model library" dialog is replaced by a Models page (`renderHub`): search box, tabs Available /
  Installed / Transfers / Import, family chips (All, Qwen, Gemma, LFM, DeepSeek, Custom), collapsible device card,
  compact model cards (ACTIVE badge, size, fit) with "Details & actions" for licence, estimates and
  verify/load/unload/export/delete. Filtering lives in `ModelHub` (JVM-tested). Provider settings moved to their own
  Providers tab under Models. The hub re-renders after load/unload/delete/import/export only while it is visible.
- Compatibility badges are honest: "RUNS ON TEST HOST • PHONE UNTESTED" for the 7 host-verified ids
  (`ModelCompat.HOST_VERIFIED`), otherwise "UPSTREAM-VERIFIED FILE • NOT RUN YET".
- ModelHubTest 35; 31/31 suites; Android compile OK. Rendering on a device is unverified (B2).

## 2026-12-03 — 07.01–07.03 + 07.07/07.09: multiple conversations, copy, regenerate
- `Conversations` (Android-free): one bounded `PremiumCore.Chat` file per conversation under `files/chats/`, atomic
  index (title, created, updated, archived, current). The old single `chat-v1.bin` is moved into the first conversation
  (titled from its first message); an empty legacy file is dropped. Limits: 200 conversations, 80-char titles,
  validated ids. Corrupt index → explicit "Reset conversations" that moves the folder aside (nothing deleted).
- Chat header: title + Chats (searchable list of titles and message text, archived toggle, tap to open, long-press for
  rename/archive/delete) + New + ⋯ (options for the current one). Switching is blocked while a reply runs; the reply is
  saved to the conversation captured at send time. Untitled chats are named after their first message.
- Assistant bubbles: Copy; the last one also has Regenerate (the new reply replaces the last turn only on success;
  history excludes the turn being regenerated). "Clear messages" clears only the open conversation.
- ConversationsTest 40; 32/32 suites; Android compile OK. Device rendering unverified (B2).

## 2026-12-03 — 07.06 formatted replies
- `ChatFormat` (Android-free) splits a reply into reasoning (leading `<think>`), fenced code (language label, open
  fence tolerated) and markdown text runs (headings, bullets, rules, **bold**, *italic*, `code`; unclosed markers
  and spaced asterisks stay literal; underscores untouched). Chat bubbles render reasoning collapsed behind
  "Show reasoning", code in a monospace, horizontally scrollable, token-coloured box with "Copy code", text with spans.
  Nothing is linked or executed. ChatFormatTest 21; 33/33 suites; Android compile OK. Device rendering unverified.

## 2026-12-03 — 07.12 drafts + 07.14 generation stats
- Unsent composer text is saved per conversation (private prefs, ≤20,000 chars) when switching conversations and on
  pause, restored when the conversation is reopened, removed when it is sent or the conversation is deleted.
- After a reply, the status line shows measured numbers: on-device replies use the engine's token count and time
  (tok/s incl. prefill); provider replies show wall time and characters. Nothing is estimated.
- ConversationsTest 42; 33/33 suites; Android compile OK.

## 2026-12-03 — 07.04/07.15 chat route selector
- Chat header shows one line saying where the next message goes — "On-device • id • loaded/not loaded",
  "Local server • host • id" or "Online provider • host • id" — plus "local-only" and "blocked: …" from the same
  `EmbeddedEngine.validateRoute` check used when sending (`StudioUi.routeLine`). Tapping it offers the on-device
  model chooser, provider settings or the Model Hub. Updates on endpoint/model edits, load/unload and opening Chat.
- StudioUiTest 130; 33/33 suites; Android compile OK.

## 2026-12-03 — 07.13 contextual chat errors
- `StudioUi.chatError` maps real failure types/messages (offline, timeout, refused connection, model not loaded,
  local-only required, bad provider settings, HTTP 401/403/404/429/5xx, no SSE, oversized reply, output limit) to a
  next step, always followed by the original message; unknown errors are shown unchanged. StudioUiTest 138.

## 2026-12-03 — 07.10 attachments
- "Attach file" adds up to 3 text/code files to the next message, from the project or from the device (opened
  read-only via the system picker). `ChatAttachments` accepts only strict UTF-8 without NUL bytes, ≤200 KB per file,
  ≤60,000 characters total (≤8,000 for on-device models, whose context is small). Attached files show as removable
  chips; the send dialog names how many are included. Files are embedded in a fence longer than any backtick run in
  them, so the saved message, history and Regenerate keep them intact; user bubbles render them as code blocks.
  ChatFormat now supports longer fences. ChatAttachmentsTest 16; 35/35 suites; Android compile OK.

## 2026-12-03 — 09.07–09.09 editor: undo/redo, find/replace, auto-indent, autosave
- `EditHistory` (Android-free): undo/redo of real text changes (typing/backspace within 1 s on a line coalesce;
  newlines and pastes are their own steps), bounded to 300 steps / 2M chars; auto-indent after a typed newline
  (keeps indentation, one level more after `{ [ ( :`); find with wrap-around, count, replace-all (one undo step).
- CodeEditor records edits and exposes undoEdit/redoEdit; history resets when a file is opened or an approved agent
  edit is loaded. Files page: Undo, Redo, Find (Next / Replace / Replace all, Match case).
- Autosave (default on, setting persisted): 2 s after typing stops and on pause, only for the file that was opened or
  saved here, only if changed, and only if the disk copy still equals what was opened — otherwise it says so and
  leaves the file alone. Unsaved indicator and line numbers already existed.
- EditHistoryTest 21; 36/36 suites; Android compile OK. Device behaviour of IME/undo unverified (B2).

## 2026-12-03 — 09.02 multiple projects
- `Projects` (Android-free): the existing `files/workspace` + `files/history` stay in place as "My project" (no data
  moved); new projects get `files/projects/<id>/{workspace,history}`. Create, rename (unique, case-insensitive),
  duplicate (regular files only — symlinks skipped; ≤5,000 files/200 MB; partial copy removed on failure; history not
  copied), delete (files + history; never follows links; the last project is kept), atomic index, ≤50 projects.
- Start screen: "Your projects" list (tap to open, long-press for Rename/Duplicate/Delete) and "+ New project".
  Switching is blocked while an agent/batch/chat runs, autosaves first, asks before discarding unsaved editor text,
  then swaps the workspace used by the editor, agent, batch, build/preview and history. Unreadable project index
  falls back to opening My project.
- ProjectsTest 23; 37/37 suites; Android compile OK.

## 2026-12-03 — 09.03/09.04 explorer search and file management
- Workspace gains confined `delete` (files/folders; links removed, never followed), `rename` (move within the
  project, never overwrites, not into itself), `isFolder` and `search` (case-insensitive over UTF-8 text files ≤1 MB,
  "path:line: text", bounded hits).
- Explorer (titled with the project): name search or "Search inside files" (tap a hit to open the file at that line),
  New file (folder/name.ext; folders are created as needed), long-press Rename/move or Delete with confirmation. The
  editor follows a moved open file; deleting it keeps the text in the editor marked unsaved. Opening from the explorer
  now resets undo history.
- ExplorerTest 15; 38/38 suites; Android compile OK.

## 2026-12-03 — 09.05 editor tabs (09.10 checked)
- `EditorTabs` (Android-free): up to 8 open files; each keeps its text, baseline, undo history and cursor; when full
  the least recently used saved tab closes, and opening is refused if all have unsaved changes. Tabs follow
  moves/renames; deleting a file keeps its tab as an unsaved buffer (autosave never recreates it).
- Files page: tab row above the editor (● marks unsaved; tap to switch, long-press to close with a discard prompt).
  Open/explorer/search/new file/agent-applied edits open or refresh tabs; Save turns the buffer into a tab. Switching
  or creating a project autosaves, then asks once if any tab still has unsaved changes.
- 09.10 checkpoints already exist (`ProjectHistory`: save named checkpoint of selected files, list, restore with an
  automatic backup); now per project.
- EditorTabsTest 16; 39/39 suites; Android compile OK.

## 2026-12-03 — 11.03 model discovery
- `ProviderTransport.models`: GET `…/models` derived from the validated chat endpoint (same scheme/host/port; local-only
  still requires 127.0.0.1), no redirects, no proxy for local servers, 1 MB cap, 30 s read timeout. A strict scanner
  reads only top-level `data[].id` (nested ids ignored, ≤500 ids). Providers page: "Find models on this server" asks
  first (names the URL and whether the API key is sent), then lets you pick an id for the Model field. Errors use
  `StudioUi.chatError`.
- ProviderModelsTest 15 — includes a real loopback HTTP server (list, bearer header only when a key is set, HTTP 401,
  redirect not followed). 40/40 suites; Android compile OK. Not tested against a real online provider (no credentials).

## 2026-12-03 — Owner request: multi-model team with auto switching (Phase 10)
Owner asked (2026-12-03): smartest agent; role models (planning, design, coding, complex coding, inspection) chosen
automatically or manually, inspector returns work to the coder until it is right; more skills; settings consolidated;
background work with progress and animations; image generation/animation; >10 tok/s with heavier models.
- DONE `ModelRouter` (Android-free): roles Planner, Designer, Coder, Expert coder, Reviewer, each with a built-in role
  skill prompt; per-role route (on-device model or provider model id; keys never stored), default model fallback.
  Auto: designer only for UI/design tasks; expert coder for hard/bug/long tasks; a failed review always goes to the
  expert coder with the findings; up to 3 reviews. Strict verdict parsing (reasoning blocks and markdown tolerated,
  verdict must be in the first lines); echoed prompt sections trimmed. Result report lists every step (role, model,
  outcome, time) and says plainly when the reviewer did not pass the work.
- Agent page: "Team mode" — auto coding-role switch, per-role model assignment (default / installed on-device model /
  model id on the current provider), Run, Stop. Before running it names every destination. Local-only mode refuses an
  online role instead of falling back. On-device roles switch models (unload → memory check → verified load).
- Host evidence (tests/HostTeamTest.java, llama.cpp b10000, 4-core x86 host, not a phone): planner Qwen2.5-Coder-0.5B
  36 tok/s, coder Qwen2.5-Coder-1.5B 15.5 tok/s, reviewer Qwen3.5-0.8B; plan → code → review PASS in 1 round, 3 model
  loads; generated is_palindrome ran and passed its asserts. The first host run found two bugs (reviewer `<think>`
  block misread as FIX; small model echoing the fix prompt) — both fixed and covered by ModelRouterTest (26).
- 41/41 suites; Android compile OK.
- Not done / honest limits: phone speed unmeasured (B2) — >10 tok/s for 3B+ models on phones is not guaranteed and
  depends on the SoC; image generation and animation generation need a separate engine (e.g. stable-diffusion.cpp,
  ~1–2 GB models) — owner decision pending; background agent work with notification progress not yet built.

## 2026-12-03 — Built-in skill packs
- `BuiltinSkills`: 14 short original skill packs (planning, requirements, UI design, motion, accessibility, Android,
  web, Python, clean code, debugging, security, performance, testing, code review), each tied to roles and keywords.
  Every team step gets role defaults plus task-matched skills within a budget (900 chars; 500 for on-device models).
  Reviewer skill says to PASS correct work rather than invent issues. Listed on the Skills page. ModelRouterTest 44.

## 2026-12-03 — Settings consolidation (12.10)
- All options now live on Settings, grouped: existing Appearance/language/downloads/data items, plus "AI and privacy"
  (Local-only AI, Team auto role selection, On-device performance, Team models per role, Providers and API key),
  "Chat" (include history, stream replies, save replies) and "Editor" (autosave). The same switch objects are moved,
  so listeners and saved preferences are unchanged. Providers keeps the endpoint/model/key fields and a note
  pointing to Settings. StudioUiTest 140; 41/41 suites; Android compile OK.

## 2026-12-03 — Background AI work with progress notification
- `WorkService` (foreground, type specialUse with declared subtype; FOREGROUND_SERVICE_SPECIAL_USE) keeps team runs,
  chat replies and multi-file batch agents alive in the background, with an ongoing notification: title, current step
  (role and model for team runs), elapsed time, "step N of up to M" when a bound is known (otherwise indeterminate),
  and Stop (stops after the current step / cancels local generation). `WorkStatus` (Android-free) holds the state;
  the service stops itself when work ends. WorkStatusTest 9; 42/42 suites; Android compile OK.
- Device-unverified (B2): background survival under OEM battery policies; Play review of the specialUse type.

## 2026-12-03 — Speed: thread count from fast cores
- Host measurement (Qwen2.5-Coder-1.5B Q4_K_M, 128 tokens): 1 thread 6.4 tok/s, 2 threads 11.5, 4 threads 21.1 —
  near-linear; the old fixed default (2) left speed unused on phones with 4 fast cores.
- `CpuInfo.recommendedThreads` reads every core's cpuinfo_max_freq and uses the cores within 80% of the fastest
  (1+3+4 → 4, 2+6 → 2, lone prime → 4, unknown → half of ≥6 cores), clamped 1–8 and to available processors. Used as
  the default and for "Defaults" in On-device performance; a value saved earlier by the user is kept.
- Tried and rejected: n_batch/n_ubatch 512 (prefill 19.2 s vs 19.2–19.5 s on a ~1.5k-token prompt — no gain);
  flash attention is already AUTO in b10000. Phone tok/s remains unmeasured (B2); >10 tok/s is likely for ≤1.5B Q4
  models on recent flagship SoCs but not guaranteed, and not for 3B+ on mid-range phones.
- CpuInfoTest 8; 43/43 suites; Android compile OK.

## 2026-12-03 — Progress animations (restrained)
- Team progress card on the Agent page: animated bar moving smoothly to the real step fraction (indeterminate until a
  step completes), step list with ✓ done / ● running / ✕ stopped, card eases in. New chat turns ease in (fade + 8dp,
  200 ms). Page transitions already existed. All motion is skipped when system animations are off.
- WorkStatusTest 10; 43/43 suites; Android compile OK. Visual check on a device pending (B2).

## 2026-12-04 — Skills for the full lifecycle and all mainstream languages (owner request)
- BuiltinSkills 14 → 63, in three categories: Always on (role defaults; new "Design brief" so the Designer role always
  has guidance — found by the new test), Software lifecycle (19), Languages & platforms (33). Each text < 400 chars.
- Matching: request is normalised (punctuation → spaces, keeping + and # for C++/C#; non-Latin text kept) so
  "main.rs", "node.js", "in Go." and "C#" match. Short keywords match whole words; risky ones use explicit boundaries
  (" rust ", " java ", " sync ", " table ", "in go ", "in r ", "in c ") — negative tests cover trust/javascript/async/
  stable/"go back"/"5 pm"/"full stack"/"python script". Matched language skills come first, then other matches, then
  role defaults, so the language survives the 500-char on-device budget.
- Skills page: grouped by category, filter field, tap to expand.
- Highlighting (PremiumCore.TOKENS, used by editor and chat): # comments (only when followed by space/!/EOL and preceded
  by whitespace, so #include/#fff are not comments), -- comments, backtick strings, ~90 keywords across languages.
- BuiltinSkillsTest 709 checks; PremiumCoreTest +8; 46/46 suites; Android compile OK.

## 2026-12-04 — On-device image and animation generation (owner request "Add this too")
- Engine: stable-diffusion.cpp pinned 5fdf590 (ggml submodule a30080c, patched ggml v1.0) fetched by
  scripts/fetch-sd.sh (licences copied to assets). It cannot share a CMake project with llama.cpp's ggml 0.16, so it
  lives in a separate `:imagegen` Android library module (included only in native builds). Both JNI libraries link
  with `--exclude-libs,ALL -Bsymbolic`: libvision_sd.so exports only its 6 JNI functions (checked by
  scripts/host-image-test.sh), so the two ggml copies cannot bind to each other.
- JNI (imagegen/src/main/cpp/vision_sd.cpp): load, txt2img and img2img (init image + strength) → ARGB, real sampling
  progress, cancel, unload, last error. NativeImage (Java) caches the loaded path; unloading happens before any text
  model loads so both are never resident.
- Model: SDXS-512 Q8_0 GGUF (682,847,200 bytes, SHA-256 409ab235…, openrail++), pinned Hugging Face revision. Kept out
  of the text catalogue (`ModelCatalog.auxiliary()`), so recommendations and team roles never pick it; downloader,
  queue and vault accept it via `ModelCatalog.known/findAny/all`. Custom entries cannot reuse its hash.
- Animation: measured first. With this one-step distilled model, strength has no effect at 1 step and multi-step
  low-strength img2img degrades into noise (contrast collapse), so "evolve by img2img" was rejected. Shipped design:
  keyframes = img2img chain at the request's steps (keeps subject/palette, composition shifts) + crossfade tweens and
  a slow cosine zoom (`ImageGen.assemble`), encoded by a pure-Java GIF89a encoder (LZW, 6×7×6 palette, ordered
  dither). Labelled in the UI as keyframe animation, not motion video. Host test fails on washed-out keyframes.
- UI: new Images page (Chat ▸ Images): model card with download/pause/cancel/remove (shared download controls),
  prompt + optional seed, Generate image / Create animation (2–8 keyframes), progress card (determinate per keyframe,
  ETA, Stop), pulsing preview, live keyframe previews, animation playback, Save to device (SAF). Results kept in
  files/images (newest 12). Runs in WorkService (notification Stop cancels natively). RAM checks; unloads the chat
  model if needed and says so.
- Host evidence (tests/HostImageTest.java, 4-core x86, not a phone): 512×512 1-step txt2img 6.5 s; same seed →
  identical pixels; different seed differs; 3 img2img keyframes 23.8 s; 20-frame GIF assembled+encoded 0.45 s
  (1.5 MB); cancel during a 20-step run stops at the next step (~3 s here) and the next generation is unaffected;
  generate after unload fails cleanly. Visual check of still and animation frames: coherent scene, no artefacts.
- ImageGenTest (GIF round-trip through the JDK's independent GIF decoder incl. LZW table resets, validation, plan,
  blend/zoom/assemble, catalogue separation, vault rejects wrong bytes). WorkStatusTest updated (4 service users).
- Device-unverified (B2): phone speed and memory, arm64 NEON performance of sd.cpp, SAF save on real devices.
- Android arm64 build (NDK 27.2): first attempt failed — sd.cpp's video helper calls posix_spawn_file_actions_*, which
  bionic provides only from API 28. The image engine's native code now targets android-28 while the app stays
  minSdk 26; on Android 8.x the library does not load, NativeImage.available() is false and the Images page says
  "needs Android 9 or newer". Native assembleDebug OK: APK has lib/arm64-v8a/libvision_llama.so and libvision_sd.so,
  apksigner verified; both libraries export 0 ggml symbols and only their 6 JNI functions each.

## 2026-12-04 — Chat-first redesign, stages A and B (owner request)
- A: `frame` (FrameLayout) holds the shell, a scrim and a drawer panel. The drawer is docked at 296dp when the window is wide (`isWide()`), otherwise it overlays and slides (animator respects system animation scale). Bottom nav and its buttons removed; navigation goes through `DRAWER_DEST`. Conversations are grouped by `StudioUi.dateGroup` (unit-tested), long-press opens the existing rename/archive/delete actions. Top bar: menu, title (tap opens model choice), model line, new chat, ⋯ menu.
- B: `chatScreen` = scrolling column (empty state, messages, inline team card, live reply) + pinned composer (pill with +, `task`, send/stop icon). `sendOrStop()` replaces the separate Ask/Stop buttons; `updateSend()` polls state every 400 ms on the chat page. User turns are bubbles, assistant turns full width with Copy/Regenerate. Agent controls moved to a new "Tools" page (StudioUi). Confirmation dialog skipped for embedded, loopback/private-network hosts and hosts the user trusted (`trust:<host>` pref).
- Evidence: 46 JVM suites pass; core APK compiles (-PwithoutNative); Robolectric screenshots (phone dark/light with drawer open, 1280×800 tablet, all pages) reviewed in the scratch harness. Device run still blocked (no emulator).
- Next: stage C (model picker sheet), D (team result and images as chat turns), E (Settings list styling, docs, screenshots).

## 2026-12-04 — Chat-first redesign, stage C: model sheet
- `chooseRoute()` now opens `modelSheet()`, a bottom-anchored Dialog (slide-up animation, rounded top, 520dp wide on tablets). Rows call the existing actions: installed entries → `selectLocal` (licence check + `loadEmbedded`) or re-route to the already-loaded model; unload; provider row; Providers, Models, `teamSettings`.
- `rememberProvider()`/`restoreProvider()` keep the previous provider endpoint, model and key in memory only so you can switch back after choosing on-device; StreamingTest checks `lastKey` never reaches prefs or a file, and that restoring states it leaves local-only mode.
- Evidence: 46 suites pass (StreamingTest 41 checks), core APK compiles, sheet screenshots (dark/light) reviewed. Device run blocked.

## 2026-12-04 — Chat-first redesign, stage D: team and images in chat
- `runTeam` records whether it started on the chat page and captures the target conversation (`captureChat`, honours "save chat"); on success `addChatTurn` saves "👥 Team task: …" + report to that conversation (or tells you which chat got it). Results page still receives the full report.
- `createImageFromChat` runs `generateImages(1)` in place when `NativeImage.available()` and the SDXS model is installed; progress mirrors into `chatLive`; Stop is the composer button (WorkStatus stop handler). The result is saved as a reply with a `[[image:<name>]]` marker; `StudioUi.imageFile` accepts only names Vision writes (no paths), and `renderChat` shows the picture via `chatImage` (tap → Images page to view/save; pruned files show a note). Markers are stripped from Copy and from history sent to models; Regenerate is hidden on team/image turns.
- Evidence: 46 suites pass (StudioUiTest marker/path-trick checks, StreamingTest wiring), core APK compiles, screenshot of chat with an inline picture (harness-drawn fixture, not model output) and a team report reviewed. Device run and real on-device image timing in chat still unverified.

## 2026-12-04 — Chat-first redesign, stage E: list rows and polish (redesign complete)
- `listify()` retags secondary buttons on Settings and Tools as "setting" rows (`styleSetting`: row ripple, left text, `ic_chevron` tinted muted); switches on those pages get matching size and padding. Actions and texts unchanged (existing wiring tests still pass). Top bar no longer repeats a section label equal to its page.
- FEATURE_MATRIX (ARC, CHAT) and UI_SCREEN_MATRIX updated for the chat-first structure.
- Evidence: 46 suites pass, core APK compiles, full Robolectric screenshot set (21 images: chat dark/light, drawer, model sheet, chat with picture and team report, tablet, every page) reviewed. Device run blocked (no emulator) — on-device check of drawer gestures, keyboard over composer and sheet animation stays open in DEVICE_TEST_PLAN.

## 2026-12-04 — Team model suggestions and measured results (owner request)
- New `TeamAdvisor` (Android-free): `suggest(installed, RAM)` assigns by size among models whose minRam fits (1 model → all roles; 2 → small plans/designs, large codes/fixes/reviews; 3+ → small, middle, large). `record(Result)` tallies per role+route: coder/expert pass = next review PASS; planner/designer pass = task passed; reviewer runs/time only. `recommend(role)` needs ≥3 runs, highest pass rate then speed, never for reviewer. Serialised to private prefs `team.results` (role, endpoint, model, counts, ms).
- `ModelRouter.Step` now carries its `Route`. Team settings gained "Suggest models for this phone" and "Results so far" (Apply / Use recommended / Reset); `runTeam` records each finished run.
- Evidence: 47 suites pass (TeamAdvisorTest 22 checks incl. scripted ModelRouter runs, RAM exclusion, persistence, no task text stored; StreamingTest wiring); core APK compiles; Results dialog screenshot with sample data reviewed. Real pass rates depend on device runs (not measured here).

## 2026-12-04 — Small-phase team mode with on-disk memory; KV cache sized per call (owner request)
- Native: `nGenerate` sets `n_ctx` to prompt+reply rounded up to 256 (min 512, max the context setting) instead of the setting. Host measurement (Qwen2.5-Coder-1.5B Q4_K_M, `tests/HostMemoryTest.java`, peak RSS over load): 1,521-char prompt — setting 8192: +236 MB → +24 MB; 4096: +123 MB → +25 MB; 9,009-char prompt at 4096: +124 MB → +67 MB. Model weights (~1 GB here) are unchanged. `ModelCompat` load check still assumes the full setting (conservative).
- `PhasedTeam` (Android-free): planner → phases (parsed, ≤10, placeholders stripped), optional short design, then per phase coder → reviewer → one expert fix → reviewer. Files: task.md, plan.md, design.md, phase-NN.md, review-NN.md, notes.md (one line per phase: SUMMARY line, else defined names), state.txt, result.md; atomic writes; resume at the next phase for the same task. Each prompt carries request excerpt, phase titles, this phase, design excerpt, notes tail and the end of the previous phase, bounded by `budgetFor(context, reply)`.
- App: Settings switch "Work in small phases" (default on), runTeam uses it with the on-device budget (24k chars for online models), resumes an unfinished task when the composer is empty, "Team work files" viewer (copy/delete). Results feed TeamAdvisor.
- Evidence: PhasedTeamTest 19 checks (parsing, bounded prompts with a 3.7k-char task, resume without re-planning, per-phase fix, folder reset), 49 suites pass; core APK compiles. Host run with real models (`tests/HostPhasedTest.java`; 0.5B planner, 1.5B coder/reviewer, context 2048): 5 phases, 11 steps, all reviews PASS, 197 s, max prompt 2,090 chars, peak RSS 1.8 GB. Quality caveat seen in that run: the 1.5B reviewer passed code with a real bug (json.dump of objects) — small reviewers are lenient; use the largest model as reviewer. Phone run not done.

## 2026-12-04 — Two-way GitHub integration (owner request)
- `GithubSync` (Android-free) over the REST Git Data API, no git binary: `planPull`/`applyPull` (branch head → recursive tree → blobs, base64 decoded and SHA-1 blob id verified, atomic writes, deletions only for files unchanged here, both-sides changes reported as conflicts and left alone), `status` (local blob ids vs the per-project base record), `push` (blobs → tree on the current head → commit → non-forced ref update; refuses when GitHub changed the same files since the base), `createBranch`, `pullRequest`, `workflows`, `runWorkflow` (workflow_dispatch), Android workflow template. `Https` API: api.github.com only, no redirects, 16 MB response cap. `Json` minimal parser/writer (depth-bounded). Secret-like names and build/tool folders never synced; simple .gitignore rules.
- `SecretStore`: opt-in AES-GCM with an Android Keystore key for the GitHub token (backups already disabled). Token otherwise session-only.
- UI: Projects › GitHub rebuilt as Account / Repository / Build on GitHub with list rows; each network call is confirmed (pull compares first, push shows the file list and asks for a message); existing read-only Actions/log/artifact tools kept. Sync record per project in files/github/<project>.json (outside the project, so never uploaded).
- Evidence: GithubSyncTest 56 checks against an in-memory GitHub fake (pull, secrets kept, push, other people's changes preserved, conflicting push refused with GitHub unchanged, deletion, path traversal skipped, truncated tree refused, branch, PR, workflow dispatch, 401/404 messages, git blob id equals `git hash-object`); live read-only pull of ajay34230/Vision-AI@vision-completion through `GithubSync.Https` (`tests/HostGithubPullTest.java`): 164 files, hashes verified, clean status after pull. Writes were not exercised against real GitHub (no permission to modify a repository); PATCH relies on Android's HttpURLConnection (plain JVM rejects it). Core APK compiles; GitHub page screenshot reviewed. Phone run not done.

## 2026-12-04 — GitHub coder: plan, edit, review, approve, branch + PR, CI fix loop (owner request)
- New `CodeEdits` (search/replace edit parser and applier with whitespace-tolerant matching and re-indent, LCS unified diff) and `GitCoder` (repo map → plan → edits → review/fix → diff approval gate → local write → new branch → push → PR → poll Actions → failed-job log → fix, bounded). `GithubSync` gained `ciRuns`, `failedJobs`, `branchExists`.
- UI: + menu item and GitHub page button; options dialog states the data flow; blocking diff dialog (Push & open PR / Phone only / Cancel; dismiss = cancel); runs in the work service with stop; report saved as a chat turn.
- Tests: CodeEditsTest 14, GitCoderTest 22 (against a fake GitHub, including CI failure → fix → pass), wiring checks in StreamingTest/WorkStatusTest; all core suites pass; debug APK builds (without native).
- Not verified: no write to a real GitHub repository, no phone run, diff dialog not screenshot-tested. Small on-device models may produce edits that fail to match; the errors are shown and nothing is written then.

## 2026-12-04 — Connect a repository by address; repository chat (owner request)
- `GithubSync.address` parses pasted GitHub addresses (owner/repo, https, .git, /tree/branch, git@) and rejects other hosts and file links; `info` reads the default branch and push permission; `switchTo` moves the project to the latest home branch, keeping unpushed phone edits; the sync record now remembers the home branch.
- `GitCoder`: `syncFirst` starts every task from the latest home branch, unique branch names (`-2`, `-3`…), `isQuestion` routes questions to `answer` (read-only, files cited by path).
- UI: connect dialog (address, token, remember, data-flow note), new project per repository, repository chip with options, chat messages become commands (`pull`, questions, changes). Screenshots: connect dialog and repository chat (Robolectric).
- Tests: GitCoderTest 51 (addresses, info, question routing, second task branches from latest main with a new name, keeps unpushed file, answer), wiring checks in StreamingTest. Not verified: real GitHub, phone.

## 2026-12-04 — Agent internet access and autopilot (owner request)
- `WebTools`: HTTPS-only fetch with local-network refusal (name and resolved address: loopback, private, link-local, CGNAT, ULA), manual re-checked redirects, 1.5 MB / 20k-char limits, HTML→text; DuckDuckGo HTML search with redirect-link unwrapping.
- `GitCoder`: optional web; models may reply with up to 3 `WEB:`/`FETCH:` lines, results are given back once as untrusted reference; used by planner, answers and CI diagnosis; answers list lookups. `Options.autopilot` skips the gate and records "Autopilot approved: …".
- UI: switches with one-time confirmation, chip shows 🌐/⚡, coder dialog checkboxes; `approveOrAuto` presses Approve on the agent edit and batch dialogs when autopilot is on.
- Tests: WebToolsTest 28, GitCoderTest 58, wiring checks; screenshots of the confirmation and chip. Not verified: live DuckDuckGo (blocked in this sandbox) — the result parser is tested on a saved sample and may need updating if DuckDuckGo changes its page; DNS is checked before connecting (a rebinding attack between check and connect is not prevented).

## 2026-12-04 — Internet for chat and Team, scraping, learning, per-area switches (owner request)
- `WebResearch`: explicit requests (pasted https links, "search for/look up/google …", "… online"), model WEB:/FETCH: requests, search reads the first readable result, sources list, learning hook. `WebTools.read` adds page links (same site first). `WebNotes`: on-phone notes (max 300, 2.5k chars each), keyword retrieval, view/delete/clear.
- Chat: notes → explicit lookups or hint → if the reply is only lookup lines, look up and ask again → sources appended, note saved. Streaming hides lookup lines. Team: notes and one planner lookup round before the run, added to reference text (task text unchanged so resume still works); sources appended.
- Settings › Internet: web.chat, web.team, web.coder (migrated from the earlier switch), web.learn (on by default; stores locally only). Screenshot checked.
- Tests: WebResearchTest 20, WebToolsTest 28, wiring checks updated. Not verified: live search (DuckDuckGo blocked in this sandbox), whether small on-device models follow the WEB:/FETCH: format reliably.

## 2026-12-04 — Stage T (APK testing engine): T01–T06 core
- New Android-free classes: `DeviceShell`, `ShellPolicy` (argv only, allowlist, target packages, protected packages, approvals, timeouts), `UiTree` (uiautomator XML, actionable controls, screen signatures, overlap/off-screen/48dp/unlabeled checks), `DeviceDiagnostics` (Java/native crashes, ANRs, error lines, source mapping, meminfo/gfxinfo/top), `TestReport` (JSON, Markdown, HTML, ZIP), `DeviceTools`, `AppExplorer` (screen exploration, forms, scrolling, back navigation, permission dialogs, risky-control skipping, monkey, performance, emergency stop).
- tests/ApkTestingTest.java: 51 checks against a simulated device. Real-device behaviour not yet verified.

## 2026-12-04 — Stage T: T07–T09 (Shizuku, Accessibility, Testing page)
- T07: Shizuku 13.1.5 (api + provider), `ShellService` UserService (argv-only, allowlisted binaries, pipes, timeout kill), `ShizukuShell` (status, permission request, bind, run). Manifest: provider, Shizuku package query, launcher query, REQUEST_INSTALL_PACKAGES.
- T08: `VisionAccessibility` (UI tree as uiautomator XML, gesture taps/swipes, typing, Back/Home, screenshot on Android 11+) and `AccessibilityShell` (limited driver; unsupported operations report "needs Shizuku", never faked).
- T09: Projects › Testing page. Device access status (Shizuku + Accessibility, permission request, links), target (installed app picker or APK import via SAF), APK-only inspection (`ApkInspector` + PackageManager manifest read), install/reinstall (Shizuku silent, else Android's installer prompt via PackageInstaller session), open/stop/uninstall (confirmed), options (forms, risky buttons, clear data, action/minute budgets, stress events), Start + Emergency stop (foreground work service), live counts, log tail and newest screenshot, results with issue details, full report, ZIP export, run history, validated device console. Commands needing approval show a dialog that is never auto-approved, autopilot included.
- Tests: ApkInspectorTest 24, WorkStatusTest updated; all host suites pass; debug APK builds; Robolectric screenshots of the page and of a result. Not verified: anything on a real phone (Shizuku binding, installs, accessibility gestures, Android 14 installer flow).

## 2026-12-04 — Stage T: T10 (AI analysis and fix → rebuild → retest)
- Issue details now have **Explain with AI** (the Expert route; refused in strict local mode when it is online; the answer is saved in the report) and **Fix and retest** (runtime issues only).
- Fix and retest: needs a connected repository and token; confirms the steps; runs the GitHub coder with the issue, log and mapped source lines; when the pushed fix's CI passes it lists that run's artifacts, downloads the APK (`GithubSync.downloadApk`: API redirect only for `/actions/artifacts/{id}/zip`, storage host must be GitHub's, token never sent there, 500 MB cap, test APKs skipped, safe file name), checks it is the same package, installs it and starts a new test, then reports whether the same bug was found again. One round per request (no unattended loops).
- Runs pass the project's .java/.kt files so crash frames map to source files.
- Repository chat: "test the app" opens Testing and starts a run.
- Tests: ArtifactDownloadTest 11, TestingWiringTest 12; 48 suites pass; APK builds. Not verified: a real CI artifact download and the loop on a phone.

## 2026-12-04 — Stage T: T11 (integration review and QA)
- Review fixes: approval dialog brought to the front with a 5-minute deny timeout (BUGS V-T1); Shizuku binder listeners refresh the page (V-T2); empty log box hidden (V-T3).
- 48 host suites pass; all Robolectric screenshots pass; debug APK builds. Device checklist written (DEVICE_TEST_PLAN.md › Stage T); nothing verified on a real phone yet.

## 2026-12-04 — "Aurora" visual redesign (owner request)
- Central restyle (StudioUi.Palette + MainActivity.paint): new palette with gradient colours, gradient primary buttons with press animation, gradient-border secondary buttons/cards/badges/composer, gradient headings, group accent bars, focus-highlighted fields, gradient switch tracks/progress, aurora page background, severity-coloured test issues.
- StudioUiTest: contrast checks for white text on gradients and for severity colours; all suites pass; Robolectric screenshots of all pages in both themes reviewed.

## 2026-12-04 — Permanent signing, more models, picture and video generation (owner request)
- Release key (RSA 4096, to 2054) kept outside the repository; Gradle signs from VISION_KEYSTORE_* env vars; `.github/workflows/release.yml` builds signed releases from repository secrets.
- 24 text models (LFM family, Q3/Q5/Q8 variants, 3 streamed) with shapes read from the pinned GGUF headers (`scripts/gguf-shape.py`); 7 host-run and added to HOST_VERIFIED.
- Streamed models load without weight repacking (`use_extra_bufts=false`) so weights stay file-backed: an 8B model ran in a 1.5 GiB cgroup (1.9 tok/s) where the old mode was OOM-killed.
- Images page: model picker (SDXS, SD-Turbo, SD 1.5, Wan 2.1 video), per-file downloads, Models › Image & video filter; JNI `nLoadParts` (allow-listed roles, `max_ram`) and `nGenerateVideo`; verifier accepts safetensors only for .safetensors parts. All four host-tested; phone untested.

## 2026-12-04 — Agent fixed for local models (owner report)
- Reproduced with real models on the host (new `scripts/host-agent-test.sh`): 0/10 passed. Fixes in AgentEngine (short-plan prompt, lenient file extraction, one retry, `reconcile` guard against dropped code) and EmbeddedEngine (agent output budget up to half the context when the prompt fits; empty `<think>` prefill for Qwen3-family models via a new native prefill argument). After: 10/11 pass.

## 2026-12-04 — Download progress fix (owner report)
- Root cause: `modelDownloadControls` started its 700 ms poll only from onViewAttachedToWindow; cards added to an already-visible page never received that callback. Fix: also post the poll when the card is already attached. Proven with a Robolectric test (fails before, passes after); engine re-checked for every catalogue entry.

- 2026-12-04 (0.17.3): chat with on-device models fixed — real conversation messages, chat sampling with repetition penalty, reasoning hidden. Host 17/28 → 26/28; ARM64 build verified under emulation. Phone check pending.
- 2026-12-04 (0.17.4): chat shows its steps live and keeps them with each reply; internet chat for on-device models grounded in page passages (9/12 → 12/12); Images page Style / Quality / Avoid and Refine (image-to-image). Phone check pending.
- 2026-12-04 (0.17.5): context up to 64k (8-bit KV + flash attention above 8k, clamped to the model's trained context, per-call memory guard); automatic run-from-storage when RAM is short. Phone check pending.
- 2026-12-04 (0.17.6): maximum output 32,768 tokens; chat reply limit shrinks to the room left in the context instead of failing. Host-tested.
- 2026-12-04 (0.17.7): Images low-memory mode instead of refusing when free RAM is short (host: SD-Turbo peak 3.8 → 2.5 GB).
- 2026-12-04 (0.17.8): Images no longer refuse on Android's free-memory figure; low-memory mode whenever it is short.
- 2026-12-06 (0.18.0): chat message edit/delete/select; chat sends hard coding tasks to the Team automatically (setting, on by default).
- 2026-12-06 (0.18.1): WhatsApp/Claude-style hold-to-select message actions.
- 2026-12-06 (0.18.2): automatic summaries of older chat messages; host 0/5 → 5/5 models recall an early fact.
- 2026-12-06 (0.19.0): external workspaces via the Storage Access Framework (persisted tree grants), file explorer, ZIP import, and a checkpointed autonomous workspace agent (pause/resume/cancel/undo, context resets, delete approval). Qwen3.5-2B host run 3/3. Phone check pending.
- 2026-12-06 (0.19.1): ZIP attachments in chat; chat told what it can see; Team ignores copied placeholder web lookups (owner screenshot).
- 2026-12-06 (0.19.2): chat reads folders through the app (folder named in chat, or the picker asks for access; recursive search; answer from real files); chat-attached folder agent with checkpoints, PROGRESS.md logging and auto-continue; local-first web; accurate capability prompt; relevant skills only for on-device models; local website hosting at 127.0.0.1.
- 2026-12-06 (0.19.3): on-device speech (OuteTTS 0.3 + WavTokenizer via llama.cpp, memory-mapped, one model resident at a time); LCM DreamShaper 7 picture model (2–6 steps, about 5–7× faster than SD 1.5 on the host).

## v0.20.0 — Pictures in chat, faster pictures, repos and skills from chat
- Image mode in the chat composer with model/style/quality chips; Wan 2.1 video in the chat model list; Refine, Variation and Save under chat pictures; failures shown as replies.
- Root cause of 12–19 minute pictures fixed: the engine RAM cap (weights re-read from storage every step) is used only for video and models larger than RAM; lean mmap mode otherwise; step counter.
- Refine works from the saved file with the picture's prompt and an installed refine-capable model; LCM refine 8 steps / 0.3.
- Background: partial wake lock while work runs; battery-optimisation exemption asked once; work is not cancelled when Android closes the screen.
- Chat creates GitHub repositories (form, POST /user/repos); Skills from GitHub (pinned catalog, install/remove, automatic download of fitting skills, never in local-only mode).
- Tests: core suite and Robolectric 9/9 pass. Phone timings and real-GitHub runs not yet measured.

## v0.21.0 — Build an app, file by file
- Implemented: `AppBuilder` (detection, platform guess, names, scaffolds with a small plug-in core per platform, planner prompt, SPEC.md checklist) and `AppWriter` (one model question per file, cut-off joining, bracket/string/placeholder checks, one retry naming the problem, automatic wiring, whole-item retry). Chat dialog "Build an app", optional new GitHub repository with the chosen name, upload through the git data API. Team asks before resuming an old task. Folder agent: content asked for when WRITE has none; code files are no longer pinned as instructions.
- Verified on host: AppBuilderTest, AppWriterTest (scripted models: cut-off join, retries, python, android lists), ProjectAgentTest, StreamingTest, Robolectric chat test; real Qwen3.5-2B runs (see TEST_REPORT.md).
- Not verified: Android generated code compiles (GitHub Action only), generated features behave as described, LFM2.5-2.6B in the folder agent, anything on the owner's phone.

## v0.22.0 — PrivateLM over Wi-Fi (cluster Mode 2)
- Read PrivateLM 1.0.7-cluster source (commit b12a871): API server, ggml-rpc protocol 7 cluster, discovery and allocator; facts in docs/PRIVATELM_PROTOCOL.md, matrix in COMPATIBILITY.md.
- Implemented: `LanProvider` (trusted private host:port list, checks of /v1/models and /v1/server/capabilities), `ProviderEndpoint` accepts only trusted LAN servers in local-only mode, `ProviderTransport`/`ModelClient` accept `[DONE]` without finish_reason and fail on error events, `SecretStore` per-server keys, Device cluster page (add, Check, Use with consent, Revoke).
- Verified on host: LanProviderTest (fake PrivateLM server), full core suite, Robolectric suite, release compile.
- Not done: test against a real PrivateLM device; Modes 3–4 (need an RPC-7 native engine); discovery, allocator, monitoring, multi-agent device mode.
- Mode 3 (master): worker list (`ClusterWorkers`), load plan with preview (`ClusterLoad`), `EmbeddedEngine.loadCluster`, Cluster page worker picker. Host tests: ClusterWorkersTest, ClusterLoadTest, ClusterPlannerTest. Not done: real-device load, discovery on master, speed measurement.
