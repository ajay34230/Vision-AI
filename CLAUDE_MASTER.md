# VISION-AI — MASTER COMPLETION & PROFESSIONAL REDESIGN PROMPT (compact master)

Saved verbatim in structure from the owner's revision prompt (2026-12-03). The supplied text ends at 14.05;
later Phase 14 items and any further phases were not included in the prompt and must be taken from
`docs/engineering/MASTER_COMPLETION_PROMPT.txt` (original 245-phase plan). Reread this file before every micro-phase.

## ROLE
Senior Android engineer, native AI inference engineer, software architect, UI/UX designer, security auditor and QA engineer.
Complete the existing Vision-AI Android app: stable, functional, professional, responsive, production-ready.
Work on the actual repository; no mere suggestions, example code or reports.

## 1. REPOSITORY AND REFERENCES
- Repository: https://github.com/ajay34230/Vision-AI — development branch `vision-completion`
- Last audited commit: d37277bd60b3658b0520c8d4bb9ff39b31934b3f (reference only; fetch current HEAD first)
- Latest successful build: actions run 47098777556; native APK artifact 15714182954
- Original master plan: docs/engineering/MASTER_COMPLETION_PROMPT.txt

## 2. ENGINEERING MEMORY FILES (read from the clone)
README, PLAN, PROGRESS, NEXT_TASK, AUDIT, ARCHITECTURE, FEATURE_MATRIX, UI_SCREEN_MATRIX, BLOCKERS, DECISIONS,
TEST_REPORT, BUILD_LOG, CHANGELOG, SECURITY, MODEL_COMPATIBILITY, DEVICE_TEST_PLAN, RELEASE_CHECKLIST, TOOLS_USED,
docs/engineering/TRANSFER_DOMAIN.md, TESTS.txt.

## 3. NON-NEGOTIABLE RULES
- Preserve working functionality and user data. Never restart the project unnecessarily.
- Do not trust previous completion claims without source and test evidence.
- Never mark disconnected helpers as completed features.
- Every functional UI control must connect to actual implementation.
- No dummy progress bars, simulated downloads, fake AI replies or hardcoded test successes.
- Do not expose credentials, private files or API keys.
- Strict offline mode must never silently use cloud services.
- Prefer free, open-source, lightweight dependencies.
- Target 100% applicable requirement completion, not an invented percentage.
- Continue all unblocked work even when physical device testing is unavailable.
- Push verified changes to the development branch. No force-push, no merge to main without authorization.

## 4. TOKEN-SAVING EXECUTION PROTOCOL
Read the original master plan once, index requirements, keep traceability to all 245 original phases (plus addenda).
Before every micro-phase: reread this file; read NEXT_TASK.md and relevant FEATURE_MATRIX entries; inspect only affected
sources and dependencies; reproduce the problem.
After every micro-phase: targeted tests; inspect diff; update affected docs; record next task; commit verified changes;
reread this file.
Reread the long plan at stage boundaries, after context resets, or when requirements change.
Use git diff, rg, targeted reads, concise logs; store long reports on disk.
Progress messages: `PHASE | FIX | TEST | STATUS | NEXT`. No unnecessary questions.

## PHASE 00 — BASELINE AND RECONCILIATION
00.01 Clone and fetch all branches · 00.02 Inspect HEAD and working tree · 00.03 Compare against audited commit ·
00.04 Inventory source/resources/tests/screens · 00.05 Read all memory files · 00.06 Locate disconnected classes and unused
methods · 00.07 Run JVM tests · 00.08 Verify latest Android CI · 00.09 Reconcile contradictory statuses ·
00.10 Record reproducible baseline and prioritized bug list.

## PHASE 01 — CRITICAL DATA-LOSS AND IMPORT FIXES (before UI/new features)
Inspect MainActivity.java, ModelVault.java, ModelCatalog.java.
01.01 Reproduce failed replacement import deleting an existing model · 01.02 Remove unconditional vault removal from import
error handlers · 01.03 Preserve existing verified model during failed replacement · 01.04 Stage incoming files separately ·
01.05 Validate GGUF format, exact size when known, trusted SHA-256 · 01.06 Commit replacements transactionally ·
01.07 Restore originals after interruption/failure · 01.08 Recover orphaned .previous/temporary files safely ·
01.09 Shared locking across vault instances · 01.10 Fix stream leaks on early validation failure · 01.11 Never move/delete
original user files · 01.12 Source size via SAF · 01.13 Remove 16 GiB reservation for small unknown-size files ·
01.14 Incremental storage checks for unknown size · 01.15 Fix progress denominator · 01.16 Indeterminate progress when size
unknown · 01.17 Throttle progress to ~5–10/s · 01.18 Persist pending import identity and picker state · 01.19 Handle rotation,
cancellation, process death · 01.20 Fix custom ID length, RAM overflow, filename collisions · 01.21 One shared validator for
all catalogue deserialization paths · 01.22 Distinguish deleting weights from removing custom registration · 01.23 Remove
invalid Download actions for local-only models · 01.24 Regression tests for every fix.
Gate: failed imports preserve the original verified model and source file.

