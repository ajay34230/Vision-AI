# Vision AI: offline, private on-device LLM chat for Android

Vision is an open-source Android app that runs large language models (LLMs) fully on your phone with llama.cpp and GGUF
models. No cloud, no account, no tracking. Chat offline, generate images on-device with Stable Diffusion models, and
optionally pool several phones on your Wi-Fi to run a bigger model.

- **Offline AI chat for Android**: Qwen, Gemma, LFM2 / LFM2.5 and OLMoE GGUF models, quantised (Q4_K_M, Q8_0).
- **On-device inference**: llama.cpp (ggml) runs on the ARM64 CPU; replies stream and can be stopped.
- **Private by default**: local-only mode; the app ships no analytics or crash-reporting SDK.
- **Image generation on phone**: Stable Diffusion, SDXS, LCM and Wan video models, via stable-diffusion.cpp.
- **Phone cluster (Wi-Fi)**: split one model across a master phone and worker phones with ggml RPC (protocol 7).
- **Developer tools**: project agent, code edits with diffs, GitHub sync and build workflows.

Search keywords: on-device AI, local LLM, offline AI chatbot, llama.cpp Android, GGUF, run LLM on phone, private AI,
Android LLM app, local AI, LLM inference on mobile.

Suggested GitHub settings (repository owners can paste these in *Settings > General* and *Topics*; the API used by the
maintainers cannot write them):

- Description: `Offline, private AI chat for Android. Run GGUF LLMs (Qwen, Gemma, LFM2.5, OLMoE) on-device with llama.cpp, plus image generation and Wi-Fi phone-cluster inference. No cloud, no account.`
- Topics: `android`, `llama-cpp`, `llamacpp`, `on-device-ai`, `on-device-llm`, `local-llm`, `local-ai`, `offline-ai`, `private-ai`, `llm-inference`, `gguf`, `android-llm`, `llm-android`, `mobile-ai`, `offline-llm`, `ai-chat`, `stable-diffusion`, `phone-cluster`

## FAQ

**Does it need internet?** Only to download models once. Chat and images run on the phone afterwards.

**Which phones?** ARM64 Android phones. Free RAM decides which models fit; the Model Hub shows a fit label per model.

**Is my data sent anywhere?** No. Local-only mode blocks provider calls; the app ships no analytics SDK.

**Is it on the Play Store?** No. Build from source (see below), or install a release APK once one is published.

**Which license?** Third-party components and model licences are listed in `OPEN_SOURCE_REUSE.md`.

# Vision Developer prototype

> **Current status (2026-12-03, branch `vision-completion`).** The sections below are a version history; where they
> conflict, this note and `MODEL_COMPATIBILITY.md`, `PROGRESS.md`, `TEST_REPORT.md` win.
> - Native runtime: llama.cpp **b10000** (`47a39665`), ARM64 CPU. The debug APK with `libvision_llama.so` builds
>   locally; it has **not** been run on a phone yet (BLOCKERS B2).
> - The same JNI bridge runs real inference on an x86_64 host (`scripts/host-native-test.sh`) with all 7 catalogue
>   models up to 2B: Qwen2.5-Coder 0.5B/1.5B, Qwen3.5 0.8B/2B, Gemma-3-1B, LFM2-1.2B and DeepSeek-R1-Distill-1.5B.
>   Host speed is not a phone benchmark.
> - Replies stream; Stop works; inference settings persist; truncated replies are marked in chat and refused for edits.
Open this directory in Android Studio with JDK 17, Android SDK 35 and Gradle 8.9. Sync then run or Build APK(s). Alternatively use installed Gradle 8.9: `gradle :app:assembleDebug`. No wrapper binary included. APK output: app/build/outputs/apk/debug/app-debug.apk. Not compiled in this environment.
Download upstream ECC from https://github.com/affaan-m/ECC/archive/refs/heads/main.zip and select Import ECC ZIP in the app. This prototype imports reference Markdown; it does not run ECC hooks or perform autonomous coding. Respect upstream licenses before redistribution. This is an independent prototype, not an official ECC app.

