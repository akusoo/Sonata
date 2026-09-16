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
- [ ] `playback/PlaybackController`: binds a `MediaController` to the
      service, exposes playback state as `Flow` for ViewModels.
- [ ] Real library screen (replaces the placeholder `HomeScreen`): song list,
      tap to play.
- [ ] Now Playing screen: art, transport controls, scrub bar.
- [ ] Persistent mini-player shown across screens, tap to expand.

## Phase 2 — Organization

- [ ] Room database: `playlists`, `playlist_tracks`, `favorites` tables.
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
