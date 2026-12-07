# C. Agent / UI repos research (Teams 3/4) — AIPaca, android-ai-agents, rikkahub

Clones: /home/user/oss/<name>, `git clone --depth 1`, 2026-12-07. Vision checked at /home/user/vision-ai commit 78480a6 (read-only).
Legend: FACT = read in source; INFERENCE = my judgement.

## Summary table

| Repo | Commit | License (file) | SPDX | Copy code? | Stack |
|---|---|---|---|---|---|
| dojekon/AIPaca | b0bb7d39ab7af5e7df0a3397e4218f2ac1906e41 (2026-11-02) | LICENSE = GNU GPL v3 (README badge "GPL-3.0-or-later") | GPL-3.0-or-later | NO (design only) | Kotlin 2.2.21, Jetpack Compose M3, Room, WorkManager, OkHttp, llama.cpp `llama-server` subprocess. 170 .kt, 0 .java |
| AI-Mobile-Coders/android-ai-agents | dc71e97c83cccd1aa2d18e4827e581224b5825bd (2026-10-13) | LICENSE = Apache License 2.0 | Apache-2.0 | Yes with NOTICE/attribution (but almost nothing to copy) | Kotlin, Compose, Google ADK + Gemini. 52 .kt total, ~568 lines of main code |
| rikkahub/rikkahub | 8dd1d582419857d843b854947981d0a1707e77d8 (2026-12-05) | LICENSE = GNU AGPL v3 | AGPL-3.0 | NO (design only) | Kotlin, Compose M3 Expressive, Koin, multi-module (ai, app, workspace, search, speech, mcp...). 962 .kt, 35 .java |

Flag: AIPaca (GPL) and rikkahub (AGPL) must NOT be copied or ported line-by-line into Vision. Re-implement ideas from scratch in Java. android-ai-agents is Apache-2.0 but is a skeleton; no relevant logic exists.

---

## 1. AIPaca (GPL-3.0) — closest analogue to Vision (on-device GGUF, Android)

What it is (FACT, README.md): wraps `llama-server` in a foreground service; streaming chat, resumable HF downloads (1-8 connections, SHA-256), launch profiles, benchmarks, OpenAI-compatible LAN API with QR.

### (a) Multi-agent orchestration
None. Single agent loop only. FACT: no router/role/merge code in `app/src/main/java/com/aipaca/android/engine/agent/`.

### (b) Tool calling
- FACT: AIPaca does NOT parse model-specific tool formats itself. It launches llama-server with `--jinja` (`engine/profiles/ServerArgBuilder.kt:23`) and relies on llama.cpp's server-side chat-template parsers to emit OpenAI `tool_calls` deltas.
- Streaming assembly: `engine/chat/SseParser.kt:25-71` reads `delta.reasoning_content` (l.40) and `delta.tool_calls` (l.61-63); `engine/chat/ToolCallAssembler.kt:1-31` merges deltas by `index`, first non-empty id/name wins, args concatenated.
- Agent loop: `engine/agent/AgentLoop.kt:51-163`. Max 25 iterations (l.16); empty args become `"{}"` (l.113); tool results capped (l.141); cancellation fills remaining calls with CANCELLED synthetic results (l.147-157); context overflow retried up to 2 times with a shrink callback (l.98-106).
- Malformed-output recovery / validation: `engine/agent/tools/AgentToolRegistry.kt:16-35` returns `ToolResult(ERROR,"Unknown tool: …")` or `"Invalid arguments JSON: expected an object"` back to the model instead of throwing. `engine/agent/AgentReducers.kt:35-60`: canonical JSON signature `name:args` (l.46) and `isRepeatedCall` blocks the 3rd identical consecutive call with message "Identical tool call repeated 3 times in a row … Use a different approach" (l.36-38, l.55). `AgentReducers.kt:41-43` parses llama-server's `exceed_context_size_error` text.
- Tool-capability detection: `data/hf/ToolSupport.kt` (l.1-76) scans HF tags (`tool-use`, `function-calling`) and chat templates for markers `"tools"`, `tool_call`, `tool_calls`, `<|tool▁calls|>`, `tool_call_start` (LFM2 marker). `engine/agent/ModelToolProbe.kt` fetches `/props` and extracts `chat_template` from the running server.
- Context management: `engine/agent/HistoryTrim.kt` (trim to 0.7 ratio, `[dropped from context]` marker), `engine/agent/Compaction.kt` (summary compaction: min 6 msgs, 24000-char transcript, head 40%/tail, 700-token summary), `engine/agent/ContextBudget.kt`.
- Reusable for Vision: ideas only (GPL). INFERENCE: the repeated-call guard, error-as-tool-result, and template-marker capability detection are small and easy to re-derive in Java.

