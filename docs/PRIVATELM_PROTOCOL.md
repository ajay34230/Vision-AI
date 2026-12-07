# PrivateLM 1.0.7-cluster: verified facts

Source read for this document: https://github.com/orailnoor/cross-platform-llm-client, tag `1.0.7-cluster`,
commit `b12a87118c1c05ccc617539d1b9dbfe94dcfc99c`, `pubspec.yaml` version `1.0.7+7` (Flutter).
PrivateLM is MIT licensed. Vision AI copies no PrivateLM code; this file only records how its interfaces behave so
Vision can talk to them. If PrivateLM code is ever reused, its MIT notice must be kept with it.

Everything below was read from that source. Nothing here was observed on a real PrivateLM device yet.

## 1. OpenAI-compatible API server (used by Vision Mode 2)
File: `lib/services/openai_server_service_io.dart`, port 8080 (`lib/controllers/server_controller.dart`).

| Request | Answer |
|---|---|
| `GET /v1/models` | `{"object":"list","data":[{"id":…,"object":"model",…}]}`; `data` is empty while no model is loaded |
| `GET /v1/server/capabilities` | `{"server","running","model","runtime","requires_litert","capabilities":{"text","image","audio","streaming","gguf"}}` |
| `POST /v1/chat/completions` | OpenAI chat format; `stream:true` gives SSE |
| `POST /v1/completions` | OpenAI completion format |

- Authentication: `Authorization: Bearer <key>`, compared in constant time. When "Allow network" is on, a key is required.
- Streaming: every chunk has `"finish_reason": null`; the stream ends with `data: [DONE]`. It never sends
  `finish_reason: "stop"`. An interrupted answer sends `data: {"error":{…}}` instead of `[DONE]`.
- Non-streamed answers have `finish_reason: "stop"`.
- Busy: HTTP 429. Errors: `{"error": "…"}`.
- Transport: plain HTTP. No TLS.

How Vision handles this (0.22.0): `LanProvider` (trusted private IPv4 host:port only, no DNS, no proxy, no redirects),
`ProviderTransport.stream` reports whether `[DONE]` arrived, and `ModelClient` treats `[DONE]` as a finished answer
and an `{"error":…}` event as a failure.

## 2. Cluster (Modes 3 and 4, not implemented in Vision)
- Transport: stock llama.cpp `ggml-rpc`, `RPC_PROTO` 7.0.0, ggml 0.25.1, `GGML_OP_COUNT == 101`.
- Worker: `ggml_backend_rpc_start_server` on TCP port 50052. On Android it runs in its own service process because the
  call blocks. While serving, the worker sends one UDP byte to the master's port 9 every 20 ms (keeps Wi-Fi awake).
- Discovery: NSD/mDNS service type `_privatelm._tcp.` with TXT keys `ram`, `bw`, `model`, `v=rpc7`, `id`.
- Pairing by QR: `privatelm://worker?host=…&port=…&name=…&ram=…&bw=…&id=…`.
- Probe: a plain TCP connect.
- Master: Android only (iOS devices can only be workers). It sets RPC endpoints, tensor-split weights and a local
  weight. Split by measured bandwidth (fastest first, or proportional). Plans for model size × 1.1, offers 70 % of its
  own free RAM and 75 % of each worker's RAM, and keeps `output` and `token_embd` weights local.
- Security: RPC has **no authentication and no encryption**. Anyone on the network who can reach port 50052 can use
  the worker. Vision must never expose such a server beyond a trusted LAN, and never publicly.

## 3. Why Vision cannot join a PrivateLM cluster yet
Vision's engine is `third_party/llama.cpp` at commit 47a3966: `RPC_PROTO` 4.0.2, ggml 0.16.0, built with
`GGML_RPC=OFF`. The ggml-rpc hello requires the same major protocol version, so 4 and 7 cannot talk. Joining needs
either a separate RPC-7 native library (worker: ggml-cpu + ggml-rpc in its own process; master: llama with RPC) or an
upgrade of Vision's whole engine. Until original unmodified PrivateLM workers have completed distributed inference with
Vision, Vision does not claim native PrivateLM cluster compatibility.
