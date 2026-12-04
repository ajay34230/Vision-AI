# v0.12.0 first device acceptance checklist

Status: not executed. Do not mark any item passed without running it on the actual APK.

1. Build `vision-core-debug-apk` first. Verify APK signature, then install the debug APK on a test phone. Debug APKs are not Play Store release packages.
2. Launch, navigate all eight workspaces, rotate screen, change theme, close and reopen. Check for crashes, clipping and lost drafts.
3. Import a known-good ECC archive; verify skill search and selection. Import invalid and oversized archives and verify safe rejection. Imported Markdown is reference data, not executable ECC hooks.
4. Create, edit and save a file. Propose an edit using a configured API and modify the file manually before approving: the old proposal must be rejected. Verify a fresh proposal and its backup.
5. Test a small multi-file batch, pause, restart, resume, and validate generated files. Check provider failure and output truncation handling.
6. Preview a small HTML/CSS/JS project with JS off then on; verify no network access, blocked external navigation and file export contents.
7. Generate Java and Kotlin starter projects, export their build kits and compile reviewed source in a separate trusted environment. Do not run unreviewed Gradle scripts with secrets.
8. Test read-only GitHub run details and log retrieval against a repository you own. Verify tokens are not persisted or shown in logs.
9. Build `vision-native-debug-apk`, install on an ARM64 phone (e.g. iQOO 7); if changing APK builds with different debug keys, uninstalling may delete app data, so export projects first. Download/import a verified model; check RAM, load/unload, cancellation, prompt size rejection and actual coding inference. Record peak memory, heat, battery and tokens/sec; no cloud fallback in embedded mode.
10. Run the separate demo advertisement workflow only after core verification. Test consent, Home-only placement and test ads. No production ad unit IDs.
11. Record device model, Android version, build artifact SHA-256, each test result, reproducible failures and logcat (redact credentials).

Pass criteria: real install and launch, no critical crashes or data loss, verified source generation and export, offline model inference for the native build, and no unintended advertising or external data transfer. Not yet achieved.

### v0.13.0 UI acceptance checks (not yet run)
- Launch on phone at 320/360/411 dp, portrait and landscape, and tablet at 720 dp or more. Check bottom tabs / More and side rail, every route, long labels, font scaling, keyboard, scrolling, rotation and back navigation.
- Toggle light/dark on all routes, open native dialogs, verify readable colors, touch targets, TalkBack and system animation scale zero.
- Select each quick-start template, ensure draft overwrite confirmation and no network request until explicit send. Check local/online configuration labels and real batch progress.
- Open large output, verify inline truncation and full copy from Results. Ensure no unintended code application.
- Search/open/save project files, change target path, confirm stale edit protections, test back/exit with unsaved editor. Verify model cards and actions; actual model import and inference need separate native build.
- Ensure optional ad demo remains restricted to Home, not visible on other routes. Check all previous engine actions and CI options remain accessible.

## v0.14.0 premium acceptance (pending device execution)
- Fresh install: check Android 12+ branded splash, older launch theme, onboarding skip/continue/replay, correct dark/light colors and phone/tablet navigation. Test TalkBack, font scaling, rotation and reduced animations.
- Chat: configure a trusted compatible provider; send two turns with history inclusion disabled/enabled, inspect consent counts and requests, confirm persistence across restart and clear history. Test storage opt-out, Unicode, long replies, malformed persisted data, local-only routing, provider switching and no API key persistence. Test HTTP SSE success, invalid JSON, abrupt disconnect, `length` and no `[DONE]`; incomplete text must not enter successful history. Embedded chat must remain non-streaming.
- Editor: open nested file, expand/collapse folders and search; confirm unsaved changes before replacing content. Check cursor, line numbers on horizontal/vertical scroll, selection/copy/paste, strings/comments/keywords, large-file handling and dark/light contrast. Verify highlighting does not alter file contents.
- Batch timeline: approve scope, pause/resume, run successful and failing mock/live requests, verify status reflects real saved files and does not claim a build. Check recent activity centre.
- Model hub: on Wi-Fi download catalog model, inspect queued/paused/running/completed progress; turn Wi-Fi off, reopen dialog/app, cancel and retry, verify import and checksum mismatch, check storage warnings and remove downloaded copy without deleting verified model. Test actual OS download notifications (permissions and OEM differences).
- Change language to Hindi and restart; verify translated navigation and common controls, English fallback technical dialogs, Hindi prompts and code text unchanged.
- Build core APK first, then native APK and optional test-ad build separately. No new production monetization enabled.

