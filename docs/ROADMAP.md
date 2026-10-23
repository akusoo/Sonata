# Sonata — Roadmap

Work top-down within the current phase. Check items off as they land. Each
item is meant to be roughly one focused Claude Code session/task.

## Phase 0 — Scaffold (done)

- [x] Project skeleton (Gradle, Compose, Media3 dependency, theme, placeholder
      home screen) — set up by the PM/planning session on 2026-09-16.
- [x] `CLAUDE.md` + `docs/` written so any Claude Code session (this one or one
      run manually in Android Studio's terminal) has full context immediately.

## Phase 1 — Library + playback core

- [x] `data/library`: MediaStore query layer — `Track`/`Album`/`Artist`
      models, repository exposing `Flow<List<Track>>`, off-main-thread.
      Landed 2026-09-16 (commit e08d594), reviewed against PRD/ARCHITECTURE/
      CONVENTIONS by `code-reviewer` — pass, no changes required to land.
      Known follow-ups before Phase 2 UI: `albums()`/`artists()` each
      re-query MediaStore independently (dedupe with `shareIn` once a
      screen collects more than one), and album art URI uses the deprecated
      legacy authority (`data/model/Track.kt` kdoc has the detail Phase 3
      image loading needs).
- [x] Runtime permission flow for `READ_MEDIA_AUDIO` (API 33+) /
      `READ_EXTERNAL_STORAGE` (below 33), with a real empty/denied state.
      `ui/permission`, gates `HomeScreen` in `MainActivity` — reviewed by
      `code-reviewer`, pass, no changes required to land. Known non-blocking
      gap: `PermissionRequestTracker`'s one-shot flag never resets, so a
      grant-then-manually-revoke-via-Settings user lands on the
      permanently-denied screen instead of a fresh system dialog — still
      correct (Settings is always a valid path back), just possibly one
      extra hop; needs real-device confirmation of actual OS behavior for
      that path before deciding if it's worth fixing.
- [x] `playback/PlaybackService`: Media3 `MediaSessionService` + `ExoPlayer`,
      registered in the manifest (see the TODO left there). ExoPlayer handles
      audio focus itself (`setAudioAttributes(..., handleAudioFocus = true)`),
      `onTaskRemoved` stops the service when nothing is actively playing
      (including a queue that ran to completion — `Player.STATE_ENDED`,
      matching a known gap in Media3's own sample,
      https://github.com/androidx/media/issues/1219) and otherwise leaves it
      running so background playback/the notification survive the task being
      swiped away. `Track` -> `MediaItem` construction pulled out as a pure
      `Track.toMediaItem()` extension (`playback/MediaItemFactory.kt`) so
      it's unit-testable without Robolectric; `onTaskRemoved`'s stop/keep-alive
      condition likewise pulled out as `shouldStopOnTaskRemoved` (`playback/
      TaskRemovedPolicy.kt`), taking the `Player` interface so it's testable
      without Robolectric or a real player. Reviewed by `code-reviewer` twice
      (once by the implementing subagent, independently again at the top
      level) — pass both times, two non-blocking findings from the second
      pass fixed before landing: `onDestroy` now releases the player and
      session independently rather than gating the player's release on the
      session's nullness (closes a leak if `onCreate` ever throws mid-setup),
      and the `onTaskRemoved` condition (which had already had one real bug
      — a missing `STATE_ENDED` check — caught and fixed during the first
      review pass) now has regression test coverage. Needs real-device verification
      (not checkable headlessly): audio focus duck/pause/resume, the actual
      notification + lockscreen/Bluetooth controls, foreground-service
      transition on API 33+, and `onTaskRemoved` behavior on a real task
      swipe. `MediaLibraryService`/`android.media.browse.MediaBrowserService`
      (for Android Auto browsing) intentionally not added yet — that's
      Phase 4 scope.
- [x] `playback/PlaybackController`: binds a `MediaController` to the
      service, exposes playback state as `Flow` for ViewModels. Landed
      2026-09-17. `PlaybackUiState` (current track, playing/paused, position/
      duration, queue, shuffle, repeat) is built from a Media3 `Player`
      snapshot via a pure `playerStateToUiState` function (`playback/
      PlaybackStateMapper.kt`) so the mapping is unit-testable without a real
      `MediaController`; queue entries are a lighter `QueueItem` (id/title/
      artist/album/artwork) rather than the fuller `data.model.Track`, since
      `MediaItem`/`MediaMetadata` don't carry `albumId`/`artistId`/
      `dateAddedSeconds` — a TODO left on `PlaybackUiState.queue`'s kdoc for
      whichever future screen needs to resolve a full `Track` by
      `QueueItem.trackId`. `connect()`/`release()` handle the async
      `MediaController.Builder(...).buildAsync()` `ListenableFuture` without
      crashing on a pre-connect call or a `release()` racing a pending
      connect; `state` starts at `PlaybackUiState.DISCONNECTED` so a
      ViewModel built before the controller finishes binding sees a defined
      "not connected yet" state rather than a crash or a silent no-op.
      Position updates for a future scrub bar are polled on a 500ms ticker
      that only runs while playing, patching just the position/duration
      fields rather than rebuilding the whole state. Reviewed by
      `code-reviewer` — pass, one real (if not yet exercised) gap fixed
      before landing: the event filter didn't include
      `Player.EVENT_POSITION_DISCONTINUITY`, so a `seekTo()` call while
      paused wouldn't have updated `currentPositionMs` until playback
      resumed (no ticker, no other event fires) — fixed. Also extracted
      `playQueue`'s start-index clamping into its own tested pure function
      per the review's suggestion. No ViewModel/UI/screen wiring included by
      design — that's the next roadmap item. Needs real-device verification
      (not checkable headlessly): the actual `MediaController` binding to a
      running `PlaybackService`, notification/lockscreen controls reflecting
      `state`, and behavior across process death/audio-focus loss/
      backgrounding.
- [x] Real library screen (replaces the placeholder `HomeScreen`): song list,
      tap to play. `ui/library` (`LibraryUiState`/`LibraryViewModel`/
      `LibraryScreen`) built against `MediaLibraryRepository.tracks()`;
      `LibraryScreen` is stateless, forwards a tapped row's list index via
      `onTrackClick`, never touches `PlaybackController` itself — that
      wiring (constructing the queue from the tapped index and calling
      `playQueue`) lives in `MainActivity`, which now also gates `Granted`
      on this screen instead of the placeholder. `SonataApplication` gained
      a minimal manual service locator (`mediaLibraryRepository`,
      `playbackController`, connected once at process start) since this is
      the first screen needing both. No search/sort/filter (Phase 2), no
      album art (Phase 3), no polished empty state (Phase 3) — a plain "No
      tracks found" row covers the empty case for now. Reviewed by
      `code-reviewer` — pass, three findings fixed before landing: a dead
      `onClick` parameter on the row composable (click handling was
      actually coming from a separate `.clickable` modifier, now
      consolidated to one path), `String.format` needed an explicit
      `Locale.US` for the duration label (default-locale digit glyphs could
      otherwise break it), and `stateIn`'s `SharingStarted.Lazily` switched
      to `WhileSubscribed(5_000)` since the upstream flow holds a live
      `ContentObserver` registration that shouldn't outlive every collector
      once more screens exist.
- [x] Now Playing screen: art, transport controls, scrub bar. `ui/nowplaying/
      NowPlayingScreen.kt` — stateless, takes `PlaybackUiState` + transport
      callbacks directly (no `ViewModel`/`PlaybackController` import), driven
      by a separately-built `NowPlayingViewModel` (a thin forwarder: `state`
      is literally `PlaybackController.state`, not a re-mapped copy, since
      `PlaybackUiState` is already the screen-agnostic type
      `docs/ARCHITECTURE.md` describes ViewModels collecting). Album art is a
      placeholder box (no Coil — Phase 3); `durationMs == C.TIME_UNSET`
      disables the scrub bar rather than doing bogus position math; seek is
      sent once on `onValueChangeFinished`, not per drag frame, with local
      state for live drag feedback; transport buttons are gated on
      `state.isConnected`, matching `PlaybackController`'s own documented
      expectation that a Now Playing/mini-player ViewModel would do this.
      Not reachable from the running app yet — no navigation wiring into
      `MainActivity`, since that's the next roadmap item (the persistent
      mini-player), which owns the "tap to expand" entry point into this
      screen. Reviewed by `code-reviewer` — one real finding fixed before
      landing: disabled transport buttons had an explicit `tint` override
      that defeated `IconButton`'s built-in disabled-alpha styling, making
      a disconnected Play/Skip button look identical to an
      active-but-toggled-off control (shuffle/repeat, on the same screen)
      instead of visibly disabled — removed the override so the default
      disabled styling applies. Also tightened: the artist line under
      "Nothing playing" no longer reserves a permanently-blank row. Known
      non-blocking UX note for later polish: releasing the scrub bar can
      show a brief snap-back to the pre-seek position before jumping to the
      seeked one, since `PlaybackController.seekTo()` is async and `state`
      only updates once Media3 confirms the seek — an optimistic local
      position (hold the released value until `state.currentPositionMs`
      catches up) would fix it, left for the Phase 3 motion pass rather
      than fixed opportunistically here.
- [x] Persistent mini-player shown across screens, tap to expand. First real
      use of Navigation Compose in this app (dependency was present, unused,
      since Phase 0) — `MainActivity` now hosts a `NavHost` (`ROUTE_LIBRARY`
      start, `ROUTE_NOW_PLAYING`) wrapped in a `Scaffold` whose `bottomBar`
      renders `ui/nowplaying/MiniPlayer.kt` (new) whenever
      `shouldShowMiniPlayer` says so — pulled out as a small pure function
      (`MainActivity.kt`, unit tested) rather than an inline boolean,
      matching this codebase's precedent for this shape of decision
      (`LibraryPermissionUiState.resolve`, `shouldStopOnTaskRemoved`): hidden
      before anything's ever played, hidden on the Now Playing screen itself
      (redundant with the real thing), shown otherwise. Mini-player and the
      full Now Playing screen share one `NowPlayingViewModel` instance
      (constructed once, passed to both) rather than each owning a separate
      one. Tapping the mini-player navigates to `ROUTE_NOW_PLAYING`
      (`launchSingleTop`, no duplicate stacking); back navigation to the
      library is `NavHost`'s default back-stack behavior, nothing custom
      needed. `docs/ARCHITECTURE.md` gained a "Pattern: navigation +
      persistent mini-player" section. No shared-element expand/collapse
      transition — Phase 3 ("Motion pass") scope, plain `navigate()` for now.
      Reviewed by `code-reviewer` — two findings fixed before landing: a
      redundant nested `.clickable` inside the mini-player's track-info row
      (the outer bar already covered that whole region with the same
      action — an accessibility smell, duplicate focus stop for one action,
      not a functional bug) removed; a comment claiming the play/pause
      button was "clickable regardless of `isConnected`" was stale and
      directly contradicted the `enabled = state.isConnected` line right
      below it (the code was already correct, matching
      `NowPlayingScreen.TransportControls`'s pattern — only the comment was
      wrong) — corrected.

## Phase 1 real-device verification (2026-09-17)

Fadli ran the app on a real device and confirmed, across all four checklist
areas: install + permission flow (grant / soft-deny / permanent-deny +
Settings round-trip), library + basic playback (list loads, tap to play,
notification + lockscreen controls), audio focus + backgrounding (duck/
resume on interruption, survives a task swipe while playing, survives
backgrounding), and Now Playing + mini-player (expand/collapse, scrub bar,
correct show/hide behavior). No issues reported. This resolves the
"needs real-device verification" notes on the `PlaybackService` and
`PlaybackController` items above — those behaviors are now confirmed, not
just code-reviewed. Phase 2 starts from a verified baseline.

## Phase 2 — Organization

- [x] Room database: `playlists`, `playlist_tracks`, `favorites` tables.
      `data/db/` — `SonataDatabase` (Room, version 1, schema exported to
      `app/schemas/`), `PlaylistEntity`/`PlaylistTrackEntity`/
      `FavoriteEntity` matching the spec exactly (`playlist_tracks.trackId`/
      `favorites.trackId` are plain `Long`s, deliberately **not** Room FKs —
      tracks live in `MediaStore`, not Room; only `playlist_tracks.playlistId`
      is a real FK, `ON DELETE CASCADE` so deleting a playlist cleans up its
      membership rows for free). `PlaylistDao`/`FavoriteDao` cover the CRUD/
      toggle/query surface from the task; `SonataApplication` gained a
      `database` `by lazy` property alongside `mediaLibraryRepository`/
      `playbackController`, same manual service-locator pattern, no DI
      framework. Room wasn't in `gradle/libs.versions.toml` yet — added
      **Room 2.8.5** (current stable) + **KSP `2.2.10-2.0.2`** (the only KSP
      release published against this project's pinned Kotlin `2.2.10`,
      confirmed against Maven Central's metadata rather than guessed) as a
      standalone `com.google.devtools.ksp` Gradle plugin; verified it
      applies cleanly with `./gradlew assembleDebug` *before* any Room code
      was written, per the task's own smallest-diff-first instruction —
      clean. Schema export wired via `ksp { arg("room.schemaLocation", ...) }`
      directly rather than pulling in the separate `androidx.room` Gradle
      plugin (not otherwise needed — one fewer dependency).

      **Test strategy (explicit choice, option 3 of the three offered)**:
      this project has no Robolectric, so the DAO layer stays thin (each
      abstract method is one query; the two `@Transaction` Kotlin default
      methods — `addTrackToPlaylist`, `reorderPlaylistTrack` — just sequence
      other DAO calls) and the two places with actual logic
      (append-position math, reorder-move math) are pulled out as pure
      top-level functions in `PlaylistTrackOrdering.kt`
      (`nextAppendPosition`, `reordered`), JVM-unit-tested with Truth
      (`PlaylistTrackOrderingTest`, 11 cases: empty/gapped/out-of-order
      input, forward/backward moves, both no-op cases). This matches the
      precedent `PlaybackStateMapper`/`TaskRemovedPolicy` set in Phase 1.
      **Not covered by any test, and needs manual/real-device verification**:
      the actual Room round-trip — does `@Insert`/`@Query` really
      persist/return the right rows, does the `ON DELETE CASCADE` actually
      cascade, does the composite primary key actually reject/replace
      duplicate `(playlistId, trackId)` rows as designed. No Robolectric
      added (would have been a further new-dependency flag) and no
      instrumented test added (this headless environment has no
      SDK/emulator to run one).

      Reviewed by `code-reviewer` — no blocking findings; two nits fixed
      before landing: a redundant explicit `@Index("playlistId")` removed
      (the composite primary key already creates a usable leftmost-prefix
      index, confirmed via the generated schema json), and
      `PlaylistTrackEntity.position`'s kdoc corrected — it claimed positions
      stay "0-based and contiguous," which `removeTrackFromPlaylist` (a
      plain `DELETE`, no renumbering) doesn't actually guarantee; reworded
      to "monotonic, not necessarily contiguous," matching what the code
      (and `nextAppendPosition`'s own kdoc) actually does.

      No UI/ViewModels/wiring into any existing screen — out of scope by
      design, next two roadmap items (playlist CRUD screens, favorites)
      pick this up.
- [x] Playlist CRUD screens (create, rename, delete, reorder tracks).

      **Data-layer slice** (repository only — screens/ViewModels documented
      further below): `data/playlist/
      PlaylistRepository.kt`, manual constructor injection over `PlaylistDao`
      + `MediaLibraryRepository`, no interface, matching
      `MediaLibraryRepository`'s own precedent. `playlists()` is a straight
      passthrough of `PlaylistDao.playlists()` — deliberately no track-count
      join, keeps the (name-only, per this item's screen spec) playlists
      list screen simple. `playlistTracks(playlistId)` is the real join:
      `Flow.combine`s `PlaylistDao.playlistTracks` (ordered membership rows)
      with `MediaLibraryRepository.tracks()` (the live library), resolving
      each row's `trackId` against a `Map` built from the library list. The
      actual resolve/order-preserve/filter-missing logic is a pure function,
      `resolveOrderedTracks(entries, tracksById)`, so it's JVM-unit-tested
      (Truth, no MockK needed) without a real `Flow`/database — 5 cases:
      normal join preserving playlist order, a deleted-from-disk track
      silently dropped (not surfaced as null/a placeholder row), empty
      playlist, order preserved even when the lookup `Map`'s own iteration
      order disagrees with playlist order, and every referenced track
      missing. One Turbine test (`PlaylistRepositoryTest`) covers the
      `Flow.combine` wiring itself end to end with both upstream flows
      mocked. Mutation methods (`createPlaylist`, `renamePlaylist`,
      `deletePlaylist`, `addTrackToPlaylist`, `removeTrackFromPlaylist`,
      `reorderTrack`) are thin `PlaylistDao` pass-throughs — `createPlaylist`
      reads `System.currentTimeMillis()` at the repository boundary (not
      inside the DAO/entity), matching `PlaylistEntity.createdAt`'s existing
      caller-supplied-timestamp design. Added one new `PlaylistDao` query,
      `playlistIdsContaining(trackId): List<Long>` (a one-shot
      `SELECT playlistId FROM playlist_tracks WHERE trackId = :trackId`) —
      not asked for by name in the original Room task, but needed for the
      planned "add to playlist" bottom sheet to render per-playlist
      toggle/checkmark state when it opens; exposed from the repository as
      `playlistIdsContaining(trackId): Set<Long>`. Purely additive — no
      change to `PlaylistDao`'s existing methods, `PlaylistEntity`,
      `PlaylistTrackEntity`, or `SonataDatabase`'s entity list/version
      (stays `1`). `SonataApplication` gained a `playlistRepository` `by
      lazy` property, same manual service-locator pattern as
      `mediaLibraryRepository`/`playbackController`/`database`.

      **Screens/ViewModels/navigation slice** (`ui/playlist/`, all built
      against the repository above): `PlaylistsScreen`/`PlaylistsViewModel`
      — empty state (icon+headline+body+button, real copy per the exact
      strings this task specified) or a `LazyColumn` of rows, each with an
      overflow menu (Rename/Delete). Create/rename dialogs share one name
      field + the given copy; delete has its own confirmation dialog
      (`Delete "%1$s"?`, interpolated with the playlist's actual name, not
      its ID). Dialog open/closed + draft-text state is local/`remember`-held
      in the screen, not hoisted into the ViewModel — only a confirmed
      action reaches it. `onCreatePlaylist`/`onRenamePlaylist` guard
      blank/whitespace-only names (no-op, not a crash or an empty-named
      row) — tested.

      `PlaylistDetailScreen`/`PlaylistDetailViewModel` — combines
      `playlists()` (filtered to the one matching `playlistId`, for its
      name) with `playlistTracks(playlistId)` into one `Loaded` state.
      Drag-to-reorder via `detectDragGesturesAfterLongPress` (no external
      library — none was authorized for this task). First ViewModel needing
      a runtime navigation argument in its `Factory`; see
      `docs/ARCHITECTURE.md`'s new "ViewModels that need a navigation
      argument" section for the `key = "playlistDetail_$playlistId"`
      reasoning.

      `AddToPlaylistSheetContent`/`AddToPlaylistViewModel` — the "add to
      playlist" bottom sheet opened from a track's overflow menu.
      `ui/library/LibraryScreen.kt` had **no overflow menu before this
      task** despite the task's premise that it did — added one
      (`TrackRow` gained an `IconButton`+`DropdownMenu`, `LibraryScreen`
      gained `onAddToPlaylistClick(index)`) as part of this work. Sheet
      shows checkable playlist rows (checked = track already in that
      playlist, via a one-shot `playlistIdsContaining` lookup) with
      optimistic toggle updates, a pinned "New playlist" action that
      creates-and-adds in one step, and Snackbar feedback ("Added to
      %1$s"/"Removed from %1$s") — implemented as `Snackbar` via
      `SnackbarHostState`, not an Android `Toast`: the task's wording said
      "toast," but `Snackbar` is the idiomatic Compose equivalent and
      composes properly with a `Scaffold`; a raw `Toast` doesn't fit this
      app's architecture. Hosted outside `NavHost`/`Scaffold` in
      `MainActivity` (a cross-screen modal, not a destination — see
      `docs/ARCHITECTURE.md`'s new "A modal that spans navigation" section,
      including its documented trade-off: this ViewModel is keyed against
      the *Activity*-scoped `ViewModelStore` since there's no backstack
      entry to scope it to, so closing the sheet doesn't evict the old
      instance — small per-instance cost, unbounded over a very long
      session opening the sheet for many distinct tracks; known, not fixed
      here).

      `MainActivity` gained `ROUTE_PLAYLISTS`/`ROUTE_PLAYLIST_DETAIL_PATTERN`
      ("playlistDetail/{playlistId}"), a `TopAppBar` (a "Playlists" action
      icon on the library screen; a back button on playlists/detail), and
      the add-to-playlist `ModalBottomSheet` host described above. A
      malformed/missing `playlistId` nav argument (not currently reachable
      — the only place that builds this route always supplies one) pops
      back to the previous screen via `LaunchedEffect` rather than
      rendering a permanently blank screen.

      Three characters garbled in transit reconstructed before use (visible
      corruption pattern: literal `$`+`s` rendered as italic math unicode)
      — `Delete "%1$s"?`, `Added to %1$s`, `Removed from %1$s` — verified
      against the actual strings.xml output, not just the reconstruction
      logic.

      Reviewed by `code-reviewer` three times: once per implementing
      subagent (Playlists list; detail+reorder+add-to-playlist), then once
      more, independently, over the whole assembled feature together at
      the top level (the first review of the pieces as a single integrated
      whole). The comprehensive pass found — and this landed only after
      fixing — one severe bug and two real gaps:
      - **Drag-to-reorder never actually fired.** `draggedIndex`/`dragOffset`
        were destructured from `remember { mutableStateOf(...) }` into
        plain values, frozen at whatever they were when the long-lived
        `pointerInput(Unit)` gesture coroutine first started (always
        null/0f) — every `onDrag` callback compared a live index against
        that permanently-stale `null`, so `onReorder` was never called from
        a real drag. Fixed by keeping the `MutableState` objects themselves
        (not destructured) and reading `.value` at the point of use inside
        the gesture callbacks, which is always current.
      - **No test in this project ever calls `Dispatchers.setMain`.**
        `viewModelScope.launch` was silently running on a real
        `Dispatchers.Default` background thread in every test, completely
        disconnected from `runTest`'s virtual scheduler — a `coVerify`
        right after a launch was racing that real thread, not synchronized
        with it (this is what caused a genuinely flaky/failing
        `AddToPlaylistViewModelTest` case mid-task, fixed at the time with
        `testScheduler.advanceUntilIdle()`, which turned out to only be
        incidentally helpful, not actually deterministic). Added
        `MainDispatcherRule` (`app/src/test/java/com/fadhli/sonata/
        MainDispatcherRule.kt`) — `StandardTestDispatcher`, not
        `Unconfined`: an earlier attempt with `UnconfinedTestDispatcher`
        broke the `Loading`→`Loaded` Turbine sequencing tests by draining
        `stateIn`'s upstream eagerly/synchronously before Turbine could
        observe the intermediate `Loading` value. `StandardTestDispatcher`
        must be threaded into every affected test's own
        `runTest(mainDispatcherRule.dispatcher) { ... }` call (a
        separately-constructed one, with its own scheduler, would just
        never advance) — applied to `PlaylistsViewModelTest`,
        `AddToPlaylistViewModelTest`, `PlaylistDetailViewModelTest`. This
        gap predates this task (no pre-existing ViewModel test set up a
        Main dispatcher either) but wasn't caught before because this task
        is the first place `coVerify`-after-`viewModelScope.launch`
        assertions were added at all.
      - Three hardcoded strings outside the task's given list ("Rename"/
        "Delete" menu items, "No tracks in this playlist yet", "Track
        actions" content description) — moved to `strings.xml`, matching
        every other user-facing string in this diff.

      Known, deliberately not fixed here (narrow/low-severity, documented
      rather than silently left): `PlaylistDetailViewModel` reuses
      `Loading`'s spinner for "playlist not found," which is not currently
      reachable (its kdoc now says exactly why and flags what a future
      feature that adds another delete path would need instead of
      papering over the gap). Resolved in 3b-3: `PlaylistDetailUiState.NotFound`
      plus a pop back to the Playlists list.

      `./gradlew clean testDebugUnitTest assembleDebug` green — 106 tests,
      0 failures, re-run 3 consecutive times after the `MainDispatcherRule`
      fix specifically to confirm it's actually deterministic now, not
      just passing once. Needs real-device verification (not checkable
      headlessly): the drag gesture's actual feel/threshold, the
      `ModalBottomSheet`'s visual behavior, and the underlying Room/
      MediaStore round-trip this all sits on (already flagged in the
      Room/repository entries above).
- [x] Favorites: like/unlike from library + Now Playing, a Favorites screen.

      Data layer: `data/favorites/FavoriteRepository.kt` mirrors
      `PlaylistRepository`'s precedent exactly — joins `FavoriteDao.
      favoriteTrackIds()` (liked-at-order) with `MediaLibraryRepository.
      tracks()` via a pure `resolveFavoriteTracks(trackIds, tracksById)`
      (order-preserving, silently drops deleted-from-disk tracks),
      unit-tested the same way `PlaylistRepository`'s equivalent was.
      Also exposes `isFavorite(trackId): Flow<Boolean>`,
      `favoriteTrackIds(): Flow<Set<Long>>` (cheap per-row lookup for a
      screen showing many tracks), `toggleFavorite(trackId)`.
      `SonataApplication` gained a `favoriteRepository` `by lazy`.

      Library: `LibraryUiState.Loaded` gained a sibling
      `favoriteTrackIds: Set<Long>` field (not a wrapper type — the
      existing `tracks` field, and `MainActivity`'s queue-construction
      call site reading it, stay untouched). `LibraryViewModel` combines
      `tracks()` + `favoriteTrackIds()`; `LibraryScreen`'s `TrackRow`
      gained a third independent tap target (heart icon, filled/outline)
      alongside the existing row-tap-to-play and overflow-menu-open-sheet
      targets — same nested-`clickable` pattern already proven not to
      cross-trigger.

      Now Playing: `NowPlayingViewModel` no longer just forwards
      `PlaybackController.state` — it's the first place this app's "deliberately
      thin, no Now-Playing-specific state" design (see the class's own
      prior kdoc) stopped being true, so it now wraps it in a real
      `NowPlayingUiState(playback, isCurrentTrackFavorite)`, built via
      `flatMapLatest` keyed on the current track's ID so the favorite flow
      correctly re-subscribes per track (and reports `false`, not stale,
      when nothing's playing).

      New `ui/favorites/`: `FavoritesScreen`/`FavoritesViewModel` mirror
      `LibraryScreen`'s Loading/empty/Loaded shape exactly (empty state:
      real copy, "No favorites yet" — no button, there's nothing to
      create). Tap-to-play builds the queue from the favorites list
      itself, not the library's. `MainActivity` gained `ROUTE_FAVORITES`,
      reachable from a new heart icon in the library `TopAppBar` next to
      the existing Playlists icon; `shouldShowMiniPlayer`'s existing
      route-agnostic logic covers it for free, no change needed there.

      Reviewed by `code-reviewer` four times: once per implementing
      subagent (repository; library toggle; Now Playing toggle + new
      screen), then once more independently over the whole assembled
      feature at the top level. Two real bugs surfaced and fixed between
      the subagents finishing and the final review — both confirmed fixed
      by the comprehensive pass, not just asserted:
      - `NowPlayingViewModel.onToggleFavoriteClick()` read
        `uiState.value.playback.currentTrack?.trackId` — `uiState` is a
        `WhileSubscribed(5_000)`-shared `StateFlow` whose `.value` is a
        one-time snapshot from construction until something actively
        collects it, so calling the toggle outside active collection could
        read a stale/wrong track ID. Caught by a real failing unit test
        ("was not called"), not by reading code. Fixed to read
        `playbackController.state.value.currentTrack?.trackId` directly —
        that `StateFlow` has no such staleness window.
      - Two of the three parallel subagents both touched `MainActivity.kt`
        and `LibraryViewModelTest.kt` concurrently despite one being told
        explicitly not to touch `MainActivity.kt` ("wired it to verify the
        build" — flagged by the agent itself, which is why it was caught).
        The second edit to the shared test file silently dropped the
        first's `MainDispatcherRule` addition, reintroducing the exact
        test-nondeterminism bug the "Playlist CRUD screens" entry above
        already documents once. Caught again by a real `./gradlew test`
        failure. Fixed by reapplying the rule; the comprehensive review
        pass independently confirmed all three affected test files
        (`LibraryViewModelTest`, `NowPlayingViewModelTest`,
        `FavoritesViewModelTest`) correctly have it now, not just the one
        that broke.

      `./gradlew clean testDebugUnitTest assembleDebug` green — 121 tests,
      0 failures, re-run multiple times (including an independent
      `--rerun-tasks` pass by the reviewing subagent) to confirm
      determinism given the dispatcher-clobbering incident above. Needs
      real-device verification, not checkable headlessly and not claimed
      as verified anywhere in this diff: how the heart-tap actually feels,
      and that the Room round-trip persists favorites across an app
      restart (the underlying `FavoriteDao`/Room round-trip itself was
      already flagged as needing this in the earlier Room-database
      roadmap entry — unchanged by this task).
## Playlist CRUD + Favorites real-device verification (2026-09-17)

Fadli ran a full device pass covering both Phase 2 UI items landed so far
(rebuilt from current master first — a stale prior install had a broken
shell with no top bar/icons, unrelated to the app itself).

- **Playlists**: pass. Create/rename/delete all work, copy reads correctly,
  and the delete confirmation explicitly (and correctly) states tracks stay
  in the library. Long-press drag-to-reorder tracked cleanly and the new
  order stuck across navigation — confirms the `MutableState`-read fix from
  `9198f31` actually works on a real device, not just in the regression test.
- **Add to playlist**: **one real bug, now fixed** (`074858c`). Multi-select
  add/remove and inline "create new playlist" both work correctly, but the
  `Added to %1$s` / `Removed from %1$s` snackbar confirmation never
  appeared. Root cause, confirmed by reading `MainActivity.kt`:
  `ModalBottomSheet` renders into its own system window layer, separate
  from and above the `Scaffold`'s window that hosted the old
  `snackbarHostState`'s `SnackbarHost` — so the snackbar composed and timed
  out entirely hidden behind the open sheet. Not caught by `9198f31`'s
  review or tests since this is a real-device window-layering issue,
  invisible to a JVM unit test and to code review alone. Fixed by giving
  the add-to-playlist sheet its own `SnackbarHostState`, rendered inside
  the `ModalBottomSheet`'s own content — feedback now shows while the
  sheet stays open, matching the original UX intent. No unit test (UI
  window-layering, not logic — verified live on an emulator instead, per
  the TDD policy's declarative/non-logic exception). Known, accepted
  tradeoff noted in the commit: dismissing the sheet before a snackbar
  finishes cancels it along with the composable subtree, so a very quick
  toggle-then-dismiss shows no confirmation. Minor and rare enough not to
  block on; revisit only if it turns out to matter in practice.
- **Favorites**: pass. Heart state syncs both directions between the
  library list and Now Playing, the Favorites screen lists exactly the
  favorited tracks, and the queue built from tapping a favorite is scoped
  to just favorites (verified by skipping to the boundary).
- **Persistence**: pass. Force-stop + cold relaunch — a deleted playlist
  stayed deleted, a reordered track order came back exactly as left, and
  favorites came back with hearts filled. **This is the first real
  confirmation that the Room round-trip actually works** (insert, query,
  cascade delete, composite-PK replace) — flagged as untested since the
  Room database commit (`6db8f3e`), now verified end to end on a real
  device.
- **Bonus finding, out of scope for this pass but real**: `ui/theme/
  Theme.kt` still follows `isSystemInDarkTheme()` + Material You dynamic
  color. Known and already tracked as pending (deliberately held for the
  visual-direction mockup reaction), not a regression from this pass.
  Update: the visual direction is now finalized as Concept C ("Deconstructed",
  a light ink-on-newsprint identity — see `docs/PRD.md`'s Aesthetic
  principle, `7eb2d88`) and the `Theme.kt` rework against it has been
  handed off as a scoped task.
  Done: `Theme.kt`/`Color.kt`/`Type.kt` reworked to the single fixed
  Concept C `ColorScheme` (paper/paper2/ink/ink-soft/shock; `wire` defined
  but unused — no MVP call site for it) and typography (Archivo Black
  display/headings, JetBrains Mono everything else, both bundled as
  `res/font` files, no downloadable-fonts network fetch). `isSystemInDarkTheme()`,
  `dynamicColor`, and the `LightColors`/`DarkColors` split are gone —
  `SonataTheme` now takes no theme params. Declarative token work, no real
  logic — no test written per `CONVENTIONS.md`'s TDD exception; contrast-
  ratio verification is still Phase 3's accessibility-review pass, not this
  task. `code-reviewer` caught that Material3's implicit defaults (not just
  explicit `colorScheme.primary` references) were filling shapes with
  `shock`: `Button` in `PlaylistsScreen.kt`/`LibraryPermissionScreen.kt`
  defaults its container to `primary`, and `Slider` in `NowPlayingScreen.kt`
  defaults its thumb to `primary` — both fixed with explicit `colors =`
  overrides (ink/paper for the buttons, ink thumb + shock active track for
  the slider, since a progress-bar track is exactly the "line" usage the
  token allows). Verified with `assembleDebug` + `testDebugUnitTest` only —
  no device/emulator available headlessly, so the actual on-screen look was
  unverified at commit time. Merged to `master` (`3d8fcca`) after Fadli built
  and ran it on device and confirmed the on-screen look. Icon tints on the
  favorite heart / shuffle / repeat active states still use `colorScheme.primary`
  (shock) unreviewed by `code-reviewer` — read as a reasonable accent-indicator
  use (small glyph, not a background), not revisited.

- [x] Search across the library. Live-filters as you type (no submit
      button), case-insensitive substring match on title/artist/album, no
      fuzzy matching. Own screen/route (`ui/search/`), same nav + back-arrow
      pattern as Playlists/Favorites, reuses `LibraryScreen`'s `TrackRow`
      (promoted `private` → `internal`) rather than duplicating it. Verified
      with `assembleDebug` + `testDebugUnitTest` only — no device/emulator
      available headlessly, so the actual on-screen look/keyboard behavior is
      unverified at commit time.
- [x] Sort (title/artist/album/date added/duration) and basic filtering.
      Sort icon + `DropdownMenu` in the Library `TopAppBar`; "Favorites only"
      `FilterChip` row below it (not another top-bar icon — would collide
      with the existing Favorites nav icon). No persistence yet by design —
      resets to Title/off on restart; DataStore-backed persistence is its own
      item below. `sortAndFilterTracks` pure function is test-driven
      (`LibrarySortTest.kt`), `flowOn(Dispatchers.Default)` applied per this
      codebase's established CPU-work-off-Main pattern (same pattern as
      `SearchViewModel`, but with an injectable `sortDispatcher` param this
      time — see the `flowOn` test-race note below). Verified with
      `assembleDebug` + `testDebugUnitTest` at commit time; Fadli built and
      ran it on device on 2026-09-18 and confirmed it works smoothly.
- [x] Queue management UI: view/reorder queue, play next, jump to item.
      Shuffle/repeat toggles were already wired on the Now Playing screen
      (`ShuffleRepeatControls`) from an earlier pass; this item was really
      just the missing view/reorder/play-next surface. `PlaybackController`
      gained `moveQueueItem`/`removeFromQueue`/`skipToQueueItem`/`playNext`,
      all operating in play-order index space. Real bug fixed during
      `code-reviewer`'s pass: the queue and its mutations were built from
      Media3's raw physical/insertion-order indices, which ignore shuffle
      order — a tap/drag/delete on a shuffled queue would have hit the
      wrong track. Fixed with one shared `windowIndicesInPlayOrder()`
      translation (`PlaybackStateMapper.kt`) reused by the state mapper and
      all three mutation methods so the two sides can't drift apart.
      New `ui/queue/` (`QueueViewModel`/`QueueScreen`), reachable via a
      queue icon on Now Playing's top bar; drag-to-reorder hand-rolled
      (Compose has no built-in `LazyColumn` reorder). "Play next" added to
      the existing track row overflow menu across Library/Search/Favorites.
      Test-driven throughout (index math, the play-order translation, drag
      math) — also caught and fixed an `onPlayNextClick` test gap that had
      an incorrect no-real-logic justification. Known non-blocking
      trade-off: `QueueScreen`'s `LazyColumn` key mixes in list index
      alongside `trackId` (a track can appear in the queue more than once,
      so `trackId` alone isn't unique) — acceptable since `onReorder`
      triggers a full state recompute anyway. Landed `aa57971`. Verified
      with `assembleDebug` + `testDebugUnitTest` and on a real device —
      drag-reorder, play-next, and shuffle+queue-mutation interaction all
      confirmed working.
- [x] DataStore-backed preferences: sort/filter, last-played state restored
      on app relaunch. (Not theme — Concept C has no toggle to persist.)
      `data/prefs/PreferencesRepository` wraps a Preferences DataStore.
      `LibraryViewModel` combines directly on its `sortOrder`/`favoritesOnly`
      Flows rather than local `MutableStateFlow`s. Last-played state (queue
      track IDs, current index, position, shuffle, repeat) is one bundled
      atomic write, not five independent keys, so a crash mid-write can't
      leave a stale `currentIndex` paired with a newer `queueTrackIds` list.
      Persistence writes on real state-change events (play/pause, skip,
      seek-settle, queue mutation), not the position ticker, plus an
      `ON_STOP` safety write. Restore happens once per cold start, into a
      PAUSED state at the saved position — deliberately no auto-play.
      `reconcileRestoredQueue` (pure function, 18 tests) reconciles the
      saved queue against the device's current library: restores in saved
      order, drops tracks deleted since last session, remaps the
      current-play index by original-position identity (handles duplicate
      track IDs in the queue correctly). Reviewed in full — matches and in
      places exceeds the original scope (the stateful test fake for
      `PreferencesRepository` in `LibraryViewModelTest`, using real
      `MutableStateFlow`s to exercise write-through, is a nice touch).
      Landed `49b36e9`. Verified with `assembleDebug` + `testDebugUnitTest`
      and on a real device — force-stop + cold relaunch confirmed sort/
      filter and last-played state both come back correctly.
- [x] Tech debt: `SearchViewModel` has the same hardcoded
      `flowOn(Dispatchers.Default)` (no injectable dispatcher) that
      `LibraryViewModel`'s sort/filter work just discovered races a test's
      virtual-time scheduler and can drop an intermediate emission — fixed
      there via an injectable `sortDispatcher` param defaulting to
      `Dispatchers.Default`. Apply the same fix to `SearchViewModel`, and
      write the pattern up as a convention (`docs/CONVENTIONS.md`'s
      "Testing stack" section and/or `.claude/agents/test-writer.md`,
      alongside its existing `MainDispatcherRule` reminder) so future
      ViewModels combining flows with `flowOn` get this right by default
      instead of it being caught ad hoc per feature. Fixed (commit
      `3fdcaf7`): `SearchViewModel` now takes `filterDispatcher`, tests
      pin it to `mainDispatcherRule.dispatcher`, and the pattern is
      written up in both `docs/CONVENTIONS.md` and `test-writer.md`.
      Verified with a forced `--rerun-tasks` build (not relying on
      up-to-date caching) — 154/154 tests pass.

## Phase 3 — Polish pass

- [x] Album art loading + caching (Coil), sized thumbnails, no scroll jank.
      `ui/common/AlbumArtFetcher` (custom Coil `Fetcher`/`Keyer`) loads from
      a track's playable `contentUri`, not the legacy `albumArtUri` (which
      can fail to resolve even with embedded art present — see `Track.kt`'s
      kdoc): `ContentResolver.loadThumbnail()` on API 29+, falling back to
      `MediaMetadataRetriever.embeddedPicture` (downsampled via a tested
      `calculateInSampleSize` — 5 tests) below that or on failure. Shared
      `AlbumArt` composable used by every call site (Library/Search/
      Favorites `TrackRow`, Now Playing, mini-player, Queue) so they all get
      the fallback chain and Coil's cache for free; `QueueItem.contentUriForArt()`
      reconstructs the content URI from just a track ID for the three
      playback-side call sites, verified to match `MediaLibraryRepository`'s
      own formula exactly. `TrackRow` had no artwork at all before this —
      net-new, not a placeholder swap. TDD-exception case for the fetcher's
      `ContentResolver`/`MediaMetadataRetriever` calls themselves (need
      Robolectric, not in this project's stack) — said so explicitly, only
      the pure downsampling math is unit-tested. Reviewed in full, no
      concerns. Landed on `worktree-album-art-coil`, merged `2588b46` after
      Fadli confirmed on device — smooth scrolling and art resolving
      correctly across every screen.
- [x] Motion pass (`eff3888`+`bf65a46` on `worktree-motion-pass`, merged
      `ae7022d`). Scope corrected against the actual Concept C spec
      (`claude/concept-c-design-spec.md` §6), which only specifies two
      loops — the mini-player↔Now Playing expand transition and the
      play/pause icon swap needed no new work (existing spring-based
      transition and standard glyph swap already satisfy the spec; an
      earlier draft of this line wrongly implied both were still open).
      Built: (1) Now Playing artwork wobble, -2°↔+2°, 6s ease-in-out,
      reversing, only while playing; (2) `ui/common/EqualizerBars` — 3-bar
      loop (30%→100%→45%→30%, 0.9s, staggered 0.15s, middle bar `accent`,
      outer two ink), in the mini-player and next to the Now Playing title.
      Both skip entirely when the system "remove animations" setting is on
      (`ui/common/MotionPreference.kt`'s `rememberAnimationsEnabled`,
      checks `ANIMATOR_DURATION_SCALE` — added unprompted, a real gap: an
      infinite animation with a zero duration scale otherwise strobes
      between its end values instead of holding still). Review caught one
      real bug before merge: the Now Playing title/artist had no line
      limit, so a long title wrapped to two lines and left the EQ bars
      (centered on the whole title block) floating away from the text —
      fixed with `maxLines = 1` + ellipsis on both (`bf65a46`), matching
      the truncation convention already used by `TrackRow`/`MiniPlayer`.
      Real-device confirmed: wobble tilts smoothly while playing and
      snaps level on pause, EQ bars stagger correctly and rest at a
      static mid-height with system animations off, long-title truncation
      keeps the bars anchored next to the (now single-line) text. One
      process note, not a code issue: an early check against the wrong
      checkout (master instead of the worktree) briefly looked like a
      missing feature — worth remembering that unmerged work only shows
      up when built from its own worktree.
- [x] Empty states polished for Library, Playlist detail, and Queue
      (24e4be4, merged 9c52795). Scoped to empty-state polish only (no new
      error-handling infrastructure — nothing in the app currently fails in
      a way that needs it; permission-denied was already handled in Phase
      1). Shared `ui/common/EmptyState(icon, title, body, actionLabel?,
      onAction?)` composable, used by Library (branches on `favoritesOnly`:
      genuinely-empty-device vs. filter-matches-nothing, the latter with a
      "Show all tracks" button), Playlist detail (body now points at the
      overflow menu's "Add to playlist"), and Queue (string finally
      extracted to `strings.xml`, was hardcoded). Playlists' existing empty
      state retrofitted onto the shared composable too (pure visual no-op).
      Favorites' empty state deliberately left as its own hand-rolled
      composable — different enough layout that forcing it on would be a
      redesign, not a refactor. Search's existing copy was already solid,
      left untouched. Real-device confirmed.
- [x] Accessibility pass (85ae005/f239f0e, merged a48d9e7). Audited
      directly from code (contrast math against the actual theme tokens,
      `contentDescription` coverage, touch targets, drag-gesture
      semantics) rather than screenshots — this is native Android/Compose
      (TalkBack), not a web page. Found and fixed: (1) Critical — Queue's
      and Playlist detail's drag-to-reorder were both built on raw
      `pointerInput`/`detectDragGestures[AfterLongPress]` with zero
      accessibility semantics, completely unreachable via TalkBack; fixed
      with `Modifier.semantics { customActions = [...] }` ("Move
      up"/"Move down") on each row, calling the same `onReorder(from, to)`
      the drag gesture already uses — Playlist detail's row also needed
      `mergeDescendants = true` since it has no `clickable()` of its own.
      Queue's drag handle also got a real 48dp touch target (was a bare
      24dp icon). (2) Major — `shock` (`#FF2F6B`) measured 2.87:1 against
      paper, below both the 3:1 icon/graphical-object floor and 4.5:1 text
      floor; shuffle/repeat's on/off state was conveyed by icon color
      alone with a static/enum-leaking `contentDescription`. Fixed:
      shuffle/repeat and all other playback contentDescriptions are now
      state-aware via an exhaustive `when`. The color-token half of this
      fix is `docs/ROADMAP.md`-tracked separately below (`accentStrong`).
      (3) Minor — Playlists' overflow button had no `contentDescription`
      (fixed); several hardcoded English contentDescription literals
      moved to `strings.xml`. Bundled in the Phase 2 sort-dropdown note:
      the sort menu now marks the active `SortOrder` with a trailing check
      plus `Modifier.semantics { selected = isSelected }` (the check icon
      itself stays non-describing — TalkBack reads the row's `selected`
      state, not a redundant icon description). Real-device TalkBack pass
      confirmed: reorder actions and shuffle/repeat state both verified.
- [x] `accentStrong` color token (`#CF003C`) — split from `shock`
      (`#FF2F6B`, kept as-is, decorative-only) per the design chat's
      2026-09-18 decision in `claude/concept-c-design-spec.md` (Sonata App
      claude.ai Project), resolving the contrast finding above. `primary`
      mapped to `accentStrong` (9e0317c, merged 2062741). The native
      session also caught `inversePrimary` still wired to `shock` — same
      role-fill bug `code-reviewer` flagged earlier — and fixed it
      unprompted in the same commit. Real-device confirmed on Library
      hearts, Now Playing shuffle/repeat, and the rename dialog; other
      `primary`-role call sites (EmptyState icons, permission screen,
      AddToPlaylistSheet, Favorites, queue current-row tint) weren't
      individually eyeballed but share the same token so are expected
      fine. Also surfaced a new, out-of-scope finding: stock `AlertDialog`
      defaults to `surfaceContainerHigh` (→ `paper2`) with `TextButton`
      text in `primary`, measuring 4.05:1 — under the 4.5:1 AA text floor.
      Tracked as its own item below rather than folded into this one.
- [x] Concept-C dialog redesign (`6921eee`+`76d5b1b`, merged `77635f2`).
      New `ui/common/ConfirmationDialog` + `UnderlineButton` +
      `UnderlineTextField` replace all four stock `AlertDialog` usages
      (`PlaylistsScreen`'s Create/Rename/Delete, `AddToPlaylistSheet`'s
      inline Create — a fourth call site with the same bug, found while
      scoping this, not in the original audit). Built on `background`
      (plain paper) instead of `paper2`, resolving the contrast gap "for
      free" — `accentStrong` clears 4.53:1 there vs. 4.05:1 on `paper2`.
      `RectangleShape`, zero elevation, `+` registration-mark corner
      glyphs, underline-button actions (dismiss = muted dashed, neutral
      confirm = ink solid, destructive = `accentStrong` solid — the one
      non-decorative use of that color), 48dp tap targets. Real-device
      TalkBack-confirmed: focus lands on the title, tab order is
      title→field→Cancel→Save, never leaks to the screen behind; holds up
      at 2x font scale via a scroll-when-short fix the implementer added
      unprompted (content scrolls, actions stay pinned). Two implementer
      calls, both routed back through this doc rather than decided
      unilaterally: (1) two new semantic tokens the spec named but that
      don't exist in code yet — `onBackgroundMuted` mapped to the
      existing `onSurfaceVariant` (4.57:1, AA-passing) rather than a new
      hex, and a 2dp rule thickness — reasonable defaults, not escalated
      since no new color value was invented; (2) the Delete dialog's
      title interpolated the playlist name then got `.uppercase()`'d by
      the shared dialog, shouting real names in caps (`DELETE "IPHONE
      FAVS"?`) — fixed by moving the name to the (non-transformed) body,
      title now a static "Delete playlist?" (`76d5b1b`). Known, accepted
      debt from this pass: `AddToPlaylistSheet`'s Create dialog still
      duplicates `PlaylistsScreen`'s (pre-existing, not caused here); the
      Search field still uses `OutlinedTextField` rather than the new
      `UnderlineTextField` (a small follow-up, not done here since Search
      wasn't in scope).
- [x] Design critique pass (2026-09-20) — `design:design-critique` run
      against 7 screenshots (Library, Search resting/results/no-results,
      Playlists, Now Playing, Delete dialog) gathered on-device by Fadli.
      No blocking visual findings; three moderate/minor polish notes
      (Now Playing scrub bar's static accent dot reads like a second
      position indicator at the far end of the track; Playlists screen's
      row density/whitespace doesn't match Library/Search's tighter
      rhythm; stock-Material icons read as less "designed" than the rest
      of the Concept-C type system) — none blocking, left as future
      polish, not re-opened as Phase 3 scope. Two real issues surfaced by
      reviewing the actual screenshots rather than critique fodder:
      (1) search input scrambles characters while typing — the
      no-results screenshot shows the query box as "aiheaR" for an
      apparent "Radiohead" search, confirming this is a real text-field
      bug (previously flagged as possibly adb-specific and left
      uninvestigated — this screenshot is from Fadli's own on-device
      typing, so that explanation no longer holds); (2) a floating
      circular button with a hamburger icon appears over the track list
      in both Search screenshots, in the same on-screen position
      regardless of list content — likely a system/tool overlay rather
      than part of Sonata's own view hierarchy given it doesn't move
      with content, but needs a direct check, not assumed either way.
      **Phase 3 was complete pending the search-input bug fix** — landed
      as `405ad03`, see the item below.
- [x] Fix search-input character scramble (found during the design
      critique pass, 2026-09-20; merged `405ad03`, fix `7627b27`) — the
      query field produced out-of-order text while typing (e.g. "aiheaR"
      for "Radiohead"). Root cause: `SearchScreen`'s `OutlinedTextField`
      took its `value` from `SearchUiState.Loaded.query`, which
      round-trips through `combine(...).flowOn(filterDispatcher)` + the
      substring filter, so the value lagged each keystroke; a text field
      whose value lags its own edit resets the cursor to position 0, so
      the first character stays put and every later one lands in front
      of it. Fix: `SearchViewModel.queryText`, Compose snapshot state
      (`mutableStateOf`, `private set`) written synchronously in
      `onQueryChange` next to the private `query` MutableStateFlow;
      `SearchScreen` gained a `query` param that feeds the field (wired
      in `MainActivity`). Snapshot state rather than a second
      `StateFlow`: a flow read via `collectAsState` still waits a
      coroutine hop before the field sees it, which leaves a narrower
      version of the same race. The `combine`/`flowOn`/`stateIn`
      pipeline and `matchesQuery` are untouched, and
      `SearchUiState.Loaded.query` stays for the no-results message.
      Tests written first (red at compile time, `queryText` did not
      exist): with the filter dispatcher never advanced, `queryText`
      equals every keystroke of "Radiohead" while `uiState.query` stays
      empty, then the pipeline catches up once the scheduler advances.
      Mutation-checked by the implementing session (sourcing `queryText`
      from `uiState` again fails the lag test on the first keystroke).
      Full suite 265 tests green; the `code-reviewer` subagent found no
      bugs. Verification (native Claude Code session, emulator driven
      over adb, field text read back from the accessibility tree):
      "Radiohead" typed one character at a time — the exact case that
      scrambled — plus "Radiohead", "Red Velvet", "Deftones" and "Banda
      Neira" all read back correctly, and results still filter. Not
      covered: a physical device or a real IME (Gboard composition,
      swipe typing), and there is no UI-level test — `androidTest` has
      the Compose ui-test dependencies wired but no tests, so the screen
      wiring (`value = query`) is guarded only by an inline comment and
      the emulator check. Swept the other text fields (create/rename
      playlist dialogs, add-to-playlist create dialog): all use
      synchronous local `remember { mutableStateOf }`, no async
      pipeline, so this was the only instance. Rule recorded in
      `docs/CONVENTIONS.md`. (The floating hamburger-icon overlay seen in
      the same screenshots is confirmed emulator-only, not Sonata — fine
      on a real device, no code change needed.) **Phase 3 fully
      complete.**

## Phase 3b — Concept C component pass (scoped 2026-09-20)

Phase 3 landed the theme, dialog and motion layers of Concept C. This
pass builds the mockup's remaining component treatments: torn art tiles,
pinned-playlist tiles, the flat scrub line, and on-brand loading states.
Scoped against the code rather than the design spec's older framing,
which turned out to be stale in three places: real album art already
loads (Coil, cropped, placeholder underneath), seeking already works (a
Material3 `Slider` with drag-then-seek-on-release), and no "pinned
playlist" concept exists anywhere (not in the PRD, this roadmap, or the
code — no `isPinned`, no Room column). Focus order needed no work:
natural reading order, TalkBack-confirmed during Phase 3.

Decisions (Fadli, 2026-09-20): (1) real album art gets the halftone
treatment, but as COLORED dots — **the plain-ink halftone build was
rejected on screen (dark covers turned to mush, pale covers vanished,
and a first "full color art" reading of the reversal was itself
corrected: Fadli wants the dots kept, each dot carrying the color of the
art underneath it, not black ink and not a plain photo). Real art =
color halftone dots on paper, clipped to the torn corners; no-art
placeholder stays the constant ink-dot grid.** The existing halftone
`Transformation` is adapted (dot color sampled from the source cell,
not the ink token), not removed; (2) pinned playlists get built, and pinned tiles
carry their own unpin control; (3) the scrub bar becomes a custom-drawn
flat line (not a restyled `Slider`); (4) stock spinners are replaced by
an EQ-bars loader and `PlaylistDetail` gets a real not-found state.
Also decided with the same feedback: track titles in list rows are capped at
two lines with an ellipsis (rows were wrapping to three), and Now
Playing's title is a single line that scrolls (marquee) when it doesn't
fit — respecting the system "remove animations" setting, and without
detaching the EQ bars from the title (the motion-pass title-wrap bug).

Sequencing is driven by file overlap — two items only run in parallel
worktrees when their files are disjoint: 3b-1 and 3b-2 first (in
parallel), then 3b-3, then 3b-4 and 3b-5 (in parallel). 3b-3 shares
`LibraryScreen`/`FavoritesScreen` with 3b-1 and `PlaylistsScreen` with
3b-5; 3b-4 shares `NowPlayingScreen.kt` with 3b-1; 3b-5 needs the tile
visuals from 3b-1, the data layer from 3b-2, and 3b-3's `PlaylistsScreen`
edit already merged.

- [x] 3b-1 Art tile foundation. Five `AlbumArt` call sites (Library row
      48dp, Favorites row 48dp, Queue row 40dp, mini-player 48dp, Now
      Playing 240dp). Adds: (a) 3-4 reusable `TornShape`s (irregular
      corner offsets of a few percent, no rounded corners), assigned by
      a stable index so a track keeps its shape; (b) one
      `HalftonePlaceholder` (ink dots on `surfaceRaised`, ~1.3-1.6dp dots
      in a 5-6dp cell per the spec) replacing today's four divergent
      placeholders (`RowArtworkPlaceholder`, Now Playing's
      `AlbumArtPlaceholder`, Queue's `ArtworkPlaceholder(isCurrent)`, the
      mini-player's inline one) — keep the queue placeholder's
      current-track cue if it is more than color; (c) a Coil
      `Transformation` applied inside `AlbumArt` so every call site gets
      it: luminance-mapped dot radius on a cell grid, ink on paper. It
      runs once per decode and is memory-cached (cache key includes the
      cell parameters) — not a real-time filter, but it must run off the
      main thread and must not regress scrolling (the `coil-compose`
      skill's guardrail still applies: no `SubcomposeAsyncImage`). Risk
      to settle on device, not on paper: a fixed 5-6dp cell on a 48dp row
      thumbnail gives only ~9 dots across, which may read as mush. Cell
      size is a per-call-site parameter; if rows are illegible, scale the
      cell with tile size before considering dropping the filter, and do
      not silently fall back to plain art — report with screenshots at
      row, mini-player and Now Playing sizes. The mockup only specifies
      constant-dot placeholders, so luminance-mapped real-art dots are an
      extension of it; flag for design-chat review if it reads off. Must
      coexist with the Now Playing wobble (rotation applied outside the
      clip) and leave art `contentDescription` handling unchanged. TDD:
      unit-test the pure parts (shape assignment is deterministic and
      cycles; luminance-to-radius mapping is monotonic; grid dimensions;
      cache key changes with parameters; output bitmap size equals input
      size). Stated exception: `Canvas`/`Path` drawing is declarative or
      needs `android.graphics` (no Robolectric), so split the pure math
      (unit-tested) from the drawing (verified on emulator screenshots).
      Verification: emulator screenshots with real art and with no art
      at all three sizes, plus a fast scroll through a long Library list.
      **Done 2026-09-20** (branch `worktree-art-tile-foundation`, merged
      `--no-ff`: 86e1236 built the ink halftone Fadli rejected on screen;
      20bb971 revised it to the decision above — colored dots,
      near-constant size — and added the two-line-title and marquee items;
      2b77d18 made the grid coarser at Fadli's request, and he signed off
      on that look). Real art is a
      colored halftone print: one dot per grid cell, drawn in that cell's
      average sRGB color (`cellAverageColor`, real RGB) on the `surfaceVariant`
      paper, torn corners still baked into the bitmap as transparent corners
      (still no `Modifier.clip`). Dot size is nearly constant: radius is
      linear in the cell's darkness inside a narrow band of 80% (palest) to
      100% (darkest) of the largest non-overlapping radius (half a cell),
      `DOT_RADIUS_MIN_FRACTION` / `DOT_RADIUS_MAX_FRACTION`. The ink build's
      wide radius range and its per-image levels stretch were deleted. No
      saturation boost was needed: sampled colors read vivid on paper on the
      test covers, so none was added. The Coil cache key covers cell px,
      paper, shape index, the band and `HALFTONE_STYLE_VERSION` (bump it when
      the look changes with no other key input changing). `HALFTONE_STYLE_VERSION` is 3.
      Cell sizes, in true tile dp, after the coarser-grid follow-up (bigger,
      fewer dots; same grid and the same single drawing pass): rows and
      mini-player 4.5dp (~10 dots across a 48dp tile; one shared
      `ROW_ART_CELL` in `AlbumArt.kt`, the mini-player's private copy is
      gone), queue 3.5dp (~11 across; rounded down from the proportional
      3.75dp), Now Playing 8dp (~30 across). The first build's finer cells
      were 2.75dp / 2.25dp / 5.5dp. No-art placeholder unchanged (constant ink dots on
      `surfaceVariant`, cached bitmap). Pure math (grid, cell average color,
      radius band, cache key, torn polygon, crop rect, cell size in source
      px) is unit-tested and was written test-first; the `Bitmap`/`Canvas`
      drawing, the `Text` line caps and the marquee are declarative or need
      `android.graphics`, so they were checked on the emulator instead
      (screenshots in `~/Sonata-screenshots/3b-1b/`, first build in
      `3b-1/`). Faces still read at row size at 4.5dp. Weak spot: the dark bold
      cover ((Do the) Act Like You Never Met Me) turns its pink and blue
      swirl into a blocky cluster at 4.5dp; 4.0dp reads it slightly better
      and is a one-constant change if that cover matters. Pale covers: the
      dots stay full size, so a pale cover reads
      as a light dotted square with its subject visible (10/10, Airbag), but
      near-white dots on the beige paper are low contrast, so the tile's edge
      is soft there. Also in this item: list-row titles (Library, Favorites,
      Search via `TrackRow`, and Queue rows) are `maxLines = 2` with an
      ellipsis, artist 1 line; Now Playing's title is one line and
      `basicMarquee` scrolls it only when it overflows, gated on
      `rememberAnimationsEnabled()` (animations off = one line with an
      ellipsis). The marquee lives in the same weighted slot as before, so it
      clips before the EQ bars, which stay attached to the title. Deviations
      from the item as first written (all kept from the first build):
      (1) `surfaceRaised` does not exist in the theme, paper is
      `surfaceVariant`; (2) art was not actually square (`size(48).padding(end=12)`
      gave 36x48; Now Playing 240x208), so call sites are now
      `padding(...).size(...)` — row text shifts 12dp right, Now Playing's art
      is 32dp taller; (3) the torn shape is baked into the bitmap / drawn as
      a path instead of `Modifier.clip` (a per-tile path clip made Library
      scrolling ~6x slower on the emulator), and the placeholder is rendered
      once into a cached `ImageBitmap` (drawing ~170 vector dots under every
      tile per frame was also measurably slower); (4) `AlbumArt` lost its
      `placeholder` lambda and requires `shapeKey` (track id) and `cellSize`;
      (5) "3-4 TornShapes" are 4 `TornSpec` polygons, not `Shape` objects; (6)
      spec item (c) as written above (luminance-mapped ink dots) is
      superseded by the colored-dot decision. The queue placeholder's
      current-track cue was color-only (accent tint on the music note) and
      survives as accent-tinted dots. Scrolling (Library, fast flings, median
      frame time over three interleaved rounds against the pre-3b-1 build
      38df5ac): colored dots at the finer grid were at parity with the
      baseline and with the first-pass ink build, and the coarser grid is
      the same or slightly better (~46ms cold / 48ms warm median versus
      57/57 at the finer grid; noisy, treat as parity); every build is "janky" by the 16ms measure on this
      emulator, so trust ratios only. **Found, not fixed (3b-4 owns
      `NowPlayingScreen.kt`):** Now Playing is not scrollable, so on a
      360x640dp screen the transport and shuffle/repeat controls are
      pushed off-screen — baseline does the same, this item makes it
      ~16dp worse. Flag for design-chat review: colored real-art dots and the coarse
      4.5dp row cell are an extension of the mockup.
- [x] 3b-2 Pinned playlists — data layer + ViewModel logic. **Done
      2026-09-20** (branch `worktree-pinned-playlists-data`). `SonataDatabase`
      1 → 2 via `@AutoMigration` (one `ALTER TABLE ... ADD COLUMN`; no
      destructive fallback), `2.json` committed, `1.json` untouched.
      Migration proof: instrumented `SonataDatabaseMigrationTest`
      (`MigrationTestHelper`, `room-testing` 2.8.5 added androidTest-only)
      — seeds v1 from `1.json`, asserts every playlist/track/favorite row
      survives with `pinnedAt` NULL, FK cascade and AUTOINCREMENT intact,
      then pin/rename/unpin/delete through the production
      `SonataDatabase.build()`; 3/3 pass on an API 37 emulator (a separate
      scratch AVD, so the shared emulator's app data wasn't touched). No
      on-device upgrade-in-place check was done. Pin persistence across
      restart is covered by tests only (no UI until 3b-5). `Loaded.pinned`
      is derived from `playlists` (body property), so no combine/flowOn and
      no dispatcher injection were needed. androidTest needed two build
      fixes (LICENSE.md packaging exclude; androidTest-only
      kotlinx-serialization 1.8.1 pin) — see `app/build.gradle.kts`.
      Spec follows. Product
      shape: a pinned playlist surfaces as a tile at the top of the
      Playlists screen (UI in 3b-5) and stays in the full list, where its
      control reads "unpin". Data: `PlaylistEntity` gains `pinnedAt: Long?`
      (null = unpinned; epoch millis when pinned, so pin order needs no
      second column). This is the first Room migration on a database
      holding real playlists: `SonataDatabase` goes from version 1 to 2
      and there is no `fallbackToDestructiveMigration` (verified), so the
      migration is mandatory and must preserve every existing row. An
      additive nullable column fits `@AutoMigration(from = 1, to = 2)`;
      commit the generated `2.json` schema next to the existing one.
      Prove row preservation with an instrumented `MigrationTestHelper`
      test (needs `room-testing`; `androidTest` has Compose deps wired
      but no tests yet) or, at minimum, an emulator upgrade-in-place
      check with playlists created on the version-1 build first — state
      which was done. Also: DAO update query + `PlaylistRepository`
      `pinPlaylist`/`unpinPlaylist` (clock supplied the way
      `createPlaylist` supplies `createdAt`); `PlaylistsViewModel` exposes
      pinned playlists (most recently pinned first) alongside the full
      list, plus `onPinClick`/`onUnpinClick`; rename keeps the pin,
      delete removes it. TDD with dispatcher injection per
      `docs/CONVENTIONS.md`. Touches no composables. Out of scope:
      a cap on pinned count (none), manual reordering of pins (order is
      most recently pinned first), first-track art on tiles (v1 tiles use
      the halftone placeholder; possible follow-up). Add a one-line
      pinned-playlists entry to `docs/PRD.md`'s MVP scope (it was not
      listed there).
- [x] 3b-3 Loading states (after 3b-1). **Done 2026-09-20** (branch
      `worktree-loading-states-notfound`). `ui/common/LoadingIndicator.kt`:
      `EqualizerBars(isPlaying = true, height = 32.dp)` centered in a `Box`
      whose size the caller sets (`fillMaxSize()` on the four screens,
      `fillMaxWidth().padding(16.dp)` in `AddToPlaylistSheet`, which replaced
      each site's own centering `Box`/`Row`). The container node carries
      `contentDescription = R.string.loading_description` ("Loading"); the
      bars stay hidden from accessibility as before. No `EqualizerBars`
      change was needed for the animations-off case: `isPlaying = true` with
      system animations off already draws three static bars at 60% height,
      so the indicator is visible, not blank (paused, `isPlaying = false`,
      would be flat 30% bars, which is why the indicator never passes false).
      `PlaylistDetailUiState.NotFound` added and the `PlaylistDetailViewModel`
      TODO removed: the `combine` only emits once both upstream flows have,
      so a list without this id is `NotFound` (first emission or a later
      delete), while "no emission yet" stays `Loading`. No `flowOn` in that
      pipeline, so no dispatcher was injected (nothing to race the test
      scheduler). `PlaylistDetailScreen` gained `onNotFound: () -> Unit`;
      on `NotFound` it draws an empty `Box` (paper, no spinner, no empty-list
      message) and calls it once (`LaunchedEffect(Unit)` inside the branch),
      and `MainActivity` passes `navController.popBackStack(ROUTE_PLAYLISTS,
      inclusive = false)`, so if the user already backed out it is a no-op
      instead of popping the screen underneath. Tests (written first, red for
      the right reason: the 3 NotFound tests failed because the VM still
      emitted `Loading`): 8 new in `PlaylistDetailViewModelTest` (stays
      Loading while either flow hasn't emitted, Loaded, NotFound on first
      emission with no match, NotFound on an empty playlists list,
      Loading -> Loaded -> NotFound on delete, the same delete with the
      cascaded empty tracks arriving before the playlist row goes (pins the
      transitional `Loaded`-with-no-tracks frame below), rename stays
      Loaded), suite 352 passing. The composable and the pop-back are declarative, so they
      were checked on the emulator, not by tests: each loading site with a
      temporary 10s delay on the two repository flows (all six sites,
      screenshots in `~/Sonata-screenshots/3b-3/`), animations off (animator
      scale 0: static bars, two frames a second apart byte-identical), and a
      playlist deleted while its detail screen was open (a temporary hack
      deleted a scratch playlist 6s after opening it; the screen ended on the
      Playlists list with the other playlists intact, and no frame in a
      0.4s-interval burst showed a spinner or a blank screen). The delay and
      delete hacks were never committed. TalkBack: with TalkBack enabled and
      bound, the accessibility tree exposes the loader as a node with
      `content-desc="Loading"`; the spoken output itself was not captured
      (no way to read TalkBack speech headlessly). Deviations: (1)
      `SearchScreen` had a sixth `CircularProgressIndicator` the item's list
      of five missed; it got the same swap, since decision 4 is "stock
      spinners are replaced" (one-line revert if unwanted). (2) Tests were
      written at the top level, not through `test-writer` (one small ViewModel,
      the whole job in one context). Known, not fixed: on a delete, the
      tracks and playlists flows update independently, so the screen can show
      `Loaded` with an empty track list (the empty-state message) for a frame
      before `NotFound`; not seen in the burst, and rendering paper only
      covers `NotFound` itself. Spec follows. A `LoadingIndicator` composable
      built on the existing `EqualizerBars` (already honors the system
      "remove animations" setting), centered, replacing
      `CircularProgressIndicator` at the five current sites: Library,
      Playlists, Favorites, PlaylistDetail, `AddToPlaylistSheet`. It gets
      a TalkBack description ("Loading"). Also closes the existing
      `PlaylistDetailViewModel` TODO: add `PlaylistDetailUiState.NotFound`
      (the combine only emits after the playlists flow's first emission,
      so "loaded but no match" is distinguishable from "not loaded yet"),
      and have the screen pop back to the Playlists list on `NotFound`
      instead of spinning forever; render nothing (paper) for any
      transitional frame, not a spinner. TDD for the ViewModel
      transitions (Loading, then Loaded, then NotFound when the playlist
      is deleted). Out of scope: skeleton rows; art-resolving state (the
      placeholder already shows through while art loads).
- [x] 3b-4 Scrub line (after 3b-1; parallel with 3b-5). **Merged
      2026-09-20** (`worktree-scrub-line`, work `00d9071`) after Fadli's own
      look and real-TalkBack check on his device passed; the accent-colored
      playhead was kept as specced (the theme comment that says accent is
      "never a shape fill" is stale and should be reworded). Replaces the
      `Slider` in `ScrubBar` with a custom-drawn `ScrubLine` in its own
      file: 2px flat line, `accent` fill up to the current position (the
      spec lists progress fill and playhead as decorative uses of
      `accent`), small filled triangle playhead, tick marks below. Ticks
      default to 10 equal intervals (the mockup only says "fixed
      intervals" — an assumption, easy to change). Removing the thumb dot
      also resolves the design critique's note that the static accent dot
      reads as a second position indicator. Interaction keeps today's
      behavior: horizontal drag and tap on the line seek, the time label
      shows the dragged position while dragging, the seek fires once on
      release, and the control is disabled when `durationMs ==
      C.TIME_UNSET`; the touch target is at least 48dp tall around the
      2px line. Folds in the known snap-back bug (roadmap note from Phase
      1): hold the released position until `state.currentPositionMs`
      catches up, with a timeout so a failed seek cannot pin the UI.
      Accessibility is the real cost of going custom: rebuild what
      `Slider` gave for free — `progressBarRangeInfo`, a `setProgress`
      action so TalkBack's adjustable gestures work, and a
      `stateDescription` like "1:23 of 3:45"; document the step size
      chosen. Check dragging near the screen edges against the system
      back-gesture zone (22dp screen padding). TDD: extract the pure
      logic (fraction to milliseconds and back, clamping, drag/optimistic
      release hold and timeout, tick positions, step increments) and unit
      test it; drawing and semantics are verified on emulator plus a
      TalkBack check by Fadli before merge.
      Also folded in (found during 3b-1, 2026-09-20; this item already
      restructures the same file): Now Playing is not scrollable, so on a
      360x640dp screen the transport and shuffle/repeat controls are
      pushed off-screen — pre-existing (baseline does it too), and 3b-1's
      true-square art made it ~16dp worse. Fix the layout (a scrollable
      column, or sizing the art to the available height capped at 240dp)
      and verify on a 360x640 emulator profile and at a large system font
      scale, not just on a tall phone.
      **Done 2026-09-20** (branch `worktree-scrub-line`; needs Fadli's real
      TalkBack run and a look before merge, see the end). Pure logic in
      `ui/nowplaying/ScrubModel.kt`, written test-first (stubs with `TODO()`,
      tests confirmed red with `NotImplementedError`, then implemented; 53
      unit tests in `ScrubModelTest`, in two red-green rounds); drawing,
      gestures and semantics in `ScrubLine.kt`; `ScrubBar`
      (`NowPlayingScreen.kt`) wires them through a `ScrubSession` (the drag +
      release-hold state as one plain, clock-injected object, so it is unit
      tested rather than buried in a composable). No ViewModel or playback
      change: `PlaybackController.seekTo` already updates `state` on the seek
      discontinuity event, so the hold lives entirely in the composable.
      Constants (all named, `ScrubModel.kt`): `SCRUB_TICK_INTERVALS = 10` (11
      marks including both ends), `SCRUB_HOLD_TIMEOUT_MS = 2000`,
      `SCRUB_CATCH_UP_TOLERANCE_MS = 1000`, `SCRUB_STEP_MS = 5000`. Look: 2dp
      flat line (not device px; `onSurfaceVariant` for the unplayed part,
      `SonataShock` fill up to the position), 12x9dp filled `SonataShock`
      triangle playhead sitting on the line, 6dp x 1dp ticks below, no thumb
      dot. Flag: the theme comment says the accent is "never a shape fill";
      the playhead triangle is a filled accent shape because this item asked
      for it (`EqualizerBars` already fills with it too), so say if it should
      be an outline or ink. Interaction: horizontal drag previews (line and
      time label follow the finger, nothing seeks), the seek fires once on
      release; a tap seeks to the tapped point; unknown or zero duration
      draws an empty line and ignores touch (a drag in flight when the
      duration goes unknown is dropped); touch target is 48dp tall, full
      width. **Step size for TalkBack: about 5 seconds.** Compose turns an
      adjustable swipe (ACTION_SCROLL_FORWARD/BACKWARD, what TalkBack sends)
      into `setProgress(current ± (max - min) / (steps + 1))`, so
      `scrubSteps` sets `steps = floor(duration / 5 s) - 1`: a 3:45 track
      steps by exactly 5 s (44 steps), any track of 10 s or more by 5 s to
      under 10 s, and under 10 s Compose's own 1/20th applies. Each swipe
      seeks immediately. A swipe that would not change the position (back at
      0:00, forward at the end) returns false from `setProgress` and does not
      seek, so it can't restart or skip the track and TalkBack can give edge
      feedback. Range info is in milliseconds; `stateDescription` is "1:23 of
      3:45" (string resources, existing `formatDuration`, now `internal`), or
      "Duration unknown" plus `disabled()` when there is no duration; the two
      time labels are hidden from TalkBack so it doesn't stop on them twice.
      Snap-back: on release the position is held (`ScrubHold`) until
      `state.currentPositionMs` is within 1 s of it, or 2 s pass; a caught-up
      hold is dropped for good (`settle`), because playback drifting away
      would otherwise revive it. Track change starts a new `ScrubSession` and
      restarts the gesture handling (`gestureKey`), so a drag in flight never
      seeks the next track. Known, accepted: with repeat-one, seeking to the
      very end can pin the line at the end for up to the 2 s timeout, because
      the track id doesn't change. Checked by screen recording (frame by
      frame playhead position, before and after the `ScrubSession` refactor)
      on a tap, a short swipe and long swipes while playing: the playhead
      follows the finger, holds at the release point, then advances; no
      frame goes back to the pre-seek position. Back-gesture edge: found and
      fixed. The system back zone is 78px (about 30dp) on each side of the
      screen; the line starts 24dp in (the screen padding is 24dp, not the
      22dp this item assumed), so the outer ~6dp at each end of the line was
      inside the zone and a swipe starting there went back instead of seeking
      (reproduced at x=68px). The line now has `systemGestureExclusion()`
      (its own 48dp band only), and the same swipe seeks. A drag that starts
      on the line and runs out to the screen edge is not taken over by back
      (dragged to x=3px, pinned to 0:00), and a swipe starting in the outer
      24dp, left of the line, is still the system back gesture, same as
      everywhere else. Now Playing short screens: `ArtAndControlsLayout` (a
      `SubcomposeLayout`) measures the controls first and sizes the art to
      what is left, capped at 240dp and floored at 96dp; the halftone cell
      scales with the tile (8dp at 240dp, ~30 dots across at any size). Tall
      phones are unchanged (art 240dp, content centred, at default and 2.0x
      font). The whole column is also a vertical scroll, for when the
      smallest art plus the controls still don't fit. 360x640dp at default
      font: everything visible, art at the 96dp floor, no scrolling (a bigger
      art there would mean tightening the 32dp gaps; not done). 360x640 at
      2.0x font: art at the floor, shuffle/repeat sit ~73dp below the fold
      and scroll into view; a vertical swipe starting on the scrub line
      scrolls the page and does not seek, and a horizontal drag on the line
      does not scroll. Instrumented tests (`androidTest`, 13, all pass):
      `ScrubLineTest` (11: drag previews but seeks once on release, tap seeks
      once, overshoot pins to the ends, disabled state, range info / state
      description / `setProgress` incl. the clamp and the no-change edges,
      the real platform accessibility tree moving the position by exactly
      +/-5 s via SCROLL_FORWARD/BACKWARD, and vertical-scroll versus
      horizontal-drag) and `NowPlayingShortScreenTest` (2: every control on
      screen at 360x640 default font; reachable by scrolling at 2.0x font).
      Needed `espressoCore` 3.5.1 -> 3.7.0 in `gradle/libs.versions.toml`
      (androidTest only): 3.5.1 dies on API 37 with
      `InputManager.getInstance` `NoSuchMethodException`, so no Compose test
      could run. Run instrumented tests with `ANDROID_SERIAL` set so they
      don't land on another job's emulator (the run uninstalls the app); the
      16 KB-page emulator images put a compatibility dialog over the
      activity (mockk's agent library), which the accessibility test
      dismisses. Reviewed by the repo's `code-reviewer`: no blockers; its
      findings (untested hold wiring -> `ScrubSession`; `setProgress` at the
      edges; drag stranded when duration goes unknown; missing layout test; a
      wrong KDoc line) are fixed. Left as is: keyboard/D-pad seeking (the
      line isn't focusable; `Slider` was), and "1:23 of 3:45" is read as
      clock-like text rather than spoken units. **Still needs a real TalkBack
      run by Fadli before merge** (focus the line, swipe up/down, hear "1:23
      of 3:45", check the 5 s step feels right and that nothing else on the
      screen is now skipped or announced twice): the accessibility-tree test
      is not TalkBack itself. The drawing itself has no unit test (declarative,
      checked on the emulator); screenshots are in
      `~/Sonata-screenshots/3b-4/`.
- [x] 3b-5 Pinned playlists — UI (after 3b-1, 3b-2, 3b-3). **Done
      2026-09-20** (branch `worktree-pinned-playlists-ui`, work `a30e240`,
      merged `--no-ff` with no conflicts after Fadli looked at the tiles and
      rows on his device and signed off; he was also asked to judge the two
      identical "Unpin X" TalkBack stops per pinned playlist (tile + list row)
      and the missing "all" header above the full list, and kept both as
      built). What was built: `PinnedPlaylistsSection.kt` (a
      "pinned" heading over a horizontal `LazyRow`; 112dp square tiles, so
      about 2.5 show on a 360dp screen and scrolling is implied). Each tile is
      a `HalftonePlaceholder` (`shapeKey` = playlist id) with a second one at
      45% alpha, 8dp down/right, using shape `id + 1`, and a 44x14dp
      `SonataShock` tape strip at 62% alpha rotated -6 degrees. Under it: the
      name (`minLines = maxLines = 2` with an ellipsis, so every tile's
      `unpin` sits at the same height) and an `unpin` `UnderlineButton`. The
      cell is `cellSizeForTile(112dp)` = 10.5dp (a new pure helper in
      `AlbumArt.kt`, unit-tested first: `ROW_ART_CELL` scaled by tile size, so
      the same ~10.7 dots across as the rows; documented in ARCHITECTURE). No
      `Modifier.clip`, no rounded corners, no dot primitives per tile. Tile
      and name are one clickable (Role.Button) that opens the playlist;
      `unpin` is its own node with description "Unpin <name>". Rows became a
      `Row` (name, `pin`/`unpin`, overflow): `pin` is `Muted` (muted text,
      dashed underline), `unpin` is the new `UnderlineButtonStyle.Active`
      (`primary` = accentStrong text, solid underline; the underline is also
      accentStrong rather than `accent`, to keep a 4.5:1 line — the tape is
      the only `accent` draw). Copy is the roadmap default, in `strings.xml`
      only: "pinned" / "pin" / "unpin" / "Pin %1$s" / "Unpin %1$s" (a test
      pins them verbatim). Deviations worth knowing: row names now cap at two
      lines with an ellipsis (the old overlaid `Box` would have run under the
      new control); the row's dropdown now anchors to its own overflow
      button (was the row's top-end); the full list has no header of its own,
      so once the section shows, the rows simply follow it (an "all" header is
      a one-line follow-up if it reads as ambiguous); a pinned playlist has
      two identical "Unpin X" stops on the screen (tile and row), as specced.
      Two bugs found on the emulator, both now covered by instrumented tests
      that fail without the fix: (a) the row of tiles anchors its first
      visible tile by key, so a newly pinned tile (index 0) landed off-screen
      left when the row was scrolled — fixed by scrolling to the start when
      the newest pinned id CHANGES (the code review caught that a first
      version also fired on first composition and threw away the saved scroll
      position after back-navigation, so the last seen id is saved too); (b)
      pinning the first playlist from a list longer than the screen left the
      list anchored on the old first row and the new section scrolled off the
      top — fixed by always emitting the section's item at index 0, as a 1dp
      spacer while nothing is pinned (a zero-height first item is skipped when
      the list picks its first visible item, which an empty item did not
      fix). Tests: 408 unit (3 new) and 34 instrumented (18 new
      `PinnedPlaylistsTest`: section hidden/shown, most-recent-first, tile and
      row callbacks carry the right id and never fire the open action, tile
      is one merged stop with a separate 48dp `unpin`, header is a heading,
      the label flips with state, rename/delete stay in the overflow, the two
      regressions above, and a tap on the unpin button's left edge) on a
      scratch API 37 AVD (`Sonata_3b5`). By hand on that emulator, screenshots
      in `~/Sonata-screenshots/3b-5/`: pin and unpin from tile and list;
      section appears and disappears; several pins newest first; relaunch
      keeps pins; rename a pinned playlist (tile and row update, order kept);
      delete one (tile and row go, the rest intact); tile opens the right
      playlist; long and unbreakable names; 360x640dp; 2.0x font on 360x640dp
      (tiles stay square, names ellipsize, controls stay reachable);
      animations off; nothing pinned (no section, no header); empty library.
      TalkBack: turned on in the emulator and read the accessibility tree —
      the tile is one focusable node (name, button role), the tape and back
      tile are text-less unfocusable layout nodes, `unpin` and the row's `pin`
      are separate nodes with the labels above. NOT observed: what TalkBack
      speaks after a pin from a row (the intent is that the focused control's
      own description flips to "Unpin X"), and where focus lands after `unpin`
      on a tile (the focused node is removed, so it falls back somewhere) —
      adb key/tap injection would not drive TalkBack focus and the emulator's
      TTS was not ready. If the flip isn't announced, add `stateDescription` or
      a polite live region to the control. Spec follows. A pinned
      section at the top of `PlaylistsScreen`, hidden entirely when
      nothing is pinned (no empty state): each tile is a halftone
      placeholder (3b-1) in a `TornShape` with a second, fainter offset
      tile behind it and a small rotated `accent` tape strip (~62%
      opacity). Tapping the tile opens the playlist (existing
      navigation). Under the tile: the playlist name and an `unpin` text
      button (the same underline-button device as list rows: `accent` and
      solid underline when pinned, 48dp target) — the mockup left the
      tile's unpin control undefined; this reuses an existing device
      rather than adding a gesture (long-press is undiscoverable and poor
      for TalkBack) or making the tape strip a button (too small and
      ambiguous). Full-list rows get a trailing `pin`/`unpin` text
      control (unpinned: `onBackgroundMuted` and dashed underline;
      pinned: `accent` and solid underline), so state is never color
      alone. Default copy, subject to the usual UX-copy check: section
      header "pinned"; controls "pin"/"unpin"; content descriptions "Pin
      %1$s" / "Unpin %1$s"; TalkBack announces the resulting state.
      Rename/delete stay in the row's overflow menu. Stated TDD
      exception: composable layout and drawing are declarative (logic
      was tested in 3b-2). Verification: pin/unpin from both the tile and
      the list, relaunch persists, rename and delete a pinned playlist,
      TalkBack pass over the tiles and rows.

## Known issues and follow-ups (recorded 2026-09-20, after 3b-4)

Nothing here is a known bug blocking use. "Do soon" items are things to
check or set up; "Known limits" are accepted behaviours, listed so they are
not rediscovered.

Do soon:

- Build `master` once in Android Studio and run the unit tests. 3b-3 and 3b-4
  were each verified on their own branch; the merge of the two (`0bcd5ed`)
  needed a keep-both fix in `strings.xml` and has not been built together.
- Back up the phone's playlists before installing a build with the Room
  1 -> 2 migration (3b-2). It preserves rows in the instrumented test but has
  never run against the real database, and it cannot be downgraded (an older
  build crashes or needs the app data wiped).
- The repo has no git remote, so nothing is pushed or backed up off the Mac.
  Add a private remote.
- Housekeeping (2026-09-21): `app/release/` (untracked, holds an `app-release.apk` and baseline profiles) is not in `.gitignore`; `.claude/worktrees/pinned-playlists-ui` is an orphan folder (only empty `.gradle`/`.idea`, not a registered worktree) and can be removed once delete permission is granted; `HomeScreen.kt` is dead scaffold code. Status as of 2026-09-21: master not yet built together, phone DB not yet backed up, no git remote; the phone install is a release build.
- The search-field fix (`7627b27`) was only verified on the emulator. Try fast
  typing on the real keyboard (Gboard); there is no UI-level test guarding it.

Known limits:

- Album art: pale covers read washed out at row size (near-white dots on the
  beige paper); the dark bold cover ((Do the) Act Like You Never Met Me) goes
  blocky at the 4.5dp cell (4.0dp reads better: one constant, `ROW_ART_CELL`).
  Cropped edge dots and transparent covers giving black dots were reported as
  pre-existing by the 3b-1 native session.
- Now Playing on a 360x640dp screen at a large font: the art sits at its 96dp
  floor and shuffle/repeat can sit below the fold (~73dp at 2.0x font); the
  screen scrolls to reach them.
- Scrub line: no keyboard/D-pad seeking (the line isn't focusable); with
  repeat-one, seeking to the very end can hold the old position for up to the
  2 s hold timeout; "1:23 of 3:45" is read as clock-like text, not spoken units.
- 3b-3: the `PlaylistDetail` NotFound state is unreachable in the shipped app
  (no other delete path). If one is added, the screen can flash "No tracks" for
  a frame before it pops, and `popBackStack` has no fallback if it returns false.
  The loader has no progress-bar role. TalkBack speaking "Loading" was seen in
  the accessibility tree, not heard.
- The theme comment that says accent is "never a shape fill" is stale (the
  scrub playhead and progress fill are accent fills, per the spec). Reword it.
- `NowPlayingViewModelTest` failed once (a Turbine "unconsumed events" error)
  and then passed four clean full reruns. Probably a timing flake; ignore
  unless it recurs.
- Test-only dependency changes: Espresso 3.5.1 -> 3.7.0 (3.5.1 crashes on API 37)
  and an androidTest-only kotlinx-serialization 1.8.1 pin.
- `NowPlayingScreen` calls `rememberAnimationsEnabled()` in two places (a nit).

## Phase 3c — Concept C screen expansion (scoped 2026-09-21, re-scoped against the code 2026-09-21)

The design chat finished a much larger Figma pass than the original five screens: new boards for every overlay, state and detail screen, plus revisions to the original five. Specs: `concept-c-screen-plan.md` (every board's layout and component list) and `concept-c-design-spec.md` (Compose-level tokens and components), both in the Sonata App Project. This section is the implementation plan; where it disagrees with those docs about what the code already does, this section is right (it was written from the code).

Working method: slices are run from `docs/handoffs/<slice>-<name>.md` following `docs/WORKFLOW.md` (PM chat owns handoffs, ROADMAP ticks and merges; the Code loop works in worktrees and writes `docs/status/<slice>.md`). A slice's box is ticked only when it is merged to master after Fadli's own look.

### Code audit findings (2026-09-21) that changed the plan

The first version of this section assumed several things that the code does not support. Corrected:

- There is no nav row. `MainActivity` uses a stock Material `TopAppBar` whose actions are four icons: sort (a `DropdownMenu`), search, favorites, playlists. "3 tabs to 2 tabs" is really a new header component plus a route restructure. Ghost type, dashed row dividers, ledger rows and the dark torn mini-player were never built either (the mini-player is a light `surfaceContainer` bar with Material icons and 3 EQ bars).
- Albums and Artists: the `Album`/`Artist` models and `albums()`/`artists()` flows exist, but nothing consumes them. No tabs, no grid, no detail screens. `Album` only carries the legacy `albumArtUri` (do not use it, see `Track.kt`), so album tiles need a representative track's `contentUri`. There is no year field and no round tile shape (only torn variants).
- Track overflow is a `DropdownMenu` with two items (add to playlist, play next). Add to queue has no controller method. Go to album/artist needs the detail screens, and `QueueItem` has no album/artist ids. Track info needs data the app does not read (bitrate, sample rate, size, path, format).
- Sort: 5 keys plus a favorites-only chip exist and persist. There is no direction (a to z / z to a), and DATE_ADDED is hard-coded newest first.
- Playlist detail exists, but its rows are not tappable (nothing plays from it), it has no art, no play all or shuffle, no remove, no edit mode. Long-press drag reorder and `removeTrackFromPlaylist` exist.
- Queue exists (drag handle, art, remove, current-row tint). It lacks the NOW PLAYING / UP NEXT split, a clear action and a clear dialog (`PlaybackController` has no `clearQueue`).
- Now Playing is not "already Concept C": Material transport icons, no ink play circle, no accent rules, heart above the title, queue link in the top bar, no queue/save/more row. The format/codec line was never implemented, so design call 10 removes nothing. The paused state is trivial (wobble already stops, glyph already swaps); the restyle is the real work.
- Search matches tracks only, in an `OutlinedTextField`. The design has All/Songs/Artists/Albums/Playlists chips and grouped results.
- Dialogs (create, rename, delete) already use the Concept C shell; only copy differs. Loader exists (3 bars, no caption). `EmptyState` exists but uses a Material `Button` and default icon size; the permission screen and the Favorites empty state are hand-rolled copies.
- Launcher icon is still the default template (purple `#6750A4`, stock foreground); no splash configuration. Every icon is a Material Filled icon. `HomeScreen.kt` is dead scaffold code.
- Measurements today: 16dp side padding on lists (24dp on Now Playing and dialogs), 48dp art tile with 12dp vertical row padding (a row is about 72dp), 40dp queue tile, cells 4.5 / 3.5 / 10.5 / 8dp.

### Decisions (Fadli, 2026-09-21)

- The Favorites screen, its route and the top-bar heart icon are removed in 3c-0 (design call 1). The favorites-only filter in Library stays. Loss accepted: "recently hearted first" ordering.
- Settings is out of Phase 3c. Its toggles map to behaviors that are already always on (pause on unplug is `setHandleAudioBecomingNoisy(true)`, resume on launch is the cold-start restore) and rescan is automatic through the MediaStore `ContentObserver` (a manual "rescan library" action was added later by i14, issue #14). Revisit in Phase 4 if daily use asks for it.
- Slice order below approved.
- Repo naming stays: Phase 3c, slices 3c-1 to 3c-7, plus new 3c-0, 3c-0m, 3c-D. The existing "Phase 4 - Extras" stays after this. The Project's `phase4-handoff-package.md` is superseded by this section.
- Components are built in the first slice that uses them, not in a component-only slice, so each can be judged on the device.

### Standing calls made while scoping (reversible)

- Keep the signed-off art tiles (48dp rows, 40dp queue) and cell sizes; use `cellSizeForTile()` for any new tile size so the dot count stays around 10 to 11 across, and compare against the design's cell numbers on the device. Try 22dp side padding on reworked screens in 3c-0 and judge it on the device.
- Track info is read on demand for the one track (MediaStore size/path/mime, `MediaExtractor` for sample rate), never in the library scan. Album year is an optional field; if missing the meta line drops it.
- Search includes playlists (the chips show them).
- The `STATE / playlist - not found` board is not built: the code pops back immediately and the state is unreachable (see Known issues). Ask the design chat to mark it "not needed".
- Traveling-wave EQ (3 to 5 bars, M-02/M-03) and the motion IDs beyond what exists stay deferred (flagged not urgent).
- The library row keeps its inline heart button and the `DropdownMenu` until 3c-3 replaces them with the sheet, so favoriting from a list is never lost between slices.

### Design file check and open questions for the design chat (relay via Fadli)

Figma file check (2026-09-21, PM chat, Figma MCP working this time): the boards exist. File `RDaMOTkO1uQpSPbUtbbCsJ` has seven pages: Screens (5 boards), Components (4 components), 02 Library & detail (8 boards), 03 Now Playing & queue (1), 04 Overlays (11: six dialogs, five sheets), 05 States (8), 07 System & brand (4: icons, brand, settings, nav map). That is 32 new boards, which is the plan doc's inventory minus its three deliberately skipped boards; there is no 06 Motion page. Names match `concept-c-screen-plan.md` (with em dashes, e.g. `LIB / tracks — filtered`) except the five originals on the Screens page, which carry the revisions but kept their old names (Library, Now Playing, Playlists, Search, Style — Foundations), so the plan's `LIB / tracks — default` is the board called `Library`. Handoffs may now cite boards by name and node id. Caveats: the boards have no captions or annotation columns (the page level holds only the frames); only four Figma components exist (Halftone Tile with four shapes, Mini Player Bar, Nav Link, Search Field), while Empty Block, Toggle Row, Dialog Frame, Underline Button, Ledger Row and the rest are plan-doc patterns drawn as plain frames and text (Bottom Sheet Frame is a named plain frame), so there are no Figma components to inspect for them; the Overlays page has an empty stray frame (`21:86`) that should be deleted; and the sheet boards show a flat grey scrim rather than a dimmed copy of the origin screen.

- Sort/filter entry point: confirmed missing. The `Library` board (`2:73`) goes from the sub-tabs straight to rows, with no sort line, icon or chip. The filtered board (`23:204`) adds `FAVORITES ONLY`, `clear` and a `sort: title a→z` line, and the plan doc says that line is tappable and opens the sheet, but no board shows the entry point when no filter is active, and the Albums and Artists boards have none either. Needed before 3c-4: is the sort line always visible under the sub-tabs?
- Row tile size: the Figma boards do not agree with each other. Library and Library filtered draw 30px tiles on a 52px pitch (the untouched original); Lists rows and Playlist detail 46 on 68; Search 40 on 60; Queue and playlist edit 40 on 56; Artist detail 40 on 50; Artists 48 on 78. Code is 48dp tiles, rows about 72dp. Standing call unchanged: keep the code values (46/68 is the nearest family; the 30/52 is the stale original). Side padding is 22 on every board versus 16dp in code, so the 22dp trial in 3c-0 is consistent with the file.
- Now Playing `more`: still unspecified. The `Now Playing` board draws `queue`, `♡ save` and `more` as dashed text links with no annotation, and the nav map has no label for it. The track overflow sheet is the only candidate, but it already holds favorite and add to queue, so it would overlap `save` and `queue`. Needs the design chat or Fadli.
- Album/artist favoriting: 3c-5a's Album detail and Artist detail boards both show a favorite heart in the action row, but favoriting in the data model is track-level only (`FavoriteDao` is keyed by `trackId`; there's no album/artist favorite concept, and adding one is a Room migration). Not built in 3c-5a — the heart is omitted from both action rows for now. Fadli's call (2026-09-26): park it, discuss once the rest of Phase 3c is finished rather than now. Does "favorite an album" mean something derived (all its tracks favorited) or does it need its own schema?

### Slices, in order

Order and parallelism are by file overlap: slices that touch `MainActivity`, `LibraryScreen` or `TrackRow` run alone; parallel worktrees only where files are disjoint.

- [x] 3c-0 Screen chrome and search field. (Merged 2026-09-21 after Fadli's device look; open follow-ups: TalkBack label check on the active Search Field, cold-start first-tap playback race repro, drag handle sits ~26dp not 22dp.) Runs alone in the UI files. Replace the Material `TopAppBar` with Concept C headers: nav header (Archivo title, ghost word, `Library` / `Lists` row, corner Search Field) on Library, Lists and Search; back header (`< origin`, ghost word, title) on Queue and Playlist detail; an interim back link on Now Playing. Library to Lists becomes a lateral swap. Search Field idle taps navigate to Search; Search shows the same field active (query plus clear glyph) and keeps its own 2-item nav row (design call 12). Remove the Favorites route, screen and icon (decision above). The sort dropdown and favorites chip stay for now, moved out of the top bar into a small row under the nav header on Library (chip left, sort icon button right). Now Playing keeps an interim `queue` text link at the top right (the top-bar queue icon goes away) until 3c-6. Lists gets the `+ new playlist` link under the nav rule (Playlists board; today a playlist can only be created from the empty state or the add-to-playlist sheet), followed by a full-width 2dp accent rule. Search takes keyboard focus on arrival (PM default, one line to remove). Delete the dead `HomeScreen.kt`. Trial: 22dp side padding on the reworked screens through one shared constant. Search field text state stays synchronous snapshot state (CONVENTIONS). Touches `MainActivity`, Library, Playlists, Search, Queue, PlaylistDetail, the Now Playing header, new `ui/common` components. Gate: Fadli's look and his TalkBack run (nav row, field).
- [x] 3c-0m Mini-player restyle (merged 2026-09-21 after Fadli's device check; open follow-ups: bottom nav-bar inset on 3-button navigation, large-font clipping of the artist line, TalkBack of the bar and play/pause, thumbnail brightness on ink) (parallel with 3c-0; files are `MiniPlayer.kt` plus one new shape file). Dark bar with the torn top edge, accent play circle, per `concept-c-design-spec.md` section 5. EQ bars stay 3 bars until the deferred wave work.
- [x] 3c-D Data prep (merged 2026-09-25 after Fadli's device check; shuffle-on addToQueue lands at a random play-order slot, not the end - reported for 3c-3's copy), tests only, no UI (parallel with 3c-0). `PlaybackController.addToQueue` and `clearQueue` (keep the current track playing), a track-details reader, the sort-direction preference (DataStore), and the album/artist fields (representative track uri, duration, optional year). TDD with dispatcher injection where `flowOn` is used.
- [x] 3c-1 + 3c-2 Dialog copy and states (merged 2026-09-25 after Fadli's device check; open follow-ups for the design chat: no rescan button on Library empty, search-idle copy doesn't mention playlists yet, delete dialog has no track count yet), delivered together. Dialogs: align create/rename/delete strings and button labels to the design (the clear-queue dialog moves to 3c-5c, its only entry point). States: rebuild `EmptyState` as the Empty Block (underline button, 40dp icon) and move the permission, favorites-only, search idle, search no-results, lists-empty and playlist-empty screens onto it; add the loader caption. `STATE / playlist - not found` is not built (see calls above).
- [x] 3c-6 Now Playing restyle and paused state (merged 2026-09-25 after Fadli's device check; open follow-ups for the design chat: title marquee replaced by a 2-line uppercase wrap - PM default, not pre-approved, easy to revert if Fadli wants the marquee back; no "from library" second eyebrow line; no ghost word defined behind the header; paused EQ silhouette doesn't match the board's frozen shape; "more" deferred to 3c-3) (parallel with 3c-1/2; `NowPlayingScreen.kt` only). Ink play circle with accent glyph, the 3px and 2px accent rules, the queue / save / more row, and the paused deltas from `NP / paused`. Gate: Fadli's look and TalkBack for the restyled controls.
- [x] 3c-6a Now Playing art size (merged 2026-09-25 after Fadli's device look; a round 2 "1.5x more" request was applied then reverted — it was meant for the mini player, see 3c-0m-a). `NOW_PLAYING_ART_MAX` 240dp to 480dp, `NowPlayingScreen.kt` only.
- [x] 3c-0m-a Mini player scale (merged 2026-09-25 after Fadli's device look; landed at 1.4x, not the handoff's 2x — Fadli tried 2x then 1.5x on his phone and settled on 1.4x; open follow-up: no nav-bar inset handling yet, the bar now covers more of the screen bottom at the bigger size, same open item as 3c-0m). `MiniPlayer.kt` only; the `PlayPauseButton` edge padding became an offset (`playPauseOffset()`, tested) since fixed padding goes negative above about 1.4x.
- [x] 3c-4 Library tabs (merged 2026-09-25 after Fadli's device look, two revision rounds for the sort icon's row placement and its alignment with the Tracks row's trailing cluster; open follow-ups: the trailing heart/overflow buttons sit ~34dp from the screen edge against the 22dp margin elsewhere, to revisit when 3c-3's overflow sheet replaces them; each Albums/Artists tab re-queries MediaStore instead of reusing LibraryViewModel's tracks flow; SearchScreen still uses the old TrackRow, not LedgerRow). Sub-tabs (Tracks / Albums / Artists), the Albums broken grid, Artists rows with round tiles, the filtered line and sort indicator, ledger rows with dashed dividers and the press stamp (M-09). `onAlbumClick`/`onArtistClick` are no-op defaults, wired by 3c-5a.
- [x] 3c-5 Detail screens, three worktrees at once (only `MainActivity` is shared, in separate blocks; merge order handled at merge time):
  - [x] 3c-5a Album detail, Artist detail, and grouped search results (merged 2026-09-26 after Fadli's look; found and fixed a real playback bug along the way — "shuffle" built as playQueue-then-shuffle-on only plays part of the list under Media3, fixed with a new `PlaybackController.playQueueShuffled`). Chips, sections, playlist results, artist/album results open the detail screens.
  - [x] 3c-5b Playlist detail and edit mode (merged 2026-09-26 after Fadli's look; all good, no revisions). Tap to play, play all, shuffle, art, header collage, remove, handles.
  - [x] 3c-5c Queue: NOW PLAYING / UP NEXT sections, EQ bars on the current row, clear action and the clear-queue dialog (merged 2026-09-26 after Fadli's device look; revised once first — Up Next capped to the first 20 with a "+N more" line, plus a new in-memory play HISTORY section capped at 50/shown up to 20; tap-to-replay on history rows added later in #18).
- [x] 3c-0-a Back link scale (merged 2026-09-26 after Fadli's device look; landed at 17sp / 3dp underline, not the handoff's 23sp/4dp — Fadli tried 23sp on his phone directly with the loop and it was too big, settled on a middle size). Reaches every back-header screen through the one shared `BackLink` composable.
- [x] 3c-6b Now Playing text scale (merged 2026-09-26 after Fadli's device look; queue/save links and artist landed at the handoff's 1.5x, timestamp at 13sp, but the title went back to its original 28sp after Fadli tried 42sp directly with the loop and asked for it back down — so the artist line now reads bigger relative to the title than before).
- [x] 3c-8 Smart shuffle queue (merged 2026-09-26 after Fadli's device look). Now Playing's shuffle toggle, turned on with Up Next empty, fills it with up to 20 random tracks from the whole library and tops it back up as they play; shuffle off keeps what's queued and stops generating; a library under 20 tracks doesn't repeat. Detail-screen shuffle/play-all and tap-to-play everywhere stay untouched. Deliberate deviation: Media3's own `shuffleModeEnabled` is left off internally (it would scatter new tracks to random slots, some before the current item) — the smart-shuffle flag is folded into the published UI state instead, so the icon still reads right. Known limits, not fixed (flagged by the loop's own review, worth a look later, not blocking): the excluded-tracks library snapshot is taken once at toggle-on so files added/removed mid-session aren't reflected; "never repeat" is against the WHOLE session's play history with nothing ever trimmed, so on a library under ~30 tracks Up Next can drain to empty once everything's been queued once; smart shuffle is in-memory only and turns off if the app is killed.
- [x] 3c-3 Bottom sheets (merged 2026-09-26 after Fadli's device look and TalkBack pass). Five sheets on one shared frame replace every `DropdownMenu` and the Library sort dropdown: track overflow (seven actions), playlist overflow (play/shuffle/rename/pin/delete), add-to-playlist restyle (bracket toggles, real track counts), sort & filter (the sort-direction UI that was missing since 3c-D — writing it, not reading it, turned out to be the actual gap), track info (new, reads `TrackDetailsReader`, format/codec line moved here from Now Playing). Side effect worth flagging: the Library/Search row's inline favorite heart is gone now that favoriting lives in the overflow sheet, so favorites-only-filter is the only place favorite state shows in a list anymore. Known, not fixed: rotating the screen with a sheet open closes it (pre-existing pattern, not new); a couple of tile-size deviations from the handoff's exact dp numbers (32/36dp vs 36/40dp); add-to-playlist's tiles use the halftone placeholder rather than real art.
- [x] 3c-7 System and brand (merged 2026-09-26 after Fadli's device look at the icon set, launcher icon and splash). 28 custom feather-style icons (`ui/icons/SonataIcons.kt`, 24x24, 2px stroke) replace every Material icon in the app; two weak mappings flagged in the audit (both permission states share LockOpen; Search covers the old "no results" glyph too). Now Playing's transport icons were NOT already custom before this slice, despite the design doc implying otherwise — these are the app's first feather-style icons; play/pause and the EQ bars stayed hand-drawn as before. Launcher icon was actually broken/stock (purple template, not wired to the vector drawables as assumed) — fixed with a real torn-corner Archivo Black "S", 3px accent stripe, registration mark, monochrome layer for Android 13+ themed icons; legacy per-density webp mipmaps removed (minSdk 26 always uses the adaptive path). Splash added from scratch (none existed) via the Android 12+ platform API and a pre-12 windowBackground fallback, no new dependency. This is the last slice in the approved Phase 3c order.
- [x] 3c-9 Now Playing + mini player polish (merged 2026-09-26 after Fadli's device look). Now Playing's layout no longer shifts between 1- and 2-line titles (a fixed, density-aware 2-line reserved height, top-aligned); the NOW PLAYING eyebrow is bigger (10sp to 13sp); the mini player's title marquee-scrolls instead of ellipsizing; swipe left/right skips previous/next on both the mini player and the Now Playing screen (64dp threshold, no velocity term). Item 4 ("waves") was misread once as the design system's EQ traveling-wave motion, built, then corrected after Fadli clarified he meant the mini player bar's own jagged torn top-edge background: it now scrolls left to right (24dp/s) while playing and freezes in place when paused, resuming from the same spot rather than resetting; the wrongly-built EQ wave and its track-change wipe were fully removed, `EqualizerBars.kt` untouched. Known, not fixed: the swipe needs to clear about 72dp from touch-down with no velocity/flick path; the marquee loops-and-restarts rather than ping-ponging; swiping isn't reachable by TalkBack (transport buttons still are).
- [x] 3c-10 Violin launcher icon + splash (merged 2026-09-26 after Fadli's device look). Replaces 3c-7's torn Archivo Black "S" with an ink violin silhouette (scroll, neck, figure-eight body, two f-hole slits), keeping the torn corner, accent stripe and registration mark adapted to the new shape, plus a monochrome layer for Android 13+ themed icons; 3c-7's 28-icon in-app set untouched. Splash shows the same violin with "SONATA" beneath it via one lockup drawable, on both the Android 12+ platform splash and the pre-12 custom windowBackground fallback. Deviation: the Android 12+ branding-image slot from the handoff was not used — it's been removed on current Android versions, so the wordmark is baked into the splash icon itself instead, which works on every version. Judgment calls flagged for the device look: the f-hole detail and torn-corner sliver may be too fine to read at home-screen sizes; the violin's proportions are chubbier than a real one.
- [x] 3c-11 Bug fixes batch (merged 2026-10-08 after Fadli's device look). Now Playing gets a real "more" menu wired to the existing track overflow sheet (looks the playing track up in the whole library since the queue item lacks album/artist ids). Cold-start race not reproduced directly (headless), but reading the code found and fixed two real windows: a tap to play a list before the MediaController connected was silently dropped (now queued, replayed once connected); a track tapped during the last-played-state restore could be silently overwritten moments later by that restore (now re-checked after the suspend, not before). Search's track rows now share the same `LedgerTrackRow` component as Library (extracted to `ui/common`), closing the margin mismatch; old `TrackRow` deleted. Item 4 investigated rather than assumed: Albums/Artists were never separate MediaStore queries (already derived from `tracks()`) — the real duplication was every library-touching screen running its own query and `ContentObserver`; `MediaLibraryRepository.tracks()` is now one shared, cached flow (`shareIn`, 5s grace period) for all of them. Mini player now clears the 3-button nav bar via the tappable-element inset (gesture nav unchanged). Two sheet tiles corrected to spec (AddToPlaylistSheet 32dp to 36dp, PlaylistOverflowSheet 36dp to 40dp). Known, not fixed: `playNext`/`addToQueue` and the transport controls can still drop a tap before the controller connects (only the two "play a whole list" actions were fixed); "more" does nothing if the playing track has since left the library; unconfirmed whether the 3-button nav fix behaves the same on API 26-28 as on 29+.
- [x] auto-1 Autonomy bootstrap — see docs/handoffs/auto-1-autonomy-bootstrap.md. MUST run before anything else merges: CI (`ci` check), master locked to green PRs only, signed releases to GitHub Releases on every merge (Fadli's own release key, the one installed on his phone, via the `SIGNING_KEYSTORE_B64` and password/alias secrets, versionCode 100+run), Roborazzi screenshot tests as the sessions' eyes, JVM Room migration tests, issue labels and template, master ruleset. From here on the project runs per the autonomous docs/WORKFLOW.md (Fadli reports via GitHub Issues; sessions plan, build, merge and release). Merged 2026-10-18 (PR 1): `ci` workflow (green on the runner, screenshot baselines verified there), signed-release workflow, 12 screenshot baselines, JVM migration test plus schema guard, labels, issue template. Ruleset, pinned weekly issue and first release outcome: docs/status/auto-1.md.
- [x] 3c-12 Library polish — see docs/handoffs/3c-12-library-polish.md. From Fadli's daily use (2026-10-18): sort icon shrunk to match the 12sp sub-tabs; Albums grid tiles fill their columns (no 66dp middle gap) and the right-column drop is removed; a "most played" row at the top of the Tracks tab (new Room table, AutoMigration 2 to 3; only tracks he taps himself count, not auto-advance); tapping a song anywhere opens Now Playing. Parallel with 3c-14. Landed 2026-10-18 (see docs/status/3c-12.md): sort glyph 18dp, albums tiles 165dp level at 390dp, most-played strip (Room v3, AutoMigration 2 to 3), song taps open Now Playing. Needs Fadli's device look, incl. favorites/playlists surviving the update.
- [x] 3c-13 Player motion — see docs/handoffs/3c-13-player-motion.md. Depends on 3c-12. Mini player slides its info block between tracks (direction by queue position); the mini player's scrolling top edge becomes rounded waves instead of sharp teeth (sheets keep the torn zigzag); bug: the mini player appears over Now Playing before the back transition finishes; Now Playing art follows the swipe and slides out/in on track change; the artwork rotation freezes at its angle on pause instead of resetting (deliberate departure from M-01). Landed 2026-10-23 (see docs/status/3c-13.md). Needs Fadli's device look at all five items.
- [x] 3c-14 Artists and search — see docs/handoffs/3c-14-artists-and-search.md. Collaboration artist tags ("A & B", feat., ft., x) are split so a track shows under each artist instead of creating a combined-name artist (accepted trade-off: band names with "&" get split too); synthetic stable artist ids replace MediaStore's ARTIST_ID. Search shows Artists, then Albums, then Songs, ranked exact > prefix > word-prefix > contains. Parallel with 3c-12 or 3c-13.
- [x] i15-a Settings screen — see docs/handoffs/i15-a-settings-screen.md. Issue #15. A "settings" link in the Library/Lists header opens a Settings screen built from existing components: About (app name, version name and code read at runtime, so a release shows its tag) and Library (track count; rescan row only if #14 already merged; Audio/equalizer only if #16 already merged). Section list ready for Backup and Crash log later. No theme toggle.
- [x] i15-b Open-source licenses — see docs/handoffs/i15-b-open-source-licenses.md. Issue #15. Depends on i15-a. Settings → Licenses: hand-maintained offline list of direct dependencies and the two fonts with full license texts, no new dependency; a unit test fails when an `implementation(...)` has no licenses entry.
- [x] i14 Rescan library (issue #14) — see docs/handoffs/i14-rescan.md. Depends on nothing. A "rescan library" action that asks the system media scanner to scan the Music folder; the list refreshes through the existing shared tracks() flow (no new MediaStore query). Entry points: underline button on the Library empty states and one row in the Sort & Filter sheet; short snackbar feedback while scanning.
- [ ] i52 Listening history (issue #52) — see docs/handoffs/i52-listening-history.md. Depends on nothing. New Room table `listens` (v3 to v4, AutoMigration, schema exported, migration test keeps favorites/playlists/play counts) holding one raw row per play: track, start time, ms actually listened, duration, source (USER / QUEUE / SMART_SHUFFLE); listened vs skipped derived from min(30 s, half the duration), never stored; listened-only and raw DAO reads; a service-side `ListenTracker`; one read-only "listening history" count row in Settings > Library. `play_counts` and the most-played strip unchanged.
- [ ] i50-a Library filter, data layer (issue #50) — see docs/handoffs/i50-a-library-filter-data.md. Depends on nothing. Hide tracks shorter than a minimum length (default 30 s, 0 = off) and tracks in excluded folders (and their subfolders), applied once on the shared `tracks()` flow in `MediaLibraryRepository` (raw list stays available as `allTracks()`); settings in DataStore; folder from RELATIVE_PATH (API 29+) or DATA (API 26-28). Favorites/playlists rows are never touched, hidden tracks only stop showing.
- [ ] i50-b Library filter, Settings UI (issue #50) — see docs/handoffs/i50-b-library-filter-settings.md. Depends on i50-a. Settings → Library gets "minimum length" (off/15 s/30 s/1 min/2 min sheet) and "excluded folders" (new screen listing folders that hold songs, with a checkbox each).

### Autonomous changes

One line per GitHub issue, added inside its PR by the worker session: `- [x] #<n> <summary> (merged <date>)`.

- [x] #8 Rename-dialog title changed from "Rename list" to "Rename playlist" (merged 2026-10-18)
- [x] #17 Smart shuffle is saved with the last-played state and restored on cold start, Up Next refilled, still paused (merged 2026-10-18)
- [x] #42 Removed the `eq` link from Now Playing (queue, save, more remain); Equalizer sistem in Settings is unchanged (merged 2026-10-23; supersedes the Now Playing `eq` link of i16, the Settings row stays)
- [x] #43 Queue: HISTORY now sits above NOW PLAYING (oldest to newest, newest right above the playing track) in a scrollable box five rows tall that opens at the bottom (merged 2026-10-23)
- [x] #13 Favorite tracks get a small display-only filled heart (accentStrong) left of the duration in Library, Search, album detail and artist detail rows (merged 2026-10-18)
- [x] #19 Taps on play next / add to queue before the player connects are kept in order and replayed on connect (`PendingActions`, replaces the single-slot `PendingAction`); shuffle and repeat are disabled until connected like the other transport controls (merged 2026-10-18)
- [x] #18 Tapping a HISTORY row on the Queue screen replays that track: inserted after the current one and played, Up Next kept, stays on Queue, counted in most-played (`PlaybackController.replayTrack`, `QueueViewModel.onHistoryItemClick`) (merged 2026-10-18)
- [x] #20 Now Playing more shows a snackbar when the playing song is gone from the library; playlist delete dialog states the song count (plurals); idle search copy mentions playlists (merged 2026-10-18)
- [x] #25 README.md rewritten: screenshots, features, install via Obtainium, build commands, tech stack, development workflow, privacy (merged 2026-10-18)
- [x] #14 "rescan library" button on the Library empty states and in the Sort & Filter sheet asks the system scanner to scan the Music folder, with snackbar feedback (merged 2026-10-23)
- [x] #41 Opening Now Playing no longer makes the art jump: its layout ignores the mini player's height, it slides up over an opaque background while the screen below holds still (`screenBottomPadding`, NavHost transitions) (merged 2026-10-23)

Not included, deliberately: the three Figma-only documentation boards (component sheet, motion frame-strips, notification spec) and the Settings board.

## Phase 4 — Extras (pick based on actual daily use, don't do all of these blindly)

- [ ] Sleep timer.
- [ ] Playback speed control.
- [ ] Gapless playback & crossfade.
- [ ] Folder-browsing view.
  - [ ] i54-a Browse by genre (issue #54) — see docs/handoffs/i54-a-browse-by-genre.md. Depends on nothing; runs after i50-a/i50-b (shared files). Genre read from MediaStore (GENRE column on API 30+, Genres table on 26-29) inside the one shared scan, ID3v1 codes like "(17)" normalized once into `Track.genre`, `genres()`/`tracksForGenre()` derived from `tracks()`. Library gets a GENRES sub-tab (the sub-tab row scrolls when it does not fit) and a genre detail screen. "No genre" entry last.
  - [ ] i54-b Browse by folder (issue #54) — see docs/handoffs/i54-b-browse-by-folder.md. Depends on i54-a and i50-a (`Track.folder`). FOLDERS sub-tab: flat list of folders that hold songs (name, parent path, count), folder detail screen with play all/shuffle. Folders hidden by the #50 filter do not show.
- [ ] Tag/metadata editing.
- [ ] Lyrics (embedded tag, then `.lrc` sidecar).
- [ ] Home screen widget.
- [ ] Equalizer / audio effects.
  - [x] i16 System equalizer link (issue #16) — see docs/handoffs/i16.md. Depends on nothing. An `eq` link in Now Playing opens Android's own audio effects panel for Sonata's audio session; hidden when the phone has no panel. No in-app equalizer.
- [ ] Volume normalization (ReplayGain, issue #49).
  - [ ] i49-a ReplayGain in playback - see docs/handoffs/i49-a-replaygain-playback.md. Depends on nothing. Reads track/album ReplayGain tags from Media3's own metadata, applies the gain in an audio processor (no boost past the peak), saved mode off/track/album, default track.
  - [ ] i49-b ReplayGain setting row - see docs/handoffs/i49-b-replaygain-settings.md. Depends on i49-a. Settings > Audio row "Volume normalization" with off / track / album.
- [ ] Listening stats, the "edition" page (issue #59).
  - [ ] i59-a Listening stats, data layer - see docs/handoffs/i59-a-stats-data.md. Depends on i52. Pure `computeStats` over the `listens` table + `tracks()`: calendar ranges week (from Monday)/month/year/all time in the phone's zone, top 5 tracks/artists/albums, total time (estimated from track length), busiest day; `StatsRepository.stats(range)`; one new DAO range query, no schema change.
  - [ ] i59-b Listening stats screen - see docs/handoffs/i59-b-stats-edition-screen.md. Depends on i59-a. Newspaper-style page (ghost word EDITION, accent rule, dashed dividers, ledger rows) opened from the Settings > Library listening history row; week/month/year/all time underline links, default month; empty state per range; display-only rows.
- [ ] Playlist import/export (`.m3u`).
  - [ ] i55-a M3U format, data layer (issue #55) — see docs/handoffs/i55-a-m3u-data.md. Depends on i50-a. `Track.fileName` (DISPLAY_NAME) plus an absolute export path, pure `data/m3u/` parser (BOM, CRLF, file://, backslashes, relative paths, UTF-8 with Latin-1 fallback), writer (extended M3U) and matcher (longest path suffix, then EXTINF artist+title, against `allTracks()`), `PlaylistRepository.importPlaylist`/`replacePlaylistTracks` in one transaction each. No UI, no Room schema change.
  - [ ] i55-b M3U import/export UI (issue #55) — see docs/handoffs/i55-b-m3u-ui.md. Depends on i55-a. "export .m3u" row in the playlist overflow sheet (system save picker), "import .m3u" link on Lists (system open picker), preview dialog with found / not found counts before anything is saved, and a replace / keep both / cancel dialog when the name already exists.
- [ ] Android Auto support.
- [ ] Track rating 1-5 stars (issue #66).
  - [ ] i66-a Rating data + giving a rating - see docs/handoffs/i66-a-track-rating.md. Depends on i52 (Room v4). Room v4 -> v5 `ratings` table (AutoMigration), star icons in SonataIcons, rating row in the track overflow sheet (Now Playing `more`) and track info sheet; tapping the same star clears it.
  - [ ] i66-b Sort and filter by rating - see docs/handoffs/i66-b-rating-sort-filter.md. Depends on i66-a. Sort "rating" (unrated last) and "minimum rating" filter in Sort & Filter, persisted.
- [ ] Auto-play when headphones connect (issue #51). LIMITED IMPLEMENTATION, Fadli's choice 2026-10-23: works only while Sonata's process is alive (app open or recently paused), no new permission; nothing happens once Android has killed the app or it was swiped away, and Android 12+ may still refuse a start from the background.
  - [ ] i51-a Headset auto-play, service side - see docs/handoffs/i51-a-headset-autoplay-service.md. Depends on nothing (after i49-a/i50-a, shared PreferencesRepository). `AudioDeviceCallback` in PlaybackService, pure decision (setting on, headset newly connected, queue not empty, not playing, no other app playing), preference default off.
  - [ ] i51-b Headset auto-play, Settings row - see docs/handoffs/i51-b-headset-autoplay-setting.md. Depends on i51-a, after i49-b (same Settings files). Settings > Audio "play on headphones" on/off row with a one-line note of the limit.
- [ ] On this day (issue #57).
  - [ ] i57 On this day strip - see docs/handoffs/i57-on-this-day.md. Depends on all i52-* slices (issue #52, dated listen history). Library Tracks tab gets a "pada hari ini" strip under "most played": songs listened to within 3 days of today's date in earlier years, most listened first, max 10; fully hidden when empty; no fake data.
- [ ] Weighted smart shuffle (issue #67).
  - [ ] i67-a Weighted smart shuffle, base - see docs/handoffs/i67-a-weighted-smart-shuffle.md. Depends on i52, i54-a and the #66 slice that adds the rating store. Picks relative to the playing track: rating 1-2 never, 24 h cooldown (relaxed when short), static genre families (untagged songs matched by artist/year), about 15% from other families, no same artist/album back to back, baskets favorite/rating 4-5/often listened 0.5, listened 0.3, never listened 0.2; falls back step by step to today's random pick. No UI, no schema change.
  - [ ] i67-b Smart shuffle learns habits - see docs/handoffs/i67-b-learned-smart-shuffle.md. Depends on i67-a; runs after i49-b/i50-b (Settings files). Learned genre/artist transitions from listened history (blended by confidence), skipped smart-shuffle suggestions weighted down (track 60 days, artist/genre per session), Settings > Audio "smart shuffle" strict/balanced/free (other-family share 0.05/0.15/0.40). Closes #67.
- [ ] Auto collections (issue #53).
  - [ ] i53-a Auto collections screen, recently added, most played - see docs/handoffs/i53-a-auto-collections.md. Depends on nothing. One parameterized collection page (back header, play/shuffle, ledger rows, empty state) opened from a new "auto" section on the Lists screen; recently added = 100 newest by MediaStore date added, most played = full page from the existing tap counts (strip on Tracks stays). No Room change.
  - [ ] i53-b Never played collection - see docs/handoffs/i53-b-never-played.md. Depends on i53-a and on the #52 slice that records listening history. Library tracks with no listen in #52's history, newest first, third row in the "auto" section.
