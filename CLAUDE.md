# Sonata — instructions for Claude Code

Sonata is a local MP3/music player for Android, for personal use only (single
user, no accounts, no cloud, no monetization). The two things it's judged on:
**fast** (cold start, scrolling, playback response) and **aesthetic**
(Material You, deliberate motion, feels considered rather than default).

Read these before touching code, in this order:
1. `docs/PRD.md` — what we're building and why, feature scope, explicit non-goals.
2. `docs/ARCHITECTURE.md` — module layout, playback design, data layer, performance rules.
3. `docs/ROADMAP.md` — phased task breakdown. Work top-down within the current phase.
4. `docs/CONVENTIONS.md` — code style, testing stack, naming.

## How to work a task

- All work is autonomous (since 2026-10-18): Claude Code cloud sessions follow `docs/WORKFLOW.md`. Planning and engineering are separate roles. The PM session triages issues and marks them `siap-kecil` or `siap-besar`; the engineer session implements only what the PM marked ready (besar work only on Fridays, Asia/Jakarta). Work on a `claude/<id>-<name>` branch, open a PR, update `docs/ROADMAP.md` inside that PR, and merge it yourself once the `ci` check is green and the code-reviewer has no blockers, at most 3 fix cycles. Never push to master directly. There is no human reviewer: the automated gate in WORKFLOW.md is the gate.
- Keep the change scoped to that task. Don't invent scope beyond `docs/PRD.md`
  — if something seems missing or ambiguous, leave a `// TODO` note and flag
  it in your summary rather than guessing at a feature.
- Test-driven from here on (decided 2026-09-17 — see `docs/CONVENTIONS.md`,
  "Test-driven development"): for anything with real logic, write the
  failing test(s) first, confirm they fail for the right reason, then write
  the minimum implementation to pass, then refactor. UI-only composables
  with no real logic still don't need tests — the line hasn't moved, only
  the order.
- Check off the item in `docs/ROADMAP.md` when done.
- Update `docs/ARCHITECTURE.md` if you introduce a new module/pattern that
  future tasks should follow.

## Build & verify

- `./gradlew assembleDebug` — compiles the app.
- `./gradlew testDebugUnitTest` — runs unit tests, including the JVM Room migration tests (`data/db/SonataDatabaseMigrationTest`, Robolectric against the exported schemas in `app/schemas`).
- `./gradlew verifyRoborazziDebug` — screenshot tests (`app/src/test/.../screenshot/`) against the baselines in `app/src/test/screenshots/`. After an intended UI change run `./gradlew recordRoborazziDebug`, then LOOK at the changed PNGs.
- `./gradlew testDebugUnitTest assembleDebug assembleRelease lintDebug verifyRoborazziDebug` — exactly what the `ci` check runs.
- Release signing and version come from env/Gradle properties only (`SONATA_KEYSTORE_*`, `-PsonataVersionCode`, `-PsonataVersionName`); locally `assembleRelease` is unsigned.
- Cloud sessions: the environment's setup script installs the Android SDK
  (`ANDROID_HOME` is set) and the image's default JDK is used; no
  JAVA_HOME change is needed. If `ANDROID_HOME` is missing or a build fails
  on a missing SDK package, say so in the status file instead of working
  around it.
- No session has an emulator or device: you cannot run instrumented tests or
  install/launch the app. If a task needs a real device to verify (playback
  behavior, notification controls, animations), say so explicitly in your
  summary instead of claiming it works.

## Working-tree safety

