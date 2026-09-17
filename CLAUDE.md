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
- `./gradlew testDebugUnitTest` — runs unit tests.
- There is no Android SDK/emulator available to headless sessions running
  this repo through the Claude Cowork device bridge — you cannot run
  instrumented tests or install/launch the app yourself from there. If a task
  needs a real device/emulator to verify (playback behavior, notification
  controls, animations), say so explicitly in your summary instead of
  claiming it works.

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
- No network calls unless a task explicitly asks for one (this app reads the
  local library only, by design — see PRD non-goals).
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
