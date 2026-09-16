# Sonata — Conventions

## Kotlin / Compose style

- Kotlin official code style (`kotlin.code.style=official`, already set).
- Composables: stateless where possible, state hoisted to the ViewModel.
  One top-level screen composable per file, named `XScreen`.
- ViewModel per screen, exposes one `StateFlow<XUiState>` (a single sealed/
  data-class state, not a grab-bag of separate `StateFlow`s per field).
- Prefer `sealed interface` for UI events/intents over booleans/enums scattered
  across a ViewModel's public API.
- No premature abstraction — this is a personal single-developer app. Don't
  add a repository interface with one implementation "for testability" unless
  you're actually writing a test against it; don't add DI framework
  (Hilt/Koin) unless/until manual wiring in `SonataApplication` genuinely
  gets painful.

## Testing stack

Matches what's already proven on this machine's other Android projects:

- `junit` for the runner.
- `mockk` for mocking.
- `turbine` for testing `Flow`/`StateFlow` emissions.
- `truth` for assertions.
- `kotlinx-coroutines-test` for coroutine test dispatchers.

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
