Slice: auto-1
Branch: claude/auto-1-autonomy-bootstrap
Commit: (filled in at merge)
Status: merged
Updated: 2026-10-18

Summary: the machinery that makes autonomous development safe. A `ci` check on every PR, a signed-release workflow, Roborazzi screenshot tests as the sessions' eyes, JVM Room migration tests with a schema-bump guard, repo labels and an issue template.

## Workflows
- `.github/workflows/ci.yml` (job id and name `ci`, no path filters; PRs into master and pushes to master): Temurin 21, Gradle cache, installs `platforms;android-36` if the runner lacks it, runs `scripts/check-room-schema.sh`, then `./gradlew testDebugUnitTest assembleDebug assembleRelease lintDebug verifyRoborazziDebug`. On failure it uploads `app/build/reports`, test results and Roborazzi outputs as the `ci-reports` artifact. PR release builds are unsigned.
- `.github/workflows/release.yml` (push to master except `docs/**` and `**/*.md`, plus manual dispatch): fails clearly if a signing secret is missing, decodes `SIGNING_KEYSTORE_B64` to a temp file, builds `assembleRelease` with `-PsonataVersionCode=100+run_number -PsonataVersionName=0.2.<run_number>`, runs `apksigner verify --print-certs` and fails before publishing unless the certificate SHA-256 equals 3D:DF:6C:55:...:07:AC, takes the notes from the merged PR's `## Catatan rilis` (commit message as fallback), and runs `gh release create v<versionName>` with `sonata-<versionName>.apk`. Old releases are kept.

## Signing and versions
`app/build.gradle.kts`: a `release` signingConfig exists only when `SONATA_KEYSTORE_PATH` is set (plus `SONATA_KEYSTORE_PASSWORD`, `SONATA_KEY_ALIAS`, `SONATA_KEY_PASSWORD`), otherwise release stays unsigned. `versionCode`/`versionName` default to 1 / 0.1.0 and take `-PsonataVersionCode` / `-PsonataVersionName`. Minification, shrinking and the proguard rules are unchanged; `assembleRelease` builds without any new keep rule. Nothing secret is in the repo.

## Screenshot tests
`app/src/test/java/com/fadhli/sonata/screenshot/ScreenshotTest.kt` (Roborazzi 1.59.0, Robolectric 4.16.1, native graphics, 390x844dp, paused clock advanced a fixed 1s, `changeThreshold = 0.01`). 12 baselines in `app/src/test/screenshots/`: library tracks / albums / artists, search with results, now playing playing / paused / playing at 1.3x font scale, mini player short and long title, track overflow sheet, empty state, confirmation dialog. They use fake data, a plain `Application` (the real one connects a Media3 controller) and no real album art (halftone placeholders). Record with `./gradlew recordRoborazziDebug`.

I looked at the baselines. Things that already look off (issues, not fixed here):
- Mini player, long title: the title is cut mid-glyph at the text-area edge with no ellipsis ("A Very Long Song Titl"), while the artist line gets an ellipsis. May be the marquee frozen on its first frame; unverified.
- Not covered yet: Artists-tab detail screens, queue, playlist screens, the other four sheets, the permission screen.
Baselines were recorded in the cloud environment, not on the GitHub runner. If the first `ci` run fails only through pixel differences, take the baselines from the `ci-reports` artifact.

## Migration tests
`app/src/test/.../data/db/SonataDatabaseMigrationTest.kt` is the JVM (Robolectric + `MigrationTestHelper`) twin of the existing androidTest: 1 -> 2 row preservation, FK cascade and autoincrement, and the migrated DB through the production builder. The unit-test classpath did hit the kotlinx-serialization AbstractMethodError, so the 1.8.1 pin now also matches configurations containing "UnitTest" (the app's runtime classpath is not pinned). The exported schemas are added as `debug` assets because Robolectric unit tests read the debug variant's merged assets (the release APK does not carry them). `scripts/check-room-schema.sh` (run by `ci`) fails when the `@Database` version is bumped without the new schema JSON, a migration and a changed migration test.

## Other fixes
- 2 lint errors (`LocalContextGetResourceValueCall`): `LocalResources.current` in `MainActivity.kt`.
- `NowPlayingViewModelTest` was order-dependent (ViewModel built in a field initializer before `MainDispatcherRule`; a Turbine assertion left an event unconsumed). It failed on a clean master and failed again once Robolectric tests ran first. Fixed in the test only.

## New dependencies (test only)
Roborazzi 1.59.0 (plugin + `roborazzi`, `roborazzi-compose`, `roborazzi-junit-rule`), Robolectric 4.16.1, `androidx.test:core` 1.6.1. Reason: JVM screenshot and migration tests. No app runtime dependency changed.

## Review
The repo's `code-reviewer` agent was not registered in the session at the time, so a general-purpose agent reviewed the diff with that role file's instructions. Its one blocker (the schema guard's `||`/`&&` precedence never flagged a missing schema JSON) is fixed and the guard was run against a fake 2 -> 3 bump (fails) and the unchanged state (passes). Non-blockers applied: `pull-requests: read` and a release concurrency group in `release.yml`, and the release job runs only on master (manual dispatch from another branch is skipped).

## Verified
`./gradlew testDebugUnitTest assembleDebug assembleRelease lintDebug verifyRoborazziDebug` passes locally in the cloud environment (JVM, no device).

## Not verified
- Anything on a device or emulator; the release APK was not signed or installed (no keystore in any session).
- `ci` ran on GitHub for this PR and passed, including `verifyRoborazziDebug` against the baselines recorded in the cloud environment (no artifact swap needed). `release.yml` had not run when this was written (see below).

## Housekeeping and handoff
(filled in after merge: labels, "Ringkasan mingguan", ruleset, first release run)
