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