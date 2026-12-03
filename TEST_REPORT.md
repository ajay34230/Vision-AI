# TEST_REPORT.md

## Latest JVM run
Command:
`export JAVA_HOME=/tmp/jdk/jdk-17.0.13+11 && export PATH=$JAVA_HOME/bin:$PATH && bash scripts/test-core.sh`

Result: all 15 suites pass:
- import allowlist/path rejection
- save/read/listing/traversal
- 13 agent checks
- 39 batch checks
- OfflineCoreTest 33
- EmbeddedCoreTest 31
- ProjectToolsTest 60
- AndroidBuildKitTest 62
- GithubHistoryTest 66
- StudioUiTest 92
- MonetizationTest 34
- ReleaseAuditTest 23
- PremiumCoreTest 40
- ModelDownloadsTest 46
- ModelCatalogTest 22

Java syntax:
`javac --release 17 scripts/ParseJava.java -d /tmp/parseout && java -cp /tmp/parseout ParseJava app/src`
Result: 26 Android source files parsed.

## Not run
- Android unit/instrumentation tests (no SDK).
- Device tests (no device/emulator).
- Native build (no NDK/Gradle).
- Real network/model tests.