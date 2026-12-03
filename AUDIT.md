# AUDIT.md

## Known required regression items
- BUG-01 Import percentage denominator: fixed to use actual source size; unknown is indeterminate. Status: IMPLEMENTED_UNVERIFIED.
- BUG-02 Fixed storage reservation: known-size preflight and bounded unknown streaming. Status: IMPLEMENTED_UNVERIFIED.
- BUG-03 Custom model missing/deleted remote Download: hidden when no URL. Status: IMPLEMENTED_UNVERIFIED.
- BUG-04 Delete custom model persistence: delete weights vs remove entry. Status: IMPLEMENTED_UNVERIFIED.
- BUG-05 JSON/legacy deserialization bypass: validators and migration. Status: IMPLEMENTED_UNVERIFIED.
- BUG-06 UI update cadence: throttling needs review in MainActivity/ModelDownloads. Status: IMPLEMENTED_UNVERIFIED.
- BUG-07 Worker-thread download lifecycle: policy/background mechanism remains partial. Status: IMPLEMENTED_UNVERIFIED/BLOCKED.
- BUG-08 pendingCustom/verifyEntry transient state: persistence needs verification. Status: IMPLEMENTED_UNVERIFIED.

## Additional findings to verify
- Custom ID suffix length/collision: ModelCatalog validation added; JVM tests added. Status: IMPLEMENTED_UNVERIFIED.
- RAM overflow: ModelCatalog uses checked validation; JVM tests added. Status: IMPLEMENTED_UNVERIFIED.
- Vault stream closure: needs code audit. Status: NOT_STARTED.
- Backup replacement crash recovery: needs audit/tests. Status: NOT_STARTED.
- Unknown quantization mislabel: custom entries use provided quant. Status: IMPLEMENTED_UNVERIFIED.
- Imported model progress visibility: custom import progress added. Status: IMPLEMENTED_UNVERIFIED.
- Download failure/pause/retry/network switch: needs device tests. Status: BLOCKED.
- Catalog metadata not proof of native support: documented; compatibility matrix pending. Status: IMPLEMENTED_UNVERIFIED.

## Open audit tasks
- P016 manifest/permissions/network/secrets.
- P017 reproduce BUG-01..08 with minimal tests.
- P018 inspect all modules for crashes/dead actions.
- P019 prioritize findings.