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

- Pick the next unchecked item from the **current phase** in `docs/ROADMAP.md`
  unless you were told to work on something specific.
- Keep the change scoped to that task. Don't invent scope beyond `docs/PRD.md`
  — if something seems missing or ambiguous, leave a `// TODO` note and flag
  it in your summary rather than guessing at a feature.
- Implement it fully: working code + unit tests for ViewModels/repositories
  where there's real logic to test (see `docs/CONVENTIONS.md` for the testing
  stack). UI-only composables don't need tests.
- Check off the item in `docs/ROADMAP.md` when done.
- Update `docs/ARCHITECTURE.md` if you introduce a new module/pattern that
  future tasks should follow.

## Build & verify

- `./gradlew assembleDebug` — compiles the app.
- `./gradlew testDebugUnitTest` — runs unit tests.
- There is no Android SDK/emulator available to headless sessions running
  this repo through the Claude Cowork device bridge — you cannot run
  instrumented tests or install/launch the app yourself from there. If a task
  needs a real device/emulator to verify (playback behavior, notification
  controls, animations), say so explicitly in your summary instead of
  claiming it works.

## Non-negotiables

- `minSdk = 26`, `compileSdk`/`targetSdk = 36`. Don't lower minSdk casually —
  check `docs/PRD.md` first.
- Background playback goes through a `MediaSessionService` (Media3), not a
  plain foreground `Service`. See `docs/ARCHITECTURE.md`.
- No network calls unless a task explicitly asks for one (this app reads the
  local library only, by design — see PRD non-goals).
- Don't add a dependency that isn't already in `gradle/libs.versions.toml`
  without flagging the version choice in your summary — versions in this repo
  were pinned against what's proven to build on this machine's Android Studio
  setup.