## v0.2.0
Configure an HTTPS OpenAI-compatible chat completions URL (including full path), model ID and your own key. Confirm before sending selected ECC content to that provider. Key is not persisted by the app. Use the private workspace editor to save and open text files manually. No automatic code execution, offline inference or APK generation yet. A GitHub Actions workflow is provided for building the debug APK after uploading the project to a repository. Workflow has not been run.

### Guided agent (v0.3.0)
Configure an HTTPS OpenAI-compatible provider, describe the task, create a plan, enter a relative workspace file path, propose an edit, then review and approve it. Existing file contents and selected reference text are sent only after confirmation. Approved edits are backed up under .vision/backups and logged in VISION_PROGRESS.md. Plans are session-only. No executable commands are run. Actual ECC archive and Android device validation remain outstanding.

## Multi-file agent (v0.4.0)
1. Configure a trusted HTTPS OpenAI-compatible chat completions endpoint, model identifier and optional session-only key.
2. Describe a task and enter one relative source file path per line in Batch (up to 12). The order entered is the processing order.
3. Choose **Agent: start multi-file batch** and review the scope and data disclosure. Approval allows the agent to replace only those files, without asking for each individual replacement. The provider receives your task, reference instructions and relevant approved source contents.
4. Pause between operations, view saved batch progress, or resume after failure with the same endpoint/model. A provider request in flight may finish before pause takes effect. Credentials are not persisted in the batch state.
5. The private `.vision/BATCH_PROGRESS.md` report and `.vision/batches/` backups are retained. Discard does not revert completed files. A new batch cannot replace an unfinished checkpoint without discarding it.

Run core tests with `bash scripts/test-core.sh` using Java 17. These tests use synthetic archives and simulated providers. No APK build or actual Android execution has been verified. Batch completion means files were written, not that the generated software compiles, passes tests or is safe to publish. The actual upstream ECC archive still needs to be imported and verified.

## v0.5.0 — Local AI connection and model library

This release provides a **local-only client for a separately installed on-device inference server**, not embedded llama.cpp. No model weights or native runtime binaries are bundled. Cloud requests require HTTPS; local mode allows only `http://127.0.0.1:<port>/v1/chat/completions`, bypasses proxies, disables redirects, and never retries against a cloud provider. The selected provider is captured when a request is approved; a mode change affects subsequent requests only. The Android network security config limits cleartext to the literal loopback host. The local server itself must be trusted; the client cannot guarantee that the server does not forward data. Use a server API key to restrict access by other apps on the phone.

### Model library

Open **Offline model library / device check**. It reports physical RAM, currently available RAM, internal storage and supported ABIs. Thresholds are conservative heuristics, not measured model limits. Both catalog entries are official Qwen Apache-2.0 Q4_K_M model files, with download URLs and published SHA-256 values checked on the upstream model pages:

- https://huggingface.co/Qwen/Qwen2.5-Coder-0.5B-Instruct-GGUF/blob/main/qwen2.5-coder-0.5b-instruct-q4_k_m.gguf (~491 MB)
- https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/blob/main/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf (~1.12 GB)

Download opens the official URL in the browser, which owns download progress and storage. Then select **Verify downloaded GGUF** for the corresponding entry and pick the downloaded file via Android's file picker. Verification streams the data, checks the GGUF magic/version and compares the published SHA-256. It does not copy, register or load the file; the server must access the same verified bytes separately. The app does not persist a model URI or claim that a checksum match proves safe execution. If upstream replaces the file, the pinned hash will fail until the catalog is reviewed and updated. The 3B Qwen2.5-Coder variant is omitted because its model card has a different research licence. Review all third-party licence terms before distribution.

### Developer setup (separate Termux runtime, not a bundled production feature)

Upstream Android instructions: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md . Use a trusted Termux installation. In Termux, install the required build tools (`pkg install git cmake clang make`), clone the upstream llama.cpp repository and build a server using the upstream instructions for the selected revision. Example for a revision providing the `llama-server` target:

