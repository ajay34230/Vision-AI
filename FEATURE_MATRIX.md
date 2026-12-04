# FEATURE_MATRIX.md

Requirement IDs: BASE, ARC, DATA, UI, CHAT, MODEL, DL, IMPORT, PROVIDER, AGENT, PROJECT, VOICE, PRIV, SEC, ADS, QA, REL.

| Requirement | Primary phases | Current status | Evidence/notes |
|---|---|---|---|
| BASE baseline/audit | P001-P019 | IMPLEMENTED_UNVERIFIED | JVM 15/15 pass; ParseJava 26 sources; no SDK/device |
| ARC architecture/navigation | P014,P102-P107 | IMPLEMENTED_UNVERIFIED | Chat-first shell: side drawer (docked ≥ wide), no bottom nav; compiles (-PwithoutNative), Robolectric screenshots; device unverified |
| DATA persistence/migration | P012,P027,P030-P032,P127-P128,P150 | IMPLEMENTED_UNVERIFIED | SharedPreferences/JSON; JVM tests |
| UI design system/screens | P095-P126,P132-P136,P152-P153,P156,P158,P171-P172,P174,P177,P180,P182,P196-P205,P231 | IMPLEMENTED_UNVERIFIED | StudioUi tokens; MainActivity UI unverified |
| CHAT conversations/streaming | P127-P140,P147-P149 | IMPLEMENTED_UNVERIFIED | Multiple conversations in drawer (date groups, search, archive), pinned composer with send/stop, bubbles, model sheet, team reports and generated images as chat turns; JVM wiring tests; device unverified |
| MODEL catalog/inference | P029-P040,P073-P094 | IMPLEMENTED_UNVERIFIED | 9 catalog records + custom import; native device unverified |
| DL durable downloads | P044-P065,P116,P120-P121 | IMPLEMENTED_UNVERIFIED | ModelDownloads + policy; background/notifications incomplete |
| IMPORT custom GGUF | P020-P043,P065,P117-P118 | IMPLEMENTED_JVM_VERIFIED | Transactional ModelImport/ModelVault (ModelImportTest); SAF size, shared validator; device unverified |
| PROVIDER endpoints | P141-P148 | IMPLEMENTED_UNVERIFIED | Loopback/HTTPS transport; provider UI incomplete |
| AGENT coding/project | P161-P175,P183-P186 | IMPLEMENTED_UNVERIFIED | Guided/batch agent; no real build execution locally |
| PROJECT files/build/preview | P150-P160,P176-P182 | IMPLEMENTED_UNVERIFIED | Workspace/project tools; WebView preview unverified |
| VOICE | P187-P194 | NOT_STARTED | No voice implementation found |
| PRIV privacy/consent | P068,P140,P146,P201 | IMPLEMENTED_UNVERIFIED | Session keys; secure persistence not fully verified |
| SEC security | P016,P206-P211 | IMPLEMENTED_UNVERIFIED | Static audit pending |
| ADS optional demo ads | P212-P213 | IMPLEMENTED_UNVERIFIED | Test-ad variant CI evidence only |
| QA testing | P008,P017,P018,P214-P231 | IMPLEMENTED_UNVERIFIED | 15 JVM suites pass; no instrumentation/device |
| REL release | P009-P011,P232-P245 | BLOCKED | No local SDK; CI evidence exists |

Counts this pass: applicable requirements 17; verified 0 at Android level; implemented-unverified 16; blocked 1 (REL local). Do not interpret JVM pass as Android verification.
| TRANSFER ledger (downloads + imports) | Phase 02 | IMPLEMENTED_JVM_VERIFIED | Shared TransferRepository used by ModelDownloads/ModelImport; TransferIntegrationTest; device unverified |
| IMG on-device image + keyframe animation | owner request 2026-12-04 | IMPLEMENTED_HOST_VERIFIED | stable-diffusion.cpp 5fdf590 + SDXS-512 Q8_0 via JNI (HostImageTest: txt2img, seed determinism, img2img keyframes, cancel); GIF encoder checked by JDK decoder; device unverified (B2) |
| IMG2 picture model picker + Wan 2.1 text-to-video | owner request 2026-12-04 | IMPLEMENTED_HOST_VERIFIED | SDXS, SD-Turbo, SD 1.5, Wan 2.1 (3 files incl. safetensors VAE) via NativeImage.load(roles…) / generateVideo; HostImageModelsTest all PASS (MODEL_COMPATIBILITY.md); phone untested |
| MODELS2 LFM family, quant variants, streamed big models | owner request 2026-12-04 | IMPLEMENTED_HOST_VERIFIED (7 of 24 run) | 33 text models; streamed mode (mmap, no repack) proven under a 1.5 GiB cgroup with an 8B model; streamed catalogue models themselves not run |
| TEST APK testing engine (Shizuku/ADB shell, Accessibility, UI Automator, logcat) | Stage T (T01–T11) | IMPLEMENTED_HOST_VERIFIED | Policy, UI analysis, diagnostics, explorer, reports: ApkTestingTest 51 (simulated device); ApkInspectorTest 24; ArtifactDownloadTest 11; TestingWiringTest 12; APK builds; Robolectric screenshots of the Testing page. Real phone not yet tested (DEVICE_TEST_PLAN Stage T) |
