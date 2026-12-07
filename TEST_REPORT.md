# TEST_REPORT.md

## 2026-12-07 PrivateLM over Wi-Fi (0.22.0)
- Core suite: all pass. New `LanProviderTest`: private-range checks (loopback, public, TEST-NET, malformed, host names and IPv6 refused), trust list, endpoint validation in local-only mode (untrusted LAN still refused, trusted LAN accepted only for its exact host:port and paths, online mode still HTTPS-only), chat header label; against a JDK HttpServer fake that answers like PrivateLM 1.0.7-cluster's `openai_server_service_io.dart`: model list, capabilities summary, wrong key, no model loaded, closed port, streamed answer with `[DONE]` and no finish_reason, interrupted stream (error event) reported as unfinished, non-streamed answer with Bearer key, Find models. `ModelHubTest` updated for the third Models page.
- Robolectric suite and release compile: pass.
- Not tested: a real PrivateLM phone (this container has no LAN and no Android device); PrivateLM cluster join (not implemented, protocol 4 vs 7).


## 2026-12-06 Pictures in chat, faster pictures, GitHub repos, skills (0.20.0)
- Core suite (`scripts/test-core.sh`): all pass. New `SkillHubTest`: catalog from SKILL.md folders at one pinned commit (scripts, hidden and oversized files skipped, only GitHub hosts), folded YAML descriptions, matching (PDF and frontend requests pick their skills; ordinary chat downloads nothing), save/load; repo creation requests recognised (questions are not), name from the message, private by default, POST /user/repos body, duplicate-name and permission errors explained. ImageGenTest: memory plan (a picture model that fits is never capped; lean mode when free RAM is short; cap only for video or models larger than RAM). MediaGenTest: LCM refine 8 steps / 0.3. WorkStatusTest: wake lock and battery-exemption permission.
- Robolectric: new `ChatImageUiTest` 2/2 (+ menu turns on image mode; chips and hint; model sheet lists all four picture models and Wan 2.1 video; Refine/Variation/Save under a chat picture; refine names; "create a GitHub repo called notes-app" opens the form with the name filled), SafFilesTest 4/4, WorkspaceUiTest 3/3. Screenshots checked.
- Host (earlier in this session, AVX build): LCM DreamShaper 7 at 4 steps — normal 67 s / 3.5 GB peak, lean 99 s / 2.2 GB, 2 GiB cap 103 s; refine at 8 steps / 0.25–0.3 keeps the composition. The phone slowdown itself (storage re-reads under the cap) could not be reproduced on this host, which has plenty of RAM: **phone timing after the fix is not measured yet.**
- Not tested: GitHub repo creation and skill downloads against the real GitHub (fake API in tests), background work with the screen off on a phone.



## 2026-12-06 Speech and fast pictures (0.19.3)
- Core suite passes, including MediaGenTest: speech text checks, sentence chunking without lost words, WAV joining, pinned and hashed entries, LCM settings, native memory-mapping and attribution.
- Host speech (`tests/HostAudioTest.java`, OuteTTS 0.3 500M Q4_K_M + WavTokenizer F16, 4 threads): 4.4 s of speech in 19 s; a 32-word text gave 7.4–8.3 s of speech in 32–40 s. The words were checked in the model's own output; the audio signal shows speech-like energy and pauses. Not checked by a speech recogniser (its install was blocked here). Before the fixes, one run stopped early (3.7 s) and one added invented words at the end; generation now stops after the last word and retries a part that stops early.
- Host pictures (`tests/HostLcmTest.java`, LCM DreamShaper 7 Q5_1): 2/4/6 steps in 51/65/85 s with good detail (portrait checked by eye). SD 1.5 for comparison: 20 steps in 315 s. LCM-LoRA on 4-bit SD 1.5 was slower (applied at every step), and its merge-once mode hit GGML_ASSERT, so it was not shipped.

