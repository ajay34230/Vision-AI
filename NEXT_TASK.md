# NEXT_TASK.md

Reread `CLAUDE_MASTER.md` before every micro-phase.

## Owner priorities (2026-12-03)
Team mode DONE (see PROGRESS). Skill packs and Settings consolidation DONE. Background work service DONE. Animations DONE. Next in order: (5) speed: thread auto-detect DONE (batch size tested: no gain); next speed lever is KV-cache reuse between team steps/turns; (6) image generation — needs owner decision on engine size.

## Done 2026-12-07
- 0.22.0: PrivateLM API over trusted Wi-Fi (cluster Mode 2). Next: owner test with a real PrivateLM 1.0.7 phone (API server, Allow network, key) and the iQOO 7 as client; then Mode 4 (Vision as an RPC-7 worker: separate native library with ggml-cpu + ggml-rpc from llama.cpp at PrivateLM's protocol, own service process, opt-in, trusted LAN only, then test with an unmodified PrivateLM master); then Mode 3 (master), discovery (`_privatelm._tcp.`), QR pairing, allocator. Do not claim cluster compatibility before a real PrivateLM device completes distributed inference with Vision.

## Done 2026-12-06
- 0.21.0: Build an app (platform, name, optional new GitHub repo), AppWriter file-by-file builder with checks, Team resume dialog. Next: phone check on the iQOO 7 (8 GB, about 3 GB free) with Qwen2.5-Coder-1.5B and LFM2.5-2.6B: time per item, does the output-limit bump fit in RAM; accept `[READ(file=...)]` tool-call text and `<think>` blocks in the folder agent for LFM2.5; run generated Web modules in a real WebView check; image diagnostics from the owner (step counter, time, errors); SDXS ignores negative prompts at cfg 1, so do not promise an "avoid" list for it.
- 0.20.0: pictures in chat (image mode, model chips incl. Wan 2.1, Refine/Variation/Save), no RAM cap for picture models that fit, refine from the saved file, wake lock for background work, GitHub repo creation from chat, skills from GitHub with auto-download. Next: phone timing of LCM DreamShaper 7 with the fix (expect about a minute or two, not 12+), screen-off run, real repo creation and a real anthropics/skills catalog refresh on the phone.
- 0.19.3: speech (+ › Speak text) and LCM DreamShaper 7. Next: phone timing for both; music/sound-effect generation has no lightweight on-device engine yet (owner decision needed before adding a large one).
- 0.19.2: chat folder search and permission flow, chat-attached agent with checkpoints, local-first web, Host site. Next: phone check of "read my bus folder" with a real picked folder; measure a BusFleet Pro pack run on the phone; terminal on the phone is not available (no Gradle/compilers on Android without Termux), so APKs are built with GitHub Actions; consider Termux integration only if the owner wants it.
- 0.19.0: Workspace page (phone folders via SAF, explorer, ZIP import, autonomous agent). Next: phone check with a real BusFleet folder (picker, restart keeps access, agent on Qwen3.5-2B); measure per-step time on the phone; consider showing the agent's diff per step in the panel.
- 0.18.2: automatic chat summaries (notes + the user's own words). Next: phone check on a long chat.
- 0.18.0: edit/delete/select chat messages; automatic Team for hard coding tasks in chat. Next: phone check of both; tune the hard-task rule from real messages.

## Done 2026-12-04
- 0.17.7: image low-memory mode (mmap, flash attention, tiled VAE). Next: phone check of SD-Turbo with ~3.5 GiB free.
- 0.17.6: output up to 32k tokens; chat replies shrink to the room left. Next: phone check of an 8k-token reply (speed, heat).
- 0.17.5: 64k context and automatic storage mode. Next: phone check of a 32k chat on a 1B model (RAM use, speed) and of storage-mode load when RAM is low.
- 0.17.4: chat steps, grounded internet chat, image Refine. Next: phone check of Refine timing on SD-Turbo; consider KV-cache reuse between chat turns.
- Chat quality fix (0.17.3): ask the owner which model/question still looks wrong on the phone; next lever is KV-cache reuse between chat turns.
- Chat-first redesign stages A (drawer shell), B (pinned composer, bubbles) C (model sheet), D (team/images in chat) and E (list-row Settings, polish): redesign complete; device check pending.
- Images & animation (stable-diffusion.cpp + SDXS, :imagegen module) host-verified; 63 built-in skills incl. 33 languages.
- Next speed lever: KV-cache reuse between team steps / chat turns; then Phase 03 remainder below.

- GitHub coder (plan → edits → review → diff approval → branch + PR → CI fix loop) DONE, fake-GitHub tested; next: try on a phone against a scratch repository (connect by address, ask, change, pull).

- Internet per area + Web notes DONE (sandbox-tested). Owner question pending: agent terminal / device testing options (cloud emulator runner recommended first).

- Stage T app testing engine DONE on the host (T01–T11): Projects › Testing with Shizuku/Accessibility drivers, APK import/inspect/install, explorer, reports, AI explain, fix → CI → reinstall → retest. **Next: run DEVICE_TEST_PLAN.md › Stage T on a real Android 14 phone** and log results in TEST_REPORT.md / BUGS.md.

- Models + video DONE on the host (2026-12-04): LFM/quant/streamed text models, SD-Turbo, SD 1.5, Wan 2.1 video. **Next: on a phone, time SD-Turbo and a 9-frame Wan clip, and one streamed model** (record tok/s, peak memory, heat) in TEST_REPORT.md.

## Exact next phase
Phase 03 — complete download manager. Already present in ModelDownloads: pause/resume/cancel, trusted-host redirects,
200/206/416 handling, Content-Range validation, truncation checks, Wi-Fi-only default + cellular opt-in, persisted
ledger. Next micro-phases in order:
(03.09 retry and 03.15–03.17 speed/ETA/states are DONE.)
(03.07 ETag/If-Range DONE; `TransferSupport.Identity` superseded → delete with the remaining unused helpers.)
(03.13/03.14 DONE.)
(03.19–03.21 DONE, device-unverified.)
(03.01 queue DONE.) 5. 03.22: review test coverage list for network change/interruption/process death; transfer history view belongs to Phase 08.11/12.07.
6. Delete still-unused helpers: TransferSupport.Hosts/Ranges/Lengths/Identity, TransferAdvanced.Checkpoint/AtomicInstall (if unused).
Delete any helper that is still unused after its phase.

## Phase 05 status
- 05.01–05.04, 05.13, 05.16, 05.20 DONE; host evidence for 05.21 recorded (device run still blocked). 05.14/05.15 DONE. 05.17–05.19 DONE (host-verified). 05.05 DONE (b10000, host-verified incl. Qwen3.5). Reasoning blocks are stripped for agents/edits (`CompletionGuard.answerOnly`). Phase 04 DONE (device checks pending). 06.08/06.10 DONE (5 destinations + Activity). Phase 08 Model Hub screen DONE (page, tabs, search, family filter; device rendering unverified). 07.01–07.03, 07.07 (copy reply), 07.09 (regenerate/stop) DONE. 07.06 (markdown, code blocks + Copy code, collapsed reasoning) DONE. 07.12 drafts, 07.14 stats DONE. 07.04/07.15 route line DONE. 07.13 contextual errors DONE. 07.10 attachments DONE. Phase 07 remaining: 07.11 composer above keyboard (adjustResize set; device check), 07.16 accessible scrolling (device). Phase 09: 09.07–09.09 DONE. 09.02 multiple projects DONE. 09.03/09.04, 09.05 tabs DONE; 09.10 exists (per project). 11.03 model discovery DONE. Next: 09.12 diagnostics panel / 09.13 build result screens review, Phase 10 agent, rest of Phase 11, 09.05 tabs, 09.10 checkpoints; then 06.01 further extraction; optional: collapse `<think>` in chat. (old note:
  try installing `ndk;27.2.12479018` + `cmake;3.22.1` here and run the native assemble).

## Carried follow-ups
- 01.19 device check of process death during SAF picker.

## Commands
- JVM: `bash scripts/test-core.sh`
- Syntax: `java scripts/ParseJava.java app/src/main/java`
- Android compile: `ANDROID_HOME=/opt/android/sdk /opt/android/gradle-8.9/bin/gradle --no-daemon -PwithoutNative :app:assembleDebug`
  (reinstall SDK in a fresh container; see BUILD_LOG.md)

## Current branch
`vision-completion`
