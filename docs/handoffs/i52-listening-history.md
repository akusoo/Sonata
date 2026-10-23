Slice: i52
Branch: claude/i52-listening-history
Issue: #52 (Fadli, "Riwayat dengar bertanggal"). Single slice, so the PR uses `Closes #52`.
Depends on: nothing on master. Besar (Room schema change): Friday rule applies.
Gate: the automated gate in docs/WORKFLOW.md, including the Room gate (migration, JVM migration test, exported schema). Fadli checks the release on his phone.

I52 LISTENING HISTORY (riwayat dengar bertanggal)

Revised 2026-10-23 after Fadli's addition on the issue: store the RAW data of every play, not only plays that passed the threshold. "Listened" and "skipped" are derived from the numbers with a threshold that lives in code, so it can change later without a migration, and other issues can use a "skipped quickly" signal.

BACKGROUND
Fadli wants every play recorded with date and time, as the foundation for automatic collections (#53), "on this day" (#57), statistics (#59) and recommendations. This slice builds the record, the derived listened/skipped rule, the read API those slices use, and one read-only Settings row so the release is visibly checkable. Collections, stats and recommendations are NOT part of it.

The existing `play_counts` table (3c-12, Room v3) counts only deliberate taps and feeds the Library's "most played" strip. It is released.

PM DECISIONS
1. `play_counts` is KEPT unchanged, alongside the new table. Not replaced, not merged.
   - It means "tracks I chose myself" and powers a released strip; replacing it would silently change what the strip means.
   - History starts empty on this release and `play_counts` has no per-play timestamps, so nothing can be backfilled: deriving the strip from history would reset it to empty. That is the "don't break what is released" rule.
   - `PlaybackController.onUserPick` / `PlayCountRepository` / `PlayCountDao` are not touched. Whether the strip later switches to history is a separate decision, not this slice.
2. One row per PLAY INSTANCE, written for every instance that actually played (more than 0 ms of playing time), whether it ends up listened or skipped. A play instance starts when a media item becomes current (any `onMediaItemTransition`, including repeat-one looping with `MEDIA_ITEM_TRANSITION_REASON_REPEAT`, and moving to the same track from another item). A seek within the same item or a pause/resume does NOT start a new instance: no double counting.
3. Raw fields per row: track id (MediaStore `_ID`), start time (wall clock, epoch millis, when the instance first started playing), milliseconds actually listened (ACCUMULATED PLAYING TIME: pauses add nothing, seeking forward adds nothing, seeking back does not subtract), track duration in ms (null when unknown), and source.
4. Source, three values, stored as a short string so a backup file stays readable: `USER` (the instance started because Fadli tapped that track: `playQueue(..., countAsUserPick = true)` and `replayTrack`), `SMART_SHUFFLE` (an item added by smart shuffle's top-up), `QUEUE` (everything else: auto-advance through a queue, play all, shuffle a list, skip next/previous, notification/lockscreen/headset controls).
   - Mechanism: `PlaybackController` tags the media item it builds with a source extra in `MediaMetadata.extras` (`USER` on the tapped item, `SMART_SHUFFLE` on top-up items, none otherwise). The service reads it at instance start. A `USER` tag only counts when the transition reason is NOT `AUTO` or `REPEAT` (a repeat-all loop back to a tapped item later is `QUEUE`). A `SMART_SHUFFLE` tag counts for any reason. No tag means `QUEUE`.
   - Unknown source strings read back as `QUEUE` (forward compatible).
5. Derived status (pure Kotlin, one place, `data/listen/ListenRules.kt` or similar): LISTENED when `listenedMs >= min(30_000, durationMs / 2)`; unknown or zero duration uses 30_000. SKIPPED otherwise. The 30 s cap is ONE constant. Never stored as a column.
6. Keep forever. No trimming (a heavy year is roughly 20-40k rows including skips, trivial). Rows of deleted files stay and simply resolve to nothing, like favorites and play counts.
7. Backup: export/import does not exist yet. docs/PRD.md records the requirement that its versioned file must include this history (all raw columns) and the play counts. Nothing to build for backup now.

SCOPE
Data (data/db, data/listen):
- New `ListenEntity`, table `listens` (names kept: #57 and #59 handoffs refer to them):
  `id` Long autoGenerate primary key; `trackId` Long (plain column, NOT a foreign key, same reason as `FavoriteEntity.trackId`); `startedAt` Long epoch millis; `listenedMs` Long; `durationMs` Long? (nullable); `source` String.
  Indices on `trackId` and on `startedAt`.
- `ListenDao`:
  - `insert(entity): Long` (returns the row id) and `updateProgress(id, listenedMs, durationMs)`.
  - LISTENED-ONLY reads, the threshold applied in SQL with the cap passed as a parameter from the one Kotlin constant (`listenedMs >= CASE WHEN durationMs IS NULL OR durationMs <= 0 THEN :capMs ELSE MIN(:capMs, durationMs / 2) END`), and a JVM test proving the SQL and the Kotlin rule agree on the boundaries:
    - `allNewestFirst(): Flow<List<ListenEntity>>` (ORDER BY startedAt DESC, id DESC): listened plays only. Later slices (#57, #59) that say "a listen" use this and its siblings.
    - `listenedCount(): Flow<Int>`.
    - `listenedTrackIds(): Flow<List<Long>>` (DISTINCT; for #53's "never played").
  - RAW read: `allPlaysNewestFirst(): Flow<List<ListenEntity>>`, every row including skips (for later skip signals and for backup).
  - Repository wrappers hide the cap parameter.
- `SonataDatabase` version 3 -> 4, `AutoMigration(from = 3, to = 4)` added (additive table). Comment line in the style of the 2 -> 3 one. No `fallbackToDestructiveMigration`, ever.
- Exported `app/schemas/com.fadhli.sonata.data.db.SonataDatabase/4.json` committed. 1.json to 3.json are never edited.
- `ListenRepository` (data/listen/), constructed in `SonataApplication` like `PlayCountRepository` (`by lazy`, from `database.listenDao()`).

Tracking (playback/):
- Pure, JVM-testable `ListenTracker` (no Android or Media3 types in its API; injected monotonic clock `() -> Long` in ms, e.g. `SystemClock::elapsedRealtime`, and a wall clock for `startedAt`). Inputs: item became current (trackId or null, durationMs or unknown, source), duration became known, isPlaying changed, flush tick, release. Outputs: `onStart(trackId, startedAt, durationMs, source)` once per instance at its first real playing moment, and `onProgress(listenedMs, durationMs)` for the current instance.
- Wire it in `PlaybackService` with a `Player.Listener` on the service's own `ExoPlayer` (the service lives while playing with the UI closed; do NOT hang it on `PlaybackController`, the UI-side MediaController). `trackId` = `mediaItem.mediaId.toLongOrNull()` (see `MediaItemFactory`); a null id is ignored. Duration from `player.duration` once known.
- Writes: insert the row at the instance's first playing moment, keep its id, and update `listenedMs`/`durationMs` on pause, on transition (final value of the old instance), when the listened threshold is crossed, every 30 s while playing (one delayed callback on the main looper, removed on pause/transition/release), and in `onDestroy` before releasing the player. So at most ~30 s of one play is lost if the process is killed.
- Writes run on `SonataApplication`'s application scope (must not be cancelled by the service being destroyed) and in order per instance (insert before its updates: a single-threaded/serial path, e.g. a `Channel` consumer or `limitedParallelism(1)`; inject the dispatcher).
- Restoring the last-played state on cold start (paused) writes nothing until it actually plays.
- `PlaybackController`: only the source tagging from decision 4 (`toMediaItem` gains an optional source parameter, default none). Nothing else changes there.

UI (one row, existing components only):
- Settings > Library section gets one read-only `SettingsRow` after the track count: label "listening history", value "<N> plays" (plurals, "1 play"), N = LISTENED plays (`listenedCount()`), placeholder while loading like the track count. No tap action, no new screen. Extend `buildSettingsSections` and its tests; Settings screenshot baseline re-recorded and looked at.

TESTS FIRST (test-writer)
- `ListenRules`: 30 s cap on a long track; half of a 40 s track (20 s); unknown/zero duration -> 30 s; exact boundary is LISTENED.
- `ListenTracker`: one start per instance, none before real playing (restore paused); pauses add no time and time resumes after resume; seek forward/back within the item neither adds nor resets time; transition reports the old instance's final listenedMs; repeat-one loop / re-entering the same track starts a new instance; null trackId never reports; startedAt is the wall clock at first playing moment; source passes through; `USER` tag with AUTO/REPEAT reason becomes `QUEUE`; release flushes.
- `SonataDatabaseMigrationTest`: 3 -> 4 keeps seeded playlists, playlist tracks, favorites and play_counts rows intact, and `listens` exists and is empty; full 1 -> 4 path still opens.
- `ListenDao` on Robolectric in-memory Room: insert + updateProgress; `allNewestFirst`/`listenedCount`/`listenedTrackIds` exclude skips and agree with `ListenRules` at the boundaries; `allPlaysNewestFirst` includes skips; newest-first order.
- `MediaItemFactory`: source extra set only when given.
- `buildSettingsSections`: the new row sits after the track count and carries the count / placeholder.

DONE MEANS
- `ci` green (unit tests incl. migration test, assembleDebug, assembleRelease, lint, Roborazzi).
- Room v4 with AutoMigration 3 -> 4 and 4.json committed; favorites, playlists and play counts survive the migration test.
- Every play that actually played leaves one row with listened ms, duration and source; the listened/skipped split is derived, never stored. Unit-tested on `ListenTracker`, `ListenRules` and the DAO; the service wiring itself can only be verified on a device: say so in docs/status/i52.md.
- Settings shows the listened-plays row, screenshot looked at.
- `play_counts` and the most-played strip behave exactly as before.
- docs/ARCHITECTURE.md: one short paragraph on the `listens` table (raw plays, derived status, listened-only vs raw DAO reads) and the service-side `ListenTracker`.
- PR body `## Catatan rilis` (plain Indonesian) includes the reminder Fadli asked for, e.g.: "Sonata sekarang mencatat setiap lagu yang kamu putar, berapa lama didengar, dan dari mana diputar. Jumlah lagu yang benar-benar didengar (minimal 30 detik atau separuh lagu) terlihat di Pengaturan. Rilis ini menambah tabel database baru; favorit dan playlist tidak diubah, tapi cadangkan datamu dulu sebelum memasang." (Export/import does not exist yet, so there is no in-app backup button to point to.)

NOT IN THIS SLICE
- No history screen, no statistics, no collections, no recommendations, no use of the skip signal yet.
- No change to `play_counts`, `PlayCountRepository`, the most-played strip, or `PlaybackController.onUserPick`.
- No backup/export code.
- No new dependency.
