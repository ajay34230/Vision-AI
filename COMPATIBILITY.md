# COMPATIBILITY.md — PrivateLM and device cluster

Protocol facts: `docs/PRIVATELM_PROTOCOL.md`. Status words: VERIFIED (real devices), HOST-TESTED (fake server or
host only), NOT IMPLEMENTED, BLOCKED.

## Modes
| Mode | What | Status |
|---|---|---|
| 1 Standalone | Vision's own on-device engine | unchanged, shipped |
| 2 External PrivateLM API | Vision chats with a PrivateLM phone's API server (port 8080) over trusted Wi-Fi | HOST-TESTED (0.22.0, fake server mirroring the 1.0.7-cluster source); not yet run against a real PrivateLM device |
| 3 Vision as cluster master | Vision splits a model across PrivateLM workers | NOT IMPLEMENTED: needs an RPC-7 engine |
| 4 Vision as worker | Vision serves ggml-rpc for a PrivateLM master | NOT IMPLEMENTED: needs an RPC-7 engine |

## Protocol versions
| Component | llama.cpp / ggml | RPC protocol | RPC built |
|---|---|---|---|
| PrivateLM 1.0.7-cluster | ggml 0.25.1 | 7.0.0 | yes |
| Vision AI 0.22.0 | commit 47a3966, ggml 0.16.0 | 4.0.2 | no (`GGML_RPC=OFF`) |

Majors differ (4 vs 7): the ggml-rpc hello refuses the connection. No mixing is possible today.

## Devices (owner's)
| Device | OS / chip | Arch | Possible roles | Mode 2 test | Cluster test |
|---|---|---|---|---|---|
| iQOO 7 | Android, Snapdragon 870 | arm64-v8a | Vision client; PrivateLM master or worker | not run | not possible yet |
| Samsung Galaxy S10 | Android, Exynos 9820 / SD 855 | arm64-v8a | Vision client; PrivateLM master or worker | not run | not possible yet |
| iPad Pro M2 (8 GB) | iPadOS, Apple M2 | arm64 | PrivateLM API server or worker only (Vision is Android-only; PrivateLM master is Android-only) | not run | not possible yet |

No GPU acceleration is claimed for any mode.

## Mode 2 security rules (as built)
- Separate from loopback: a LAN server must be added on the Device cluster page and confirmed ("plain HTTP on your
  Wi-Fi"). Untrusted LAN addresses are still refused in local-only mode.
- Only private IPv4 literals (10/8, 172.16/12, 192.168/16, 169.254/16); no host names, no DNS, no proxy, no redirects.
- Only the exact trusted `host:port` and the paths `/v1/chat/completions` and `/v1/models`.
- The API key is kept encrypted per server (`SecretStore`); Revoke removes trust and key.
- Online mode still requires HTTPS; a LAN server never counts as an online provider. Nothing goes to the internet.
- Chat text is sent to the chosen LAN device, which is what the user approves when adding it.
