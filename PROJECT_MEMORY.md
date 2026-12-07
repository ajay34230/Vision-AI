# PROJECT_MEMORY.md — resume point for any new session

Read this first after a context reset. Then read `CURRENT_PHASE.md`, `NEXT_TASK.md`, `CLAUDE_MASTER.md`.

## Governing instructions
- `CLAUDE_MASTER.md` (standing rules).
- Owner's multi-agent master prompt (2026-12-07): Stage A (finish pending development) → Stage B (reinspect,
  redesign UI, refactor, optimize) → Stage C (independent review, correct, verify, build). Reuse open-source code
  before writing new code; record each reuse in `OPEN_SOURCE_REUSE.md`.
- Never claim PrivateLM cluster compatibility until an unmodified PrivateLM device completes distributed inference
  with Vision. Never fabricate tests, agent activity or skill usage.

## Where the required records live (existing equivalents are kept, not duplicated)
| Required file | Kept in |
|---|---|
| MASTER_PLAN.md | `PLAN.md` (Stage C cluster section and later stages) |
| CURRENT_PHASE.md | `CURRENT_PHASE.md` |
| DEVELOPMENT_PROGRESS.md | `PROGRESS.md` |
| PENDING_FEATURES.md | `NEXT_TASK.md` + `FEATURE_MATRIX.md` |
| TEAM_ASSIGNMENTS.md | `TEAM_ASSIGNMENTS.md` |
| CLUSTER_ARCHITECTURE.md | `CLUSTER_ARCHITECTURE.md` |
| RPC_COMPATIBILITY.md | `COMPATIBILITY.md` + `docs/PRIVATELM_PROTOCOL.md` |
| CLUSTER_TEST_RESULTS.md / TEST_RESULTS.md | `TEST_REPORT.md` |
| CODE_AUDIT.md / UI_AUDIT.md / FINAL_AUDIT.md | `AUDIT.md`, `UI_SCREEN_MATRIX.md` (Stage B/C sections added when run) |
| SECURITY_AUDIT.md | `SECURITY.md` |
| BUG_TRACKER.md | `BUGS.md` |
| SKILL_USAGE.md | `SKILL_USAGE.md` |
| BENCHMARKS.md | `BENCHMARKS.md` |
| HARDWARE_TESTING_REQUIRED.md | `DEVICE_TEST_PLAN.md` + `HARDWARE_TESTING_REQUIRED.md` |

## Environment facts
- Repo `/home/user/vision-ai`, branch `vision-completion`, remote ajay34230/Vision-AI. Checkpoint tag before the
  engine upgrade: `checkpoint-pre-rpc7` (78480a6, 0.22.0).
- No Android device, no LAN (only 192.0.2.2), no GPU in the container. Host x86-64 builds and loopback tests only.
- Native: `third_party/llama.cpp` (b10000, 47a3966, RPC 4.0.2, ggml 0.16.0, RPC off) → `libvision_llama`;
  `third_party/stable-diffusion.cpp` with its own ggml → `libvision_sd` (symbols kept private on both).
- PrivateLM 1.0.7-cluster: Android llama.cpp copy is RPC 7; its iOS copy is RPC 4.
