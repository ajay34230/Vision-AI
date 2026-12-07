# D: stable-diffusion.cpp + LFM2.5 tool-calling research (Teams 2/3)

Read-only. Nothing in /home/user/vision-ai was modified. F = fact read from source, I = inference.

## Part 1: stable-diffusion.cpp

### How Vision builds image generation (F)
- `settings.gradle`: `include ':imagegen'` unless `-PwithoutNative`.
- `imagegen/build.gradle`: separate Android library, CMake target `vision_sd`, `-DANDROID_PLATFORM=android-28` (sd.cpp uses posix_spawn), arm64-v8a only. Comment: separate module because sd.cpp needs its own ggml, which cannot share a CMake project with llama.cpp's ggml.
- JNI bridge: `imagegen/src/main/cpp/vision_sd.cpp` (152 lines). Java side: `app/src/main/java/dev/vision/mobile/NativeImage.java:13-20` (natives `nLoadParts, nSupportsVideo, nGenerateVideo, nGenerate, nProgress, nCancel, nUnload, nError`), `ImageGen.java` (model catalogue and requests).
- Source vendored at `third_party/stable-diffusion.cpp`, pinned by `scripts/fetch-sd.sh:5-6`:
  - `SD_COMMIT=5fdf590e4aa44598bdaeec3fbfa956aaed98b609` (2026-12-04, "perf: prefetch file-backed weights during segmented execution (#2505)"). Checkout HEAD matches.
  - `GGML_COMMIT=a30080c041b263044264b4dac3d043b3cdf6653b` (2026-12-01, "perf(cuda): batch contiguous concat slices in a single launch"). `ggml/CMakeLists.txt:6-8` declares GGML_VERSION 1.0.0 (version constant, not informative).
  - Script verifies both hashes and copies LICENSE files into `app/src/main/assets/licenses/`.

### Upstream clone (F)
- `/home/user/oss/stable-diffusion.cpp`, license MIT (Copyright (c) 2023 leejet).
- Latest commit: `da1c031c0b1b0d3c4ee1a8fdfaa124be8eb8c723` (2026-12-07, "perf: reduce MiniMax H3 VRAM usage with adaptive token tiling (#2541)").
- ggml submodule: `5db9ef67837ac4595b7d1470ef8070bf6c69b0f3`.
- Vision pin is 16 commits behind. Between them: `2759cb0 refactor(api): unify generation and DGL progress callbacks (#2531)`, `825c96f fix(api): let embedders control log threads and upscaler progress (#2539)`, `b853093 feat: support --max-ram in CLI and server generation`, `c2e72d1 fix: allow allocations after advisory memory prechecks`, `15f75a5 fix(sycl)...`.
- **Breaking API changes upstream (F)**: `sd_set_progress_callback` is gone from upstream `include/stable-diffusion.h`; replaced by `sd_ctx_set_progress_callback(ctx, sd_generation_progress_cb_t, data, const sd_progress_options_t*)` (upstream header ~L347). `sd_set_log_callback` gained a third param `bool use_output_thread` (upstream L291). Updating would break `vision_sd.cpp:28` and need JNI changes.

### (a) Progress callback and cancel
Vendored header `third_party/stable-diffusion.cpp/include/stable-diffusion.h`:
- L283-284: `typedef void (*sd_progress_cb_t)(int step, int steps, float time, void* data); SD_API void sd_set_progress_callback(sd_progress_cb_t cb, void* data);` (global, legacy).
- L286-300: richer `sd_generation_progress_t {stage, detail, unit, sample_pass, completed, total}` via `sd_set_generation_progress_callback(sd_ctx_t*, cb, data)` (context-local; register only while idle).
- L229-238: `enum sd_cancel_mode_t {SD_CANCEL_ALL, SD_CANCEL_NEW_LATENTS, SD_CANCEL_RESET}`; `sd_cancel_generation(sd_ctx_t*, mode)`.
- L280-281: `sd_set_log_callback(sd_log_cb_t, void*)`.
- L314: `sd_set_preview_callback(...)` (per-step preview images).

