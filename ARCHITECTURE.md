# ARCHITECTURE.md

## Modules
- `MainActivity`: monolithic Activity containing navigation, chat, models, projects, agent, settings and UI state.
- `StudioUi`: design tokens, palette and paint helpers.
- `ModelCatalog`: built-in and custom model metadata, validation, serialization.
- `ModelVault`: private model storage, checksum install and deletion.
- `ModelDownloads`: download coordinator, progress and policy.
- `ModelClient`: OpenAI-compatible provider client.
- `ProviderEndpoint`/`ProviderTransport`: endpoint validation and HTTP transport.
- `Workspace`/`ProjectTools`: scoped file operations and project utilities.
- `AgentEngine`/`BatchAgent`: guided and batch generation.
- `CompletionGuard`: strict completion handling.
- `EmbeddedEngine`/`NativeLlama`: local inference JNI bridge.
- `WebPreview`: restricted WebView preview.
- `GithubBuild`: read-only GitHub REST integration.
- `ProjectHistory`: named ZIP checkpoints.
- `Monetization`: optional ad integration boundary.

## State
- UI state is primarily Activity fields and direct view mutation.
- Model/catalog state is in-memory plus SharedPreferences.
- Transfer state is in-memory plus persisted download IDs.
- Chat history is bounded and persisted when enabled.

## Threading
- Network, hashing, large file I/O and inference are intended off the main thread; UI updates must be throttled.

## Boundaries
- No arbitrary code execution in app process.
- Workspace path confinement and SAF imports.
- Network security config restricts cleartext to loopback.