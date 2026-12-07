# B — Cluster repos investigation (Team 2, Distributed Computing)

Scope: DistAi, phoneborg, llama-cpp-android-node, evaluated for Vision Mode 4 (ggml-rpc worker that an unmodified PrivateLM 1.0.7-cluster master can use, RPC_PROTO 7.0.0, TCP 50052) and Mode 3 (Vision as master).
Clones: /home/user/oss/{DistAi,phoneborg,llama-cpp-android-node} (`git clone --depth 1`). Nothing in /home/user/vision-ai was modified.
Supporting upstream data: blobless llama.cpp clone at /home/user/oss/_llama/lc (history of ggml/include/ggml-rpc.h only).

Legend: **FACT** = read in a file (path:line given). **INFERENCE** = my conclusion, not verified by running code.

---------------------------------------------------------------------------------------------------
## 0. Cross-cutting findings (read first)

### 0.1 Which llama.cpp builds speak RPC_PROTO 7.0.0 (FACT, from `git log -L9,11:ggml/include/ggml-rpc.h`)
| proto | introduced by | date |
|---|---|---|
| 4.0.x | adb541a6a | 2026-04-15 |
| 5 | f5b9bd39b (tensor_memset) | 2026-07-29 |
| 6 | d0132a680 (event/async APIs) | 2026-08-26 |
| **7.0.0** | **760984655 = tag b10985** ("rpc : hash-cache only weights") | 2026-09-15 |
| 8 | a46709b68 = tag b11450 ("RPC: add -sm tensor") | 2026-10-06 |
| 9/10/11 | cf92c1323 / 29dbbad2b / cdaf1d9e8 | Nov–Dec 2026 |

- Verified: b10984 = 6.0.0, **b10985 = 7.0.0, b11449 (65840ed53) = 7.0.0**, b11450 = 8.0.0. So **every tag b10985…b11449 is proto 7.0.0**.
- Version check rule at proto 7 (a46709b68~1, ggml/src/ggml-rpc/ggml-rpc.cpp:356): client rejects if `response.major != RPC_PROTO_MAJOR_VERSION || response.minor > RPC_PROTO_MINOR_VERSION`. Server side (same file ~:1829-1845) rejects anything other than HELLO first and a HELLO payload size different from `sizeof(rpc_msg_hello_req)`. => A Vision worker must be built from a llama.cpp revision with **major exactly 7, minor 0**.
- Server loop at proto 7 (same file :2090-2157): `ggml_backend_rpc_start_server` ends in `while (true) { accept(); rpc_serve_client(...); }` — one client at a time, serial, **no stop function, no auth, no TLS**. Only exits on socket create/accept failure.
- **Vision today**: /home/user/vision-ai/third_party/llama.cpp is commit 47a39665e7081dc482feec169961acc09750a5c4 (2026-07-14); its ggml/include/ggml-rpc.h:9-11 = **4.0.2**. /home/user/vision-ai/app/src/main/cpp/CMakeLists.txt does not set GGML_RPC (lines 11,13 set GGML_NATIVE OFF, GGML_CPU_ARM_ARCH armv8-a). => Vision's current tree cannot talk to a PrivateLM proto-7 peer in either direction.

### 0.2 Repo ↔ protocol summary
| repo | llama.cpp rev | proto | usable against PrivateLM 7.0.0? |
|---|---|---|---|
| DistAi | 69f201a (2026-10-10) + 2 server patches | **8.0.0** (fetched header at 69f201a, line 9-11) | **No** (major mismatch) |
| phoneborg | tag b11136 (057494f9, 2026-09-23) | **7.0.0** | Yes (version-wise) |
| llama-cpp-android-node | tag b11429 default | **7.0.0** | Yes (version-wise) |