Vision use (F, `imagegen/src/main/cpp/vision_sd.cpp`):
- L16 `on_progress(step, steps, float, void*)` stores atomics; L28 `sd_set_progress_callback(on_progress, nullptr)` at load; L150 `nProgress` returns permille.
- L151 `nCancel` -> `sd_cancel_generation(c, SD_CANCEL_ALL)` (reads `ctx` without the lock, by design so cancel can run during generate).
- NOT used: `sd_set_generation_progress_callback` (would give stage names such as loading vs sampling vs VAE decode), `sd_set_preview_callback`, `sd_set_log_callback`.
- Gap: progress only covers sampling steps. With SDXS (`steps=1`) the bar goes 0 -> 100% in one jump; text-encode, weight load and VAE decode time are invisible (I, from the legacy callback signature).
- No `SD_CANCEL_RESET` call before a new generate (I: check whether a cancel that lands after a generation finished leaves a pending request that aborts the next run; the enum comment at L234 "Clear a pending cancellation request" suggests it can).

### (b) SDXS at cfg_scale 1.0: is the negative branch computed? NO (F)
Vision: `ImageGen.java:68` `M_SDXS` = 512 px, steps 1, cfg `1f`, `euler_a`. `ImageGen.java:55` already drops the negative prompt when `cfg<=1` (`cfg>1f?negative:""`), and `:114` `sdxs()` passes `""`. `vision_sd.cpp:99` only sets `negative_prompt` when non-empty.

sd.cpp skips the negative in two places:
1. Negative prompt is not even encoded. `src/api/generation_program.cpp:314-316`:
   ```
   request.flags["encode_negative"] = image.sample_params.guidance.txt_cfg != 1.f || use_apg || request.flags.value("image_guidance", false) ||
                                      method == EULER_CFG_PP_SAMPLE_METHOD || method == EULER_A_CFG_PP_SAMPLE_METHOD ||
                                      std::any_of(guidance_schedule.begin(), guidance_schedule.end(), [](float scale) { return scale != 1.f; });
   ```
   `src/api/templates/image.dgl:47-51`: `{% if flags.encode_negative %} negative_text = encode_prompt(... negative_prompt ...) {% else %} negative_text = positive_text {% endif %}`. So at cfg 1 the negative text is replaced by the positive conditioning.
2. Unconditional UNet pass is skipped. `src/dgl/ops/predictor.cpp`:
   - L89-91 (active-branch collection): `if (scale != 1.f || guidance->image_only) self(self, *guidance->negative);` — negative predictor is not scheduled at scale 1.
   - L574-587 `cfg()`: `if (scale != 1.f || branches.negative.get() == unconditional_) batch_cfg(branches);` ... `if (scale == 1.f) return {{}, pos};` — returns the positive denoised result directly.
   - L590-594 `apg()`: same early return `if (scale == 1.f && !branches.image_only) return {{}, denoised(positive)};`.
   Same lines exist in upstream HEAD (`generation_program.cpp:314`, `predictor.cpp:90`, `:579`).

Conclusion (F): with SDXS at cfg 1.0 a negative prompt has zero effect (not encoded, no uncond pass). Only exceptions in code: `*_cfg_pp` sample methods, APG, image guidance, or a guidance schedule with a value != 1 (none used by Vision for SDXS). The UI should not offer a negative prompt for SDXS/cfg 1 (I). Raising cfg above 1 on SDXS doubles compute and the model is distilled for cfg 1 (I, not tested).

### (c) Memory-usage reporting hooks
- Vendored header L571-575: `bool sd_device_memory(const char* device, size_t* free_bytes, size_t* total_bytes)` with devices from `sd_list_devices` (L565-569). Backend figures, may be estimates; for CPU this is system memory at best (I).
- Memory sizes are only reported through logs: e.g. `src/core/execution_engine.cpp:792` "compute buffer size: %.2f MB ... (peak across N segments)" (VERBOSE), `src/model_loader.cpp:1111` "memory-mapped %zu tensors ... (%.2f MB)" (INFO), `src/model_manager.cpp:756/1182/1612` params buffer prepare/stage/release MB (VERBOSE).
- **Vision gets none of these**: vendored `src/core/util.cpp:700-705` — `static sd_log_cb_t sd_log_cb = nullptr;` and `sd_log_dispatch` returns immediately when it is null. Vision never calls `sd_set_log_callback` (grep of imagegen/ and app/src/main/cpp: no hits). So every sd.cpp error detail/warning/memory line is dropped; only `sd_get_last_error()` reaches the user (`vision_sd.cpp:19`).
- No peak-RSS API. Java side can read `/proc/self/status` VmRSS/VmHWM around generate (I).