```sh
git clone https://github.com/ggml-org/llama.cpp.git
cd llama.cpp
cmake -B build -DCMAKE_BUILD_TYPE=Release -DGGML_OPENMP=OFF -DLLAMA_BUILD_SERVER=ON
cmake --build build --target llama-server -j2
# Set up shared storage access with termux-setup-storage if needed, then
# copy the verified model from Downloads into Termux's home directory.
# Set a private API key, replacing the example placeholder.
./build/bin/llama-server -m "$HOME/qwen2.5-coder-0.5b-instruct-q4_k_m.gguf" --host 127.0.0.1 --port 8080 --alias local-model -c 4096 --api-key 'REPLACE_WITH_YOUR_PRIVATE_KEY'
```

Exact build flags and server executable may vary with upstream releases; this command has not been run on a phone here. Do not bind to 0.0.0.0. Open Vision Developer, enable **Local-only AI**, enter the matching API key and model alias and choose **Test configured model**. It reports elapsed wall time for a small prompt, not token throughput. If the trusted local server is running entirely on-device, no cloud inference is required. After downloading and building, test in airplane mode (loopback remains available). Small models may fail larger coding tasks or context limits; use smaller tasks and a smaller reference set. Local mode reduces ECC reference budget, not total context, and no model can be considered device-tested yet.

### Validation and outstanding work

`bash scripts/test-core.sh` runs five JVM suites; the new offline suite tests URL restrictions, actual loopback HTTP POST against a mock server, rejection of redirects/errors, memory/ABI/storage rules and synthetic GGUF verification. No Android SDK, Gradle or NDK is available in this environment; Android compilation, real model download/checksum validation, Android network policy behavior, memory profiling, and actual inference remain unverified. The upstream ECC archive remains unbundled. Next: pin and integrate an audited native llama.cpp Android/JNI runtime, test on physical ARM64 phones, add persistent managed model storage and benchmark token throughput, then compile an APK.

## v0.6.0 — Embedded inference integration (source prototype)