### (c) Chat UI
- `ui/chat/StreamThrottle.kt`: UI refresh at most every 50 ms during streaming (l.3). Trivial idea; Vision can do same with Handler.
- `ui/chat/ChatScreen.kt:268-330`: overflow menu with regenerate/copy etc.; per-message copy l.637-640; collapsible Thinking section (README).
- `ui/chat/AgentNotifier.kt`, `AgentSessionRunner.kt`: agent runs survive leaving the screen with notifications (INFERENCE from names; not read in full).
- `ui/chat/ChatTitleGenerator.kt`: auto chat title.
- `ui/common/ThermalWatcher.kt`: thermal state watcher (relevant to on-device inference UX).
- Navigation (`ui/destinations/Destinations.kt:6-41`): start = Chat; drawer menu items = Models, Settings; sub-pages = Search, Server, Bench, About, Workspace.
- Settings (`ui/screens/SettingsScreen.kt` l.134-361): sections in order: Bench/Server entries, Profiles (remote URL + sync), Hugging Face token, Downloads, Engine (NPU power), Storage.

### (d) Model hub / downloads — strongest part
- `data/download/DownloadEngine.kt`: probe with `Range: bytes=0-0`, `acceptRanges` iff 206 (l.55-70); `planParts(totalBytes, connections)` splits into N ranges (l.76); per-part resume from offset (l.98-136), detects truncated ranges (l.136); `verifySha256` (l.172-184); file name sanitizing (l.225).
- `data/download/DownloadManager.kt`: Room tables `DownloadEntity` + `DownloadPartEntity` (per-part progress survives process death); `enqueue/pause/resume/cancel/remove/clearAll` (l.100-198); WorkManager unique work per id (l.484-496); Wi-Fi-only pauses with `pausedByWifi` (l.74, 234-235); generation counter to drop stale progress (l.435-446); connection count clamp (l.501); SHA mismatch → `STATE_ERROR` with `SHA_MISMATCH` (l.337-343).
- `data/download/DownloadService.kt`, `DownloadWorker.kt`: foreground service + worker.
- Compare Vision (FACT): `ModelDownloads.java` already has states READY/QUEUED/DOWNLOADING/PAUSING/PAUSED/VERIFYING/CANCELING/FAILED/INSTALLED (l.5), Range resume (`rangeTotal` l.46), sha256 (l.29), retry backoff 2s-30s (l.48), network-policy pause (l.51), partial-file migration (l.32-33). Gap vs AIPaca (INFERENCE): Vision is single-connection; AIPaca adds multi-part parallel ranges with per-part persisted offsets and HF search/bookmarks.

### (e) Cluster / distributed
- Not a cluster. But FACT: OpenAI-compatible server on localhost or LAN, configurable port, generated API key, QR (`ui/server/ServerUtil.kt:17-67`: `generateApiKey` with SecureRandom l.22, `lanIpv4Address` l.52, LAN IPv4 filter l.67). INFERENCE: matches Vision's `LanProvider.java`/`LocalHost.java` idea; the QR-to-pair flow is a good UX to copy as design.

---

## 2. android-ai-agents (Apache-2.0) — mostly empty skeleton