### Is an sd.cpp update needed for diagnostics? No (recommendation)
Everything needed exists in the pinned revision. Minimal changes to `vision_sd.cpp` only:
1. `sd_set_log_callback(cb, nullptr)` forwarding to `__android_log_print` (WARN/ERROR always, INFO/VERBOSE behind a debug flag). Biggest win: memory lines and real failure reasons.
2. Optionally `sd_set_generation_progress_callback(ctx, ...)` after `sd_ctx_create` to expose stage name (load / encode / sample / decode).
3. Call `sd_cancel_generation(ctx, SD_CANCEL_RESET)` at the start of `nGenerate`/`nGenerateVideo` (I: verify pending-cancel semantics first).
Do NOT bump to upstream HEAD for this: it renames the progress API and changes `sd_set_log_callback`'s signature (above), forcing JNI changes for no diagnostic gain.

## Part 2: LFM2.5-2.6B tool calling

Saved: `/tmp/claude-0/-home-user-Asingh/a29eb4c8-69f6-58de-9c80-ceb5c6523e6c/scratchpad/research/lfm25_chat_template.jinja` (5443 bytes, fetched from `/raw/main/chat_template.jinja`, HTTP 200) and `lfm25_tokenizer_config.json` alongside.
Verified (F): the chat template embedded in Vision's pinned GGUF (`LFM2.5-2.6B-GGUF` rev `e7caca5d...`, Q4_K_M, first 12 MB range-fetched) is byte-identical to this file.

### Tool declaration (F, template L62-76)
No `<|tool_list_start|>`/`<|tool_list_end|>` in LFM2.5's template (unlike LFM2). Literal:
```
<|startoftext|><|im_start|>system
{system prompt}\nList of tools: [{tool1 json}, {tool2 json}]<|im_end|>
```
i.e. `"List of tools: ["` + tools joined by `", "` + `"]"`, appended to the system prompt after a newline. Tools that are strings are inserted verbatim; others `tojson`. Model card example: `List of tools: [{"name": "get_candidate_status", "description": "...", "parameters": {"type": "object", "properties": {...}, "required": [...]}}]`.

### Tool-call output format (F, template L36-53, model card)
Pythonic list between tokens:
```
<|tool_call_start|>[name(arg1='v', arg2=3), other(x=[1,2])]<|tool_call_end|>optional text<|im_end|>
```
- Template (`format_arg_value` L4-12) renders strings in SINGLE quotes with `\\ \' \n \r` escaped; dicts/lists as JSON; numbers/bools via `| string` (I: bools likely render as Python `True`/`False` under Python Jinja; not verified).
- Model card example output uses DOUBLE quotes: `<|tool_call_start|>[get_candidate_status(candidate_id="12345")]<|tool_call_end|>Checking the current status...`. Parser must accept both quote styles.
- Card: "You can override this behavior by asking the model to output JSON function calls in the system prompt."
- Multiple calls: comma-separated inside one `[...]`.

### Tool results (F, template L116-121, card)
Role `tool`, plain content, no `<|tool_response_start|>` token:
```
<|im_start|>tool
[{"candidate_id": "12345", "status": "Interview Scheduled", ...}]<|im_end|>
```

### Special tokens (F, tokenizer.json added_tokens)
| id | token | special |
|---|---|---|
| 124893 | `<|pad|>` | true |
| 124894 | `<|startoftext|>` (bos) | true |
| 124895 | `<|endoftext|>` | true |
| 124899/124900 | `<|im_start|>` / `<|im_end|>` (eos) | true |
| 124901/124902 | `<think>` / `</think>` | false |
| 124903/124904 | `<|tool_list_start|>` / `<|tool_list_end|>` | true (exist in vocab, unused by the 2.5 template) |
| 124905/124906 | `<|tool_call_start|>` / `<|tool_call_end|>` | false |
| 125013/125014 | `<|text_start|>` / `<|text_end|>` | true |
(`tokenizer_config.json`: bos `<|startoftext|>`, eos `<|im_end|>`, pad `<|pad|>`, no chat_template key.)

### Thinking (F)
- Template L124: generation prompt is `<|im_start|>assistant\n<think>` — the model is "a pure reasoning model that always thinks before it answers" (card).
- History: `<think>...</think>` kept only for assistant turns after the last user message unless `preserve_thinking` (L87-101).

