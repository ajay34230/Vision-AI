# SECURITY.md

## Threat model (initial)
- Archives: path traversal, unsafe ZIP entries, duplicate resources, oversized expansion.
- Model files: checksum mismatch, unsafe header, path traversal, unverified weights.
- Network: cleartext restrictions, redirect validation, credential leakage, policy bypass.
- WebView: local-only preview, JS opt-in, no native bridge.
- Agent: workspace confinement, approval, backup, no arbitrary execution.
- Credentials: session-only by default; no secrets in logs/repo.

## Current status
Static audit pending (P016, P206-P211). No real secret scan performed in this pass.
## Permissions added 2026-12-03
- FOREGROUND_SERVICE, FOREGROUND_SERVICE_DATA_SYNC: only for user-started model downloads (TransferService, not exported).
- POST_NOTIFICATIONS: transfer progress notification; requested once, optional.

## GitHub token (2026-12-04)
- Sent only to https://api.github.com (fixed host, redirects off). Session-only by default; "Remember" stores it AES-GCM-encrypted with a non-exportable Android Keystore key; "Forget token" deletes it. Never written to project files, logs or sync records.
- Sync never uploads secret-like files (local.properties, .env*, *.jks/*.keystore/*.p12/*.pem/*.key, id_rsa*, google-services.json, names containing "secret") or build/tool folders, and never overwrites them from GitHub. Every upload is listed and confirmed first.
- GitHub coder: the task, a repository file map and the contents of files being edited are sent to the team models (on-device, or the configured provider unless local-only mode is on, in which case online routes are refused). Model output is parsed as edit text only, never executed. Edits are limited to syncable text files and `.github/workflows/*.yml`; secret-like files are refused. Every push needs approval of the shown diff (CI fixes too, unless the owner turns that off), and pushes go to a new branch only, never the base branch. Only the tail of a failed CI job log is sent to the model.
- Connect by address: only github.com addresses are accepted; the token typed there is the same session token (sent only to api.github.com, stored only if "Remember" is ticked). In repository chat, questions read files and send excerpts to the team models but change nothing; changes still need diff approval before any push.
- Agent internet (opt-in): search words and page addresses are chosen by the model and may contain names from the code; they go to DuckDuckGo and the sites. HTTPS only, no local/private addresses (checked on every redirect), size and time limits; page text is untrusted reference, never executed. Allowed in local-only mode only because the owner turned it on explicitly.
- Per-area internet switches (chat, Team, GitHub coder) are independent; each is off until confirmed. Pasted links and "search for" requests in chat are sent to the sites/DuckDuckGo only when chat internet is on. Web notes are stored in app-private storage (not backed up), contain web-derived AI text, and are always given to models as untrusted reference.
- Autopilot (opt-in, confirmed): replaces the owner's approval for pushes to a new branch, CI fixes and agent edits/batches; every automatic approval is logged. Hard limits stay: never the base branch, never merge, never delete projects, token only to api.github.com.

## App testing engine (2026-12-04)
- Shell access only through Shizuku, which the owner installs, starts and approves; no root. Commands are argument lists run without a shell (no pipes, redirection or substitution), limited to a list of testing tools (pm, am, cmd, input, screencap, uiautomator, logcat, dumpsys, monkey, …), checked again inside the shell service, with timeouts.
- Apps the engine may change without asking: only the chosen test target. Changing any other app (uninstall, clear data, stop, grant) always asks the owner in a dialog — never answered by autopilot; no answer in 5 minutes means no. Vision, Shizuku, Android system and Play components can never be uninstalled, cleared or stopped. Temporary files are limited to /data/local/tmp/vision_*.
- The accessibility service acts only during a run started on the Testing page; it reads the window being tested and keeps nothing.
- Reports, screenshots and logs stay in Vision's private storage until the owner exports them. Screenshots and logs of the tested app can contain personal data: test with test accounts.
- Explain with AI sends the issue, its log and nearby source lines to the Expert model (on-device only when local-only mode is on). Fix and retest sends them to the GitHub coder's models and the fix to GitHub; the built APK is downloaded only from GitHub's artifact storage (the token is never sent there; other hosts refused; 500 MB cap).

## Release signing key (2026-12-04)
- One permanent key (RSA 4096, PKCS12, alias `vision-release`, SHA-256 `7F:0D:93:85:CF:64:7D:3D:C1:E7:52:9F:26:50:B1:5E:70:6E:50:E5:CA:FA:49:D2:C2:97:55:1A:76:1E:18:E8`) signs every release so updates install over earlier versions.
- The key and password are never in the repository (`*.jks`, `*.keystore` ignored). Gradle reads them only from `VISION_KEYSTORE_FILE` / `VISION_KEYSTORE_PASSWORD` environment variables; the `Signed release APK` workflow decodes the `VISION_KEYSTORE_BASE64` secret into the runner's temp folder and deletes it after the build.
- The owner keeps the only backup. If the key is lost, existing installs cannot be updated (uninstall needed); if it leaks, others could publish updates that install over Vision.