FACT: 16 modules but most contain only `ExampleUnitTest` and a manifest. Real code (all of it): `agents-core/.../Agent.kt` (44 lines: `send`, `stream`, DSL), `AgentBus.kt` (15 lines: `AgentBus.send`, `AgentRegistry.register/find`), `agents-comm/.../InProcessAgentBus.kt` (34 lines: ConcurrentHashMap name→agent, throws if missing), `agents-gemini/GeminiClient.kt` (102), `agents-a2ui/A2Ui.kt` (68: renders `UiComponent.Text/Card/Button/Input/ListView` and emits `UiEvent.Click/Submit`), `agents-compose/AgentChatScreen.kt` (61), `agents-ready/ChatAgent.kt` (27).

- (a) Multi-agent: only planned. `docs/MODULE_SPECS.md:238-250`: `RouterAgent` (LLM classifies query, delegates), `SequentialPipeline` (chain), `ParallelPipeline` (fan-out then merge) — all unchecked "to build". Name-addressed bus exists (InProcessAgentBus).
- (b) Tool calling: `:agents-tools` is "to build" (`MODULE_SPECS.md:194-202`). No parser. Cloud Gemini only.
- (c) UI: trivial Compose chat. A2UI concept (agent emits UI component list, app renders it, events go back) is the only idea of note.
- (d) Downloads: none. (e) Cluster: none.
- Reusable: license allows copy, but INFERENCE: nothing substantive; the three orchestration pattern names (router / sequential / parallel+merge) are a useful vocabulary for Vision's team mode.

---

## 3. rikkahub (AGPL-3.0) — mature multi-provider chat client; best UI/IA reference

FACT: cloud/remote-provider client (OpenAI/Google/Claude/ChatGPT/Grok compatible), MCP, skills, proot Linux workspace, phone-use, web server, search. No on-device model runtime, no model downloads.

### (a) Multi-agent orchestration
None found. FACT: grep for subagent/orchestr/delegate in .kt returned nothing relevant. "Assistant" = persona/config (Screen.Assistant), not multi-agent.

### (b) Tool calling
- FACT: no text-format tool parser (no `<tool_call>`, `<|tool_call_start|>`, pythonic). Only `tool_call_start/delta/end/output` stream-chunk SerialNames in `ai/src/main/java/me/rerere/ai/ui/StreamChunk.kt:61-83` (provider-native JSON events).
- Agent loop `ai/src/main/java/me/rerere/ai/agent/AgentLoop.kt`: step limit (l.62); approval gating — tools whose `needsApproval(args)` is true become `Pending` (l.71-78); states Auto/Approved/Denied(reason)/Answered/Pending (l.200-209); denied → error output "Tool execution denied by user. Reason: …" (l.202-204); invalid args JSON → error string returned to model "Invalid tool arguments JSON for X" (l.211-215); empty output replaced by placeholder (l.216); cancellation rethrown (l.217-219).
- `ai/.../agent/Retry.kt:16-62`: RetryPolicy, retry only IOException, 1s/2s/4s, checks coroutine still active before retrying (user stop not treated as network error, l.50-52).
- `ai/.../core/Tool.kt:11-29`: Tool = name, description, JSON schema, per-tool system prompt contribution, `needsApproval(args)`, execute.
- `app/.../data/ai/transformers/ThinkTagTransformer.kt:11`: `Regex("\\A\\s*<think>([\\s\\S]*?)(</think>|$)")` — handles unterminated think block (Vision has `ModelRouter.stripThink`).
- Reusable: ideas only (AGPL). INFERENCE: per-call approval predicate (approve only dangerous args) and "Answered" state (ask_user tool) are worth re-implementing.