### 0.3 How everyone handles the blocking server / "no stop" (FACT)
None of the three calls `ggml_backend_rpc_start_server` through JNI. All three run **upstream `ggml-rpc-server` as a separate executable process** and stop it with signals:
- DistAi: `Process.destroy()` (SIGTERM) — NodeService.kt:135-141.
- phoneborg: Go `exec.CommandContext` with `cmd.Cancel = SIGTERM`, `WaitDelay 5s` (then Go kills) — node-agent/runtime.go:160-163; stale PID SIGKILL on restart — runtime.go:198-215.
- android-node: SIGTERM, poll up to 800 ms, then `destroyForcibly()` (SIGKILL) — service/ProcessLifecycleController.kt:699-725 (sync variant :727-760).
Packaging trick in all Android ones: the executable is renamed `lib*.so`, put in `jniLibs/arm64-v8a`, with `android:extractNativeLibs="true"` + `useLegacyPackaging = true`, and executed from `applicationInfo.nativeLibraryDir` (the only exec-allowed app location).
INFERENCE: this is the right pattern for Vision too — process isolation also gives a clean kill, crash isolation from the chat engine, and avoids ggml symbol clashes with Vision's own libvision_llama / libvision_sd (Vision already hides ggml symbols, CMakeLists.txt:21-22).

---------------------------------------------------------------------------------------------------
## 1. DistAi (alex8819/DistAi)

### 1.1 License
- FACT: /home/user/oss/DistAi/LICENSE — MIT ("Copyright (c) 2026 DistAI contributors"). SPDX: **MIT**. Compatible with Apache-2.0/MIT app (keep notice).
- FACT: THIRD_PARTY_NOTICES.md: bundled .so built from llama.cpp commit 69f201a with native/patches/, ggml MIT license reproduced.

### 1.2 Revision
- Cloned commit **b1c17109498e87b3db99f8f23648d84483b68bb9** (2026-10-17).
- llama.cpp: not a submodule; build expects `native/llama.cpp` checked out at **69f201a** (README.md:105, :203; native/build-pc.py:16). Prebuilt binaries committed: app/src/main/jniLibs/arm64-v8a/librpcserver_{v8,v82,v86}.so, libllamaserver_{v8,v82,v86}.so.
- RPC proto: **8.0.0** (upstream header at 69f201a). App code hard-checks it: RpcBench.kt:54 `require(hello[0].toInt() == 8)`. **Incompatible with PrivateLM 7.0.0.** Its prebuilt .so must not be used for Vision Mode 4.

