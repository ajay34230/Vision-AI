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