### (c) Chat UI — very rich
- Model picker `app/.../ui/components/ai/ModelList.kt`: bottom sheet (`ModelListSheet` l.320) grouped by provider with collapsible provider headers persisted as pref (l.395-405), favorites section on top, keyword search across models (l.413-415), filter by ModelType, auto-scroll to currently selected model (l.424-466), tags for type / modality / abilities (l.856-910), drag handles for reordering (l.775).
- Message actions `ui/components/message/ChatMessageActions.kt`: inline icons copy, regenerate (with confirm dialog l.207-215), TTS, translate, more → sheet with select-and-copy, render in WebView, edit, share, fork, delete (destructive) (l.279-298).
- Branching `ChatMessageBranch.kt` (switch between regenerated alternatives); `ChatMessageContextCheckpoint.kt`; `ChatMessageCopySheet.kt`.
- Stats `ChatMessageNerdLine.kt:65-134`: per-message step count, tok/s speed, context tokens, cached tokens.
- Tool steps `ChatMessageTools.kt`: chain-of-thought style step list (l.74-134), approve/deny buttons with deny-reason dialog (l.172-215, 285-290, 529), ask-user step with inline answer (l.340-478), live tool duration (l.320).
- `ui/components/ai/`: `MessageQueuePanel.kt` (queue messages while generating), `BackgroundTasksSheet.kt`, `ReasoningPicker.kt`, `McpPicker.kt`, `SearchPicker.kt`, `ChatTopBarCapsule.kt`, `CompressContextDialog.kt`, `ProviderQuotaText.kt`.
- Providers: `ai/.../provider/ProviderSetting.kt:52-324` sealed types OpenAI/Google/Claude/ChatGPT(account)/Grok with custom base URL; `Model.kt:8-60` per-model custom headers/bodies, modalities, abilities, provider override, contextLength. `ai/.../util/KeyRoulette.kt` rotates multiple API keys (default random, LRU l.9-56). `ai/.../registry/ModelRegistry.kt` + `ModelDsl.kt` infer abilities/modalities/context from model id tokens/regex. QR export/import of providers: `ui/components/ui/QRCode.kt`, `QRCodeScanner.kt`, used in `ui/pages/setting/SettingProviderPage.kt`.
- Local network providers: FACT `AndroidManifest.xml:18` declares `android.permission.ACCESS_LOCAL_NETWORK`; `SettingPage.kt:164-168` shows a `LocalNetworkPermissionCard` when not granted; `ui/components/ui/permission/PermissionTypes.kt:80`. INFERENCE: Vision's LAN provider path will need the same permission card on new Android versions that gate LAN access.

### (d) Model hub / downloads
None for models (cloud client). `workspace/RootfsInstaller.kt` installs a proot rootfs (not reviewed in depth).

### (e) Cluster / distributed
None. Has a web server for multi-device access (`SettingWebPage.kt`, `web/`, `web-ui/`; settings flag `webServerLocalhostOnly`) and SSH workspace backend (`workspace/ssh/*`). INFERENCE: "use my phone's chats from another device via web UI" pattern, not inference distribution.

---

## 4. Vision comparison (tool-call parsing)

FACT (grep): Vision's only structured action parser is the line protocol in `app/src/main/java/dev/vision/mobile/ProjectAgent.java`:
- `ACTION` regex l.126 (LIST|READ|SEARCH|WRITE|EDIT|INSERT|REPLACE|RENAME|DELETE|MKDIR|NOTE|DONE|FINISH, tolerant of bullets, numbering, bold, backticks, missing "ACTION:").
- `parse()` l.127-130 strips think, trims stray `*`/backticks, removes parenthetical commentary, unquotes args.
- Recovery: re-ask for action line once (l.94), formatErrors counter + corrective tool message (l.95), re-ask for missing body after WRITE (l.120-122), not-found errors that tell the model the exact corrective action (l.143, 161).
- Body extraction: `AgentEngine.java:37` `<vision-file>` and fenced-block patterns.
- Team: `PhasedTeam.java` (planner → designer → per-phase code+review, files on disk, `parsePhases` l.25), `TeamAdvisor.java`.
- FACT: grep for `tool_call`, `<tool_call>`, `tool_call_start`, `"tool_calls"`, pythonic, function_call across `app/src/main/java` → zero hits. Vision has no native/JSON tool-call parser for chat.