## v0.15.0 model downloads / agent directory
- [ ] On ARM64 Android, select an absent 0.5B model from Agent and Models, confirm prompt and requirements. Download on Wi-Fi only. Pause mid-transfer, check bytes retained, resume and confirm HTTP Range. Repeat after force-stop/restart. Disable Wi-Fi and confirm transfer stops without cellular data. Restore Wi-Fi and retry. Cancel mid-transfer and confirm partial bytes deleted. Confirm 7B warning on a low-RAM phone. Test full download, checksum verification, native load and inference. Test corrupt partial / failed checksum, retry from zero. Test legacy system download import/removal. Ensure no duplicate transfer, installed copy retained when cancelling, and no install of unverified bytes. Check accessibility and theme in all controls.
- [ ] Open every external agent link in browser/store and verify listing, share/copy link to iPad; check Kestrel/Nimote iPadOS compatibility on device. No silent executable install. Confirm 3B licence warning and external-only access.

## Chat-first redesign (added 2026-12-04)
- Drawer: opens from ☰ and closes with back, scrim tap and choosing a chat; docked on a tablet/landscape ≥ wide breakpoint.
- Composer stays above the keyboard; Send turns into Stop while a reply, team task or image runs, and Stop works for each.
- Model sheet slides up; choosing an installed model loads it; switching back to the provider restores endpoint/model/key in the same session; the key is gone after the app process restarts.
- Team task from chat lands in the starting conversation even after switching chats; Create image from + shows progress and the picture inline; tapping it opens Images.

## Stage T — App testing engine (Projects › Testing): device checklist

Status: not executed. Everything below was built and tested on a computer (host tests with a simulated phone, Robolectric screenshots, APK build) but has never run on a real phone.

1. Shizuku: install Shizuku, start it with Wireless debugging (Android 11+). The Testing page should switch to "Ready • Shizuku vN • shell (ADB)" without tapping Check again. Tap "Allow Vision to use Shizuku" and allow it, then deny it once and check the message. Stop Shizuku and check the page notices.
2. Shell service: in Device console, run `id` (expect uid=2000 shell), `getprop ro.build.version.sdk`, `dumpsys meminfo <target>`. Try `ls; rm -rf /` and `pm uninstall com.android.settings`: both must be refused. Try `am force-stop` on an app that is not the target: an approval dialog must appear, even with autopilot on.
3. Install: import an APK (Files app / Downloads), Inspect it (check facts and findings), then Install with Shizuku (silent) and, with Shizuku stopped, through Android's prompt (allow "Install unknown apps" for Vision). Reinstall over an existing version. Android 14: an APK targeting API < 23 should be refused by Android itself.
4. Full run (Shizuku) on a simple app you own: start, watch the live counts, log and screenshots; check the app is opened, screens explored, forms filled, Back used, risky buttons skipped; the report lists screens, actions, start time, memory, slow frames. Test Emergency stop mid-run (from the page and from the notification): the run ends and the tested app is stopped.
5. Crash/ANR detection: use a debug app with a "crash" button and a button that blocks the main thread for 10 s. The report must show a critical crash with stack trace (and source line in source mode) and an ANR.
6. Accessibility mode: stop Shizuku, turn on "Vision app tester" in Accessibility settings, run a test. Taps, swipes, typing and Back should work; crash dialogs should be detected; screenshots on Android 11+. Installs, logs and performance must say "needs Shizuku" (not faked). Check that relaunching the app from the background works on Android 14.
7. Approval while testing: make a run need a CONFIRM command (e.g. a console command on another app while a run is active); Vision must come to the front and ask; no answer for 5 minutes = denied.
8. Report export: export a ZIP; open report.html in a browser, check screenshots and logs are included.
9. Explain with AI: with an on-device model and local-only mode on, Explain a crash; with an online Expert model and local-only mode on, it must refuse.
10. Fix and retest: on a scratch repository you own with the Vision Android build workflow, connect it, test its debug build, open a crash and tap Fix and retest. Check: branch + PR created, CI passes, the APK artifact downloads, installs and a new run starts, and the result says whether the bug is gone.
11. Record device, Android version, Shizuku version, and results; attach exported reports (remove anything private).