### How Vision actually prompts LFM2.5 (F + I)
- `app/src/main/cpp/vision_llama.cpp:37-39`: uses `llama_model_chat_template` + legacy `llama_chat_apply_template` (no Jinja). Roles limited to system/user/assistant (L38) — no `tool` role.
- `third_party/llama.cpp/src/llama-chat.cpp:99-104`: any template containing `<|im_start|>` (no `<|im_sep|>`/`<end_of_utterance>`) maps to `LLM_CHAT_TEMPLATE_CHATML`; L250-256 renders plain ChatML and `<|im_start|>assistant\n` WITHOUT `<think>` (I: LFM2.5 is therefore driven via plain ChatML; tools never declared via `List of tools:`).
- `vision_llama.cpp:51`: `llama_token_to_piece(..., special=false)`. I: `<|tool_call_start|>`/`<think>` are non-special added tokens (USER_DEFINED in GGUF), which llama.cpp renders even with special=false, so they may appear in the reply text; verify on device.
- Observed `[READ(file=...)]` = the model's trained Pythonic tool-call habit (possibly wrapped in `<|tool_call_start|>`/`<|tool_call_end|>`), not ACTION lines.

### ProjectAgent parse functions (F, `app/src/main/java/dev/vision/mobile/ProjectAgent.java`)
- L201-216 `SYSTEM`/`CONTINUOUS`: prompt demands "The first line of every reply starts with ACTION:" with one example per verb (LIST, READ, SEARCH, INSERT, REPLACE, WRITE, RENAME, DELETE, MKDIR, NOTE, DONE; FINISH in continuous mode). `prompt()` ends "Step N. Reply with one ACTION line." (L226).
- L125 `Action{kind,arg,body}`.
- L126 `ACTION` regex: `(?im)^[ \t>*`#-]*(?:\d+[.)]\s*)?(?:\*\*)?(?:ACTION\s*:?\s*)?(?:\*\*)?\s*(LIST|READ|SEARCH|WRITE|EDIT|INSERT|REPLACE|RENAME|DELETE|MKDIR|NOTE|DONE|FINISH)\b[ \t:]*(.*)$`. "ACTION:" is optional, but a leading `[` or `<|tool_call_start|>` is not in the allowed prefix class, so `[READ(file=...)]` fails (F by regex reading).
- L127-133 `parse(reply)`: `ModelRouter.stripThink` (ModelRouter.java:79: strips only a leading `<think>...</think>`; an unclosed `<think>` returns "") -> first regex match -> kind/arg cleanup -> body = text after the line.
- Call sites: L93 main loop, L94 re-ask ("Now reply with only the ACTION line..."), L123 `withBody` (asks for content after a bare WRITE/INSERT/REPLACE/EDIT). L95-96: after `MAX_FORMAT_ERRORS` misses the agent pauses ("did not follow the action format").
- Execution: L135+ `execute(Action)` switch on kind; READ arg parsed by `splitRange` (L192) as `path [from-to]`; INSERT/REPLACE parse `path N[-M]` (L158); EDIT uses `CodeEdits.parse` SEARCH/REPLACE blocks (L155).

### Where an LFM parser should hook in
Single choke point: `ProjectAgent.parse` at **ProjectAgent.java:127**, right after `stripThink`, before `ACTION.matcher(r)`. All three call sites (L93, L94, L123) go through it. Suggested shape (not implemented):
- Regex `(?s)(?:<\|tool_call_start\|>)?\s*\[\s*([A-Za-z_]+)\((.*?)\)\s*(?:,.*?)?\]\s*(?:<\|tool_call_end\|>)?` on the reply; take the first call.
- Upper-case name; accept only the existing verbs. Map kwargs to `arg`: READ `file`/`path` (+ `start`/`end` or `lines` -> "path a-b"), LIST `path`/`folder`, SEARCH `query`/`text`, WRITE `file` + `content` -> body wrapped in ``` block, INSERT/REPLACE `file` + `line`/`start`/`end` + `content`, RENAME `from`/`to` -> "a -> b", DONE/FINISH/NOTE `summary`/`text`/`message`. Unknown kwargs: fall back to the first positional/value.
- Unescape both `'...'` and `"..."` strings (`\\`, `\'`, `\"`, `\n`, `\r`); values may also be JSON lists/dicts.
- Return `new Action(kind,arg,body)` and let the existing ACTION regex remain the primary path; only use the LFM branch when the ACTION regex finds nothing (keeps other models unchanged).
- Optional, larger: declare the verbs as tools with `List of tools: [...]` in `SYSTEM` for LFM models only (gated by model id in `ModelCatalog`), and pass results back as `tool` role — needs `vision_llama.cpp:38` to accept role `tool` (legacy ChatML renders any role string verbatim, so `<|im_start|>tool\n...` would match the LFM2.5 format; I).
- Also consider `ModelRouter.stripThink` (ModelRouter.java:79): LFM2.5 always thinks; if the reply is truncated inside `<think>` the whole reply becomes "" and parse fails (I).
