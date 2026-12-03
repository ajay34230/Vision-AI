# MODEL_COMPATIBILITY.md

## Upstream audit (2026-12-03, `scripts/audit-catalog.py` → `docs/engineering/MODEL_UPSTREAM_AUDIT.json`)
Source: public Hugging Face API, independent of the app. Enforced by `CatalogPinTest` (download pinned to the audited
commit, exact size, LFS SHA-256, architecture).

| Model | Arch | Pinned revision | Exact bytes | SHA-256 | Licence | Loads on bundled llama.cpp b6500 |
|---|---|---|---|---|---|---|
| Qwen2.5-Coder-0.5B-Instruct-GGUF | qwen2 | `ebb2015119` | 491,400,064 | match | Apache-2.0 | expected (arch present; device-unverified) |
| Qwen2.5-Coder-1.5B-Instruct-GGUF | qwen2 | `f86cb2c1fa` | 1,117,320,768 | match | Apache-2.0 | expected (arch present; device-unverified) |
| Qwen2.5-Coder-3B-Instruct-GGUF | qwen2 | `f74adce6aa` | 2,104,932,800 | match | see card | expected (arch present; device-unverified) |
| Qwen2.5-Coder-7B-Instruct-GGUF | qwen2 | `13fb94bfda` | 4,683,073,536 | match | Apache-2.0 | expected (arch present; device-unverified) |
| Qwen3.5-0.8B-Instruct-GGUF | qwen35 | `6ab461498e` | 532,517,120 | match | Apache-2.0 | NO — arch missing; download disabled |
| Qwen3.5-2B-Instruct-GGUF | qwen35 | `f6d5376be1` | 1,280,835,840 | match | Apache-2.0 | NO — arch missing; download disabled |
| LFM2-1.2B-Instruct-GGUF | lfm2 | `5399e76c64` | 730,893,248 | match | see card | expected (arch present; device-unverified) |
| Gemma-3-1B-IT-GGUF | gemma3 | `f9c28bcd85` | 806,058,240 | match | Gemma | expected (arch present; device-unverified) |
| DeepSeek-R1-Distill-Qwen-1.5B-GGUF | qwen2 | `13473bfed1` | 1,066,227,008 | match | MIT (base model) | expected (arch present; device-unverified) |

Corrections made by the audit: Gemma-3-1B size (845,150,208 → 806,058,240), DeepSeek size (1,147,818,496 →
1,066,227,008), Qwen2.5-Coder sizes made exact, DeepSeek licence Apache-2.0 → MIT (deepseek-ai card), all downloads
pinned from `/resolve/main/` to commit SHAs.

## Runtime compatibility
- Bundled runtime: llama.cpp **b10000** (47a39665, 2026-07-14), upgraded from b6500 in 05.05. Supported generative
  architectures: `ModelCompat.SUPPORTED` (111 of the 135 LLM_ARCH_NAMES at that tag; excluded: encoder-only and
  encoder-decoder, embedding, diffusion, speculative-draft heads, OCR and unverified names).
- Why b10000: Qwen3.5 (`qwen35`) first appears at b8126 (2026-02-22); b10000 has carried it for ~5 months and keeps
  the C API this bridge uses (`use_mmap`, `llama_decode`/`llama_batch_get_one`). Newer tags (≥ b11000) remove
  `llama_model_params.use_mmap` and deprecate the decode API, so they need a bridge rewrite (tracked, not needed now).
- Every load goes through `EmbeddedEngine.load` → `ModelCompat.requireSupported` (reads `general.architecture` from the
  GGUF header); unsupported or unknown architectures are refused before the native backend is touched.
- Qwen3.5 now loads (05.05). Its hybrid layout (every 4th layer full attention) is reflected in the KV estimate.

## Verification status
- Metadata/hash/size/revision: verified against upstream (JVM).
- Native load/generation on device: BLOCKED (B2/B4).
- Native load/generation on an x86_64 Linux host (`scripts/host-native-test.sh`, production JNI bridge + pinned
  llama.cpp b6500, CPU, 2 threads, context 2048, output limit 256; models downloaded by the production `ModelDownloads`
  from pinned revisions with exact size + SHA-256). Prompt: "Write a Python function that returns the sum of a list of
  integers. Reply with code only." Host CPU speed is NOT a phone benchmark (05.21 on device remains blocked).

