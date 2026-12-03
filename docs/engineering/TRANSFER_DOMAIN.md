# Transfer domain schema and legal transition table (P044)

Status: design baseline for Stage C. This document defines the durable transfer
domain used by model downloads, custom GGUF import and future export/upload
work. It is a specification only; it does not change runtime behavior.

## Scope

A transfer moves bytes from a trusted source into private app storage, verifies
them, and atomically installs them. Transfers are never executable code. Every
transfer has one owner, one source, one destination, and one terminal outcome.

Sources:
- managed catalog model (HTTPS, trusted host allowlist)
- custom/imported GGUF (content-provided stream, user-supplied SHA-256)
- future reviewed export/upload destination (explicit user consent)

Destinations:
- `ModelVault` private model file
- project workspace file (existing ProjectTools export path)
- future upload staging file

## Transfer operation schema (version 1)

```json
{
  "schemaVersion": 1,
  "id": "uuid",
  "kind": "model-download | model-import | project-export | project-upload",
  "state": "READY",
  "modelId": "string | null",
  "source": {
    "type": "managed-http | content-uri | workspace-file",
    "uri": "string",
    "expectedSize": 0,
    "sizeKnown": false,
    "sha256": "hex64 | empty",
    "etag": "string | empty",
    "revision": "string | empty",
    "networkPolicy": "wifi-only | cellular-allowed"
  },
  "destination": {
    "vault": "models",
    "relativePath": "string",
    "partialPath": "string",
    "installedPath": "string | null"
  },
  "progress": {
    "bytesTransferred": 0,
    "bytesVerified": 0,
    "startedAt": "iso8601 | null",
    "updatedAt": "iso8601 | null",
    "attemptCount": 0,
    "lastErrorCode": "string | empty",
    "lastErrorMessage": "string | empty"
  },
  "metadata": {
    "minRamBytes": 0,
    "minAvailableBytes": 0,
    "license": "string",
    "quantization": "string",
    "userAcknowledgedLicense": false
  }
}
```

Field rules:
- `id` is stable for the life of the operation and survives process death.
- `expectedSize` is `0` when unknown; `sizeKnown` must be false in that case.
- `sha256` is required for model import and managed catalog install.
- `relativePath` and `partialPath` must pass `Workspace.resolve`/`ModelVault.safeTarget`
  path validation and must not contain traversal, backslashes, control characters,
  absolute paths, or symlink escapes.
- `bytesTransferred` is derived from the partial file length on recovery, not from
  an in-memory counter.
- `lastErrorMessage` must not contain URLs, credentials, or user file contents.

## Transfer states

- `READY`: no active work; no verified destination.
- `DOWNLOADING`: bytes are being received.
- `PAUSING`: pause requested; worker is finishing the current read.
- `PAUSED`: inactive with a resumable partial file.
- `VERIFYING`: all declared bytes received; checksum and size validation running.
- `CANCELING`: cancellation requested; cleanup in progress.
- `FAILED`: terminal recoverable failure; partial file may remain.
- `INSTALLED`: destination verified and atomically installed.

## Legal transition table

| From | Event / command | To | Required guard |
|---|---|---|---|
| READY | start | DOWNLOADING | source known, destination absent, policy allows network |
| PAUSED | resume/start | DOWNLOADING | partial file valid, source identity unchanged |
| FAILED | retry/start | DOWNLOADING | error cleared, destination absent or partial retained |
| DOWNLOADING | pause | PAUSING | active worker exists |
| PAUSING | worker stops | PAUSED | partial file retained |
| DOWNLOADING | all bytes received | VERIFYING | byte count matches declared or bounded unknown limit |
| VERIFYING | checksum succeeds | INSTALLED | atomic move succeeds |
| VERIFYING | checksum/size fails | FAILED | partial file deleted |
| DOWNLOADING | cancel | CANCELING | active worker exists |
| PAUSED | cancel | CANCELING | partial file deleted |
| FAILED | cancel | CANCELING | partial file deleted |
| CANCELING | cleanup complete | READY | no partial file remains |
| DOWNLOADING | network loss | PAUSING | pause reason recorded |
| DOWNLOADING | disk-full/truncation | FAILED | partial file retained for diagnosis |
| DOWNLOADING | HTTP 416 with matching offset | VERIFYING | offset equals partial length |
| DOWNLOADING | HTTP 416 with mismatch | FAILED | no install attempted |
| DOWNLOADING | redirect to untrusted host | FAILED | no bytes committed |
| any active state | process death | PAUSED or FAILED | recovered from partial file and metadata |

## Invariants

1. At most one `DOWNLOADING`, `PAUSING`, `VERIFYING`, or `CANCELING` operation may be
   active per process. Future work may refine this to per-model locking, but the
   transition table must still serialize conflicting operations.
2. A destination is never marked `INSTALLED` unless its SHA-256 and size checks
   pass and the atomic move succeeds.
3. `bytesTransferred` on recovery is the partial file length, capped by the
   declared or bounded unknown maximum.
4. Canceling deletes the partial file and never leaves an unverified destination.
5. A failed checksum never installs or overwrites an existing verified model.
6. Source identity (URL, ETag, revision, or supplied SHA-256) is checked before
   resume; a changed source starts a new operation instead of appending.
7. Network policy is enforced at initial connect, redirect, and every read.
8. Progress events are throttled and a final state is always published.

## Error classes

- `policy`: network not allowed.
- `source`: untrusted host, redirect, changed identity, invalid metadata.
- `transport`: HTTP status, timeout, truncation, malformed Content-Range.
- `storage`: insufficient space, path escape, atomic move failure.
- `verification`: SHA-256 or size mismatch.
- `state`: illegal transition or conflicting operation.

## Relationship to current code

Current implementation maps to this schema as follows:
- `ModelDownloads.State` provides the runtime state subset.
- `ModelVault` owns destination confinement, checksum verification and atomic
  install.
- `ModelCatalog` owns source metadata, validation and persistence.
- `MainActivity` owns UI observation and picker lifecycle.

Durable persistence, notification integration and background execution are
Stage C follow-up work (P045-P065).
EOF
echo created