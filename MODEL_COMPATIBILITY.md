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

## LFM family, quantisation variants and streamed models (2026-12-04)
24 catalogue entries added (33 text models in total). Each row's pinned commit, exact size, LFS SHA-256, architecture,
layers and KV bytes per token were read from the pinned file's GGUF header over HTTP range requests
(`scripts/gguf-shape.py`), not typed by hand.
- **LFM (Liquid AI):** LFM2.5-230M (Q4_K_M, Q8_0), LFM2.5-350M (Q4_K_M, Q8_0), LFM2-350M, LFM2-700M (Q4_K_M, Q8_0),
  LFM2.5-1.2B-Instruct (Q4_K_M, Q5_K_M, Q8_0), LFM2.5-1.2B-Thinking, LFM2.5-2.6B (Q4_K_M, Q8_0), LFM2.5-8B-A1B (MoE),
  LFM2.5-24B-A2B (streamed).
- **More quantisations:** Qwen2.5-Coder 0.5B Q8_0, 1.5B Q5_K_M and Q8_0, 7B Q3_K_M; Qwen3.5-2B Q8_0 and Q3_K_M;
  Gemma-3-1B Q8_0.
- **Streamed from storage:** Qwen2.5-Coder-14B (9 GB), Qwen3-Coder-30B-A3B (18.6 GB), LFM2.5-24B-A2B.

Host run (`scripts/host-native-test.sh`, llama.cpp b10000, x86_64, 4 threads, context 2048, output limit 256; files
downloaded by the production `ModelDownloads` with size and SHA-256 checks; same prompt as above). All 7 passed,
including streaming of partial output and cancellation. They are now in `ModelCompat.HOST_VERIFIED`.

| Model | Arch | Load ms | Output tokens | Complete | tok/s | Result |
|---|---|---|---|---|---|---|
| LFM2.5-350M | lfm2 | 204 | 10 | yes | 54.9 | correct `sum` function |
| LFM2-700M | lfm2 | 371 | 18 | yes | 36.1 | correct |
| LFM2.5-1.2B-Instruct | lfm2 | 576 | 17 | yes | 28.9 | correct |
| LFM2.5-1.2B-Thinking | lfm2 | 555 | 256 | no (output limit) | 34.2 | reasoning in `<think>`; reported as truncated |
| LFM2.5-2.6B | lfm2 | 1239 | 256 | no (output limit) | 18.3 | reasoning in `<think>`; reported as truncated |
| Qwen2.5-Coder-1.5B Q8_0 | qwen2 | 242 | 16 | yes | 9.4 | correct |
| LFM2.5-8B-A1B (MoE) | lfm2moe | 3930 | 184 | yes | 21.1 | correct after `<think>` |

Variants not in this table (other quantisations of models above, the 230M, the 7B Q3_K_M) are marked untested in the
app; their shapes come from the pinned headers.

### "AirLLM-style" big models: what Vision does instead
AirLLM is a Python/PyTorch desktop library and cannot run inside an Android app. Vision gets the same effect (a model
larger than RAM) with llama.cpp memory-mapping: streamed models load with `use_mmap` and **without weight repacking**
(`use_extra_bufts=false`), so the weights stay file-backed and Android pages them in from storage as layers run.
Evidence (`scripts/host-stream-test.sh`, LFM2.5-8B-A1B, 4.8 GiB file, inside a 1.5 GiB cgroup memory limit):

| Load mode | Result |
|---|---|
| streamed (new) | 48 tokens at **1.90 tok/s**, correct output; anonymous memory 81 MiB, file pages 1.4 GiB, cgroup peak 1.50 GiB |
| normal (repacked weights) | **killed by the OOM killer**: llama.cpp builds a 3.75 GiB repacked copy (`CPU_REPACK`) |

Limits, stated in the app: streamed models are very slow (storage speed decides tokens/s; dense 14B models read
every weight for every token), they need free storage for the whole file, they are excluded from recommendations and
team roles, the first load asks for confirmation, and **the three streamed catalogue models themselves have not been
run** (host disk/time); only the mechanism was proven with the 8B file above. Phone storage is slower than the host
SSD, so expect lower speed.

## Picture and video models (2026-12-04)
Engine: stable-diffusion.cpp `5fdf590` via `libvision_sd` (`NativeImage.load(roles, paths, threads, maxRamGiB)`; roles
allow-listed in Java: model_path, diffusion_model_path, t5xxl_path, vae_path). Host run
`scripts/host-image-models-test.sh`, x86_64, 4 threads; every file verified against its pinned SHA-256 first.

| Model | Files (pinned) | Size | Defaults | Host time | Peak RSS | Result |
|---|---|---|---|---|---|---|
| SDXS-512 | concedo Q8_0 | 683 MB | 512², 1 step, cfg 1 | 6.3 s | 1.3 GiB | correct scene |
| SD-Turbo | Green-Sky q8_0 (`19a3158`) | 2.02 GB | 512², 2 steps, cfg 1 | 39.6 s | 3.7 GiB | good detailed picture |
| SD 1.5 | second-state Q4_0 (`031b5f5`) | 1.57 GB | 512², 20 steps, cfg 7 | 315 s | 3.2 GiB | coherent, slower |
| Wan 2.1 T2V 1.3B | samuelchristlie Q4_K_M + city96 UMT5-XXL Q3_K_S + Comfy-Org VAE (safetensors) | 4.10 GB | 256², 9 frames, 8 steps, cfg 5, flow shift 3 | 183 s | 6.8 GiB (4.1 GiB with `max_ram` 3) | real motion (fox running in snow) |

The app caps video weights at free memory − 1 GiB (2–6 GiB) so the engine frees the text encoder after encoding.
Requirements shown in the app: SDXS 3 GiB RAM, SD-Turbo / SD 1.5 6 GiB, Wan 8 GiB RAM and 4.5 GiB free. A phone CPU is
several times slower than this host; none of these has run on a phone (labelled "phone untested").
Licences: SDXS openrail++, SD-Turbo Stability AI Community, SD 1.5 CreativeML OpenRAIL-M, Wan/UMT5/VAE Apache-2.0.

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

## Catalogue additions (cluster Mode 3 work)

- **LFM2.5-8B-A1B-GGUF** (existing row, shape added to `ModelCompat`): `lfm2moe`, 24 layers, 6 with attention, 8 KV heads x 64 dims, f16. Licence "LFM Open License" (other; see model page).
- **OLMoE-1B-7B-0924-GGUF** (new row, Apache-2.0): `olmoe`, 16 layers, 16 KV heads x 128 dims, f16 (16x2x16x128x2 = 131072 bytes per token). Upstream audit record in `docs/engineering/MODEL_UPSTREAM_AUDIT.json`.
- **MobileMoE-M / MobileMoE-L**: not added. No GGUF published, only safetensors/MNN; research licence is non-commercial.

## Cluster load estimates (`ClusterLoad`)

Shown in the load preview as estimates, not measurements:
- Output + embedding bytes = 2 x file bytes / (layers + 2), kept on this phone.
- KV cache = kvBytesPerToken x 4096 (default context).
- Overhead = 256 MiB per phone.
- Worker free RAM = the RAM the worker reported when paired (not live).
- Latency term = 2.0 ms per hop.

Host-tested only (`ClusterLoadTest`, `ClusterPlannerTest`). Not measured on phones.
