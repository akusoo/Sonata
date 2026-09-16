# Sonata — Architecture

## Baseline (proven on this machine)

Reused from an existing working project on this Mac rather than guessed, to
avoid first-build version-mismatch pain:

| | |
|---|---|
| AGP | 9.2.1 |
| Kotlin | 2.2.10 |
| Gradle (wrapper) | 9.4.1 |
| Compose BOM | 2026.02.01 |
| compileSdk / targetSdk | 36 |
| minSdk | 26 |

Media3 is pinned to `1.5.1` in `gradle/libs.versions.toml` with a note to
verify it's still current before Phase 1 playback work starts — Media3 ships
frequently and this was a conservative known-good pick, not confirmed against
the latest release.

## Pattern: MVVM, unidirectional data flow

Each screen = one `@Composable` (stateless, hoisted state) + one `ViewModel`
exposing a single `StateFlow<UiState>`. Composables never touch
`ContentResolver`, `Room`, or the player directly — always through the
ViewModel.

## Pattern: runtime permission gate (`ui/permission`)

The library-read permission (`READ_MEDIA_AUDIO` API 33+ /
`READ_EXTERNAL_STORAGE` below) gates the library screen (and everything
navigable from it) — `MainActivity` shows `LibraryPermissionScreen` instead
until granted. Worth knowing the shape of this for any future permission
(e.g. notifications) that needs the same treatment:

- The OS API for "should I explain before re-prompting"
  (`ActivityCompat.shouldShowRequestPermissionRationale`) needs an
  `Activity`, so it's computed in `MainActivity`, not the ViewModel — the
  ViewModel's actual state-transition logic (`LibraryPermissionUiState.resolve`)
  stays a pure function taking plain booleans, so it's unit-testable without
  Robolectric or a real Activity.
- The OS can't distinguish "never asked" from "permanently denied" — both
  report `shouldShowRationale = false`. `PermissionRequestTracker` persists
  a one-shot "have we ever launched the request" flag (`SharedPreferences`,
  not the DataStore prefs layer — this isn't a user-facing setting) to break
  that tie.
- The ViewModel is seeded with the initial OS signals via its factory
  (computed synchronously during first composition, before the `StateFlow`
  is created) rather than starting from a guessed default and correcting a
  frame later — avoids a flash of the wrong empty state on cold start.

## Pattern: navigation + persistent mini-player

Once the permission is granted, `MainActivity` hosts a single `NavHost`
(`androidx.navigation.compose`) with route constants defined at file scope
(`ROUTE_LIBRARY`, `ROUTE_NOW_PLAYING`) — no navigation graph exists before
the permission gate, and none is needed for the permission screens
themselves (they're a separate top-level branch in `MainActivity`, not
`NavHost` destinations).

The mini-player lives in a `Scaffold`'s `bottomBar` slot wrapping the
`NavHost`, not inside any one screen — that's what makes it "persistent
across screens" rather than something each destination has to remember to
render. It's shown when there's a current track (`PlaybackUiState.currentTrack
!= null`) and the current route isn't `ROUTE_NOW_PLAYING` (showing it on top
of the full Now Playing screen would be redundant). Tapping it navigates to
`ROUTE_NOW_PLAYING`; a future destination follows the same rule for free
just by existing as a `NavHost` entry other than `ROUTE_NOW_PLAYING`.

The mini-player and the full Now Playing screen share one
`NowPlayingViewModel` instance (constructed once in the `Granted` branch,
passed to both) rather than each owning a separate one — both are just
different views onto the same `PlaybackController.state`.

Expand/collapse between mini-player and Now Playing is a plain
`navController.navigate(...)` today, no shared-element transition — that's
Phase 3 ("Motion pass") scope.

## Package layout (package-by-feature, not package-by-layer)

```
com.fadhli.sonata/
  SonataApplication.kt
  MainActivity.kt
  ui/
    theme/          # SonataTheme, color/type — dynamic color on API 31+
    permission/      # runtime READ_MEDIA_AUDIO/READ_EXTERNAL_STORAGE gate
    home/            # HomeScreen — superseded by library/, kept unused for now
    library/         # song/album/artist browsing, search, sort/filter
    nowplaying/      # full Now Playing screen + mini-player
    playlist/        # playlist CRUD, playlist detail
    settings/
  playback/
    PlaybackService.kt      # Media3 MediaSessionService (foreground service)
    PlaybackController.kt   # wraps MediaController, exposes playback state as Flow
  data/
    library/         # MediaStore query layer (the raw device library)
    db/               # Room: playlists, favorites, play history
    prefs/             # DataStore: theme choice, sort/filter settings, last played
    model/             # shared domain models (Track, Album, Artist, Playlist)
```

Keep it flat like this while the app is small — don't split into Gradle
modules until a real reason shows up (build time becoming painful, or a
component that's genuinely reusable elsewhere). A personal project doesn't
need enterprise modularization.

## Playback design

- `PlaybackService` extends Media3's `MediaSessionService`, owns the
  `ExoPlayer` instance and a `MediaSession`. This is what makes background
  playback, the media notification, and lockscreen/quick-settings controls
  work almost for free — don't hand-roll a plain foreground `Service` +
  manual `NotificationCompat.MediaStyle`.
- UI never talks to `ExoPlayer` directly. `PlaybackController` binds to the
  service via `MediaController` and exposes playback state (current track,
  position, playing/paused, queue, shuffle/repeat mode) as a `StateFlow` /
  `Flow` the ViewModels collect.
- Queue is the single source of truth for "what's playing next" — playlists
  and the library screen both just call into the controller to set/append to
  the queue, they don't maintain their own playback ordering.

## Data layer

- **Library data** (the actual audio files) comes from `MediaStore` via
  `ContentResolver`, queried off the main thread, exposed as `Flow<List<Track>>`.
  Never cache the whole library scan result stale in a database — MediaStore
  is the source of truth for what tracks exist; re-query (or use a
  `ContentObserver`) rather than letting Sonata's idea of the library drift
  from the device's.
- **User-generated data** — playlists, favorites, custom track metadata
  overrides, play counts — lives in Room, keyed by the `MediaStore` track ID.
- **Preferences** (theme, sort order, last-played position, shuffle/repeat
  state) live in Jetpack DataStore (`androidx.datastore.preferences`).

## Performance rules (this is the whole point of the app)

- Library queries and any file I/O happen on `Dispatchers.IO`, never the main
  thread.
- Domain models (`Track`, `Album`, etc.) are immutable data classes so Compose
  can skip recomposition safely — mark composables `@Immutable`/`@Stable`
  where it isn't automatically inferred.
- `LazyColumn`/`LazyGrid` items always get a stable `key` (track/album ID),
  never index.
- Album art loads through a caching image loader (Coil is the natural choice
  when this is wired up) sized to the actual thumbnail dimensions — never
  decode a full-resolution embedded image just to show a 48dp thumbnail.
- Avoid doing any non-trivial work inside composition; hoist it into the
  ViewModel or a `remember`/`LaunchedEffect` with the right keys.

## Testing

ViewModels and repositories get unit tests (see `docs/CONVENTIONS.md` for the
stack: MockK, Turbine, Truth). Composables are covered by preview +
occasional instrumented tests for critical flows (play/pause, queue
reorder) — but instrumented tests need a real device/emulator, which isn't
available to a headless session, so flag those as "needs manual verification
in Android Studio" rather than claiming they pass.