### 1.3 Build / run / stop
- Build: native/build-android.sh:39-53 — NDK toolchain, `ANDROID_ABI=arm64-v8a ANDROID_PLATFORM=android-24 ANDROID_STL=c++_static BUILD_SHARED_LIBS=OFF -DGGML_RPC=ON -DGGML_OPENMP=OFF -DGGML_NATIVE=OFF -DGGML_LLAMAFILE=ON -DGGML_CPU_ARM_ARCH=<variant> -DLLAMA_OPENSSL=OFF`, targets `llama-server ggml-rpc-server`, `llvm-strip` into `librpcserver_$v.so`. Three variants (lines 21-25): v8=`armv8-a`, v82=`armv8.2-a+dotprod+fp16`, v86=`armv8.6-a+dotprod+fp16+i8mm`.
- Runtime variant pick: Native.kt:24-36 (all cores' /proc/cpuinfo Features must have asimddp/fphp/i8mm).
- native/unbuffer.c: constructor that `setvbuf(..., _IONBF)` stdout/stderr, linked via CMAKE_EXE_LINKER_FLAGS (build-android.sh:33-34,44) so the app receives logs live.
- Patches (server-side only, no wire change, INFERENCE from reading the diff):
  - native/patches/rpc-threadpool.patch: persistent ggml threadpool in rpc server, env GGML_RPC_POLL, GGML_RPC_CPUMASK (big-core pinning).
  - native/patches/rpc-repack.patch: repacks weights to CPU_REPACK buffer type on first use in graph_compute (comment says prompt runs 4-5x slower on ARM Q4_0 without it), GGML_RPC_REPACK=0 disables.
- Start: NodeService.kt:109-133 — `ProcessBuilder(librpcserver_$variant.so -H 0.0.0.0 -p 50052 -t <bigCores> -c)`, env `LLAMA_CACHE=<cacheDir>/rpc-cache`, `GGML_RPC_CPUMASK=<big core mask>`; launch helper :338-365 (redirectErrorStream, log thread, onExit callback, wake/wifi/multicast locks :369-383).
- Stop: NodeService.kt:135-141 `worker?.destroy()` (SIGTERM). Foreground service type `specialUse` (manifest line 43; NodeService.kt:441-446).
- Resource reporting: memInfo via ActivityManager.MemoryInfo (Native.kt:80-84); bigCores/bigCoreMask from cpufreq (Native.kt:57-78); WorkerStats parses worker stdout and /proc for RSS/CPU (WorkerStats.kt:28-61).

### 1.4 Discovery / pairing / security
- mDNS: NodeService.kt:144-163 registers `_distai._tcp.` port 50052, TXT `dev`, `ram`, `free`, `cpu` (cores/variant). Discovery.kt:62-154 serialized NsdManager resolves (one at a time), drops IPv6, plus manual add (:128-131).
- No auth, no TLS, no token, no allowlist, no QR. README.md:67 states RPC has no auth/encryption. network_security.xml: `cleartextTrafficPermitted="true"`.
- **Security concern (FACT)**: StatusServer.kt:53-82 exposes on port 50053, unauthenticated: `GET /status`, `GET /files/<name>.gguf` (serves model files), `POST /coord/start` and `/replica/start` (remote start of llama-server, downloading a model from a caller-supplied `source` URL — StatusServer.kt:111-122), `/coord/stop`, `/replica/stop`. Do NOT replicate this control plane as-is.
- Bandwidth benchmark: RpcBench.kt — raw ggml-rpc client in Kotlin: HELLO, ALLOC 4× Q4_0 4096² (~38 MB) filled by MEMSET (no data over network), chain of 16 mat-vec in GRAPH_COMPUTE, sync via GET_TENSOR; gives RTT and effective GB/s (:93-112); GFLOPS variant (:115-130). Command IDs and rpc_tensor layout (:21-34, :141-156) are **v8-specific**; also it occupies the single-client worker (doc :16).

### 1.5 Master side
- Coordinator = `llama-server` process (NodeService.kt:183-232): `--rpc host:port,... -ngl (ngl+1) -ot "^(output|output_norm|token_embd)[.]weight$=CPU" --poll 100 -ts <split>`. Comment :187-189: output layer counted as an extra layer and otherwise lands on last node; logits (~600 KB/token) would cross Wi-Fi; keeping it local measured 3.5→5.3 tok/s. **This is exactly the "keep output/token_embd local" requirement.**
- Split algorithm SplitPlan.kt:74-192: per-layer MB = avg layer bytes + KV per layer (Gguf.kt:26-28, :68-86 sums tensor bytes per `blk.N`); budgets = coordinator `free*0.6` (ANDROID_COORD_FRAC, :64) minus 400 MB reserve and 200 MB compute minus non-layer bytes; Android workers `free*0.5` (ANDROID_RAM_FRAC, :58) minus same. Layer caps = budget / per-layer. If benchmarks exist: brute-force best subset (≤12 nodes) filling fastest-first, cost model `sum(layers*layerGB/GBps) + rtt + 10 ms/hop` (:137-141, :147-192); else proportional to RAM (:103-112). TooBig if caps insufficient (:88-93). Unit test: app/src/test/java/com/distai/app/SplitPlanTest.kt.
- Failure handling: health poll /health (:244-259); process exit callback clears state; restart for speculative tuning (Cluster.kt:226-238). No mid-inference worker failover (INFERENCE: none found).

### 1.6 Reusable for Vision
- Worth copying (MIT, attribute): the **launch/stop pattern** (NodeService.kt:338-365, :109-141), **lock acquisition** (:369-389), **Native.variant / bigCores / bigCoreMask / localIp** (Native.kt:24-111), **NSD register** (NodeService.kt:144-168) adapted to `_privatelm._tcp.` + TXT ram,bw,model,v=rpc7,id, **Discovery serialized resolve** (Discovery.kt:133-154), **GGUF header reader** (Gguf.kt) and **SplitPlan** logic (to re-weight to Vision's 70%/75% rule), **unbuffer.c**.
- Learn only: rpc-threadpool / rpc-repack patches (performance; they are against proto-8 source; would need re-porting to a b10985–b11449 tree and re-validation). RpcBench (must be re-derived for v7 wire format). StatusServer (insecure).
- Do NOT use: committed librpcserver_*.so (proto 8).

---------------------------------------------------------------------------------------------------
## 2. phoneborg (dzaczek/phoneborg)

### 2.1 License
- FACT: /home/user/oss/phoneborg/LICENSE — Apache License 2.0. SPDX **Apache-2.0**. Compatible (keep NOTICE/attribution). Language is Go (controller, node-agent run as native binaries on phones via adb) — little directly portable code into a Java app.

### 2.2 Revision
- Cloned commit **743ed86023eccb6f7fb789edb9d6310469618db4** (2026-11-22).
- llama.cpp: `LLAMA_TAG ?= b11136` (Makefile:49; runtime/llama/Dockerfile:6), cloned at build time. b11136 = 057494f9 (2026-09-23) → **proto 7.0.0** (verified). Makefile:64-70 builds the host "head" from the same tag ("the RPC protocol must match").

### 2.3 Build / run / stop
- Build: runtime/llama/Dockerfile:4-19 — **not NDK**: Alpine/musl static (`-DCMAKE_EXE_LINKER_FLAGS=-static`), `-DGGML_NATIVE=OFF -DGGML_CPU_ARM_ARCH=${ARM_ARCH} -DGGML_OPENMP=OFF -DGGML_RPC=ON`, targets llama-bench llama-server ggml-rpc-server. Variants (Makefile:56-59; provisioner/llama_variant.go:19-23): `armv8.2-a+dotprod+fp16`, `armv8.2-a+fp16`, `armv8-a`. Pushed by adb to /data/local/tmp-like dir (provisioner/provision.go:172-182). Not an APK.
- Start: node-agent/runtime.go:146-174 `ggml-rpc-server -H 127.0.0.1 -p <port> -t <threads> -c`, env `LLAMA_CACHE=<rpc-cache>`.
- Stop: SIGTERM via `cmd.Cancel`, 5 s WaitDelay (runtime.go:160-163); stale PID kill with cmdline check (:198-215). Cache wiped when model changes (manager.go:580-585).
- Thread policy "rpc": every core except the lowest-frequency cluster (node-agent/cpu.go:55-90).
- Liveness: exactly one TCP connect after start, then only process-alive, because "the server takes one client at a time, so probes with the head connected would pile up unaccepted" (docs/DECISIONS.md:2052-2055). **Important for Vision: do not health-probe port 50052 while a master is connected.**
- Free RAM: MemAvailable capped by cgroup (node-agent/inventory.go:182-190).

### 2.4 Discovery / pairing / security
- No mDNS, no QR. Phones are provisioned over USB; agent talks to controller via `adb reverse` (DECISIONS ADR-003, docs/DECISIONS.md:18); ggml-rpc-server binds **127.0.0.1** and is reached by the head through `adb forward` (runtime.go:157; provision.go:199). Security model = "never on the LAN". Gateway API keys exist for clients (controller/gateway/auth.go) but not for RPC.
- INFERENCE: not applicable to PrivateLM's LAN/mDNS model, but validates "bind loopback by default".

### 2.5 Master side
- Head = host `llama-server` (controller/bigbrain.go:499-518): `--rpc a,b,c -ngl 99 -ts <MiB per member> -c ctx -np 1 -fa on -ctk q8_0 -ctv q8_0 -t 2`.
- Split: `-ts` = each member's freeRAM − 900 MiB (bigBrainSplit, bigbrain.go:301-310; reserve const :62-63); fit check model×1.05 ≤ sum (:64-66, :344). RAM-only weighting, no bandwidth.
- Failure handling: state machine preparing/loading/ready/error (:37-43); member leaves RPC mode → head stopped (:392-398); config key change → restart (:401-407); head exit → exponential backoff 30 s→10 min (:596-606, consts :68-69); stale heartbeats tolerated while running (:132-138 comment, :360); 15 s settle before re-fit (:74-75).

### 2.6 Reusable for Vision
- Copy (Apache-2.0, attribute): concepts/small logic only — the cpu "rpc" thread policy (cpu.go), MemAvailable+cgroup cap (inventory.go:182-190), reserve/margin constants as a starting point, backoff/state machine design.
- Learn: one-probe-only rule; loopback binding; RPC tensor cache wipe on model change; same-tag rule for both ends.
- Not reusable: Go binaries, musl static build (Vision is an APK using NDK).

---------------------------------------------------------------------------------------------------
## 3. llama-cpp-android-node (adil-adysh/llama-cpp-android-node)

### 3.1 License
- FACT: **no LICENSE file in the repo** (git ls-files shows none). README.md:117-119 says "MIT License. Uses llama.cpp licensed under MIT." No SPDX headers in source.
- **Flag: treat as "no license" for copying purposes** (a README sentence without license text/copyright holder is legally weak). Do not copy code; learning from design is fine. Optionally ask the author to add a LICENSE file.

### 3.2 Revision
- Cloned commit **1f763b55b2d9f1866eebe53d370971256388238e** (2026-10-14).
- llama.cpp: scripts/build-native.sh:4 default `LLAMA_REF=b11429`, full clone + checkout (:51-58); CI default same (.github/workflows/build-release.yml `llama_ref` default b11429). b11429 is within b10985–b11449 → **proto 7.0.0**. Prebuilt path: scripts/fetch-prebuilt-native.sh downloads a GitHub release tarball and **verifies SHA-256** from checksums.txt (:29-47).

### 3.3 Build / run / stop
- Build: scripts/build-native.sh:65-93 — NDK toolchain, `ANDROID_PLATFORM=android-28 BUILD_SHARED_LIBS=OFF GGML_BACKEND_DL=OFF GGML_NATIVE=OFF GGML_RPC=ON GGML_VULKAN=ON GGML_OPENMP=ON LLAMA_BUILD_SERVER=OFF`, target `ggml-rpc-server` only → `libggml-rpc-server.so`, plus NDK `libomp.so`. **No GGML_CPU_ARM_ARCH set** (INFERENCE: CPU kernels built for the toolchain default arch, likely no dotprod/i8mm → slower CPU path). Needs Vulkan/SPIR-V headers (:27-49). CI NDK 28.0.12433566.
- Gradle: minSdk 28, `useLegacyPackaging = true` (app/build.gradle.kts:15, :45-46), manifest `extractNativeLibs="true"`, FGS `specialUse` (manifest :19, :35). Gradle check that the binary exists (build.gradle.kts:106-115).
- Start: RpcServerManager.startServer (service/RpcServerManager.kt:224-248) → RpcServerService → ProcessLifecycleController.start (:138). Command (:93-121): `-H host -p port [-c] [-t n] [-d Vulkan0|CPU|Vulkan0,CPU]`. Env (:123-136): `LD_LIBRARY_PATH=nativeLibDir:...` (for libomp), HOME, TMPDIR, XDG_CACHE_HOME.
- Readiness: probe TCP connect every 150 ms for up to 5 s (:595-620). Vulkan init failure detection + CPU fallback (:179-217, supervision :219-360, exit codes 143/137 decoded :359-360).
- Stop: SIGTERM → wait 800 ms → SIGKILL (:699-725). Port default 50052, binding default **LOOPBACK** with explicit LAN opt-in (RpcServerManager.kt:36-39, :72-75; README.md:50).
- Hardware discovery: runs the binary with `-d __probe_discovery__` and parses its device list output (util/DeviceDiscoveryManager.kt:37-130).

### 3.4 Discovery / pairing / security
- No mDNS, no QR, no auth, no TLS. Only security control is loopback-by-default binding. Self-updater downloads APK from GitHub releases and uses REQUEST_INSTALL_PACKAGES (updater/UpdateManager.kt:34, :147; manifest :11) — not relevant/undesired for Vision.
- No resource reporting beyond the device memory line parsed from the server's own startup output.

### 3.5 Master side
- None. Worker-only; README benchmark table shows a 2-phone cluster driven by an external llama.cpp (README.md:110-113).

### 3.6 Reusable for Vision
- Do not copy code (license). Learn: build recipe for b11429 ggml-rpc-server via NDK; the probe-then-fallback (Vulkan→CPU) supervision; SIGTERM-then-SIGKILL timing; loopback default; SHA-256 verified prebuilt fetch.

---------------------------------------------------------------------------------------------------
## 4. Recommended integration procedure for Vision (INFERENCE, derived from the above)

### Mode 4 (worker for unmodified PrivateLM master)
1. Add a second, pinned llama.cpp source for the worker only: any tag **b10985–b11449** (proto 7.0.0). Suggested b11429 (same as android-node) or b11136 (phoneborg). Do not change Vision's chat engine pin for this.
2. Build `ggml-rpc-server` executable with NDK 27.2 (Vision's ndkVersion, app/build.gradle:10), `-DANDROID_ABI=arm64-v8a -DANDROID_PLATFORM=android-26 -DANDROID_STL=c++_static -DBUILD_SHARED_LIBS=OFF -DGGML_RPC=ON -DGGML_OPENMP=OFF -DGGML_NATIVE=OFF -DGGML_CPU_ARM_ARCH=<variant> -DLLAMA_BUILD_TESTS=OFF -DLLAMA_BUILD_EXAMPLES=OFF`, `--target ggml-rpc-server` (DistAi recipe minus llama-server, minus OpenMP so no libomp.so). Produce 2–3 variants (armv8-a, armv8.2-a+dotprod+fp16, armv8.6-a+dotprod+fp16+i8mm) and strip; ship as `librpcworker_<v>.so` in jniLibs. Requires `useLegacyPackaging true` / `extractNativeLibs=true` (FACT: neither appears in /home/user/vision-ai/app/build.gradle or app/src/main/AndroidManifest.xml today). Optionally link DistAi unbuffer.c.
3. Run as child process from a foreground service (`specialUse` or `dataSync`), argv `-H 0.0.0.0 -p 50052 -t <bigCores> -c`, env `LLAMA_CACHE=<cacheDir>/rpc-cache`, HOME/TMPDIR set. Stop: SIGTERM, 800 ms, SIGKILL. Hold partial wake lock + Wi-Fi low-latency lock + multicast lock (DistAi pattern).
4. Advertise NsdManager `_privatelm._tcp.` port 50052 with TXT ram, bw, model, v=rpc7, id; QR `privatelm://worker?host=&port=&name=&ram=&bw=&id=`. `bw` must come from a Vision-side benchmark (DistAi SelfBench/RpcBench idea, re-implemented for v7 wire format, run against own worker before announcing; worker is single-client).
5. Health: one TCP connect after start, then process-alive only (phoneborg rule).
6. Security (ggml-rpc has none): default OFF + explicit user toggle, warn "trusted Wi-Fi only", consider binding to the Wi-Fi interface IP rather than 0.0.0.0, auto-stop on network change / timeout, show connected-client indicator by parsing "Accepted client connection" stdout. Never add a DistAi-style unauthenticated control HTTP server.

### Mode 3 (Vision as master)
- To drive PrivateLM workers, the master side must also be proto 7: Vision's in-process llama.cpp (currently proto 4.0.2) would need to move to the b10985–b11449 window **and** be built with GGML_RPC=ON; or run a separate `llama-server` built from the worker tree (DistAi approach). Pick one; do not mix protos.
- Equivalent of DistAi coordinator flags in-process: RPC devices via `ggml_backend_rpc_add_server`, `tensor_split` weights, `n_gpu_layers = remoteLayers+1`, and tensor_buft_overrides `^(output|output_norm|token_embd)[.]weight$` → CPU (DistAi NodeService.kt:190-191).
- Allocation: reuse SplitPlan structure, replace fractions with Vision rule (own free RAM × 0.70, each worker RAM × 0.75), weight by bw; abort with TooBig instead of OOM.
- Failure: a worker drop kills the in-flight graph (INFERENCE: ggml-rpc client has no reconnect); implement phoneborg-style state machine + backoff and fall back to local-only.