Gaps and which external idea fills each (all re-implement, none of these repos supply text-format parsers):
1. LFM2 `<|tool_call_start|>[f(a=1)]<|tool_call_end|>` / pythonic calls / Qwen `<tool_call>{json}</tool_call>`: no repo here parses them. AIPaca delegates to llama-server `--jinja`. INFERENCE: if Vision's `NativeLlama`/`EmbeddedEngine` is a JNI binding without server-side template parsing, Vision must write its own parser; llama.cpp's `common/chat.cpp` (MIT) is the license-safe reference, not these repos. Reuse from AIPaca as design: marker list for capability detection (`ToolSupport.kt` incl. `tool_call_start`).
2. Streaming OpenAI `tool_calls` delta assembly for LAN/remote providers (`ProviderTransport`/`LanProvider`): AIPaca `ToolCallAssembler.kt` pattern (index-keyed builders). Small; re-derive.
3. Argument validation and malformed recovery: error-as-tool-result (AIPaca `AgentToolRegistry.kt:16-35`, rikkahub `AgentLoop.kt:211-216`); repeated identical call guard (AIPaca `AgentReducers.kt:35-60`); context-overflow retry with shrink (AIPaca `AgentLoop.kt:98-106`). Vision has re-ask recovery but (from grep) no repeated-call guard — INFERENCE, verify in ProjectAgent before building.
4. Approval: Vision has `DeviceTools.Approver` and DELETE needs approval; rikkahub's per-args `needsApproval` + deny-with-reason fed back to model is a richer design.
5. Multi-agent: none of the three has real orchestration. Vision's PhasedTeam is already ahead. android-ai-agents specs give names only (router / sequential / parallel+merge).

---

## 5. UI/UX ideas for Vision's redesign (concrete)

1. Chat-first IA (AIPaca `Destinations.kt`): app opens to Chat; drawer holds chat history + 2 primary items (Models, Settings); rare tools (Server, Bench, Workspace, About) are sub-pages, not top-level.
2. Settings grouping (rikkahub `SettingPage.kt:181-415`), as 4 cards with title + one-line description per row:
   - General: color mode, Preferences, Assistants/personas, Extensions.
   - Models & services: Default models, Providers, Search, TTS, Media, MCP, Web server.
   - Data: Backup, Chat storage (with computed size).
   - About: About, Quick start, Docs, Request logs, Share.
   Plus status cards at the very top: "no provider/model configured → Quick start", "local network permission missing", "notification permission missing" (l.156-175).
3. Model picker as bottom sheet: search field, Favorites section, provider/source groups (e.g. "On device", "LAN: <host>", "Cloud") collapsible with remembered state, capability chips (vision, tools, reasoning, context length), auto-scroll to current model (rikkahub `ModelList.kt`).
4. Message actions: 2-3 inline icons (copy, regenerate, more) and a bottom sheet for the rest (select text, edit, share, fork/branch, delete in red). Confirm before regenerate overwrites (rikkahub `ChatMessageActions.kt`).
5. Per-message stats line, tappable for details: tok/s, steps, context used / limit, cached tokens (rikkahub `ChatMessageNerdLine.kt`; AIPaca shows tok/s from server timings).
6. Tool/agent steps rendered as a collapsible step timeline in the message, each step with status, live duration, and inline Approve / Deny(with reason) buttons when pending; ask-user tool answered inline (rikkahub `ChatMessageTools.kt`).
7. Collapsible "Thinking" section, collapsed by default once answer starts (AIPaca README, rikkahub `ChatMessageReasoning.kt`).
8. Stream UI throttle 50 ms (AIPaca `StreamThrottle.kt`) to keep programmatic Views smooth.
9. Message queue while generating + background tasks sheet (rikkahub `MessageQueuePanel.kt`, `BackgroundTasksSheet.kt`), and agent runs continuing with notification after leaving screen (AIPaca `AgentNotifier.kt`).
10. Downloads screen: per-item state chip, speed/ETA, pause/resume/cancel, "paused: waiting for Wi-Fi" reason, SHA "verifying" stage, connections setting (AIPaca `DownloadsMenu.kt`, `DownloadManager.kt`).
11. LAN sharing screen: toggle localhost/LAN, port, generated key, QR to pair another device; provider import via QR scan (AIPaca `ServerUtil.kt`, rikkahub `QRCodeScanner.kt`).
12. Thermal indicator during on-device runs (AIPaca `ThermalWatcher.kt`).
13. Context compression action in chat ("Compress context" dialog, rikkahub `CompressContextDialog.kt`; AIPaca `Compaction.kt`).