| Model | Arch | Load ms | Output tokens | Complete | tok/s (incl. prefill) | Result |
|---|---|---|---|---|---|---|
| Qwen2.5-Coder-0.5B-Instruct | qwen2 | 260 | 10 | yes | 21.2 | correct `sum(numbers)` |
| Qwen2.5-Coder-1.5B-Instruct | qwen2 | 637 | 14 | yes | 14.1 | correct, fenced code |
| Gemma-3-1B-IT | gemma3 | 399 | 81 | yes | 17.8 | correct loop version + docstring |
| LFM2-1.2B-Instruct | lfm2 | 446 | 75 | yes | 26.4 | correct + extra prose |
| DeepSeek-R1-Distill-Qwen-1.5B | qwen2 | 742 | 256 | **no** (output limit) | 12.9 | still inside `<think>`; reported as incomplete (05.20) |

  Cancellation of a running generation was honoured for every model where it was requested in time (LFM2's run in the
  second pass finished before the cancel; it cancelled correctly in the first pass). Reasoning models (DeepSeek-R1)
  need a larger output limit (app default 1024) — the chat marks truncated replies; code edits refuse them.
- b10000 run (same harness, `LLAMA_SRC=<b10000 checkout>`), all 7 catalogue models ≤ 2B, context 2048, output 256:

| Model | Arch | Load ms | Output tokens | Complete | tok/s (incl. prefill) | Streamed updates | Result |
|---|---|---|---|---|---|---|---|
| Qwen3.5-0.8B | qwen35 | 771 | 16 | yes | 19.4 | 4 | correct (empty `<think>` block first) |
| Qwen3.5-2B | qwen35 | 968 | 72 | yes | 14.3 | 30 | correct after a short `<think>` block |
| Qwen2.5-Coder-0.5B | qwen2 | 266 | 10 | yes | 21.1 | 2 | correct |
| Qwen2.5-Coder-1.5B | qwen2 | 863 | 14 | yes | 14.8 | 4 | correct |
| Gemma-3-1B-IT | gemma3 | 460 | 82 | yes | 17.6 | 29 | correct |
| LFM2-1.2B | lfm2 | 620 | 75 | yes | 27.7 | 16 | correct |
| DeepSeek-R1-Distill-1.5B | qwen2 | 845 | 256 | no (output limit) | 18.4 | 90 | reported as truncated |

  Catalogue shapes matched the downloaded files for every model; KV and compute buffers matched the estimate formula
  (Qwen3.5: KV 24 MiB for 6 attention layers, compute 122.75 MiB, recurrent state 19 MiB inside the 64 MiB overhead).
  Qwen2.5-Coder 3B/7B were not run here (size); their shapes were read from the pinned files' headers.
- Follow-up: Qwen3.5 and DeepSeek-R1 emit `<think>…</think>` reasoning; the chat shows it, and agent/edit parsing must
  strip or reject it (tracked in NEXT_TASK).

## Memory estimates (05.14 / 05.15)
- Physical RAM = `MemoryInfo.advertisedMem` (API 34+) or `totalMem` rounded up to the marketed size when within 20 %
  (an "8 GB" phone reports ~7.3 GiB usable). Used for the catalogue `minRam` check and recommendations.
- Estimate = weights (file size, memory-mapped) + f16 KV cache (`kvBytesPerToken` × context) + compute buffer
  (n_vocab × n_ubatch 128 × 4 B) + 64 MiB runtime. `kvBytesPerToken` = 2 B × Σ layers kv_heads × (key_len + value_len),
  read from GGUF metadata (`ModelCompat.shape`); hybrid models (LFM2) count only attention layers.
- Verified against llama.cpp's own allocation logs on host: KV sizes exact for all 5 runnable models (e.g. DeepSeek 56 MiB
  at 2048, Gemma 8+44 MiB, LFM2 24 MiB); compute buffer within 1 MiB.
- Available RAM must cover max(catalogue minAvailable, estimate at the configured context). Checked in the Model Hub
  (fit label, recommendation) and again at load time using the real file (custom models included); the refusal says
  whether to lower the context or pick a smaller model.
- Caveat (host evidence, `RssAnon`/`RssFile`): when llama.cpp repacks weights for faster CPU kernels, the repacked copy
  is anonymous memory while the original mapped pages stay as reclaimable page cache, so measured RSS reached
  estimate + repack size (e.g. Qwen2.5-Coder-1.5B: estimate 1260 MiB, RSS 1843 MiB with 597 MiB repacked). Whether ARM64
  phones repack depends on CPU features (dotprod/i8mm); on-device measurement is 05.21 (blocked, B2).

| Model (context 2048) | Estimate MiB | Host RSS MiB | RssAnon MiB | Repacked MiB |
|---|---|---|---|---|
| Qwen2.5-Coder-0.5B | 631 | 616 | 127 | 28 |
| Qwen2.5-Coder-1.5B | 1260 | 1843 | 757 | 597 |
| Gemma-3-1B | 1013 | 1078 | 289 | 72 |
| LFM2-1.2B | 817 | 1430 | 717 | 483 |
| DeepSeek-R1-Distill-1.5B | 1211 | 1985 | 954 | 703 |
