# Repository profile: Vision AI

Use this page for listings, directories, press kits and GitHub settings. Facts are checked against the code; search
research is dated 2026-12-08.

## One-liner

Offline, private AI chat for Android. Runs GGUF language models on the phone with llama.cpp. No cloud, no account, no
analytics SDK.

## Facts

| Field | Value |
|---|---|
| Name | Vision AI (repo `ajay34230/vision-ai`; README title "Vision AI") |
| Platform | Android, ARM64 phones (x86_64 host builds for tests) |
| Language | Java (app), C/C++ (llama.cpp JNI bridge) |
| Inference engine | llama.cpp (ggml), GGUF models |
| Models | Qwen2.5-Coder, Qwen3.5, Gemma-3, LFM2 / LFM2.5, LFM2.5-8B-A1B, OLMoE-1B-7B, DeepSeek-R1-Distill |
| Images and video | Stable Diffusion family, SDXS, LCM, Wan 2.1 (on-device) |
| Distinctive | Wi-Fi phone cluster (ggml RPC protocol 7) to split one model across phones; project agent; GitHub sync |
| Privacy | Local-only mode; no analytics or crash SDK in the app |
| Status | Pre-release. Host-tested; not yet verified on a physical phone for cluster mode |
| Licence | Third-party licences in `OPEN_SOURCE_REUSE.md` (no top-level LICENSE file yet) |

## Positioning

Closest open-source neighbours (2026): PocketPal AI (MIT, GGUF, llama.cpp), Maid (F-Droid, GGUF), ChatterUI (AGPL-3.0,
roleplay and remote APIs), OfflineLLM (jegly, zero network permissions), on-device-llm (sebytzr16, Android and Windows).

Angle to lead with: the only one of these that combines on-device chat, on-device image generation, and a Wi-Fi phone
cluster for a larger model. Say "pre-release" until a phone build is verified.

## Search keywords

Primary (use in title, description, first README line):
- offline AI chat Android
- on-device LLM Android
- local LLM Android app
- run LLM on phone offline
- llama.cpp Android

Secondary (README sections, docs headings):
- GGUF Android app
- private AI assistant Android
- offline ChatGPT alternative
- on-device AI image generation Android
- phone cluster LLM Wi-Fi

Long-tail (FAQ questions, release notes):
- how to run LLM on Android without internet
- which GGUF model runs on a phone with 6 GB RAM
- split LLM across two phones over Wi-Fi

Search-volume data was not available from the tools used. Pull volumes from Google Keyword Planner, Ahrefs or Semrush
before ranking the list.

## GitHub settings (owner must paste; the maintainer session cannot write repo settings)

Description (under 350 characters):

    Offline, private AI chat for Android. Run GGUF LLMs (Qwen, Gemma, LFM2.5, OLMoE) on-device with llama.cpp, plus image generation and Wi-Fi phone-cluster inference. No cloud, no account.

Topics (18):

    android, llama-cpp, llamacpp, on-device-ai, on-device-llm, local-llm, local-ai, offline-ai, private-ai,
    llm-inference, gguf, android-llm, llm-android, mobile-ai, offline-llm, ai-chat, stable-diffusion, phone-cluster

Topic pool sizes (GitHub search, 2026-12-08): local-llm 13,495; local-ai 9,743; llama-cpp 7,199; llm-inference 5,898;
gguf 3,615; on-device-ai 3,526; offline-ai 2,029; llamacpp 1,052; on-device-llm 102; android-llm 13.

## Off-GitHub

- Add a social preview image (1280x640) in repo Settings.
- Publish releases with the APK and a changelog; release titles should carry the keywords.
- Link the repo from any project page or blog post that describes the app, using the one-liner as anchor text.
- Stars and forks drive GitHub Trending and are the strongest visible signal; no README change replaces them.

## Limits

No official GitHub ranking documentation was found; the guides consulted are third-party and disagree on field weights.
No keyword volume data was available. Treat this page as a plan, not a measured result.
