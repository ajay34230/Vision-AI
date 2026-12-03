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
- Vault stream closure: install closes source on all paths; copyVerified closes source. Status: IMPLEMENTED_UNVERIFIED.
- Backup replacement crash recovery: constructor reconciles orphaned .previous files. Status: IMPLEMENTED_UNVERIFIED.
- Unknown quantization mislabel: custom entries use provided quant. Status: IMPLEMENTED_UNVERIFIED.
- Imported model progress visibility: custom import progress added. Status: IMPLEMENTED_UNVERIFIED.
- Download failure/pause/retry/network switch: needs device tests. Status: BLOCKED.
- Catalog metadata not proof of native support: documented; compatibility matrix pending. Status: IMPLEMENTED_UNVERIFIED.

## Open audit tasks
- P016 manifest/permissions/network/secrets.
- P017 reproduce BUG-01..08 with minimal tests.
- P018 inspect all modules for crashes/dead actions.
- P019 prioritize findings.

## P018 module audit findings (static, JVM-level; device/runtime unverified)

Scope: all 24 Android Java modules under `app/src/main/java/dev/vision/mobile`, tests and scripts. Method: source inspection + JVM test baseline (15/15 pass) + ParseJava (26 sources). No Android SDK/device execution.

Severity: CRITICAL/HIGH/MEDIUM/LOW. Status values follow master prompt.

### Crash findings
- F001 (MEDIUM) `ProviderEndpoint.validate`: `u.toURL()` is outside the caught `URISyntaxException|IllegalArgumentException`; a malformed-but-parseable URI can throw uncaught `MalformedURLException` instead of IOException. Module: ProviderEndpoint. Repro: endpoint string with unsupported protocol syntax. Status: IMPLEMENTED_UNVERIFIED (fixed this session).
- F002 (MEDIUM) `ModelCatalog.deserializeCustom`: bypasses `addCustomEntry` validation; persisted corrupt/out-of-range entries (bytes/minRam/quant) are accepted and can produce invalid state or later crashes. Module: ModelCatalog. Status: IMPLEMENTED_UNVERIFIED (fixed this session) (related BUG-05).
- F003 (MEDIUM) `ModelVault.copyVerified`: process death between moving installed file to `.previous` and moving `.part` to destination leaves `.previous` with no reconciliation; restart reports model missing. Module: ModelVault. Status: IMPLEMENTED_UNVERIFIED (fixed this session) (related BUG-02/backup recovery).
- F004 (LOW) `PremiumCore.tokenType`: assumes non-empty match; an empty regex match would throw StringIndexOutOfBounds. Module: PremiumCore. Status: IMPLEMENTED_UNVERIFIED (fixed this session) (defensive; no current empty match observed).
- F005 (LOW) `MainActivity.showModels`: `new StatFs(dataDir).getAvailableBytes()` can throw on inaccessible path; not guarded. Module: MainActivity. Status: IMPLEMENTED_UNVERIFIED (fixed this session).
- F006 (LOW) `Workspace.list`: `Files.walk` propagates IOException on unreadable entries. Module: Workspace. Status: IMPLEMENTED_UNVERIFIED (fixed this session).
- F007 (MEDIUM) `MainActivity.verifyModel` custom final `addCustomEntry(finalE)` can throw after bytes are installed (e.g. >16 GiB or validation failure); catch removes pending entry but leaves installed weights orphaned. Module: MainActivity/ModelCatalog. Status: IMPLEMENTED_UNVERIFIED (fixed this session).

### Dead-action / misleading-action findings
- F008 (LOW) `MainActivity` "Agent: saved batch progress" reports only saved report when idle; while a batch is running it does not surface live progress (status message only). Module: MainActivity/BatchAgent. Status: IMPLEMENTED_UNVERIFIED (fixed this session).
- F009 (LOW) Model Hub `verify` ("Import verified GGUF") button is shown for research-only entries before the research-only `continue` guard in some flows? Actually research-only cards call `continue` before verify; verify only on non-research cards. OK. No dead action found. Status: NOT_APPLICABLE for research cards.
- F010 (LOW) `resultShortcut` visibility depends on `hasOutput`; switching to Results clears hasOutput, so shortcut disappears as expected. No dead action. Status: NOT_APPLICABLE.
- F011 (MEDIUM) Custom import adds a catalogue entry before file selection; picker cancellation removes it, but process death/recreation can leave a ghost custom entry with no weights (pendingCustom not persisted). Module: MainActivity/ModelCatalog. Status: IMPLEMENTED_UNVERIFIED (fixed this session) (related BUG-08).

