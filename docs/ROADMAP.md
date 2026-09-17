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
- [ ] Playlist CRUD screens (create, rename, delete, reorder tracks).
- [ ] Favorites: like/unlike from library + Now Playing, a Favorites screen.
- [ ] Search across the library.
- [ ] Sort (title/artist/album/date added/duration) and basic filtering.
- [ ] Queue management UI: view/reorder queue, play next, shuffle, repeat.
- [ ] DataStore-backed preferences: theme, sort/filter, last-played state
      restored on app relaunch.

## Phase 3 — Polish pass

- [ ] Album art loading + caching (Coil), sized thumbnails, no scroll jank.
- [ ] Motion pass: mini-player ↔ Now Playing shared-element/expand transition,
      play/pause icon morph, screen transitions.
- [ ] Empty/error states for every screen (no library permission, empty
      playlist, no search results).
- [ ] Accessibility pass — run `design:accessibility-review` against the
      built screens (contrast, touch targets, screen reader labels).
- [ ] Design critique pass — `design:design-critique` on the polished flows
      before calling Phase 3 done.

## Phase 4 — Extras (pick based on actual daily use, don't do all of these blindly)

- [ ] Sleep timer.
- [ ] Playback speed control.
- [ ] Gapless playback & crossfade.
- [ ] Folder-browsing view.
- [ ] Tag/metadata editing.
- [ ] Lyrics (embedded tag, then `.lrc` sidecar).
- [ ] Home screen widget.
- [ ] Equalizer / audio effects.
- [ ] Playlist import/export (`.m3u`).
- [ ] Android Auto support.