This section supersedes older instructions about requiring an external server. The default native build is ARM64 CPU-only. It is not compiled or tested on Android yet. The JNI implementation targets llama.cpp b6500, exact commit `a7a98e0fffed794396b3fbad4dcdbbc184963645` (https://github.com/ggml-org/llama.cpp/releases/tag/b6500). The older tag was selected for a stable, documented API, not because it is the newest or security-audited version. Review upstream security fixes before release.

### Build on a network-connected machine

Install JDK 17, Gradle 8.9, Android SDK platform 35 and build tools 35.0.0, NDK 27.2.12479018 and CMake 3.22.1. From the project root:

```sh
bash scripts/test-core.sh
bash scripts/fetch-llama.sh
gradle :app:assembleDebug
```

Alternatively use the included GitHub Actions workflow in a repository you control. The workflow fetches the pinned source and includes its MIT licence in Android assets. It has not been run in this session. The APK path after a successful build is `app/build/outputs/apk/debug/app-debug.apk`. `gradle -PwithoutNative :app:assembleDebug` is an explicit external-server-only fallback build. No source or binaries are downloaded at runtime by the JNI bridge. Check 16 KB page compatibility and all native dependency notices before release. Flexible page-size support is requested but not verified.

### Use after successful build

1. Open the offline model library and download an official catalogue model through the browser.
2. Choose Import verified GGUF; select the downloaded file. A second private copy is created after SHA-256 and GGUF verification. The original download remains under your control; enough free space for both copies is required.
3. Select Load installed model. The file is reverified before native loading; RAM checks are conservative heuristics. The app selects the embedded-only route. No separate server or internet is required for this path once the model is installed.
4. Configure context (512–8192 tokens), maximum response (32–2048 tokens, less than context), and CPU threads (1–8). Defaults: 4096, 1024, 2. These are session settings, not persisted. Test a simple prompt first. The native context is recreated per request; weights remain loaded.
5. Use chat, planning and approved multi-file agent operations through the same model route. Prompts exceeding context, cancelled responses and output-limit truncation fail rather than being applied as edits. The current interface is not streaming; cancellation takes effect at decode checks, not during loading. Small models may fail structured edit tasks.
6. Last embedded benchmark displays output tokens and elapsed time including prefill/context setup; not a device benchmark suite or pure decode rate. Unload or delete private model copies using the controls. Separate loopback server support remains optional.

### Limitations and release gates

- Native API checked against the b6500 published example; actual C++/NDK link and runtime not verified. Only JVM mock backend and synthetic model fixtures tested. No APK produced here. No real GGUF, upstream ECC archive or llama.cpp sources are included in this ZIP.
- No GPU/NPU acceleration, streaming, persistent settings, background generation service, or lifecycle stress testing. On Android process death, load the model again. Cancellation does not interrupt the external HTTP provider. Memory estimates do not guarantee successful inference.
- Next validate CI APK and real phone inference (including memory pressure, cancellation, non-ASCII input, context overflow and repeated model switches). Then implement sandboxed preview and build/test tools. Ads, GitHub integration, full ECC runtime adaptation and generated app monetization remain pending.

## v0.7.0 — Project preview, validation and export

Choose **Suggest website files** (or manually enter one relative file per line), set an HTML entry such as `index.html`, and review the approved scope. **Validate website references** scans quoted HTML src/href and CSS url() references; this is a heuristic and misses dynamically generated references, unquoted attributes, JS syntax errors, CSS imports, and other semantic issues. **Preview website** displays a bounded immutable snapshot of the approved files in a WebView with a randomized HTTPS virtual origin. JavaScript is off by default; enable only for trusted generated code. No native JS bridge is exposed. File/content access, network loads, form submissions, pop-ups, device permissions and external navigation are restricted; CSP further limits resource loading. This is not a hardened OS sandbox and the restrictions have not been verified on a phone. Do not preview untrusted scripts or secrets. Local storage, external CDN assets, service workers and network APIs are intentionally unavailable. Actual local resource loading with network blocking must be tested on Android. Closing the preview displays captured console and loading diagnostics. **Use diagnostics in next agent task** prepares a reviewable repair prompt; it does not send the prompt or modify files automatically. Approve a normal agent edit or batch to apply repairs, then preview again.

**Suggest export files** lists up to 100 candidate files; review the exact selection and choose **Export selected project ZIP** to save with the Android document picker. The immutable snapshot is limited to 1 MB per file and 12 MB total. Hidden files, common credential names, keystores, build outputs and agent checkpoints are excluded. This is not a comprehensive secret scanner; review all selected contents. Some legitimate project configuration (e.g., gradle.properties) is excluded and may need to be recreated manually. No files are uploaded. Interrupted export can leave a partial destination file; retry with a new filename. **Check Android project structure** scans the selected files for conventional Gradle scripts and module manifests without executing them. This is not a compiler or an APK generator. Native Android compilation of generated projects remains pending.

### Device acceptance checklist (not yet run)

- Build the APK using the existing CI workflow; confirm install and startup on ARM64 Android 8+ (API 26) and current Android.
- Save index.html, a CSS file and a JS file. Verify local resources load, JavaScript off by default, then enable trusted JS and check the console after closing.
- Attempt external URLs, file/content URIs, network fetches, forms, popups and device permission requests; confirm no network traffic using an independent monitor. Include WebRTC and DNS tests before claiming sandbox isolation.
- Verify missing resource diagnostics; prepare a repair task, approve an edit, then revalidate.
- Export only approved files, inspect ZIP, cancel picker, simulate storage write failure and rotate activity while picker open.
- Test actual inference, memory limits and the original ECC archive. No Android build or runtime test has been performed in this environment.

Seven JVM suites now pass, including 60 project-tool checks. Java parsing is not Android API type checking.

### v0.8.0: Android project creation and reviewed build handoff
1. Enter a new Android project folder (e.g. `my-app`). Tap **Create Android Java/Kotlin starter**, enter a display name and application ID, and choose Java or Kotlin. Six files are created under `projects/<folder>/`; existing project folders are not replaced. The selected file list is also suggested for the agent batch; review it before starting.
2. Edit files or use the existing agent. Tap **Suggest Android build files**, review the scope and remove personal information or embedded secrets. Tap **Export reviewed Android build kit (APK/AAB CI)** and choose a ZIP destination. Only selected files within the project are exported, with project prefix removed. The application inserts a fixed manual CI workflow and instructions.
3. Review all sources and build scripts. Extract to a fresh isolated GitHub repository (private if needed), with no secrets or signing keys; commit including `.github`, manually run **Reviewed Android build** in Actions, and download the `android-build` artifact on success. This uses network and may count toward GitHub usage limits. Alternatively use a trusted SDK 35 / Gradle 8.9 / JDK 17 environment. No Gradle wrapper is bundled. The debug APK is for testing; release AAB from the template is unsigned. Review current Play Store requirements separately.
4. If the build fails, sanitize logs, paste into **Analyze pasted Gradle build errors**, review the local heuristic report, then use **Use diagnostics in next agent task** and explicitly approve file edits. Do not paste credentials; redaction is incomplete. The app never runs or uploads Gradle scripts automatically. A hosted CI runner is not a security sandbox for malicious code; use reviewed projects only. Workflow action tags are not immutable pins.

Verification: eight JVM suites passed; Android runtime and actual APK/AAB compilation remain unverified. See PROGRESS.md and TESTS.txt.

## v0.9.0 — GitHub and local project checkpoints
1. Export a reviewed Android build kit, inspect its code and dependencies, and upload to a fresh isolated GitHub repository without secrets. The app provides a browser shortcut; it does not push or clone files. Use Actions in the browser to manually run the workflow. GitHub usage limits and charges may apply.
2. Enter owner/repository and optionally a short-lived fine-grained personal access token restricted to the selected repository with Actions: read and metadata access. Do not use a broad write token. The token is kept only in the current activity, excluded from saved UI state, never passed to the AI provider, and clearable. Explicit online confirmation is required for API reads, even in local-only AI mode. No OAuth sign-in is implemented.
3. Request recent builds and copy the run ID into the run field. List jobs and copy a job ID to retrieve its log. Log retrieval is limited to 2 MB; triage scans only a bounded portion and secret redaction is incomplete. Review it before any model request. If a download redirect uses an unknown host, use the browser instead. Results are first page only.
4. List artifacts for the run, then open the run page in the browser and sign in to download an artifact before expiration. The direct artifact browser shortcut is optional; use the run page if it fails. No archive auto-extraction, install or signature validation is performed. APKs are debug builds; AABs need separate release signing. Official docs: https://docs.github.com/en/rest/actions/workflow-runs ; https://docs.github.com/en/rest/actions/workflow-jobs ; https://docs.github.com/en/rest/actions/artifacts ; https://docs.github.com/en/actions/how-tos/manage-workflow-runs/download-workflow-artifacts .
5. To save a local checkpoint, review the approved project scope and choose a unique name (letters/digits/underscore/hyphen, max 64). It stores a private bounded ZIP of selected files, not Git history. Inspect a saved UTF-8 file, then restore with explicit confirmation. A changed current file is backed up before restoration; if the file changed after preview, restoration is refused. Existing checkpoints can be deleted with confirmation. Limits: 30 checkpoints including backups, 100 files and 12 MB uncompressed per snapshot. No whole-project transaction, binary restore or branch/merge support. Secret filename filtering is incomplete; review scope. Checkpoints disappear if app data is cleared.

Verification: JVM path/size/redirect checks and local checkpoint tests, no live GitHub API test or Android build. Manual browser downloads, not integrated artifact downloading. v0.9.0 is uncompiled source; actual upstream ECC archive not bundled. The app's own CI now runs only manually with read-only contents access and checkout credential persistence disabled.

## v0.10.0 — Native studio interface

The original Java Android Activity now hosts eight connected pages: Home, Agent, Files, Models, Build, GitHub, Skills and Results. Navigation uses a horizontal strip on narrow displays and a sidebar at 720 dp or wider. The Activity handles orientation and screen-size changes to preserve in-memory fields during reflow; Android process death still loses session-only state.

- Light/dark palette stored in private preferences; switching does not recreate the Activity or save API credentials.
- Short page fade animations respect the platform animator setting. Buttons have touch feedback. The status area displays real batch file counts, with a shortcut to the latest output. Results are not a persisted chat history or streamed tokens.
- Source editor has a monospace font and unsaved-text replacement confirmation. File selection does not open or overwrite files. Saving over an unopened or externally changed file requires confirmation, and the file is rechecked before writing.
- Skills search is case-insensitive, with 60 entries per page; selection survives filtering within the session. Imported skills remain untrusted text.
- Existing model library, project tools, GitHub read-only client, native build configuration and previous core engines remain available. The model library still uses a dialog. No external dependencies were introduced.

Run `bash scripts/test-core.sh` and `java scripts/ParseJava.java app/src/main/java` to reproduce host checks. Android UI is not runtime-tested. The JDK parser validates syntax only, not Android API/resource types.

### Android acceptance checklist (not run)

1. Compile via the existing reviewed CI workflow; install debug APK on a test device. Check phone width and tablet width, light/dark, rotation, system bars and keyboard resizing.
2. Navigate through all pages while preserving task, selected skills, unsaved editor text and session credentials. Test output shortcut and accessibility font scaling. Confirm process death clears credentials.
3. Import a real ECC archive, search/select across pages, connect a test provider and run a batch. Verify progress never describes compilation as completed.
4. Verify file selection does not overwrite an editor; confirm open/copy warnings and changed-target overwrite protection. Exercise checkpoint restore, preview/export, GitHub and model load/unload.
5. Review Android UI rendering, memory and native build on actual hardware before release.

AdMob integration, generated-app monetization, streaming chat history, syntax highlighting, system notifications, actual APK compilation and Play Store release remain pending. This package does not bundle upstream ECC or llama.cpp source/model weights.

## v0.11.0 — Optional demo advertisements and generated-app monetization

The standard build remains ad-free, with no Google advertising dependencies. An optional debug-only variant uses pinned Google Mobile Ads (legacy) 25.5.0 and UMP 4.0.0, sample app/banner IDs and separate application ID `dev.vision.mobile.adtest`. It is not intended for distribution or revenue. No live ad units, rewarded ads, native feed ads, subscriptions, payments, or revenue-sharing backend are included. Release variants are disabled when `withTestAds` is present.

Build the ordinary APK with `gradle -PwithoutNative :app:assembleDebug` for initial UI testing without native inference (or fetch llama.cpp and omit `withoutNative`). Build the optional demo variant with `gradle -PwithoutNative -PwithTestAds :app:assembleDebug`. The manual `Android demo advertisement build` GitHub workflow is provided for the latter; it deliberately excludes native inference. Neither build has run here. Do not publish the demo variant. Both commands require SDK 35, Gradle 8.9, JDK 17 and dependency downloads. No wrapper is bundled.

In the demo variant, Home contains a session-only opt-in and a manual request button. It checks validated connectivity, foreground state, local-only mode and busy state. Consent information is refreshed before requesting a banner; errors fail closed. If the demo UMP app has no usable message, the request may fail. Returning from a consent UI that pauses the activity may require another request. Explicit requests are capped at three per activity instance with a two-minute minimum interval. A banner is removed within 60 seconds or on navigation/pause/opt-out/eligibility loss; these are app request controls, not guaranteed impression counts. SDK internal requests or initialization already started cannot necessarily be cancelled; use the standard ad-free APK for strict offline use. No SDK initialization or ad request is explicitly invoked by the app before opt-in, but SDK startup components and network behavior must be inspected on device. The manifest requests removal of AD_ID and delayed app measurement initialization; inspect the merged manifest to confirm. Privacy options are accessible when required by UMP. No app data is intentionally attached to ad requests.

In Build, choose Generated app monetization guide. Default is ad-free. For an optional user-owned account, enter public AdMob app/unit IDs and affirm ownership/authorization. The app checks syntax and publisher prefix and creates a local text guide only; it does not verify actual ownership, inject SDKs or alter generated code. Review test ads, consent, app-ads.txt, store Data safety, age audience, readiness and placements before production. Developer retains their own publisher revenue. No Vision ad ID is inserted. A shared revenue program requires separately verified publisher authorization, contracts and payout/accounting systems.

References: https://developers.google.com/admob/android/quick-start ; https://developers.google.com/admob/android/privacy ; https://developers.google.com/admob/android/banner ; https://support.google.com/admob/answer/14538460 . Versions pinned for this prototype, not a claim of compatibility. No policy approval is implied.

## v0.12.0 — First APK readiness and targeted audit

The current release is still source-only. Two independent jobs in `.github/workflows/android.yml` now build the **core APK** (without embedded llama.cpp or advertising SDK) and **native APK** (ARM64, no ads). The existing demo ad workflow is separate. The core job can succeed even when the native dependency fails. Each job checks the debug signature; the native job checks the packaged shared library as well. CI has not been run in the available environment.

### Build the first APK using GitHub
1. Create an empty repository you control, preferably private. Extract the ZIP and commit the project contents, including hidden `.github/workflows/` and `.gitignore`. Do not upload API keys, model files, or credentials. Review the code first.
2. Open the repository's Actions tab, select **Android debug build**, then **Run workflow**. The workflow must exist on the default branch and Actions must be enabled. No AI provider credentials are needed to compile.
3. Open the completed run and download `vision-core-debug-apk` first. Extract its `app-debug.apk`; install it on a test device. `vision-native-debug-apk` is a separate artifact with embedded inference if the job succeeds. Do not confuse a signature check with functional testing. Debug signing keys from different build jobs may differ; export workspace files before uninstalling an old version.
4. Follow `DEVICE_TEST_PLAN.md` and save the build logs if anything fails. The core build can use online APIs or a trusted external loopback server, but cannot run embedded inference.

For a local build with JDK 17, Gradle 8.9, Android SDK 35 and build tools 35.0.0 installed, run `bash scripts/build-debug.sh core`. Use `bash scripts/build-debug.sh native` after installing the pinned NDK and CMake. Neither script has been able to compile an APK here. No Gradle wrapper is included.

### Audit fixes
- Guided file edit proposals retain the original file contents (or absence) and reject an apply if the file changed since generation. Batch checkpoint protection remains in place.
- ECC import accepts root-level resources and one enclosing folder; rejects unsafe names and duplicate normalized resource names, caps overall decompressed bytes at 256 MiB (even ignored entries), and retains the per-resource/Markdown limits. A real ECC archive may exceed these limits; validate before increasing them.
- OpenAI-compatible completions must return `finish_reason=stop`; missing, length-limited, filtered or tool-call responses fail closed. This deliberately narrows provider compatibility. Actual provider response parsing is not Android-tested.
- Home displays whether the embedded native library is available. This is not a model performance test.
- All 12 host JVM suites passed, including 23 new targeted checks; Java syntax and XML/YAML parsing passed. The audit is not exhaustive, Android API type checking, dependency vulnerability scanning and device testing are still outstanding.

## v0.13.0 — Premium interface refresh
This revision focuses on the actual native Java UI, not new agent capabilities. The default theme uses midnight navy, mint accents, gradient hero, spacious cards and a vector launcher mark; a light theme remains available. Home includes a quick-start draft and four editable prompt templates. Nothing is transmitted by choosing a template or continuing to Agent; existing explicit provider and file-change approvals remain required. On phones use the bottom Home / Agent / Files / Models / More navigation; More opens Build, GitHub, Skills and Results. Tablets at 720 dp or wider retain all eight destinations in a side rail. Page scroll positions are retained in the current activity and transitions respect the system animator setting.

The Agent page mirrors the latest workspace output (not a persistent chat transcript, and not streaming); long output is clipped in the preview only, with full output preserved in Results. The code editor shows line and character counts and an unsaved-change indicator. Project explorer supports filename/path search with explicit file selection and opening. Model library uses a hardware summary and model cards with estimated device fit, not a measured performance guarantee. The header shows current status and real batch progress, not fake completion percentages. All previously implemented engines, model catalog, build workflows and ad controls remain unchanged.

Validation: all 12 JVM suites passed; the UI helper suite now has 91 checks (52 added). Java and XML syntax were checked, not Android type checking or rendered UI. No Android SDK/NDK/Gradle is available here, so no APK, screenshots from a running app, or real-device animation/layout checks. See DEVICE_TEST_PLAN.md before claiming a production-quality interface.

## v0.14.0 — Premium UX, chat and model downloads

- **Conversation:** Agent offers a private single-thread chat history, up to 24 completed user/assistant turns, with six recent turns inline and a full history viewer. Turn storage is on by default and can be disabled or cleared. Reusing previous turns is off by default; enable it and explicitly approve each provider request. History is stored in app-private files, not encrypted separately. Never enter passwords or keys in chat text. Agent plans and file editing remain separate workflows.
- **Streaming:** Optional OpenAI-compatible HTTP SSE chat, requiring a successful `stop` finish reason and `[DONE]` event. Unsupported, interrupted or filtered streams fail without committing the incomplete reply. Disable streaming if a provider does not support this format. Embedded llama.cpp inference remains non-streaming. The response stream does not execute tools or edit files.
- **Editor:** Monospace source editor with display-only lexical syntax colors and a line-number gutter, horizontal scrolling and bounded visible height. Highlights are limited to 100,000 characters / 6,000 tokens and are not a compiler or full language parser. Expand folders or search project paths; unsaved text replacement requires confirmation.
- **UI:** Real batch file progress timeline, first-run three-step onboarding, Settings workspace, session-only activity notices and Android 12+ branded system splash. English/Hindi navigation and common control labels persist; technical dialogs, errors and some controls remain English.
- **Model downloads:** Model hub uses Android DownloadManager with official catalog URLs, Wi-Fi-only transfers, system-managed progress, cancellation and separate verified import. The app remembers download IDs. Two copies need sufficient free storage during import; remove the downloaded copy after verifying if desired. Downloads may continue when the app is closed. Catalog checksums and model vault verification still apply; no automatic execution or cloud fallback.
- **Validation:** 13 host JVM suites passed, including 40 new PremiumCore checks (history, tree, translation, editor tokens, progress and SSE framing). Android source syntax and XML/YAML checked. No Android SDK/NDK/Gradle here, no actual APK, no UI rendering or real provider/download testing, and no original ECC bundle. See DEVICE_TEST_PLAN.md for runtime acceptance steps.

## v0.15.0 — Agent directory and resumable Model Hub
- Models / Agent → Choose or download local model. Selecting absent supported weights prompts download/resume; installed selection verifies and loads through existing embedded engine. Missing embedded selections in chat, test, plan and batch routes also prompt selection. Downloading does not itself load the model; tap Use installed model afterwards.
- Models → Android & iPad coding agents: nine external app/source links, platform, requirements and copy-link actions. The directory is not a runtime/plugin integration. Store compatibility, account and subscription requirements depend on publishers. PocketCode is development-stage source; Kestrel iPad support not verified. Android cannot install iPad apps. No arbitrary APK downloads or silent install permissions.
- Managed Q4_K_M weights: Qwen2.5 Coder 0.5B (~491 MB, 3 GiB RAM/1.5 GiB available), 1.5B (~1.12 GB, 5/3 GiB), 7B (~4.68 GB, 12/7 GiB). Qwen2.5 Coder 3B (~2.1 GB, 8/4 GiB) is listed with official link but excluded from managed use because publisher labels it Qwen Research licence. All figures are conservative estimates, not device benchmarks. ARM64, Android 8+ and native build required; storage recommendation includes 512 MiB overhead, CPU backend. Larger models may be too slow for agent tasks. No cloud fallback for local inference.
- Wi-Fi-bound HTTPS transfers to official HF/CDN domains; one active transfer, persisted partial weights, Range resume, restart if server ignores Range, SHA-256 and GGUF verification, atomic install. Pause/cancel requests take effect at read boundaries (up to 15-second network timeout); verification cancellation may wait for hashing. Cancel clears partial files, not installed copies. Retry reuses partial file unless invalid. After process termination reopen Model Hub and manually resume; no guaranteed foreground/background service. Failed messages are session-only; partial bytes survive. No automatic retries or cellular switch. Old DownloadManager records may be imported if complete, or explicitly removed to start a new managed download. Storage checks are advisory; exact available memory can change.
- Model sources: https://huggingface.co/Qwen/Qwen2.5-Coder-3B-Instruct-GGUF and https://huggingface.co/Qwen/Qwen2.5-Coder-7B-Instruct-GGUF (model cards / single-file GGUF pointer SHA-256 checked Dec 3 2026). Prior 0.5B/1.5B metadata retained.
- No native APK, real model inference or external apps tested. No ECC archive bundled. Android compile/device validation remains required.
