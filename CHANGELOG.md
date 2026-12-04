# CHANGELOG.md

## Unreleased (vision-completion)
- Tap the chat title to open a model sheet: pick any model already on your phone (it loads if needed), switch back to your online or local-server provider without retyping (remembered only while the app is open, never saved), unload the on-device model, or open provider settings, the Model Hub or team roles.
- New chat-first design: the app opens straight into the conversation. A side menu (☰, or docked on tablets) lists your chats grouped by Today, Yesterday, Previous 7 days and so on, with search, archived chats, and links to Images, Agent tools, Projects, Models, Activity and Settings. The bottom bar is gone.
- The message box stays at the bottom as a rounded field with + (attach a file, create an image, team, agent tools, skills) and a single Send button that turns into Stop while a reply is generated. Your message appears immediately.
- Your messages show as bubbles on the right; replies use the full width with Copy and Regenerate underneath. An empty chat shows four suggestions.
- Online providers on this phone or your own network no longer ask for confirmation before each message; other providers can be trusted per host with "Don't ask again". Chat options (remember, stream, save) are now remembered.
- Agent controls (provider, model, skills, guided editing, team settings, batch) moved to their own "Agent tools" page.
- 63 built-in skills: the whole development lifecycle (end-to-end delivery, milestones, architecture, data models, APIs, error handling, concurrency, logging, refactoring, docs, Git, CI/CD, release, dependencies, localisation, privacy, offline sync, working in existing code) and 33 languages and platforms (Java, Kotlin, JavaScript/Node, TypeScript, C, C++, C#/.NET, Go, Rust, Swift, Objective-C, Dart/Flutter, PHP, Ruby, SQL, shell, PowerShell, Lua, R, Julia, Scala, Haskell, Elixir, Perl, MATLAB, Zig, assembly, Solidity, game development, machine learning and more). Vision recognises the language from your request or file names (for example main.rs) and gives it priority. The Skills page groups them, with a filter.
- Code highlighting now understands more languages: # and -- comments, backtick strings and keywords from Python, Rust, Go, Swift, Ruby, Lua and others.
- New Images page (under Chat): create pictures and short animations from a description, entirely on your phone. It uses an optional 683 MB image model that you download once (checked before use) and can remove at any time. Animations are AI keyframes joined by smooth crossfades and a slow zoom, saved as GIF. Generation runs in the background with progress and a Stop button.
- Team tasks show a live progress card with each step; new chat messages ease in. Motion follows the system animation setting.
- Faster on-device replies: Vision now uses all of your phone's fast CPU cores by default (on a test machine, 4 threads ran about twice as fast as the previous 2).
- AI work (team tasks, chat replies, multi-file agents) keeps running in the background with a progress notification and a Stop button.
- All options are now in Settings, grouped into AI and privacy, Chat, Editor, Downloads and Appearance.
- 14 built-in skills (planning, design, Android, web, Python, debugging, security, testing, review and more) are applied automatically to each team step.
- Team mode: a planner, designer, coder, expert coder and reviewer can each use a different model (on-device or online). Vision picks the right coder for the task, and the reviewer sends faulty work back until it passes, with a step-by-step report.
- Providers: "Find models on this server" lists the models a local server or provider offers and fills in the one you pick.
- Editor tabs: open several files at once; each keeps its unsaved changes, cursor and undo history.
- Project explorer: search inside files and jump to the line, create new files, rename or move files and folders, and delete them.
- Several projects: create, open, rename, duplicate and delete projects from the Start screen. Your existing files stay as "My project".
- Code editor: undo/redo, find and replace, automatic indentation, and safe autosave that never overwrites changes made outside the editor.
- Attach up to three text or code files (from the project or the device) to a chat message; they appear as code blocks in the conversation.
- Chat errors explain what to do next (load the model, check the API key, turn off streaming, go offline-first) while still showing the original error.
- The chat header shows which model will answer (on-device, local server or online provider) and whether local-only mode blocks it; tap it to change models.
- Unsent messages are kept as a draft per conversation. After each reply Vision shows measured speed (on-device tokens per second) or response time.
- Chat replies are formatted: headings, lists, bold/italic, inline code, highlighted code blocks with Copy code, and model reasoning collapsed behind "Show reasoning".
- Chat keeps multiple private conversations: create, search (titles and messages), rename, archive and delete. Your existing chat history is kept as the first conversation. Replies can be copied, and the last reply can be regenerated.
- Model Hub is now a full page with search, Available/Installed/Transfers/Import tabs and family filters; model cards stay compact with details on demand. Provider settings have their own tab.
- New navigation: Chat, Projects, Models, Activity and Settings. Activity shows download and import history.
- Installed models can be exported to a file of your choice with progress and checksum verification.
- Project ZIP files can be imported after a preview of exactly which files will be added or replaced; unsafe paths, binaries and oversized archives are refused or skipped.
- Importing a model opens an import screen with real progress, speed, checksum verification, Cancel and Retry.
- Updated the on-device inference engine (llama.cpp b10000); Qwen3.5 0.8B and 2B can now be downloaded and run.
- On-device replies stream as they are generated; a Stop button ends a reply without saving partial text; a loaded model can be unloaded to free memory.
- Model Hub shows each model's estimated memory at your context size and uses the device's real (advertised) RAM; loading explains when memory is too low and what to change.
- Local replies cut off by the output limit are shown marked as incomplete in chat; code edits refuse incomplete replies instead of applying them.
- Model catalogue audited against Hugging Face: downloads pinned to commits, exact sizes, DeepSeek licence fixed.
- Models the bundled runtime cannot load are clearly labelled and not offered for download.
- Model downloads continue in the background with a progress notification offering Pause and Cancel.
- Downloads pause when the network no longer matches the policy and resume automatically; metered downloads require confirmation with the data size.
- Downloads retry transient failures with bounded backoff and show measured speed and time remaining.
- Downloads and imports are now recorded in one persistent transfer repository (real progress, verified INSTALLED,
  persisted failures, crash recovery, migration of existing partial downloads).
- Removed obsolete ImportBridge, Migration and Locks helpers.
- Fix (data loss): a failed model replacement import no longer deletes the existing verified model.
- ModelVault: shared per-directory locking, staged + verified + atomic commit, exact SAF size check,
  incremental storage checks, no 16 GiB reservation for unknown sizes, throttled/indeterminate progress, safe recovery.
- New `ModelImport` orchestrator and `ModelImportTest` (73 checks).
- Custom models: single validator for all paths, overflow-safe input parsing, remove-from-library action.
- Local-only models no longer offer a Download action.
- Added `CLAUDE_MASTER.md` and Phase 00 baseline report.
- Transfer helpers: mandatory checksum in AtomicInstall, verified ImportBridge completion, real
  transition-table QA check, model exchange import copies instead of moving the source.
- Added canonical master completion prompt.
- Added engineering memory files required by master prompt.
- Continued U2 design-token refinements in chat composer and Model Hub.
- No Android build/device changes.