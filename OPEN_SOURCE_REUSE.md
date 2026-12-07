# OPEN_SOURCE_REUSE.md

Every external repository considered for Vision AI: what was reused, from which commit, under which licence, what
was changed and how it was verified. "Ideas only" means no code was copied (licence or quality reasons); Vision's
implementation is its own.

| Repository | Commit read | Licence | Decision | Reused / learned | Verified |
|---|---|---|---|---|---|
| orailnoor/cross-platform-llm-client (PrivateLM) | b12a871 (tag 1.0.7-cluster) | MIT | protocol reference; no code copied so far | API server behaviour, RPC cluster facts (`docs/PRIVATELM_PROTOCOL.md`) | Mode 2 against a fake server mirroring its source |
| dojekon/AIPaca | b0bb7d39 | GPL-3.0-or-later | ideas only (GPL) | tool-error results fed back to the model, block a third identical tool call, context-overflow retry, 50 ms stream UI throttle, QR LAN pairing | — |
| rikkahub/rikkahub | 8dd1d582 | AGPL-3.0 | ideas only (AGPL) | settings grouping, model sheet with search and capability chips, tool-step timeline with approve/deny, per-message tokens/s line, retry backoff, local-network permission card | — |
| AI-Mobile-Coders/android-ai-agents | dc71e97c | Apache-2.0 | nothing to reuse (mostly stubs, ~568 lines) | orchestration patterns only described in docs | — |
| ggml-org/llama.cpp `common/chat.cpp` | (per engine revision) | MIT | reference for tool-call formats (LFM2, Qwen, pythonic) | pending | pending |

Further rows (llama.cpp engine revision, DistAI, PhoneBorg, llama-cpp-android-node, stable-diffusion.cpp, LFM2.5
template) are added as each investigation and integration finishes. Full research notes are kept in
`docs/research/`.

| Project Nayuki QR Code generator (`app/src/main/java/io/nayuki/qrcodegen/*.java`) | per file header | MIT | QR code drawing for the worker pairing screen | in use | Copyright notice kept in each copied file |