## 2026-12-06 Chat folders, local first, Host site (0.19.2)
- Core suite (`scripts/test-core.sh`): all pass, including the new ChatFoldersTest (owner's two questions detected, "bus" hint, general file questions left alone, folders inside folders searched, hidden and key files never shown, local-first web rules, skills filter, hosting requests, local server serves index.html and refuses hidden, key and outside paths, bound to 127.0.0.1) and new ProjectAgentTest cases (checkpoints, PROGRESS.md logging and undo, micro-task naming, prefetch, re-read redirects, lenient code blocks).
- Robolectric: SafFilesTest 4/4, WorkspaceUiTest 3/3 (folder attached to chat, chips).
- Host, real models (`tests/HostChatFolderTest.java`): with the folder read by the app, Qwen2.5-Coder-0.5B and Qwen3.5-2B both answered "When does the first bus on route 7 leave?" correctly (05:40) from a file two folders deep. For "read bus folder files" the 0.5B model repeated the files back and the 2B model listed them. Asked bare, the 0.5B model still claims "Sure, I can read my internal folders", which is why the app now handles that question itself.
- Host, BusFleet Pro mock pack with the owner's prompt (`tests/HostPackAgentTest.java`, Qwen3.5-2B): the best run completed B00-01 (docs/TOOLS.md) and B00-02 (Bus.kt) with PROGRESS.md lines; other runs looped on an INSERT without code. Not reliable enough to claim unattended completion of large packs.

## 2026-12-06 ZIP in chat and placeholder lookups (0.19.1)
- `ZipChatTest` (core suite): ZIP detection, listing + contents, binary entries skipped, on-device budget (small files first, rest listed), traversal refused, no-text and no-room messages, chat instruction, placeholder WEB/FETCH lines ignored, Team lookups must relate to the task: all pass.
- Host: Qwen2.5-Coder-0.5B and Qwen3.5-2B answered correctly about an attached 3-file BusFleet ZIP; asked "Do it support zip", Qwen3.5-2B named + › Attach a file and Projects › Workspace (0.5B: "Yes, it supports ZIP files").

## 2026-12-06 workspace folders and agent (0.19.0)
- `ProjectAgentTest` (core suite, scripted model): every action, path and secret-file refusals, delete approval and refusal, undo, format re-ask, loop detection, model failure → FAILED → resume, pause/checkpoint/restart/resume, cancel, context reset with factual notes, step and write limits, 80-line READ windows, line INSERT/REPLACE, brace and empty-DONE checks: all pass.
- `SafFilesTest` (Robolectric, real DocumentsProvider): list/read/stat, create/edit/rename/move/delete, cannot leave the granted folder (including a forged document id): 4/4.
- `WorkspaceUiTest` (Robolectric, the real app): folder picker result → persisted read/write grant, switching, browsing, create/rename/search/delete, editor Save through SAF, ZIP import, an interrupted agent task offered for Resume after an app restart, removing the folder releases the grant; + menu opens the page: 2/2.
- `HostProjectAgentTest` with Qwen3.5-2B Q4_K_M (4 threads, 8k context) on a sample BusFleet project: 3/3 runs added a correct `totalSeats()` inside the class, 4 steps, 53–70 s. Not yet run on a phone.
- Full core suite (`scripts/test-core.sh`) passes.

## 2026-12-04 downloads (owner report: no progress / not starting)
- Engine, every model: the production ModelDownloads started all 37 downloadable entries (33 text + 7 picture/video files, minus 3 not offered) and received data for each; the 18.6 GB Qwen3-Coder-30B was correctly refused for lack of space on the test machine. Full downloads to INSTALLED with SHA-256: LFM2.5-230M (GGUF, 5 s) and the Wan VAE (safetensors, 3 s).
- UI (Robolectric, `tests/robolectric/DownloadUiTest.java`, real network): before the fix all 32 hub cards and the Images card stayed on "Checking model…" after a rebuild and a started download never showed progress; after the fix 0 cards are stuck in every family filter and for every picture/video model, and a real download showed 0.0 → 33.0 → 91.8 → 153.4 MB on the card.

## 2026-12-04 Agent with local models (`scripts/host-agent-test.sh`)
Task: "Add a function is_even(n) to math_utils.py" on a file that already has add(). Path = the app's embedded agent call. Check: plan, edit parsed, add() kept, is_even() added, Python parses.
- Before the fix: 0 of 10 models passed (plan cut at 1024 tokens: Qwen2.5-0.5B, Qwen3.5-2B, LFM2.5-Thinking, LFM2.5-2.6B; format rejected: LFM2-1.2B, Gemma-3-1B, DeepSeek-R1; Qwen2.5-Coder-1.5B and LFM2.5-1.2B returned only the new function, which would have deleted add(); LFM2.5-8B ran out of tokens while reasoning).
- Release APK 0.17.1 (permanent key, 16 KB aligned): SHA-256 f2d3dfc05a6da43ecd7fbe7458fe2ff741dc0d363dbd811484781c31b3e5c055.
- After: all checks pass for Qwen2.5-Coder 0.5B and 1.5B, LFM2.5-1.2B, LFM2-1.2B, Gemma-3-1B, DeepSeek-R1-1.5B, LFM2.5-1.2B-Thinking, LFM2.5-2.6B, LFM2.5-8B-A1B, Qwen3.5-2B (10/11). Qwen3.5-0.8B loops while writing the file and is refused (nothing applied).

## 2026-12-04 models run (LFM, quantisations, streamed, picture and video)
- Text (`scripts/host-native-test.sh`, b10000, 4 threads): LFM2.5-350M, LFM2-700M, LFM2.5-1.2B-Instruct, LFM2.5-1.2B-Thinking, LFM2.5-2.6B, Qwen2.5-Coder-1.5B Q8_0, LFM2.5-8B-A1B — all downloaded by the production downloader (size + SHA-256), loaded, generated, streamed and cancelled. Table in MODEL_COMPATIBILITY.md.
- Streamed (`scripts/host-stream-test.sh`, 1.5 GiB cgroup): LFM2.5-8B-A1B (4.8 GiB) generated 48 tokens at 1.90 tok/s in streamed mode; the old load mode was OOM-killed. The three streamed catalogue models were not run.
- Pictures/video (`scripts/host-image-models-test.sh`, sd.cpp `5fdf590`, 4 threads, x86_64): SDXS 6.3 s, SD-Turbo 39.6 s (2 steps), SD 1.5 315 s (20 steps), Wan 2.1 9 frames 256×256 8 steps 183 s (peak RSS 6.8 GiB; 4.1 GiB with the 3 GiB cap, same output). Pinned SHA-256 verified for all 7 files incl. the safetensors VAE; same seed reproduces the same picture; video frames change (7.7/255 mean). Outputs checked by eye.
- `bash scripts/test-core.sh`: all suites pass (ImageGenTest and ModelHubTest extended). Robolectric screenshots of the Images page (Wan selected) and Models › Image & video.
- Release APK: Vision-0.17.0-release.apk, 53.4 MB, signed with the permanent release key (certificate SHA-256 7f0d9385…761e18e8), 16 KB aligned, SHA-256 1347f7cc1f66a15221abf93ca1fd5ae9afdaa4d1701d53c6e3e1a4c61904128c. Debug APK with both native engines builds; the new JNI symbols are present in arm64 libvision_sd.so.
- Not run: anything on a phone.

## 2026-12-04 release APK (Aurora redesign)
`gradle :app:assembleRelease` with native engines (lint steps skipped: Maven Central returned HTTP 429 for lint's own dependencies), zipaligned (16 KB) and signed with a test key kept outside the repository. Result: Vision-0.16.0-release.apk, 53.4 MB, arm64-v8a (libvision_llama.so 3.5 MB, libvision_sd.so 49.4 MB), targetSdk 35, not debuggable, SHA-256 421eab0c315b9277ef0365939a62abe73e89b401c8e03f3ac3279ea177cd096e. Not yet installed on a phone.

## 2026-12-04 run (Stage T complete on the host: T01–T11)
`bash scripts/test-core.sh`: 48 suites pass, incl. ApkTestingTest 51, ApkInspectorTest 24, ArtifactDownloadTest 11, TestingWiringTest 12. Robolectric ScreenshotTest: all tests pass (every page incl. Testing, a result with issues). `gradle -PwithoutNative :app:assembleDebug`: debug APK builds (Shizuku 13.1.5). Not run: anything on a real phone, real Shizuku, real CI artifact download — see DEVICE_TEST_PLAN.md › Stage T.

## 2026-12-04 run (Stage T: T01–T09)
All host suites pass (`bash scripts/test-core.sh`), including ApkTestingTest 51 (simulated device: policy, UI analysis, diagnostics, explorer, report, emergency stop) and ApkInspectorTest 24. Debug APK assembles with Shizuku 13.1.5. Robolectric screenshots of Projects › Testing (status, target, result with issues). Not run: any real-device test (Shizuku, accessibility, installs) — see DEVICE_TEST_PLAN.md.

## 2026-12-03 run (05.05 b10000, 05.14–05.19, reasoning blocks)
29/29 JVM suites pass (MemoryEstimateTest 45, StreamingTest 38, TruncationTest 28, ModelCompatTest 34). Native ARM64
debug APK assembled against llama.cpp b10000 (`libvision_llama.so` 11.0 MB). Host native run on b10000: 7 catalogue
models ≤ 2B (incl. Qwen3.5 0.8B/2B) load, stream, cancel and answer; shapes match files (MODEL_COMPATIBILITY.md).
Not run: on-device (B2); Qwen2.5-Coder 3B/7B inference (size).

## 2026-12-03 run (05.20 + host inference)
26/26 JVM suites pass (new TruncationTest 19 checks). Native ARM64 debug APK assembled (8.2 MB, includes
lib/arm64-v8a/libvision_llama.so 7.98 MB). Host native run (`scripts/host-native-test.sh`): Qwen2.5-Coder 0.5B/1.5B,
Gemma-3-1B, LFM2-1.2B complete and correct; DeepSeek-R1-Distill-1.5B truncated at 256 tokens and reported as such.
Not run: on-device inference (B2).

## 2026-12-03 run (Phase 02)
22/22 suites pass. New TransferIntegrationTest 35 checks (real ModelDownloads/ModelImport → persisted records:
migration, resume to INSTALLED with verified bytes, hash mismatch FAILED and visible after restart, cancel reset,
process-death recovery, corrupt store, bounded history, import INSTALLED/FAILED/READY, download refused during import).
TransferSupportTest 25 and TransferAdvancedTest 21 after removing obsolete helpers. Android compile OK.

## 2026-12-03 run (Phase 01)
Command: `bash scripts/test-core.sh` (host OpenJDK 21, `--release 17`). Result: 21/21 suites pass.
New: ModelImportTest 73 checks — failed/truncated/invalid/cancelled replacement preserves original; source retained;
stream closure on early failures; small unknown-size import with 200 MB free; mid-copy storage exhaustion;
progress denominator/indeterminate/throttling; cross-instance locking; recovery of .previous/orphan staging/legacy
part files while keeping download partials; pending custom commit/withdraw; weights vs registration removal;
local-only download refusal; custom input validation; shared validator on JSON and legacy paths.
Phase 02 additions: TransferAdvancedTest 29 checks (checksum required, unverified import FAILED/not registered), UploadExportSupportTest 17 checks (source retained, spec-based transition QA).
ParseJava: 30 sources. Android: `gradle -PwithoutNative :app:assembleDebug` compiled locally (no device run).

## Latest JVM run
Command:
`export JAVA_HOME=/tmp/jdk/jdk-17.0.13+11 && export PATH=$JAVA_HOME/bin:$PATH && bash scripts/test-core.sh`

Result: all 15 suites pass:
- import allowlist/path rejection
- save/read/listing/traversal
- 13 agent checks
- 39 batch checks
- OfflineCoreTest 33
- EmbeddedCoreTest 31
- ProjectToolsTest 60
- AndroidBuildKitTest 62
- GithubHistoryTest 66
- StudioUiTest 92
- MonetizationTest 34
- ReleaseAuditTest 23
- PremiumCoreTest 40
- ModelDownloadsTest 46
- ModelCatalogTest 22

Java syntax:
`javac --release 17 scripts/ParseJava.java -d /tmp/parseout && java -cp /tmp/parseout ParseJava app/src`
Result: 26 Android source files parsed.

## Not run
- Android unit/instrumentation tests (no SDK).
- Device tests (no device/emulator).
- Native build (no NDK/Gradle).
- Real network/model tests.

## Chat quality with on-device models (0.17.3)
`scripts/host-chat-test.sh <models> 4 new|old <ids>` — same models, same questions, "old" replays the 0.17.2 chat path.

| Model | Old (0.17.2) | New (0.17.3) |
|---|---|---|
| LFM2.5-350M | 4/5, follow-up no, greeting no | 5/5, follow-up no, greeting yes |
| Qwen2.5-Coder-0.5B | 4/5, yes, yes | 4/5, yes, yes |
| Qwen3.5-0.8B | 0/5 (reasoning tags in every reply), yes, no | 5/5, yes, yes |
| LFM2.5-1.2B | 5/5, yes, no | 5/5, yes, yes |
| **Total** | **17/28** | **26/28** |

Also new path at 512 output tokens: Gemma-3-1B 5/5 basic checks; LFM2-700M 5/5; DeepSeek-R1-1.5B 4/5 (reasoning used the whole 512-token limit once; app default is 1024). Remaining misses are model knowledge limits of sub-1B models.
Android build check: the app's own vision_llama.cpp compiled for arm64-v8a (NDK 27, armv8-a) and run under qemu-aarch64 answered correctly with Gemma-3-1B, Qwen3.5-0.8B, LFM2.5-1.2B and Qwen2.5-Coder-0.5B (DeepSeek-R1 Q4_0 timed out under emulation). Not yet checked on a physical phone.

## Internet chat with on-device models (0.17.4)
`scripts/host-web-chat-test.sh <models> 2 new|old <ids>` — fake web: one search result and one page per question, with facts the models cannot know (2026 cup winner, a phone price, a building height), padded with menus and cookie notices. "old" replays 0.17.3 (model asked to reply with WEB: lines first).

| Model | Old (0.17.3) | New (0.17.4) |
|---|---|---|
| Qwen3.5-0.8B | 2/3 (printed raw WEB:/FETCH: lines once) | 3/3 |
| LFM2.5-1.2B | 3/3 | 3/3 |
| Gemma-3-1B | 1/3 (invented "$799.99" and "178 metres" after a WEB: line) | 3/3 |
| Qwen2.5-Coder-0.5B | 3/3 | 3/3 |
| **Total** | **9/12**, 138 s | **12/12**, 65 s |

Live web search could not be exercised from the test machine (DuckDuckGo showed its human check and Wikipedia rate-limited the shared address); the fallback from DuckDuckGo to Wikipedia's search API, passage selection and failure reporting are covered with a fake network in `WebChatLocalTest`.

## Picture quality settings (0.17.4)
`tests/HostImageQualityTest.java`, prompt "a man riding a bicycle on a city street", seed 42, SD-Turbo 512×512, host CPU, judged by eye:
- 1 and 2 steps: almost the same picture; usable.
- 4 steps: cleaner structure (bike frame, rider).
- Detail words alone (2 steps): the rear wheel turned into a ghost — so "As typed" stays the default style.
- **Refine** (image-to-image from that broken 2-step picture, strength 0.5, 4 steps): wheel and rider repaired, realistic lighting — the clearest improvement.
Phone timing not measured.


## Long context and 8-bit memory (0.17.5)
`tests/HostLongContextTest.java`: one secret number placed in the middle of a long filler text, asked at the end, through `EmbeddedEngine.chat` with the context set to 65,536 (host CPU, 4 threads, while another test shared the CPU).

| Model | Text | Conversation memory (KV) | Peak RAM | Time | Found the number |
|---|---|---|---|---|---|
| LFM2.5-350M | ~6k tokens | 60 MB, 16-bit | 0.52 GB | 114 s | yes |
| LFM2.5-350M | ~20k tokens | 102 MB, 8-bit + flash attention | 0.57 GB | 615 s | yes |
| Qwen3.5-0.8B | ~20k tokens | 100 MB, 8-bit + flash attention | 1.04 GB | 856 s | yes |
| Gemma-3-1B | 160k characters (estimated 40k tokens; it fits the model's 32k limit) | 32,000 cells (model limit 32k used), 432 MB, 8-bit | 1.47 GB | 1607 s | yes ("The secret code for the vault is 4817.") |

8-bit memory and flash attention switched on above 8,192 tokens as designed, and Gemma's request for 64k was held to the context it was trained for. Long inputs are slow on a CPU: expect minutes for 20k+ tokens on a phone. Phone check pending.

### SD 1.5 (same prompt and seed, host CPU, 512×512)
- 20 steps: 8.3 min; with the Avoid list: 11.3 min — the rider became the clear subject instead of a small figure in the distance.
- 30 steps: 16 min, slightly crisper than 20.
- **Refine** (strength 0.45, 30 steps over the 20-step picture): 14.8 min; same layout, the bicycle wheels and frame come out sharper. Works as intended; slow on CPU, so SD-Turbo stays the better choice on a phone.

## Longer replies (0.17.6)
Host, LFM2.5-350M, 4 threads, a "very long story" request: 16,384 context / 8,192 output → 1,851 words in one reply, finished on its own, 29 s. 1,024 context / 1,000 output with a 1,437-character prompt → before: "exceeds the context" error; now 453 words, marked incomplete at 585 tokens.

## Picture low-memory mode (0.17.7)
Host, SD-Turbo Q8_0, 512×512, 2 steps, 4 threads, same seed: normal 41 s, peak RSS 3.83 GB; low-memory mode (enable_mmap, diffusion flash attention, max_ram 2 GiB, VAE tiling) 69 s, peak RSS 2.50 GB including memory-mapped model pages. Pictures compared side by side: same composition, no tile seams. Phone not tested.

## Chat summaries (0.18.2)
`tests/HostSummaryTest.java`: the first message says "My dog is called Biscuit and I live in Pune"; 9 later Kotlin questions with real-length answers push it out of a 4096-token chat's history window (3 turns summarised, 7 kept). Asked "What is my dog's name, and which city do I live in?":

| Model | Without summary | With summary | Summary time |
|---|---|---|---|
| LFM2.5-350M | "Max, New York" | Biscuit, Pune | 1.4 s |
| Qwen3.5-0.8B | "I am an AI…" | Biscuit, Pune | 8.0 s |
| Gemma-3-1B | refused | Biscuit, Pune | 7.6 s |
| LFM2.5-1.2B | "no access" | Biscuit, Pune | 5.8 s |
| Qwen2.5-Coder-0.5B | off-topic | Biscuit, Pune | 4.8 s |

Findings along the way: model notes alone lost the fact on LFM2.5-350M and Gemma invented facts ("Alex", "a cat named Pixel"), so the user's own words are kept as well; a neutral "summary" heading made Gemma and LFM2.5-1.2B refuse as if it were private data, so the notes are introduced as "the user told you these things". Greedy decoding made Qwen3.5 loop for 2048 tokens; summaries use chat sampling.

## App builder with a real 2B model (0.21.0)
`tests/HostAppBuilderTest.java`, Qwen3.5-2B-Instruct Q4_K_M, 4 threads, request "Create an advanced expense tracker app", Web platform. Planner: 9 to 12 features in 13 to 18 s. Old folder-agent loop (READ/INSERT/DONE): 0 items finished in 317 s; the model answered `ACTION: WRITE index.html` with no content (5 tokens), looped on READ and INSERT, used line numbers past the end of the file. New `AppWriter`, output limit 900 tokens: 1 of 4 item attempts passed (the others were cut off or unbalanced), 218 to 265 s per attempt. Output limit 2,500 tokens: 3 of 3 items passed in 98, 192 and 218 s; `node --check` ok for every file; a stub-DOM run loaded all modules and started every feature with no "failed:" section. This shows the files are syntactically valid and start; it does not show every feature works as titled. LFM2.5-2.6B-Q4_K_M with the folder agent: 0 valid actions in 3 steps (it writes `<think>` and `[READ(file='index.html'), ...]`); the new writer was not run with it. Phone timings not measured.