## PHASE 02 — CONNECT DISCONNECTED TRANSFER MODULES
Modules: TransferRepository, TransferSupport, TransferAdvanced, UploadExportSupport, ModelCatalogueAudit.
02.01 Trace helpers and callers · 02.02 One app-owned transfer repository · 02.03 Connect ModelDownloads to persistent
operations · 02.04 Connect ModelVault and import workflows · 02.05 Shared per-model conflict locking · 02.06 Migrate partial
downloads safely · 02.07 Persist operation IDs, source identity, real progress · 02.08 Atomic recoverable checkpoints ·
02.09 Prevent lost updates from multiple repository instances · 02.10 Validate persisted records, bound storage ·
02.11 Verification before INSTALLED · 02.12 Consistent catalogue registration + installation · 02.13 Fix AtomicInstall
accepting missing checksums · 02.14 Fix ImportBridge marking installation complete prematurely · 02.15 Replace hardcoded
allTransitionsCovered() · 02.16 Remove obsolete transfer implementations · 02.17 Test real integration paths.
Gate: existing UI actions execute the integrated transfer architecture.

## PHASE 03 — COMPLETE DOWNLOAD MANAGER
03.01 Queue + persistent history · 03.02 Pause/resume/cancel/retry · 03.03 HTTPS redirect + trusted host validation ·
03.04 Pin revision, file identity, hash · 03.05 Correct 200/206/416 · 03.06 Full Content-Range validation · 03.07 ETag,
If-Range, changed remote files · 03.08 Reject truncation/incorrect sizes/malformed responses · 03.09 Bounded retry with
backoff · 03.10 Disk exhaustion · 03.11 Wi-Fi-only default · 03.12 Explicit cellular opt-in · 03.13 Show data usage before
large cellular downloads · 03.14 Pause on policy-violating network · 03.15 Real transferred bytes · 03.16 Real speed/ETA ·
03.17 Separate downloading/verifying/installing states · 03.18 Recover interrupted downloads · 03.19 Compliant background
transfers · 03.20 Notification channels with pause/cancel · 03.21 Background execution restrictions · 03.22 Test network
changes, interruptions, process death.
Gate: no fake progress; completion requires verified installation.

## PHASE 04 — MODEL IMPORT, EXPORT AND UPLOAD
04.01 Dedicated local import screen · 04.02 SAF selection + real copy progress · 04.03 Show size, identity, checksum,
verification · 04.04 Cancel and retry · 04.05 Safe model export with real progress · 04.06 Project ZIP import/export ·
04.07 Prevent traversal, symlinks, archive bombs · 04.08 Show destination/contents/size before outbound transfer ·
04.09 Remote upload only with explicit consent · 04.10 Validate server responses · 04.11 Disable unsupported destinations
with explanations · 04.12 Cancellation never corrupts sources.
Never label local import as upload; never transmit weights/project data without approval.

## PHASE 05 — REAL LOCAL AI INFERENCE
05.01 Audit catalogue against official upstream metadata · 05.02 Remove self-comparison verification · 05.03 Verify
licenses, hashes, revisions, sizes, architecture · 05.04 Inspect pinned llama.cpp compatibility · 05.05 Choose compatible
reviewed native revision · 05.06 Compile JNI, verify ARM64 packaging · 05.07 Qwen2.5 Coder · 05.08 Qwen3.5 0.8B/2B ·
05.09 LFM2 1.2B · 05.10 Gemma 3 1B · 05.11 DeepSeek R1 Distill Qwen 1.5B · 05.12 Custom GGUF architectures · 05.13 Reject
unsupported models gracefully · 05.14 Physical RAM for recommendations · 05.15 KV-cache/runtime/context estimates ·
05.16 Unify Java/native setting limits · 05.17 Native streaming · 05.18 Stop generation · 05.19 Load/unload/switch ·
05.20 Honest truncation handling · 05.21 Benchmark tokens/s, memory, thermal · 05.22 Airplane-mode inference.
Primary target: iQOO 7, Android 14, ARM64, 6 GB RAM. No GPU/compatibility promises without evidence.

## PHASE 06 — PROFESSIONAL UI ARCHITECTURE
06.01 Separate navigation, state, screen controllers, services (MainActivity ~91.6 KB) · 06.02 Reusable components ·
06.03 Typography · 06.04 Spacing · 06.05 Dark/light palettes · 06.06 Standard buttons/cards/inputs/dialogs · 06.07 Top app
bar · 06.08 Primary navigation · 06.09 Headings/subheadings · 06.10 Group functions into screens · 06.11 Bounded scrolling ·
06.12 Keyboard/system insets · 06.13 Preserve state/scroll · 06.14 Phone/landscape/tablet · 06.15 Touch targets/contrast ·
06.16 Restrained transitions/feedback · 06.17 Empty/error/offline/loading states.
Primary navigation: CHAT | PROJECTS | MODELS | ACTIVITY | SETTINGS. Original Vision identity; no excessive gradients.

