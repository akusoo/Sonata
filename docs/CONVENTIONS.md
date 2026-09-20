# Sonata — Conventions

## Kotlin / Compose style

- Kotlin official code style (`kotlin.code.style=official`, already set).
- Composables: stateless where possible, state hoisted to the ViewModel.
  One top-level screen composable per file, named `XScreen`.
- ViewModel per screen, exposes one `StateFlow<XUiState>` (a single sealed/
  data-class state, not a grab-bag of separate `StateFlow`s per field).
- Text-field input state is the one exception to the single-`UiState`
  rule: what a `TextField` displays must update synchronously with its own
  `onValueChange`, so keep it in Compose snapshot state (a local
  `remember { mutableStateOf(...) }`, or `mutableStateOf` with `private set`
  in the ViewModel when the ViewModel needs the text too) and feed any async
  pipeline from it. Never source a field's `value` from a `StateFlow`, a
  `combine`/`flowOn` result, or a `collectAsState`d flow: a value that lags
  its own edit resets the cursor and scrambles fast typing (Search showed
  "aiheaR" for "Radiohead", fixed in `7627b27`). Reference:
  `SearchViewModel.queryText`.
- Prefer `sealed interface` for UI events/intents over booleans/enums scattered
  across a ViewModel's public API.
- No premature abstraction — this is a personal single-developer app. Don't
  add a repository interface with one implementation "for testability" unless
  you're actually writing a test against it; don't add DI framework
  (Hilt/Koin) unless/until manual wiring in `SonataApplication` genuinely
  gets painful.

## Test-driven development (decided 2026-09-17)

From this point on, every task with real logic (ViewModel state transitions,
repository/query logic, pure functions like the playlist reorder math) is
test-driven, not tested-after:

1. Write the test(s) first, from the roadmap item's spec — before the
   implementation exists.
2. Run them and confirm they fail for the right reason (missing
   implementation, not a typo or compile error in the test itself).
3. Write the minimum implementation to make them pass.
4. Refactor with the tests as a safety net.

This replaces the "write code, then add tests" order used through Phase 2's
Room database, playlist CRUD, and favorites work — those aren't being
retrofitted retroactively, but everything from here forward follows
red-green-refactor. See `CLAUDE.md`'s "Multi-agent delegation" section for
how this changes subagent ordering (`test-writer` runs before
`ui-implementer`/`playback-engineer`, not after).

UI-only composables with no real branching/logic still don't need a test —
there's nothing to drive with one. The line for what needs a test hasn't
moved, only the order it's written in.

## Testing stack

Matches what's already proven on this machine's other Android projects:

- `junit` for the runner.
- `mockk` for mocking.
- `turbine` for testing `Flow`/`StateFlow` emissions.
- `truth` for assertions.
- `kotlinx-coroutines-test` for coroutine test dispatchers.

Any ViewModel that combines flows with `flowOn` off `Main` takes an
injectable `CoroutineDispatcher` constructor param, defaulting to the real
dispatcher (e.g. `Dispatchers.Default`) in production. Tests pin it to
`mainDispatcherRule.dispatcher` instead of relying on the hardcoded default —
a real `Dispatchers.Default` there can race a test's virtual-time scheduler
(`runTest`/`MainDispatcherRule`) and silently drop an intermediate emission.
See `LibraryViewModel`'s `sortDispatcher` / `SearchViewModel`'s
`filterDispatcher` for the pattern.

## Naming

- Packages: lowercase, no underscores, feature-based (see
  `docs/ARCHITECTURE.md`).
- Files: `PascalCase.kt` matching the primary class/composable inside.
- Compose previews: `private fun XScreenPreview()`, annotated
  `@Preview(showBackground = true)`.

## Commits

Small, scoped commits — one roadmap task per commit where practical.
Imperative subject line ("Add library scan repository", not "Added" or
"Adding"). Body explains *why* when it's not obvious from the diff.
