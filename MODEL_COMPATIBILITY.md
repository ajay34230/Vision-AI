# MODEL_COMPATIBILITY.md

## Catalog
- 9 built-in catalog records from v0.16.0 work.
- Custom GGUF import supported with user-provided SHA-256 and license acknowledgment.

## Verification status
- Metadata/hash: JVM tests pass.
- Download/import: JVM/unit logic only.
- Native load/generation: BLOCKED (no NDK/device).
- Compatibility matrix by architecture and device: pending.