## PHASE 07 — CHAT SCREEN
07.01 Searchable history · 07.02 Multiple persistent conversations · 07.03 New/rename/archive/delete · 07.04 Model/provider
selector · 07.05 Message hierarchy · 07.06 Markdown + code blocks · 07.07 Copy code/response · 07.08 Streaming display ·
07.09 Regenerate/stop · 07.10 Attachments + previews · 07.11 Composer above keyboard · 07.12 Drafts · 07.13 Contextual
errors · 07.14 Generation stats · 07.15 Strict local-only privacy · 07.16 Accessible scrolling.

## PHASE 08 — MODEL HUB SCREEN (replace oversized dialog)
08.01 Heading + hardware summary · 08.02 Search · 08.03 Available/Installed/Transfers/Import tabs · 08.04 Family and
compatibility filters · 08.05 Compact expandable cards · 08.06 Details page · 08.07 Quant/size/RAM/license/source ·
08.08 Compatible vs estimated vs unverified · 08.09 Download/import/load/delete controls · 08.10 Active model indicator ·
08.11 Transfer detail page · 08.12 Real progress/bytes · 08.13 Speed/ETA/network/status · 08.14 Working pause/resume/cancel/
retry · 08.15 Installation/verification results · 08.16 Progress survives navigation · 08.17 Storage management ·
08.18 Test every model button.

## PHASE 09 — PROJECTS AND CODE EDITOR
09.01 Dashboard · 09.02 Create/import/rename/duplicate/delete · 09.03 Searchable explorer · 09.04 File/folder management ·
09.05 Multi-file tabs · 09.06 Syntax highlighting · 09.07 Undo/redo/find/replace · 09.08 Line numbers/indentation ·
09.09 Autosave/unsaved indicators · 09.10 Checkpoints/rollback · 09.11 Isolated website preview · 09.12 Diagnostics panel ·
09.13 Build/test result screens · 09.14 Reviewed Android source export · 09.15 Safe GitHub integration · 09.16 Tests.

## PHASE 10 — CODING AGENT
10.01 Inspect AgentEngine/BatchAgent · 10.02 Bounded resumable project queues · 10.03 Requirement analysis/planning ·
10.04 Project indexing + context retrieval · 10.05 No whole-project prompts · 10.06 Multi-file proposals · 10.07 Diff review
+ approval policies · 10.08 Concurrent change detection · 10.09 Persist tasks/checkpoints · 10.10 Error recovery ·
10.11 Controlled build/test · 10.12 Debug/repair loops · 10.13 No unrestricted commands · 10.14 Activity timeline ·
10.15 Task states · 10.16 Skills + project memory · 10.17 Full workflow tests. Never claim an app works merely because files exist.

## PHASE 11 — ONLINE AND LOCAL PROVIDERS
11.01 Provider config screen · 11.02 Local/online endpoints · 11.03 Model discovery · 11.04 Connection testing ·
11.05 Capabilities · 11.06 SSE + completion markers · 11.07 Timeout/rate-limit/auth errors · 11.08 Secure credentials ·
11.09 Cancellation · 11.10 No automatic cloud fallback · 11.11 Cost/network implications · 11.12 Tests (authorized creds or mocks).

## PHASE 12 — VOICE, ACTIVITY AND SETTINGS
12.01 Optional STT · 12.02 TTS · 12.03 Prefer verified offline engines · 12.04 Mic permission/denial · 12.05 Recording
indicators · 12.06 Stop/playback · 12.07 Persistent activity history · 12.08 Group downloads/imports/builds/errors ·
12.09 Searchable details · 12.10 Settings categories · 12.11 Appearance/accessibility · 12.12 Network/storage ·
12.13 Privacy/data deletion · 12.14 AI performance · 12.15 English + Hindi · 12.16 Onboarding/troubleshooting ·
12.17 Settings persistence tests.

## PHASE 13 — SECURITY AND PERFORMANCE
13.01 Permissions/manifest · 13.02 Dependencies/licenses · 13.03 Credentials/sensitive logs · 13.04 Network security ·
13.05 Filesystem confinement · 13.06 WebView isolation · 13.07 Imported files/webpages/skills untrusted · 13.08 No unsafe
auto-execution · 13.09 Leaks/obsolete threads · 13.10 Off-UI-thread work · 13.11 Fewer redraws/polling · 13.12 Lifecycle-safe
task ownership · 13.13 Profile memory/startup/responsiveness · 13.14 Storage cleanup · 13.15 Test ads isolated ·
13.16 No hidden ads/auto-clicks/deceptive impressions.

## PHASE 14 — AUTOMATED TESTING AND APK
14.01 Run all JVM suites · 14.02 Missing regression tests · 14.03 Replace superficial tests · 14.04 Integration tests on real
runtime consumers · 14.05 Test all transfer states.
(Prompt text ended here; continue from the original plan for remaining release phases.)
