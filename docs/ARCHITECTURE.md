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

### Screen headers (3c-0, `ui/navigation/` + `ui/common/ScreenHeader.kt`)

There is no `topBar`: the `Scaffold` has none, so its `innerPadding` carries
the status-bar inset (headers sit below it exactly once, don't add another).
Every screen draws its own Concept C header through a
`header: @Composable () -> Unit` slot, rendered above its content in every
state so it never disappears; `MainActivity` fills the slot with
`RouteHeader(route, ...)`. The route constants live in `ui/navigation/Routes.kt`.

- The pure decisions are functions in `ui/navigation/ScreenChrome.kt`, each
  unit-tested: `headerForRoute` (which header, title, back target),
  `activeNavTab`, `navTabAction` (Library and Lists are lateral peers, so tab
  taps never grow the back stack; `NavController.performNavTabAction` in
  `NavTabNavigation.kt` executes the result), `searchFieldDisplay` (placeholder
  and clear-button visibility). `RouteHeader` is the only place that maps that
  spec to strings and composables.
- Two header kinds: `NavHeader` (Library, Lists, Search: title,
  Library/Lists tab row, corner `SearchField`, 1dp rule) and `BackHeader`
  (Queue, Playlist detail, Now Playing: `‹ origin` link and optional
  title). Elements that use a natural-case string for TalkBack (uppercased
  visible text) hide the visible text with `clearAndSetSemantics {}` and put the
  description on the tap target.
- `SearchField` is idle (one Button that navigates to Search) on Library and
  Lists and a real `BasicTextField` on Search. Its text is the ViewModel's
  synchronous snapshot state (`SearchViewModel.queryText`), passed down through
  the header slot: never a `UiState` value (see CONVENTIONS).
- Horizontal screen padding is `SCREEN_SIDE_PADDING` (`ui/common/ScreenLayout.kt`,
  22dp trial), one constant so it can be flipped back in one edit.

### Library tabs, ledger rows and the press stamp (3c-4, `ui/library/` + `ui/common/LedgerRow.kt`)

- The Library screen has four sub-tabs (Tracks / Albums / Artists / Genres, `LibrarySubTabRow`). The selected tab
  is `rememberSaveable` state inside `LibraryScreen` (default Tracks), not persisted. Each tab's list state
  is hoisted above the tab switch so a tab keeps its scroll position. The labels sit in a horizontal scroll
  viewport with the sort icon pinned outside it; a programmatic select scrolls the label into view
  (`subTabRevealScroll`, pure and tested). Taps never need it, and when everything fits nothing scrolls.
- Albums, Artists and Genres come from a sibling `LibraryCollectionsViewModel` (states `CollectionUiState<T>`),
  not from `LibraryViewModel`: `LibraryScreen` takes the three `StateFlow`s and collects one only while its tab is
  showing, so a closed tab costs nothing. The deriving (`deriveAlbums`/`deriveArtists`) runs on an injected
  dispatcher (`flowOn`), not on Main.
- `LedgerRow` is the generic list row (leading slot, title, optional secondary line, trailing slot, full-bleed
  dashed divider between rows via `showsDividerAfter`). Its content padding is inside the clickable area so the
  divider and the press stamp bleed edge to edge. Reuse it for album, playlist and queue rows; no track types in it.
- The press stamp (M-09, `PressStampIndication`) is the app's pressed feedback for rows and tiles, in place of
  a ripple: a paper-2 flash, 80ms in and 120ms out, no fade when system animations are off. Use
  `rememberPressStamp()` as the `indication` of a `clickable`.

### Album / artist / genre detail and grouped Search (3c-5a, `ui/detail/`)

- `ui/detail/` holds Album detail, Artist detail and Genre detail (i54-a: `genreDetail/{genreId}`, the same
  pattern; its tracks are `LedgerTrackRow`s so the overflow sheet opens, hosted in `MainActivity`).
  Each has its own screen, view model and `UiState`. Both routes take a
  Long id (`albumDetail/{albumId}`, `artistDetail/{artistId}`) and get a keyed view model in `MainActivity`, the
  same as playlist detail. The header row (album or artist) is picked from `albums()` / `artists()` by id, the
  tracks come from `MediaLibraryRepository.tracksForAlbum` / `tracksForArtist` (ordered by `tracksOfAlbum` /
  `tracksOfArtist`, which agree with the representative-track order). The view models derive on an injected
  dispatcher (`flowOn`), like `LibraryCollectionsViewModel`.
- `DetailPlayback` is the shared play all / shuffle / play-from logic. **Shuffle uses
  `PlaybackController.playQueueShuffled`**, not `playQueue` with a random start index: with shuffle on, Media3
  continues along the shuffled order from the current item's slot, so an explicit start index skips the slots
  before it. Start a shuffled queue with `setMediaItems(items, resetPosition = true)` (first slot in shuffle
  order). Play all turns shuffle off first.
- `SectionHeader` is the shared section label (Artist detail's ALBUMS / TRACKS, Search's SONGS / ARTISTS /
  ALBUMS). Search returns three groups (`SearchUiState.Loaded`: `results` = songs, `artistResults`,
  `albumResults`); artists and albums are capped at `SEARCH_GROUP_CAP`, songs are not. "No results" means all
  three are empty (`hasResults`). `ArtistLedgerRow` (from the Library's Artists tab) is reused for artist results.

### ViewModels that need a navigation argument

`PlaylistDetailViewModel`/`AddToPlaylistViewModel` (Phase 2) are the first
ViewModels needing a runtime value from navigation (a playlist ID; a track
ID) rather than just a fixed repository dependency. Their `Factory` takes
that value as a plain constructor parameter alongside the repository —
`MainActivity` reads it (`NavHost`'s `backStackEntry.arguments` for a real
route argument; a `remember`-held `var` for the add-to-playlist sheet, which
isn't a `NavHost` destination) and passes it into `viewModel(factory = ...)`.

The one thing this requires that fixed-dependency ViewModels didn't: passing
an explicit `key` to `viewModel(key = ..., factory = ...)` whenever the same
screen/call site can be asked for a *different* instance of that argument
during the `Composable`'s lifetime (e.g. the add-to-playlist sheet re-opened
for a different track without the hosting composable itself leaving
composition) — otherwise Compose's default ViewModel caching would keep
handing back the first track's ViewModel forever. A `NavHost` destination
doesn't need this: a new route argument means a new back-stack entry, which
already gets its own `ViewModelStore` for free.

### A modal that spans navigation (the add-to-playlist sheet)

The add-to-playlist bottom sheet isn't a `NavHost` destination — it needs to
be reachable from a track's overflow menu on *any* screen that lists tracks,
without losing whatever screen is underneath it. It's hosted directly in the
`Granted` branch (sibling to the `Scaffold`, not inside it), with its
visibility driven by a plain `remember`-held nullable track ID rather than a
route. This is the pattern to follow for any other cross-screen modal
(future ones, if they come up) — a `NavHost` destination is for "the user is
now looking at a different screen," not for "a transient overlay on top of
whatever they're already looking at."

Known trade-off: because this ViewModel is keyed (`"addToPlaylist_$trackId"`)
against the *Activity*-scoped `ViewModelStoreOwner` (it's outside `NavHost`,
so there's no backstack entry to scope it to), dismissing the sheet doesn't
remove that key's entry — only `ViewModelStore.clear()` on Activity
destruction does. Re-opening the sheet for a different track correctly gets
a fresh instance (a new key is a cache miss), but the *old* one stays
retained, mostly idle thanks to `WhileSubscribed(5_000)` tearing down its
Flow subscription. Small per-instance cost, unbounded over a long session
opening the sheet for many different tracks — known, not yet worth the
complexity of a manual `ViewModelStore` eviction for how rarely this sheet
is likely reopened per session.

### Bottom sheets (3c-3, `ui/sheets/`)

Every overflow menu and the Library's sort control is a bottom sheet on one shared frame,
`BottomSheetFrame`: Material's `ModalBottomSheet` for the scrim, dismissal, focus and TalkBack dismiss
action, with its chrome replaced (transparent container, no corner radius, no elevation) and the paper
surface drawn by hand with a zigzag top edge (`tornBarPath`, 24dp teeth, one filled path, never
`Modifier.clip`) and a 40 x 4dp handle under it (i125-d). Small shared pieces live in `SheetParts.kt` (2dp rule, dashed divider, title, action row,
`BracketToggle`, stacked tile, header). Rules to keep:
- Shared controls of the identity (i125-d, all in `ui/common/`, reuse them instead of building another):
  `SegmentedControl` (square cells, 1dp ink border, selected = ink fill, 48dp tall and at least 48dp wide; Theme in
  Settings, Minimum rating in Sort & filter), `SonataSwitch` (square 1.5dp ink-outline track, ink fill when on; purely
  visual, the row that holds it is the toggleable), `DestructiveButton` (2dp accent-strong outline, the only way a
  dialog shows a destructive confirm), `SonataSnackbar` / `SonataSnackbarHost` (ink surface, message left, detail in
  `SonataData` right; the host shows a snackbar's `actionLabel` as that detail text, there are no snackbar actions),
  and `UnderlineButtonStyle.Link` (ink text, dashed underline). `BracketToggle` stays for checkbox rows (Favorites only,
  Add to playlist, Excluded folders).
- A sheet is stateless: it takes data and callbacks. Track overflow, track info and add-to-list are hosted in
  `MainActivity` (Library and Search rows both open them); Sort & Filter and Playlist overflow are hosted by
  the screen that owns their data.
- Every action row closes the sheet FIRST (`onDismiss`), then runs, so navigation or a follow-on sheet never
  opens underneath it.
- Sort & Filter edits a local `SortFilterDraft`; only `apply` writes, in ONE DataStore edit
  (`PreferencesRepository.setSortAndFilter`), so the library re-sorts once.
- Pure display logic (track info strings) is in `TrackInfoFormat.kt`, unit-tested.

### Icons (3c-7, `ui/icons/SonataIcons.kt`)

Every glyph in the app comes from `SonataIcons`: feather-style `ImageVector`s (24x24, 2px stroke, round caps
and joins, outline, colour-neutral) used through `Icon(imageVector, tint = ...)`, so tinting works as it did
with Material icons. Do not add `androidx.compose.material.icons` imports (the extended-icons dependency was
removed); add a new glyph to `SonataIcons` instead. Bespoke shapes stay drawn where they are used: the
equalizer bars, the scrub playhead, the torn edges and Now Playing's and the mini-player's play/pause.
The launcher icon, its themed layer and the splash reuse `drawable/ic_launcher_foreground.xml` (paper
`sonata_paper` behind it); there is no separate splash art and no `androidx.core.splashscreen` dependency.

### One shared library query (3c-11, `data/library/MediaLibraryRepository`)

`tracks()` is a shared flow: ONE MediaStore query and ONE `ContentObserver` serve every subscriber (screens,
`FavoriteRepository`, `PlaylistRepository`, the shuffle button), with the latest list replayed to a late subscriber.
It keeps running 5 seconds after the last subscriber leaves and then drops its cache, so a quick screen switch does
not re-query and the next cold subscriber always starts from a fresh query. `albums()`, `artists()`,
`tracksForAlbum()` and `tracksForArtist()` derive from it. Subscribe only after the media permission is held.

Library filter (i50-a): `tracks()` is the FILTERED library (minimum length and excluded folders from `PreferencesRepository.libraryFilter`, applied by the pure `applyLibraryFilter`), `allTracks()` is the raw MediaStore list. New screens that list tracks use `tracks()`; only code that must resolve a track that is already playing (Now Playing "more", Queue history replay) uses `allTracks()`. Still one query and one observer: the filtered flow is a cheap `combine` over the raw shared flow (own `shareIn` with no extra grace period, so the observer still goes 5 s after the last subscriber). `Track.folder` is a normalized relative path (`Music/Rec/`) from `RELATIVE_PATH` on API 29+ and `DATA` on API 26-28. Nothing in Room is touched by the filter: hidden tracks only stop showing.

Genre (i54-a): normalized once in `toTrack` (`Track.genre`, via `normalizeGenre` in `data/library/Genres.kt`; GENRE column on API 30+, a Genres-table map built inside the same `queryTracks` on 26-29) and grouped by `genres()` / `tracksForGenre()`; nothing else parses genre strings.

### Manual rescan (i14, `data/library/LibraryRescanner`)

`LibraryRescanner.rescan()` asks the system `MediaScannerConnection` to scan the public Music folder (audio files found by extension, the folder path itself as fallback) and returns once every path called back or after 30 s (`RescanResult(pathsSent, timedOut)`). It adds no MediaStore query: the list refreshes through the shared `tracks()` flow and its `ContentObserver`. The Android call is injected as a function so the logic is JVM-testable. `LibraryViewModel.rescan()` ignores a second call while one runs.

The in-flight guard and result channel live in `ui/library/LibraryRescanCoordinator` (i15-a), built once in `SonataApplication` on the application scope. Library and Settings both call its `rescan()`, so a second tap from either screen is ignored, one snackbar stream reports the outcome, and a scan started from Settings outlives that screen. Any new rescan entry point should call the coordinator, not `LibraryRescanner` directly.

### Theme and the Theme setting (i125-b, `ui/theme/`, `ui/settings/`)

The app has two palettes, light (the default) and dark, with the same role mapping. `SonataTheme(darkTheme = false, content)` picks the scheme: `lightColorScheme` or `darkColorScheme` (`primary` = accent-strong, `surfaceContainer*` and `surfaceVariant` = paper-2, `inverseSurface` = ink, and so on). `SonataShock` (the accent) is in no Material role.

Colors with no Material role go through `SonataExtraColors`, a data class of the active theme's decorative tones (`shock`, `paper2`, `raised`, `rule`, `ruleSoft`, `scrim`, `playDisc`, `playGlyph`, `onAccent`), provided by `SonataTheme` through `LocalSonataExtraColors`. Read it in a composable as `LocalSonataExtraColors.current.shock`; hoist the value out of `drawBehind`/`Canvas` lambdas, which are not composable. Do not import the light `Sonata*` constants in a composable: the dark theme would keep the light tone. The constants stay for the theme itself and for previews. Text never uses `shock`; text and icons use `colorScheme` roles (`primary`, `onSurface`, `onSurfaceVariant`).

- Halftone covers are drawn on `LocalSonataExtraColors.current.paper2` (the active paper-2), so they do not vanish in dark. Album art itself is never themed.
- Sheets and dialogs sit on `raised` (the ground in light, paper-2 in dark).
- `MainActivity` collects `PreferencesRepository.themeMode` (`collectAsStateWithLifecycle`, seeded with a value read once before `setContent`, so there is no light first frame) and passes `resolveDarkTheme(mode, isSystemInDarkTheme())` to `SonataTheme`. Switching recomposes; there is no activity recreate. The activity declares `android:configChanges="uiMode"` so that SYSTEM following the phone's dark setting does not recreate it either. A `DisposableEffect` re-applies `enableEdgeToEdge` with a matching `SystemBarStyle` (dark icons on light, light icons on dark) whenever the resolved value changes.
- Dynamic color (Material You wallpaper colors) stays off.

### Settings (i15-a, `ui/settings/`)

Settings is a `ScreenHeader.Back` route (`ROUTE_SETTINGS`) reached from the "settings" link at the top-right of the Library and Lists headers (`NavHeader`'s `onSettingsClick`; Search has none). Its content is pure: `buildSettingsSections(version, trackCount)` returns an ordered `List<SettingsSection>`, and `SettingsScreen` draws whatever it is given. A new section (Equalizer, Backup, Crash log) is one more entry in that builder, with no screen change. `SettingsViewModel` takes a `VersionProvider` (production: `PackageVersionProvider`, which reads `PackageManager` at runtime) and `MediaLibraryRepository.tracks()`; the track count starts as the null loading placeholder, not 0.

The Appearance section comes first (i125-b): one `SettingsRow.Theme(mode)` row (Light, Dark, System) with the help line "System follows the phone's dark theme. Album art never changes." under it. Tapping it opens `ui/sheets/ThemeSheet` (the same `OptionRow` choice as the normalization sheet), whose choice calls `SettingsViewModel.onThemeModeSelected`, which saves the mode; the row follows the store's flow.

The Audio section is always present (i49-b): its first row is `SettingsRow.VolumeNormalization(mode)` (ReplayGain off / track / album from `PreferencesRepository.replayGainMode`, TRACK until the store answers), then the system equalizer row only when a panel exists. The row's value is the trailing short label; tapping it opens `ui/sheets/VolumeNormalizationSheet` (a `BottomSheetFrame` with `OptionRow` choices, the same pattern as the minimum-length sheet, no `DropdownMenu`). Choosing a mode calls `SettingsViewModel.onVolumeNormalizationSelected`, which writes the store; the row follows the store's flow, not the tap.

The last About row is `SettingsRow.CopyDeviceInfo` (i98, "Salin info perangkat"). `SettingsViewModel.deviceInfoReport()` builds the text from the rows currently shown plus a `DeviceInfoProvider` (production: `AndroidDeviceInfoProvider`, reads `Build.*`); `MainActivity` owns the clipboard write and the snackbar. The text format lives only in `diagnostics/DeviceInfoText.kt`: `formatDeviceBlock` (four lines: app version, database version, phone, Android) is the shared block, and the crash report (#97) must reuse it rather than define a second format. Counts only, never titles or paths.

### Licenses (i15-b, `ui/settings/`)

The Licenses screen is a `ScreenHeader.Back` route (`ROUTE_LICENSES`, back link to Settings), reached from the "Open-source licenses" section's "Licenses" row (`SettingsRow.Licenses`). Its rows come from `OpenSourceLicenses.entries`: a hand-maintained, checked-in list, no Gradle plugin. A JVM drift guard (`OpenSourceLicensesTest`) fails if an `implementation(libs.…)` alias in `app/build.gradle.kts` is not covered by an entry (`covers`, exact or `prefix.*`), or if an entry's license text is missing. Adding a dependency means adding it to an entry in the same change.

Each license text is a raw resource (`res/raw/<licenseKey>.txt`, e.g. `apache_2_0`, `ofl_1_1`), shared by every entry under that license. Tapping a row opens a sub-screen route, `licenseText/{licenseKey}` (`ROUTE_LICENSE_TEXT_PATTERN`, built with `licenseTextRoute`), whose `LicenseTextViewModel` reads the raw file lazily through an injected `(Int) -> String` reader on `Dispatchers.IO`, so the read never happens in composition or on launch. It is a sub-screen rather than a bottom sheet because the Apache text is long. Mono, one vertical scroll, no WebView.

### Stats screen (i59-b, `ui/stats/`)

The stats ("edition") page is a `ScreenHeader.Back` route (`ROUTE_STATS`, header "EDITION", back link to Settings), reached from the Settings > Library "listening history" row (`SettingsRow.ListenedPlays`, now tappable and keeping its plays value; `SettingsScreen`'s `onListeningHistoryClick`). Its `StatsViewModel` (via `StatsViewModel.Factory(app.statsRepository)`, scoped to the back-stack entry) holds the range choice in memory only (week, month, year, all time; default month) and maps `StatsRepository.stats(range)` to `StatsUiState` (Loading, Empty, Loaded, each carrying the range). `StatsScreen` is stateless: it takes the state, a `today: LocalDate` captured once per visit in `MainActivity`, and `onRangeSelected`. The range picker stays on screen in every state. The dates and the plural and duration wording come from the pure `StatsFormat.kt` (`formatListenTotal`, `mastheadText`, `busiestDayText`, `playsText`), which is English-only and JVM-tested. The top tracks, artists and albums are display-only `LedgerRow`s, numbered and read as one TalkBack item each; nothing on this page is tappable besides the range picker.

### Auto collections (i53-a, `ui/collection/`)

The automatic collections (recently added, never played, most played) share one parameterized route and screen, `autoCollection/{kind}` and `AutoCollectionScreen`, reached from the Lists screen's "auto" section (`AutoCollectionRows`, counts from the same view models). A new collection is a new `AutoCollection` value plus a selection function; its Lists row comes with it. "Never played" (i53-b) is the library minus `ListenRepository.listenedTrackIds()` (the distinct LISTENED track ids of #52's history, re-emitting on every listens write, deduped by id set), through `selectNeverPlayed`; tap counts are not an input.

### Online sources (i116-a, `data/online/`)

The only network feature (PRD, "Online sources"; issues #116 and #117). This slice is the data layer below the UI: settings values, HTTP, matcher, cache, queue and "clear online data". Settings rows and showing the art came in i116-b; the per-album cover actions, the backup rule and the README came in i116-c. Off means off: the switch is `PreferencesRepository.onlineSourcesEnabled` (default false), `onlineWifiOnly` (default true), `onlineExplainerShown` (default false). The downloaded art and the lookup records are never backed up; only the list of removed covers is (see Backup below).

**What runs at start.** `SonataApplication.onCreate` launches `onlineSourcesCoordinator.start()` in `applicationScope`, which only collects the one switch flag (a DataStore read off the main thread). While it is false nothing else is built: no network monitor, no queue, no repository, no database access, no request. Turning it on creates and starts the `ConnectivityManager` default-network callback (`AndroidOnlineNetworkMonitor`, needs `ACCESS_NETWORK_STATE`) and `OnlineArtQueue`; turning it off stops both and closes the gate. Turning it off deletes nothing.

**The gate.** One pure function, `onlineRequestsAllowed(enabled, wifiOnly, networkAvailable, networkUnmetered)` = enabled AND available AND (NOT wifiOnly OR unmetered). `OnlineSourcesCoordinator.requestsAllowed()` evaluates it over the latest values. It is checked before every request: by the queue loop, by `OnlineArtRepository.fetch` before the search, before each front-art lookup and before the download, and again inside `HttpOnlineArtApi` after the rate-limiter wait. A closed gate makes the queue wait on a signal (`wake()`: network change, Wi-Fi-only change, new visible request); it never polls.

**Pieces** (all in `data/online/`; the pure ones are JVM-tested on recorded responses in `app/src/test/resources/musicbrainz/`, none touches the network):
- `onlineAlbumKey(title, artist)`: lowercase, trimmed, whitespace-collapsed, joined by U+001F; null (never queried) for a blank/Unknown/`<unknown>` title or artist. Not the MediaStore album id. The image file is `cacheDir/online-art/<sha1(key)>.jpg` (`onlineArtFileName`), never stored in the row.
- `OnlineMatchText`: `normalizeMatchText` (lowercase, apostrophes dropped, other punctuation to space) and `normalizeAlbumTitleForMatch` (also strips TRAILING `(...)`/`[...]` groups containing an edition word: edition, deluxe, remaster, remastered, expanded, anniversary, bonus, reissue, special; `(Live)` is kept).
- `MusicBrainzSearch`: `release:"<title>" AND artist:"<artist>"`, Lucene specials escaped, `fmt=json&limit=10`.
- `MusicBrainzRelease`: `parseMusicBrainzReleases` (a search; `hasFrontArt` stays null because a search response has no `cover-art-archive` block) and `parseFrontArtFlag` (a release lookup, `/ws/2/release/<mbid>?fmt=json`).
- `OnlineAlbumMatcher`: candidate = score >= 90, normalized title equal, some credited artist equal, local track count <= release track count, front art true. Order: exact track count, higher score, earlier date (none last), input order. Two or more at the top rank from different release groups = NotFound. Up to 8 candidate ids are kept for i116-c.
- `resolveFrontArt` (the production flow, since the search has no front flag): filter and rank without the front rule, then look the flag up in rank order through the shared limiter, at most 3 lookups per album, first with front art wins; lookups continue only inside the winner's rank tier so the ambiguity rule still sees tied rivals. A failed lookup is a temporary failure. i116-c: a FOUND match keeps up to `OnlineAlbumMatcher.MAX_CANDIDATE_IDS` (8) candidate ids. The verified ones come first, then the rest of the ranked list with front art unverified (`resolveFrontArt(includeUnverifiedCandidates = true)`, used by `fetch` only). A candidate without front art fails to load in the change-cover sheet and is left out there; ids looked up and found to have no front art are not offered.
- `MusicBrainzRateLimiter`: one instance per process (`SonataApplication.musicBrainzRateLimiter`), a mutex-serialised "at most one request per second" with an injected clock and sleep. i117-a must share it.
- `OnlineHttpClient` (`HttpURLConnection`, no library; `coil-network-okhttp` is not needed because Coil loads the downloaded `File` with its core file support): User-Agent `onlineUserAgent(versionName)` on every hop, redirects handled by hand (https only, 5 hops; the CAA redirects to archive.org), connect 10 s / read 20 s, body size caps, JSON via `org.json`. Images are written to `<name>.tmp` and renamed. Any failure returns null/false: silent. Always called on `Dispatchers.IO`.
- `OnlineArtRepository`: `fetch` = search, resolve, download `https://coverartarchive.org/release/<mbid>/front-500`, then one `online_album_art` row. NOT_FOUND is cached too and retried after 90 days (`shouldQueryOnlineAlbum`, `ONLINE_NOT_FOUND_RETRY_AGE_MS`); FOUND and REMOVED are never re-queried automatically. A non-200 or failed download is a temporary failure and writes no row. `clearOnlineData()` deletes the FOUND and NOT_FOUND rows and the whole `online-art` folder, but keeps the REMOVED rows (the user's decisions, not fetched data; the confirmation says "your removed covers stay removed"). A fetch in flight at that moment writes nothing (generation counter under a mutex). `clearOnlineData` also deletes every `online_genre` row (i117-a). File work runs on an injected `io` dispatcher (default `Dispatchers.IO`), so tests keep it on their own scheduler.
- `OnlineArtQueue`: visible requests first (newest first), then due retries, then the sweep over the rest of the library (albums with no embedded art, probed by `EmbeddedArtProbe` at 32 px off the main thread, and no cache row). One album in flight. The sweep starts 10 s after `start()`. Temporary failures retry after 30 s then 60 s, three attempts then given up until the next app start; three failures in a row pause the queue 5 min. In-process only (no WorkManager): leftovers continue on the next start. The dispatcher is injected (`OnlineArtQueueTest` uses virtual time).

**Room.** `online_album_art(albumKey PK, status, releaseId?, releaseGroupId?, candidateIds?, fetchedAt)`, schema v6 (`AutoMigration(5, 6)`, `app/schemas/.../6.json`), `OnlineAlbumArtDao`.

**Online genre fill (i117-a).** Fills ONLY tracks whose own genre is null; a file tag is never replaced. Source per album: the release group stored by i116-a (`online_album_art.releaseGroupId`, any status while the id is still there; REMOVED clears it) via `/ws/2/release-group/<id>?inc=genres`; without one (or when its genres give nothing usable) the album's primary artist via `/ws/2/artist/?query=artist:"<name>"&limit=5`, accepted by `OnlineArtistMatcher` only when exactly one result scores 100 with an equal normalized name and no other result scores 90 or more, then `/ws/2/artist/<id>?inc=genres`. If i116-a never queried the album, `OnlineArtRepository.fetchGenre` runs the same album match first, but stores no `online_album_art` row and downloads no image. `chooseOnlineGenre` drops names whose `familyOf` is null or OTHER, takes the highest vote count (ties alphabetical) and stores the MusicBrainz name; nothing usable stores a null-genre row, retried after 90 days (`ONLINE_NOT_FOUND_RETRY_AGE_MS`). `online_genre(key PK, genre?, source RELEASE_GROUP|ARTIST, mbid?, fetchedAt)`, schema v7 (`AutoMigration(6, 7)`), `OnlineGenreDao`. Queue: the lowest priority in `OnlineArtQueue`, only after the cover sweep has walked the whole library, one album at a time, only for `OnlineSweepAlbum.hasEmptyGenre`; same gate, same limiter, same retry/backoff (genre work shares the `handled`/`retries` maps under a `genre:` key prefix). Applying: `MediaLibraryRepository.sharedTracks` runs `applyOnlineGenres` through `withOnlineGenres` (injected `onlineGenres` flow, ioDispatcher): the plain list is emitted as soon as it is read, the fill follows when the cache arrives, a switch or cache change re-applies it to the list already read (no MediaStore query), and with the switch OFF the overlay is `OnlineGenreOverlay.OFF` and the list passes through as the same instance. Filled tracks carry `Track.genreSource = ONLINE` and the title-cased name (`onlineGenreDisplayName`), so they group with a file tag of the same name in `deriveGenres`. `SonataApplication.onlineGenreOverlay` reads the database only while the switch is on.

**Licence check, genres (i117-a, read 2026-11-13 from musicbrainz.org/doc/About/Data_License and musicbrainz.org/doc/MusicBrainz_Database).** Verified: core data (artists, release groups, releases) is CC0; supplementary data, which explicitly includes "tags (including genre associations)", is CC BY-NC-SA 3.0 (non-commercial, credit MusicBrainz, share-alike for derivatives). Genres fall under the supplementary licence, so they need attribution and non-commercial use. Sonata is personal and non-commercial; the genres live only in the app database on the phone, are never written into files and never shipped in the APK. Attribution: a plain text entry "MusicBrainz genre data (CC BY-NC-SA 3.0)" on the offline licenses screen (`res/raw/cc_by_nc_sa_3_0.txt`, a plain-language notice with the links, not the legal text). Keep the app non-commercial and do not bundle a genre cache.

**Licence check (read 2026-11-12 from musicbrainz.org/doc/About/Data_License and musicbrainz.org/doc/Cover_Art_Archive).**
- MusicBrainz core data (what the release search returns: titles, artists, track counts, dates, ids) is CC0, public domain. The supplementary data is CC BY-NC-SA 3.0. Cover matching uses only core data. Genres (i117-a) are supplementary data and are covered by the genre-fill notes above.
- The MusicBrainz data licence page states that the dataset does not contain cover art; cover art comes from the Cover Art Archive. The CAA page says the covers are collected for archival purposes, are accessible to the public, and "use the images at your own risk", asking users to respect the rights of artists and labels. It grants no licence: the images remain the rights holders' property.
- Consequence for Sonata: the APK is personal and non-commercial, and what is downloaded is cached in the app's cache dir on the listener's own phone, shown only next to music that listener already owns, never redistributed, never bundled into the APK, never written into the music files. That fits "use at your own risk" for personal use. If the APK is given to friends, each friend's phone fetches its own copies; the APK itself carries no cover art. Do not bundle a cache, do not ship covers in a release, and keep the app non-commercial.
- The MusicBrainz rate-limiting page asks for a meaningful User-Agent and answers with 503 when a client is throttled; the 1 request per second limiter and the `Sonata/<version> ( https://github.com/akusoo )` User-Agent follow it. The page https://musicbrainz.org/doc/About/Data_License answered with a connection reset on the first fetch and was read on a second try; nothing here is guessed.

**Per-album cover actions (i116-c).** Offered on the album detail only when `shouldShowCoverActions(switchOn, hasEmbeddedArt)` holds (switch on, the album has no embedded art) and the album has an online key (a real title and artist). The album's `more` link opens `AlbumOverflowSheet` (`ui/sheets/`): "change cover" and "remove online cover". Neither is destructive; a removed cover comes back through "change cover", and both rows are shown whatever the row's status.
- `AlbumDetailViewModel` takes an `OnlineCovers` holder (`ui/detail/`): the switch flow, the repository as a lambda, the gate (`requestsAllowed`) and the embedded-art probe. `OnlineCovers.Off` is the default (tests, previews), so a screen built without Online sources never touches the repository. `SonataApplication.onlineCovers` supplies the real one. The probe runs once per album, not per library emission.
- "Change cover": `onChangeCoverOpened` lists `candidateIdsFor` without the current release (`currentReleaseIdFor`, the FOUND row's release), up to 8, and asks `candidateThumbnail` for each in turn (on the injected IO dispatcher). A thumbnail that fails or is refused by the gate is left out, so the sheet fills in one by one. When nothing is listed and the load is done, the sheet says one line: "No other covers found, or you are offline." Works on REMOVED albums: their candidate ids are kept.
- `ChangeCoverSheet` (`ui/sheets/`) shows the candidates as halftone tiles, four to a row: each is decoded and run through the same `HalftoneTransformation` as the album tiles (torn shape, paper outside it), on `Dispatchers.Default`, with `HalftonePlaceholder` until then. No clip. A tap calls `onCoverPicked`; the sheet stays open during the download and closes when the choice is stored. A failed download keeps the sheet open with one line in accentStrong and the old cover.
- `chooseCover` downloads to a `<file>.choose` staging file beside the cache, then renames it over the cached file and stores FOUND with that release id (candidate ids and release group kept). `removeCover` deletes the cached file and stores REMOVED (candidate ids kept, release id cleared). A successful `chooseCover` and every `removeCover` bump `cacheEpoch`, because the Coil memory key is `<uri>|online-art/<epoch>/<albumKey>` and the same key would otherwise show the old bitmap. `candidateThumbnail` downloads to a temp file in `online-art`, reads it, deletes it: nothing is stored and no row is written.

**Backup (i116-c, `data/backup/`).** `BackupData.removedOnlineCovers` is a sorted list of the album keys whose row is REMOVED, written as `removedOnlineCovers` in the JSON. The field is optional on read: a file without it (any version-1 backup from before this change) restores with an empty list, and an older app ignores the field, as it ignores any unknown key. The format version stays 1: the field is additive and optional, so no bump is needed. FOUND and NOT_FOUND rows and the images are not backed up.
- Gabung (merge): each key from the file becomes a REMOVED row, keeping the device's candidate ids for that album; a key that is already REMOVED is left as it is, so restoring the same file twice changes nothing.
- Ganti (replace): `clearAll` first deletes the device's REMOVED rows, then the file's keys are written as above.
- The cached image file of a restored REMOVED album is not deleted by the restore; it is never shown for a non-FOUND row and the next "clear online data" removes it.

**Showing online art (i116-b).** Tiles know only a track URI, so `OnlineArtTiles` (`ui/common/`, provided as `LocalOnlineArtTiles`) holds one immutable snapshot (track index, FOUND files from `OnlineArtRepository.foundArt()`, `cacheEpoch`) built off the main thread and only while the switch is on; `modelFor(uri)` is a map lookup, and `AlbumArt` reads it through `derivedStateOf` so only the tiles of an arrived album recompose. Chain: embedded art, then the cached online file (`shouldShowOnlineArt`), then the placeholder; with no embedded art and the switch on the fetcher calls `requestVisible` once. The Coil memory key for online art is `<uri>|online-art/<epoch>/<albumKey>` (`onlineArtCacheKey`), present only while the switch is on and the album is FOUND; switching off drops the target so the key reverts to the plain URI key, and "clear online data" bumps the epoch so no stale bitmap can match. Settings: "Online" section between Data and Audio, explainer shown once (`onlineExplainerShown`).

### Remote library (i135, `data/remote/`)

Opt-in (Settings switch, OFF by default) streaming from the user's own Subsonic/Navidrome server. i135-a is the data
layer only; Settings, library rows and playback come in i135-b/c/d.

- **One host.** Requests go only to the base URL the user typed (must be `https://`, `checkServerUrl` rejects `http://`;
  no network security config). No telemetry, every failure is silent. While the switch is off nothing here makes a request
  or registers a network callback, and cold start is untouched (`RemoteLibrarySync.start()` is a warm-up that reads one
  flag).
- **Token auth.** `u`, `t = md5(password + s)`, `s` a fresh random hex salt per request, `v=1.16.1`, `c=sonata`, `f=json`
  (`RemoteUrls.kt`, one pure URL builder). The password is never in a URL. The URL carries the token, so it is never
  logged (at most the endpoint name); `RemoteServer.toString()` is redacted.
- **Encrypted password.** AES/GCM key in the Android Keystore (alias `sonata_server_password`) behind `SecretCipher`;
  DataStore holds ciphertext + IV only. A password that does not decrypt (auto-backup restored DataStore onto a new phone
  without the key) reads as `NEEDS_PASSWORD`, never a crash. Server settings and credentials are not in Sonata's backup
  file.
- **Stable negative ids.** `remote_track.id` is negative (`min(min(id), 0) - 1`, assigned inside the page transaction),
  once per `remoteId`, never reused or changed. It is the id favorites, playlists, ratings, listens and play counts store,
  so it survives syncs, URL changes and restarts.
- **Never delete, mark missing.** A sync never deletes rows. Only a successful COMPLETE sync (every page fetched) sets
  `missing = 1` on rows it did not see; a partial or failed sync changes no flag. A returning song keeps its id.
- **Sync triggers.** Once per app start, at the earliest 10 s after start, on `refresh()`, never a polling loop. Pages of
  500 via `search3` with an empty query, one transaction per page. One sync at a time (a second `refresh()` joins it).
  Result and time go to DataStore (`remoteLastSyncAt/Result`).
- **Reachability.** `RemoteLibrarySync.state` (`RemoteServerState`): updated by sync/ping results and by a network callback
  (loss -> `UNREACHABLE`, comeback -> one ping). It owns its own `AndroidOnlineNetworkMonitor` instance, not the Online
  sources one (`stop()` there clears the single callback).
- **HTTP.** `HttpSubsonicApi` over `OnlineHttpClient.getTextResult`, which (unlike `getText`) tells a non-200 answer
  (SERVER_ERROR) from no connection (UNREACHABLE).
- **Exception to "do not cache the library".** `remote_track` is a deliberate cache: the server is not on the phone, so the
  catalog must be. Local library data still comes only from `MediaStore`.

### Motion (i125-f, `ui/common/Motion.kt`)

- `Motion.kt` is the single place for phone motion values (screen push, container transform, row stagger,
  cross-fade). The sheet and snackbar enter specs belong to Material3 and the cover wobble to `wobbleAngle` in
  `NowPlayingScreen.kt` (3c-13); neither is overridden. Change a value there, never at the call site. Source of truth:
  `docs/design/identity-2026-11/README.md`, "Motion (phone values)".
- The pure helper `rowStaggerDelayMs` is unit-tested in `MotionTest`.
  Compose modifiers live in `MotionModifiers.kt`: `rowFadeUp` (first-load row fade-up, `graphicsLayer` only) and
  `rememberRowIntroGate` (closes the first-load window after one frame, so later rows never animate).
- Reduced motion comes from `rememberAnimationsEnabled()` (the animator duration scale). Read once, as before.

## Package layout (package-by-feature, not package-by-layer)

```
com.fadhli.sonata/
  SonataApplication.kt
  MainActivity.kt
  diagnostics/      # device-info text (formatDeviceBlock shared with the crash report), Build.* provider
  ui/
    theme/          # SonataTheme(darkTheme), color/type — Concept C light and dark palettes (Theme setting), no dynamic color, decorative colors via SonataExtraColors. Type: Archivo for UI text, JetBrains Mono only for data via the top-level `SonataData` TextStyle (tabular figures); use it for times, counts, dates, sizes, paths, version
    permission/      # runtime READ_MEDIA_AUDIO/READ_EXTERNAL_STORAGE gate
    common/          # shared composables: screen headers, search field, art tiles, dialogs
    navigation/      # route constants, header/tab decisions (pure, tested), RouteHeader
    library/         # song/album/artist browsing, sort/filter
    nowplaying/      # full Now Playing screen + mini-player
    playlist/        # playlist CRUD, playlist detail
    queue/           # play queue: reorder, remove
    search/          # library search — own screen/route (its field lives in the header)
    settings/
  playback/
    PlaybackService.kt      # Media3 MediaSessionService (foreground service)
    PlaybackController.kt   # wraps MediaController, exposes playback state as Flow
  data/
    library/         # MediaStore query layer (the raw device library)
    db/               # Room: playlists, favorites, play history
    playlist/           # joins Room's playlist membership with live MediaStore tracks
    favorites/           # joins Room's favorites table with live MediaStore tracks
    prefs/             # DataStore: sort/filter settings, last-played state
    online/            # opt-in Online sources (i116): MusicBrainz match, CAA art, queue, cache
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
- Auto-play on headset (i51-a): `PlaybackService` registers an
  `AudioDeviceCallback` on the main handler and feeds the connected output
  sinks to `HeadsetConnectionTracker`; on a real none -> headset transition
  (not the initial device list, not a second device) it reads the
  `autoPlayOnHeadset` preference and asks the pure `shouldAutoPlay`. The limit
  is deliberate: it only works while the process is alive (no extra
  permission, no manifest receiver, `ACTION_HEADSET_PLUG` cannot be declared
  on API 26+). If Android 12+ refuses the foreground-service start, Media3's
  `MediaSessionService.Listener` makes the service pause again.

## Data layer

- **Library data** (the actual audio files) comes from `MediaStore` via
  `ContentResolver`, queried off the main thread, exposed as `Flow<List<Track>>`.
  Never cache the whole library scan result stale in a database — MediaStore
  is the source of truth for what tracks exist; re-query (or use a
  `ContentObserver`) rather than letting Sonata's idea of the library drift
  from the device's.
- **User-generated data** — playlists, favorites, custom track metadata
  overrides, play counts — lives in Room, keyed by the `MediaStore` track ID.
  **Schema changes are migrations, never resets** (rule set with the first
  one, `SonataDatabase` 1 → 2 in Phase 3b-2): this database holds real
  playlists, so there is no `fallbackToDestructiveMigration` and there must
  not be one. Additive changes use `@AutoMigration(from = n, to = n + 1)`;
  bump `version` *before* building (KSP overwrites the committed
  `app/schemas/.../<version>.json` for the current version), commit the
  generated JSON (never hand-edit, never touch an older one — it describes
  what is installed on the device), and prove row preservation in
  `SonataDatabaseMigrationTest` (`androidTest`, `MigrationTestHelper`).
  Anything beyond an additive nullable column (new index/FK, rename,
  non-null column) needs its own review: it can take Room's table-rebuild
  path, where `ON DELETE CASCADE` on `playlist_tracks` is the danger.
- **Preferences** (sort order, favorites-only filter, last-played queue/
  position/shuffle/repeat state, and the Theme choice) live in Jetpack DataStore
  (`androidx.datastore.preferences`). The Theme choice is `ThemeMode`
  (LIGHT, DARK, SYSTEM) under `PreferencesRepository.themeMode`, stored by enum
  name, default LIGHT; an unknown stored value reads as LIGHT (i125-b). It is
  in the backup as an optional field (`BackupFormat.themeMode`), so a backup
  from before the setting still imports, as LIGHT.

- **M3U playlists** (`data/m3u/`): pure-Kotlin parser, writer and matcher (plus `M3uImporter` / `M3uExporter` use cases); entries are matched by path suffix, then `#EXTINF` artist + title, against `allTracks()` (unfiltered), never `tracks()`. Playlists keep only MediaStore track ids in Room, so no schema change.

### Play counts ("most played")

`play_counts` (Room, DB v3: `trackId` PK, `count`, `lastTappedAt`) holds how often the user tapped a track to play it. Only a deliberate row tap counts: call sites pass `playQueue(tracks, index, countAsUserPick = true)` and `PlaybackController` reports the tapped track to `onUserPick`, which `SonataApplication` wires to `PlayCountRepository.recordTap`. Auto-advance, smart-shuffle top-ups, play all, shuffle and overflow actions never pass the flag, so a new playback entry point is uncounted unless it opts in. `PlayCountRepository.mostPlayed()` joins the counts with the live library (deleted files drop out, no cleanup job).

### Listening history (i52, `data/listen/`, `playback/ListenTracker`)

The `listens` table (Room v4) stores RAW data, one row per play instance that actually played (more than 0 ms): `trackId` (MediaStore id, no FK), `startedAt` (wall clock), `listenedMs` (accumulated playing time), `durationMs?`, `source` (`USER` / `SMART_SHUFFLE` / `QUEUE`, stored as the enum name). "Listened" vs "skipped" is DERIVED, never stored: `ListenRules` (`listenedMs >= min(30 s, duration / 2)`, unknown duration uses 30 s) is the one Kotlin rule, and the DAO applies the same threshold in SQL with the cap passed in as a parameter. Read "a listen" through the listened-only reads (`allNewestFirst`, `listenedCount`, `listenedTrackIds`, via `ListenRepository`, which hides the cap); `allPlaysNewestFirst` is the raw read with skips, for skip signals and backup. `play_counts` is separate and unchanged (it means "tracks I tapped"). The writer is a pure `ListenTracker` (injected clocks, no Android types) owned by `PlaybackService` with a `Player.Listener` on its own ExoPlayer, so it counts while the UI is closed. It flushes on pause, on transition, every 30 s while playing (and at the listened threshold), and in `onDestroy`. `ListenRecorder` queues those calls on one channel and writes on the application scope, so an insert always precedes its updates and a destroyed service cannot cancel them. `PlaybackController` only tags items with the source extra (`EXTRA_LISTEN_SOURCE`); `resolveListenSource` applies the transition-reason rule in the service.

`StatsRepository` (i59-a, `data/stats/`): statistics (top tracks/artists/albums, total time, busiest day per calendar range) are derived from the listened plays in `listens` (`listenedSince` / `listenedPlays`) + `MediaLibraryRepository.tracks()` by the pure `computeStats`, recomputed on either input changing and never stored; listens of tracks no longer in the library resolve to nothing.

`OnThisDayRepository` (i57, `data/onthisday/`): the library's "on this day" strip, same inputs as Stats. The pure `onThisDayWindows` cuts one closed epoch-millis window per earlier year (oldest first, 29 Feb maps to 28 Feb, last year's window clipped at 31 Dec) from the oldest listened play (`earliestListenedAt`); one range query per window (`listenedBetween`) is combined with the live `tracks()` and ranked by the pure `selectOnThisDay` (listen count, then latest listen, max 10, deleted tracks skipped without costing a slot). "Today" is read from the clock every time the `listens` table changes (each write re-runs the cheap `earliestListenedAt` MIN query) and when collection starts; `distinctUntilChanged` on the pair (earliest play, local date) means listen progress writes within the same day do not restart the window queries, while a new earliest play or a new date does. There is no midnight tick, and a library-only change keeps the date the strip already has. The quick-access strips on the Tracks tab (most played, on this day) share `ui/library/TrackStrip.kt`.

The `ratings` table (Room v5, i66-a) holds one row per rated track (`trackId` = MediaStore id, no FK; `rating` 1..5; `updatedAt`); an unrated track has no row. `RatingRepository` (`data/rating/`) exposes `rating(trackId)` / `ratings()` and `onStarTapped`, whose toggle rule (tap the current star to clear) is the pure `RatingRules.nextRating`. Ratings are separate from favorites and never written to file tags.

Backup and restore (i99, `data/backup/`): `BackupRepository` writes one JSON file (`sonata-backup`, version 1, `org.json`, no dependency) from the Room user data (favorites, playlists, ratings, play counts, listens) plus the user-chosen settings (`PreferencesRepository.snapshot`/`restore`). Tracks are stored once as refs with their metadata, and matched on restore by `BackupTrackMatcher` (never by the file's MediaStore id alone). `preview` writes nothing; `apply` runs in one Room transaction. The Settings Data section (`SettingsSectionTitle.DATA`) drives it through `BackupActions` and `BackupViewModel`; the picker and dialog wiring lives in `MainActivity` and `ui/settings/BackupDialogs.kt`. The schema is unchanged (DB stays at v5).

Crash report (i97-a, `data/crash/`): `CrashHandler` is installed first in `SonataApplication.onCreate` and wraps the previous default handler; it writes ONE scrubbed report (exception messages dropped, class names and frames only, capped at 32,000 chars) to `noBackupFilesDir/crash/last-crash.txt` via `CrashReportStore`, then always calls the previous handler. Local only, no network; native crashes, ANRs and pre-`Application.onCreate` crashes are not covered. The next start shows it once (i97-b, `ui/crash/`): `CrashReportViewModel.load()` reads the report on IO and deletes the file at once, the text lives only in the ViewModel, and `MainActivity` shows `CrashReportDialog` over every screen (permission screen included), with Copy to the clipboard.

### Smart shuffle selection (i67-a, `playback/SmartShuffle.kt`, `playback/SmartShuffleFamilies.kt`)

`pickSmartShuffleTracks` is a pure function (no Android or Media3 types; injected `Random` and `now`) that picks the `count` tracks of a fill or top-up ONE AT A TIME. Each pick is relative to the PLAYING track; the spread rule uses the track the pick will directly follow (previous pick, or the last queued track for the first). Inputs beyond the library: `SmartShuffleSignals` (`data/smartshuffle/`: ratings, favorites, listened-play stats, tap counts per MediaStore id), built by `SmartShuffleSignalsSource`. Hard filters, in order: rating 1-2 never (not relaxed, a short Up Next is fine); the session exclusion set (queued items and the playing track); the listen cooldown (24 h, relaxed to 6 h and then dropped when fewer than `SMART_SHUFFLE_TARGET` candidates remain, decided once per call). Relatedness to the playing track: genre families come from the one keyword table in `SmartShuffleFamilies.kt` (`familyOf`, enum declaration order = match order, first family wins; substring match except the whole-token words `ost game score emo idol`; unknown genre = `OTHER`, related only to the identical genre name; blank genre = no genre). A candidate with no genre, or a reference with none, is related only by a shared artist or years within `SMART_SHUFFLE_YEAR_WINDOW`. Per pick one random draw sends it to the unrelated pool with probability `SMART_SHUFFLE_OUT_OF_FAMILY_SHARE` (otherwise related; an empty pool gives way to the other); the spread rule drops tracks sharing an artist or album with the followed track unless that would empty the pool; then a basket is drawn among the non-empty ones (HIGH 0.5: favorite, rating 4-5 or at least `SMART_SHUFFLE_OFTEN_LISTENED` listened plays; MID 0.3: listened or tapped; NEW 0.2; rating 3 and unrated are neutral) and a track uniformly inside it. Fallback ladder: related, unrelated, whole filtered pool, then plain random over the session-excluded library (cooldown ignored, rating 1-2 still never). With no genre on the reference or any candidate and empty signals the pick is a plain uniform draw, exactly the pre-i67 behaviour. All constants live at the top of `SmartShuffle.kt`; do not duplicate them in callers.

**Learning and skips (i67-b, `playback/SmartShuffleLearning.kt` + the same `pickSmartShuffleTracks`).** `learnTransitions(plays, tracksById)` is pure: it keeps only LISTENED plays (`ListenRules`, any source) whose track is still in the unfiltered library, sorts them oldest to newest and counts consecutive pairs A -> B when `B.startedAt - (A.startedAt + A.listenedMs) <= SMART_SHUFFLE_TRANSITION_WINDOW_MS` (30 min). Skipped plays and plays of deleted tracks are dropped before pairing (they neither form nor break a pair). Counts are kept per genre group (`GenreKey`: the family, `Named(normalized name)` for OTHER, `None` without a genre) and per primary artist (trimmed, lowercased) in `LearnedTransitions`, which rides in `SmartShuffleSignals.learned`; it is computed by `SmartShuffleSignalsSource` when the history changes, never per pick. The source (started from `SonataApplication.onCreate`) subscribes to `MediaLibraryRepository.allTracks()` only while `SonataApplication.mediaPermissionGranted` is true (seeded from `checkSelfPermission`, updated by `MainActivity` on every permission result and resume), because that flow must not be collected before the media permission is held; until then the learned counts are empty. Used in two places. (1) Out-of-family distribution: the setting `SmartShuffleSimilarity` (STRICT 0.05, BALANCED 0.15 = the i67-a default, FREE 0.40, passed to the pick; stored in `PreferencesRepository`) sets the out-of-family share. With n = count(C -> *) transitions out of the playing track's group C, each unrelated group F is drawn with weight `conf * learned(F) + (1 - conf) * static(F)`: `conf = n / (n + SMART_SHUFFLE_CONFIDENCE_K)`, `learned(F) = (count(C -> F) + 1) / (n + K)` (K = groups the candidates can fall in, normalized over the groups present in the pool), `static(F)` = its share of the pool's tracks. The related share is scaled down when C is often left: `out = setting + conf * max(0, leaveRate - setting)`, capped at `min(3 * setting, 0.60)` (`SMART_SHUFFLE_OUT_SHARE_MAX_FACTOR`, `SMART_SHUFFLE_OUT_SHARE_MAX`: STRICT at most 0.15, BALANCED 0.45, FREE 0.60). History shapes the distribution and can raise the share only to that ceiling, so the setting stays a faithful description of the size (strict about 1 in 20, balanced 1 in 7, free 2 in 5 with no history). With n = 0 (no history, or a reference without a genre) none of this runs and the draw is i67-a's, call for call. (2) Within the chosen pool a candidate whose primary artist is often played after the playing track's primary artist gets a boost, x1 below 3 transitions, linear to x2 at 10 (`SMART_SHUFFLE_ARTIST_BOOST_*`). Skip penalties, from `SmartShuffleSignals.skippedSuggestions` (SMART_SHUFFLE plays whose status is SKIPPED): persistent per track, each skip in the last 60 days halves the track's weight (floor 0.125) and a LISTENED play after the skip (`ListenStat.lastListenedAt`) clears it; per session, each skip with `startedAt >= sessionStartedAt` multiplies candidates sharing an artist by 0.5 (floor 0.25) and sharing the exact genre by 0.75 (floor 0.5); the skipped track is resolved by id from the library given to the pick. The playing track's own row is ignored there (an in-progress play has `listenedMs` 0 for its first 30 s and would read as a skip). The session start is held in memory by the controller (the `smartShuffleActive` lifetime), so a new session starts without penalties. These weights act on the track draw inside a basket (uniform when nothing applies). `SmartShuffleSignals.isEmpty()` counts learned data and skips, so the penalties also apply when no track has a genre. Known lag: a skipped play's final `listenedMs` is written on the same transition that triggers the top-up, so a skip affects the picks from the next top-up on. All the i67-b constants sit next to the i67-a ones at the top of `SmartShuffle.kt`.

### ReplayGain (i49-a, `playback/ReplayGain*.kt`)

Loudness is applied by a `ReplayGainAudioProcessor` (a Media3 `BaseAudioProcessor`, 16-bit and float PCM, inactive for other encodings), not by `player.volume`, so it can boost and does not share a knob with anything else. It is wired only in `PlaybackService`, through a `DefaultRenderersFactory` subclass whose `buildAudioSink` passes it to `DefaultAudioSink.Builder.setAudioProcessors`. Tags come from the selected audio track's `Format.metadata` (`onTracksChanged` -> `replayGainInfoFrom`), so there is no extra file read. `replayGainFactor(info, mode)` is pure; the saved mode (`PreferencesRepository.replayGainMode`) is collected in a service-lifetime scope cancelled in `onDestroy`. Threading rule: the factor is a `@Volatile` field written on the main thread and read on the playback thread; no locks in the audio path. Any failure falls back to factor 1.0, never to stopped playback. New processors follow the same pattern: add them to the same `setAudioProcessors` array.

## Performance rules (this is the whole point of the app)

- Library queries and any file I/O happen on `Dispatchers.IO`, never the main
  thread.
- Domain models (`Track`, `Album`, etc.) are immutable data classes so Compose
  can skip recomposition safely — mark composables `@Immutable`/`@Stable`
  where it isn't automatically inferred.
- `LazyColumn`/`LazyGrid` items always get a stable `key` (track/album ID),
  never index.
- Album art loads through Coil (`ui/common/AlbumArt.kt`), sized to the
  actual thumbnail dimensions via a custom `AlbumArtFetcher` — never decode
  a full-resolution embedded image just to show a 48dp thumbnail. Loads from
  a track's playable `contentUri`, not the legacy `albumArtUri` (see
  `Track.kt`'s kdoc), falling back from `ContentResolver.loadThumbnail()`
  (API 29+) to `MediaMetadataRetriever` below that or on failure.
- Art tiles (Phase 3b, `ui/common/`): `AlbumArt` renders every album-art
  thumbnail as a coloured halftone print with torn corners: one dot per grid
  cell, in that cell's average colour, on paper, at a nearly constant size
  (radius 80-100% of the largest non-overlapping dot, darker = slightly
  bigger). The pure math (grid, cell average colour, radius band, torn
  polygon, crop rect, cache key) is in `HalftoneMath.kt`/`TornShape.kt` and
  unit-tested; the `android.graphics`/Compose drawing
  (`HalftoneTransformation.kt`, a Coil `Transformation` that runs once per
  decode off the main thread and is memory-cached; `HalftonePlaceholder.kt`,
  constant ink dots for tracks with no art) is verified on-device, not in
  unit tests (no Robolectric). Rules for anything that draws a tile:
  - `cellSize` is a required per-call-site parameter in true on-screen tile
    dp (the transformation converts it to the thumbnail bitmap's pixels, so
    art and placeholder share one dot pitch), tuned per tile size: ~10 dots
    across a small tile (`ROW_ART_CELL` = 4.5dp at 48dp, a deliberately
    coarse print; Now Playing uses 8dp at 240dp). Faces still read there,
    but a bold dark cover already goes blocky, so 5-6dp on a 48dp tile is
    mush. Two tiles of the same size share one constant. A small tile of
    another size (the 112dp pinned-playlist tiles) derives its constant with
    `cellSizeForTile(tileDp)` (`ROW_ART_CELL` scaled by tile size, so the same
    dot count across) instead of picking a number.
  - **Never `Modifier.clip` a torn shape.** A path clip on every list tile
    cost ~6x the frame time scrolling Library on the emulator (relative to
    baseline; the host was loaded, so trust ratios, not absolutes). Bake the
    shape into the bitmap instead: `tornPolygon` becomes transparent corners
    in the transformation's output, and a filled path in the placeholder.
    The same rule covers the mini-player's torn top edge: `TornEdge.kt`
    (`tornEdgePoints`, `tornBarPath`) builds one filled path through
    `drawWithCache`; the 3c-3 bottom sheet frame reuses it inverted.
  - Anything that changes the transformation's output must be in its
    `cacheKey` (cell px, paper colour, shape index, dot band, and
    `HALFTONE_STYLE_VERSION` for algorithm changes): Coil's memory cache is
    keyed on it, so a missing parameter serves a bitmap made with other
    settings.
  - Don't draw many vector primitives under every list tile per frame — the
    placeholder's dots are rendered once into a shared `ImageBitmap` cache.
  - Put the gap to a neighbour *outside* the tile (`padding` before
    `size`), or the tile stops being square.
- Avoid doing any non-trivial work inside composition; hoist it into the
  ViewModel or a `remember`/`LaunchedEffect` with the right keys.

## Testing

ViewModels and repositories get unit tests (see `docs/CONVENTIONS.md` for the
stack: MockK, Turbine, Truth). Composables are covered by preview +
occasional instrumented tests for critical flows (play/pause, queue
reorder) — but instrumented tests need a real device/emulator, which isn't
available to a headless session, so flag those as "needs manual verification
in Android Studio" rather than claiming they pass.