- Never run a destructive git command (`git checkout .`, `git reset --hard`,
  `git stash` you don't immediately pop, etc.) without being explicitly
  asked to. On 2026-09-17 a subagent's working session silently reverted
  another in-progress task's uncommitted changes this way — no git trace,
  the work just had to be redone from scratch. If uncommitted work exists
  that isn't yours, leave it alone.
- Commit each roadmap item as soon as it's done and reviewed, rather than
  batching multiple items' uncommitted changes at once — smaller windows
  for this kind of accident.

## Non-negotiables

- `minSdk = 26`, `compileSdk`/`targetSdk = 36`. Don't lower minSdk casually —
  check `docs/PRD.md` first.
- Background playback goes through a `MediaSessionService` (Media3), not a
  plain foreground `Service`. See `docs/ARCHITECTURE.md`.
- No network calls, except the opt-in "Online sources" feature (issues #116 and
  #117: MusicBrainz and Cover Art Archive only, switch off by default, see
  `docs/PRD.md` and the "Online sources" section of `docs/ARCHITECTURE.md`),
  and the in-app updater (issue #133: GitHub API and release downloads of the
  public `akusoo/Sonata-releases` repo only, see `docs/PRD.md`), and the opt-in
  "Remote library" (issue #135: only the user's own Subsonic/Navidrome server
  URL typed in Settings, switch off by default, see `docs/PRD.md`).
  Everything else reads the local library only, by design.
- Don't add a dependency that isn't already in `gradle/libs.versions.toml`
  without flagging the version choice in your summary — versions in this repo
  were pinned against what's proven to build on this machine's Android Studio
  setup.

## Multi-agent delegation

This repo has four subagents defined in `.claude/agents/`, tiered by task difficulty rather than all running on one model:

- `test-writer` (haiku) — writes the failing tests FIRST, from the roadmap item's spec, before any implementation exists (test-driven development, decided 2026-09-17 — see `docs/CONVENTIONS.md`). Not for instrumented/UI tests (need a real device, can't run headless).
- `ui-implementer` (haiku) — implements Compose UI/components against tests that already exist and are failing, following an established pattern.
- `playback-engineer` (sonnet) — implements Media3/MediaSessionService, queue/playback state, MediaStore scanning, and other concurrency- or lifecycle-sensitive work in `playback/` or `data/`, against tests that already exist and are failing.
- `code-reviewer` (sonnet) — reviews a diff against `docs/PRD.md` / `ARCHITECTURE.md` / `CONVENTIONS.md` before a roadmap item is checked off, including whether it was actually test-driven rather than tested-after.

As the top-level session working a `docs/ROADMAP.md` item: decide whether it's routine UI, playback/data-layer work, or both (split it). For anything with real logic, delegate to `test-writer` FIRST — get the failing tests, confirm they fail for the right reason — then delegate implementation to `ui-implementer`/`playback-engineer` against those tests. Then always run `code-reviewer` before checking the item off — don't skip review just because a subagent said it's done. If a task doesn't clearly fit one of these four, do it yourself at the top level rather than forcing a bad fit.

**This tiering is for cost/quality (cheap models on routine work, expensive models on tricky work and review), not for speed by itself.** Within one self-contained slice of work, the steps are a real dependency chain — you can't implement against tests that don't exist yet, can't review a diff that isn't written — so running `test-writer` → implementer → `code-reviewer` serially on a single small file is not slower than doing it yourself, and the subagent round-trips add real overhead. Don't force a task into the full pipeline just because it exists; a small, obviously-scoped fix (one file, one concern, no real logic to test-drive — see the TDD exception in `docs/CONVENTIONS.md`) can go straight to whichever single subagent fits, or be done at the top level.

**The actual speed lever is running independent slices concurrently.** When a roadmap item splits into pieces that touch different files and share no state (e.g. a UI screen with no dependency on a data-layer change landing in the same item, or two unrelated roadmap items run together), dispatch the subagent calls for those pieces in one message so they run in parallel, instead of one after another. Each independent slice still keeps its own internal order (that slice's `test-writer` before that slice's implementer) — it's the slices themselves that go concurrent, not the steps inside one.

**The one hard rule for going parallel: never let two concurrent subagents write the same file.** This isn't hypothetical — it already happened once (see `docs/ROADMAP-ARCHIVE.md`'s Phase 2 favorites entry): two subagents both touched `MainActivity.kt`/`LibraryViewModelTest.kt` in the same run, and one silently clobbered the other's fix, reintroducing a bug that had already been fixed once. Before dispatching concurrently, check each slice's expected file list for overlap. Any overlap (even one shared file) means those two slices are not actually independent — serialize them, or give the shared file to one slice and have the other slice's changes land as a small follow-up against the result, rather than dispatching both at once and hoping the merge is clean.