### Edge-case findings
- F012 (MEDIUM) `ModelDownloads.rangeTotal` requires `end == all-1`, rejecting servers that return a partial Content-Range not reaching EOF; resume fails on such servers. Module: ModelDownloads. Status: IMPLEMENTED_UNVERIFIED (fixed this session).
- F013 (MEDIUM) `ModelDownloads.run` on HTTP 416 sets expected=offset without validating the server's actual range; a mismatched 416 can allow truncated install. Module: ModelDownloads. Status: IMPLEMENTED_UNVERIFIED (fixed this session).
- F014 (LOW) `ModelDownloads.start` storage preflight for unknown/custom size (`bytes=0`) reserves only 512 MiB, not a safe bounded stream limit. Module: ModelDownloads. Status: IMPLEMENTED_UNVERIFIED (fixed this session) (related BUG-02).
- F015 (LOW) `ModelCatalog.addCustomEntry` duplicate-hash check only applies when `bytes>0` and exact byte match; duplicates with differing sizes are allowed. Module: ModelCatalog. Status: IMPLEMENTED_UNVERIFIED (fixed this session).
- F016 (MEDIUM) `ModelCatalog.deserializeCustom` performs no validation/deduplication, so persisted corrupt or colliding entries bypass all guards. Module: ModelCatalog. Status: IMPLEMENTED_UNVERIFIED (fixed this session) (related BUG-05).
- F017 (LOW) `MainActivity.onConfigurationChanged` rebuilds navigation but does not restore scroll position for the current page. Module: MainActivity. Status: IMPLEMENTED_UNVERIFIED (fixed this session).
- F018 (LOW) `MainActivity.load` ECC archive uses `File.renameTo`, which is not guaranteed atomic across filesystems; failure leaves `ecc.tmp`. Module: MainActivity. Status: IMPLEMENTED_UNVERIFIED (fixed this session).
- F019 (LOW) `ModelVault.install` reservation adds existing destination length even for a fresh install, over-reserving when a partial/old file exists. Module: ModelVault. Status: IMPLEMENTED_UNVERIFIED (fixed this session).
- F020 (LOW) `ProviderTransport.readEvents` throws if stream ends without `[DONE]`; providers that close after final data without DONE marker fail. Module: ProviderTransport. Status: IMPLEMENTED_UNVERIFIED (fixed this session).
- F021 (LOW) `SkillStore.read` derives a secondary `path` from entry name and validates the original name but not the derived path for traversal. Module: SkillStore. Status: IMPLEMENTED_UNVERIFIED (fixed this session).
- F022 (LOW) `PremiumCore.Chat` `readFully` failure on truncated file surfaces as IOException; caller may leave chat null and UI reports history unavailable. Module: PremiumCore/MainActivity. Status: IMPLEMENTED_UNVERIFIED (fixed this session).
- F023 (LOW) `AgentEngine.apply` writes backup to `.vision/backups/<uuid>/<path>`; if path contains many segments, backup restore path length could exceed filesystem limits. Module: AgentEngine/Workspace. Status: IMPLEMENTED_UNVERIFIED (fixed this session).
- F024 (LOW) `ProjectHistory.apply` backup checkpoint name `before-<uuid>` relies on UUID format matching checkpoint regex; current UUID.toString() matches. Status: NOT_APPLICABLE (verified).

### Summary
- New findings: 24 (F001-F024), of which 6 MEDIUM crash/data-integrity, 18 LOW edge/dead-action.
- No CRITICAL or HIGH found in this static pass beyond already tracked BUG-01..BUG-08.
- Device/runtime verification remains BLOCKED (B1/B2).
