Slice: auto-1
Worktree: autonomy-bootstrap        (branch claude/auto-1-autonomy-bootstrap)
Depends on: nothing. This MUST be the first item any worker session does; nothing else may merge before it, because it builds the gate everything else merges through.
Parallel with: none.
Gate: automated (see docs/WORKFLOW.md). This is the one item that runs without a PM label and outside the Friday rule; Fadli starts it by hand. For this one slice only, the merge is allowed once the `ci` job it adds is green on its own PR.

AUTO-1 AUTONOMY BOOTSTRAP (CI, signed releases, screenshot tests, migration tests)

BACKGROUND
From 2026-10-18 Sonata is developed with no human review or manual testing (see docs/WORKFLOW.md). Fadli reports issues and gets updates on his phone through Obtainium from GitHub Releases. This slice builds the machinery that makes that safe. Repo today: no `.github/`, no signing config, `versionCode = 1`, `versionName = "0.1.0"`, Room DB version 2 with exported schemas, and `./gradlew lintDebug` reports 2 pre-existing errors (`LocalContextGetResourceValueCall` in `MainActivity.kt`, add-to-playlist snackbar strings).

PART 1 — CI (`.github/workflows/ci.yml`)
- Triggers: pull_request into master, and push to master. No `paths` filters on this workflow: docs-only PRs (the PM's) must report `ci` too, or the required check never appears and the PR is stuck.
- One job with id AND name `ci` (the master ruleset requires a check named exactly `ci`).
- ubuntu-latest, Temurin JDK 21 (`actions/setup-java`), Gradle cache (`gradle/actions/setup-gradle`). The runner image ships an Android SDK; if `platforms;android-36` is missing, install it with sdkmanager in the job.
- Runs: `./gradlew testDebugUnitTest assembleDebug assembleRelease lintDebug verifyRoborazziDebug`. `assembleRelease` on PRs builds unsigned (no secrets on PRs); that's fine, it proves R8/release config builds.
- On failure, upload test reports and Roborazzi diff images as artifacts so a session can read them.
- Fix the 2 existing lint errors so `lintDebug` passes (keep lint warnings as warnings).

PART 2 — SIGNING AND VERSIONS (`app/build.gradle.kts`)
- A `release` signingConfig read ONLY from environment variables: `SONATA_KEYSTORE_PATH`, `SONATA_KEYSTORE_PASSWORD`, `SONATA_KEY_ALIAS`, `SONATA_KEY_PASSWORD`. Apply it to the release build type only when `SONATA_KEYSTORE_PATH` is set; otherwise release stays unsigned (CI on PRs, local builds). Nothing secret in the repo.
- `versionCode` and `versionName` overridable from Gradle properties (`-PsonataVersionCode=... -PsonataVersionName=...`), defaulting to the current 1 / "0.1.0" for local builds.
- Do not turn on minification or change release build behavior beyond signing; if `assembleRelease` needs a keep rule to build, add the minimal one and say so.

PART 3 — RELEASES (`.github/workflows/release.yml`)
- Trigger: push to master, with `paths-ignore: ['docs/**', '**/*.md']` so bookkeeping commits don't cut a release. Also `workflow_dispatch` for manual re-runs.
- Signing: decode the repo secret `SIGNING_KEYSTORE_B64` to a temp file and set the env vars above from the repo secrets `SIGNING_KEYSTORE_PASSWORD`, `SIGNING_KEY_ALIAS` and `SIGNING_KEY_PASSWORD`. The keystore is Fadli's own release key (certificate CN=Aqsha Azhim, O=Articster, SHA-256 3D:DF:6C:55:13:CA:01:19:12:7B:B2:49:F4:2C:DE:5A:3A:D0:A7:43:66:17:E9:5D:8E:0B:7E:E4:9E:E7:07:AC). It is the key that signed the build installed on his phone (verified 2026-10-18 with apksigner on the installed APK: versionCode 1, versionName 0.1.0, not debuggable) and, he says, the one registered in the Android Developer Console, so every release must be signed with exactly this key or Android refuses the update and he would lose his data. The release workflow must verify this: after `assembleRelease`, run `apksigner verify --print-certs` on the APK, compare the SHA-256 with the value above and fail the run with a clear message if it differs, before anything is published. If any secret is missing, fail with a clear message too. Never print the secrets.
- Version: `versionCode = 100 + github.run_number` (must stay above the installed build's 1 and always increase), `versionName = "0.2.<run_number>"`.
- Build `assembleRelease`, then create a GitHub Release with tag `v<versionName>`, notes taken from the `## Catatan rilis` section of the merged PR's body (find the PR with `gh api repos/{owner}/{repo}/commits/<sha>/pulls`; fall back to the commit message if the section is missing), and the APK attached as `sonata-<versionName>.apk` (Obtainium matches on that). Use `gh release create` with `GITHUB_TOKEN` and `permissions: contents: write`.
- Keep old releases (Fadli can roll back in Obtainium).

PART 4 — SCREENSHOT TESTS (the sessions' eyes)
- Add Roborazzi with Robolectric (JVM, native graphics mode) and record baselines for the key screens and states, using fake data (the existing `@Preview` data helps): Library Tracks tab, Albums grid, Artists tab, Search with results, Now Playing playing and paused, the mini player (short title and long title), one bottom sheet (track overflow), an empty state, a dialog. Phone size around 390x844dp, default font scale, plus Now Playing at 1.3x font scale.
- Commit the baseline PNGs. `verifyRoborazziDebug` must pass in CI. Look at every baseline yourself before committing and note in the status file anything that already looks wrong (that becomes an issue, not a fix in this slice).
- Animations: capture a still frame (paused clock / animations disabled) so baselines are deterministic.
- Baselines are recorded in the cloud environment and verified on the GitHub runner. Use a small comparison tolerance. If the first CI verification fails only through rendering differences, take the baselines from the actual-image artifact that `ci` uploads and say so in the status file. Nobody runs `verifyRoborazziDebug` on a Mac; its pixels differ.
- Add the new dependencies to `gradle/libs.versions.toml` with versions that build with AGP 9.2.1 / Kotlin 2.2.10, and state them in the PR.

PART 5 — MIGRATION TESTS
- Add Room migration testing that runs on the JVM (Robolectric + `room-testing` `MigrationTestHelper` against the exported schemas) with a test for the existing 1 -> 2 migration, so every future schema change has a pattern to follow. Known trap: `app/build.gradle.kts` pins kotlinx-serialization-core 1.8.1 only for configurations whose name contains "AndroidTest", because room-migration needs it; the unit-test classpath will most likely hit the same AbstractMethodError, so extend the pin to configurations containing "UnitTest" too, and do NOT pin the app's own runtime classpath. If it still can't run on the JVM, say exactly why and put the closest working alternative in place. Either way add a `ci` check that fails when the Room `@Database` version is bumped without a new schema JSON, a Migration and a migration test.

PART 6 — REPO HOUSEKEEPING
- Create issue labels if missing: `bug`, `enhancement`, `needs-fadli`, `wontfix`, `siap-kecil`, `siap-besar`, `perlu-pm`, `pause`. Also create a pinned issue "Ringkasan mingguan" for the PM's weekly summary.
- Add `.github/ISSUE_TEMPLATE/laporan.md`: one free-form template (Indonesian) with optional prompts "Apa yang terjadi / apa yang kamu mau", "Di layar mana", "Screenshot (opsional)". Fadli should be able to ignore it and just write.
- Try to create the master ruleset via the GitHub API (require a pull request and the status check `ci` for master, block force pushes and deletion, allow merge commits; add Fadli's account as a bypass actor for pull requests only, so he can unblock a stuck pipeline). If the session lacks permission, open an issue labelled `needs-fadli` with exact click-by-click steps instead.
- Update `CLAUDE.md`'s "Build & verify" section to list the screenshot and migration test commands.

AFTER MERGE
- Watch the first release workflow run. If it fails only because one of the signing secrets (`SIGNING_KEYSTORE_B64`, `SIGNING_KEYSTORE_PASSWORD`, `SIGNING_KEY_ALIAS`, `SIGNING_KEY_PASSWORD`) is not set yet, open a `needs-fadli` issue with the exact steps (see the PM note in the ROADMAP line). If it succeeds, comment the release URL on that issue or in the status file.
- Then stop. From here the PM labels items and the engineer Routines pick them up per docs/WORKFLOW.md; 3c-12, 3c-14 and 3c-13 are besar, so they run on Fridays. Fadli's setup steps for the Routines are in docs/ROUTINES.md.

REPORT (docs/status/auto-1.md)
Workflow files and what each runs, the signing/version scheme, the screenshot list and anything that looked wrong in the baselines, the migration test setup, whether the ruleset was created or handed to Fadli, and the first release's outcome.
