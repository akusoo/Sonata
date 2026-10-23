Slice: i52
Branch: claude/i52-listening-history
Issue: #52 (Fadli, "Riwayat dengar bertanggal"). Single slice, so the PR uses `Closes #52`.
Depends on: nothing on master. Besar (Room schema change): Friday rule applies.
Gate: the automated gate in docs/WORKFLOW.md, including the Room gate (migration, JVM migration test, exported schema). Fadli checks the release on his phone.

I52 LISTENING HISTORY (riwayat dengar bertanggal)

BACKGROUND
Fadli wants every track he actually listened to recorded with date and time, as the foundation for later automatic collections (#53), statistics and recommendations. This slice only builds the record and one read-only Settings row so the release is visibly checkable. Collections, stats and recommendations are NOT part of it.

The existing `play_counts` table (3c-12, Room v3) counts only deliberate taps and feeds the Library's "most played" strip. It is a different signal from "listened" (which includes auto-advance) and it is released.

PM DECISIONS
1. `play_counts` is KEPT unchanged, alongside the new table. Not replaced, not merged.
   - It means "tracks I chose myself" and powers a released strip; replacing it with listens would silently change what the strip means.
   - History starts empty on this release and `play_counts` has no per-play timestamps, so nothing can be backfilled: deriving the strip from listens would reset it to empty for Fadli. That is the "don't break what is released" rule.
   - `PlaybackController.onUserPick` / `PlayCountRepository` / `PlayCountDao` are not touched. Whether the strip later switches to listens is a separate decision (#53 or later), not this slice.
2. Threshold: a play counts as a listen once its ACCUMULATED PLAYING TIME reaches min(30 s, duration / 2). Playing time, not position: seeking forward does not count, pauses do not count. Unknown or zero duration (C.TIME_UNSET): use 30 s.
3. Source does not matter: taps, play all, shuffle, smart-shuffle top-ups, auto-advance, history replay, notification/lockscreen/headset controls all count when they meet the threshold. Counting is about listening, not pressing.
4. One listen per play instance. A play instance starts when a media item becomes current (any `onMediaItemTransition`, including repeat-one looping with `MEDIA_ITEM_TRANSITION_REASON_REPEAT`, and seeking back to the same item from another one). A seek within the same item does not start a new instance and does not reset the accumulated time. Recorded at most once per instance.
5. Timestamp stored = when the instance started playing (epoch millis, wall clock), the "tanggal dan jam" Fadli sees later.
6. Keep forever. No trimming (about 20k rows a year at heavy use, trivial). Rows of deleted files stay and simply resolve to nothing, like favorites and play counts (no cleanup job).
7. Backup: the export/import feature does not exist yet (it is only a draft, not an issue). This slice records the requirement in docs/PRD.md: when backup is built, its versioned file must include the listening history (and play counts) besides favorites and playlists. Nothing to build for backup now.

SCOPE
Data (data/db, data/listen):
- New `ListenEntity`, table `listens`: `id` (Long, autoGenerate primary key), `trackId` (Long, MediaStore `_ID`, plain column, NOT a foreign key, same reason as `FavoriteEntity.trackId`), `startedAt` (Long, epoch millis). Indices on `trackId` and on `startedAt`.
- `ListenDao`: `insert(entity)`, `count(): Flow<Int>`, and `allNewestFirst(): Flow<List<ListenEntity>>` (ORDER BY startedAt DESC, id DESC) as the read API #53 will build on. Nothing else.
- `SonataDatabase` version 3 -> 4, `AutoMigration(from = 3, to = 4)` added to the list (additive table, AutoMigration is enough). Comment line in the same style as the 2 -> 3 one. No `fallbackToDestructiveMigration`, ever.
- Exported `app/schemas/com.fadhli.sonata.data.db.SonataDatabase/4.json` committed. 1.json to 3.json are never edited.
- `ListenRepository` (data/listen/), constructed in `SonataApplication` like `PlayCountRepository` (`by lazy`, from `database.listenDao()`). `recordListen(trackId, startedAt)` and `count(): Flow<Int>`.

Tracking (playback/):
- Pure, JVM-testable `ListenTracker` (no Android or Media3 types in its API; injected monotonic clock `() -> Long` in ms, e.g. `SystemClock::elapsedRealtime`, and wall clock for `startedAt`). Inputs: item became current (trackId or null, durationMs or unknown), duration became known, isPlaying changed, a check tick. Output: a callback `onListen(trackId, startedAt)` fired exactly once when the threshold is reached in the current instance.
- Wire it in `PlaybackService` with a `Player.Listener` on the service's own `ExoPlayer` (the service is what lives while playing with the UI closed; do NOT hang it on `PlaybackController`, which is the UI-side MediaController). `trackId` = `mediaItem.mediaId.toLongOrNull()` (see `MediaItemFactory`); a null id is ignored. Duration from `player.duration` once known (`onPlaybackStateChanged` READY / `onTimelineChanged`).
- Record as soon as the threshold is crossed, not only at the end of the track: while playing, post ONE delayed callback on the main looper for the remaining time (re-posted on resume, removed on pause/transition/release). Also evaluate on pause, on transition and in `onDestroy` before releasing the player.
- The write runs on `SonataApplication`'s application scope (expose a small method or the repository; the write must not be cancelled by the service being destroyed). Room handles the IO dispatcher for suspend DAO methods.
- Restoring the last-played state on cold start (paused) must not record anything by itself.

UI (one row, existing components only):
- Settings > Library section gets one read-only `SettingsRow` after the track count: label "listening history", value "<N> plays" (plurals, "1 play"), placeholder while loading like the track count. No tap action, no new screen, no new visual language. Extend `buildSettingsSections` and its tests; Settings screenshot baseline re-recorded and looked at.

TESTS FIRST (test-writer)
- `ListenTracker`: 30 s threshold on a long track; half duration on a 40 s track (20 s); unknown duration -> 30 s; pauses do not count and accumulated time resumes after resume; seek forward within the item does not add time; recorded once per instance even when playing on; repeat-one loop / re-entering the same item counts again; transition before threshold records nothing and resets; null trackId never records; startedAt is the wall clock at instance start.
- `SonataDatabaseMigrationTest`: 3 -> 4 keeps seeded playlists, playlist tracks, favorites and play_counts rows intact, and `listens` exists and is empty; full 1 -> 4 path still opens.
- `ListenDao` on Robolectric in-memory Room: insert, count flow, newest-first order.
- `buildSettingsSections`: the new row sits after the track count and carries the count / placeholder.

DONE MEANS
- `ci` green (unit tests incl. migration test, assembleDebug, assembleRelease, lint, Roborazzi).
- Room v4 with AutoMigration 3 -> 4 and 4.json committed; favorites, playlists and play counts survive the migration test.
- A track played past the threshold (by any route) adds one row; skipped before the threshold adds none. Unit-tested on `ListenTracker`; the service wiring itself can only be verified on a device: say so in docs/status/i52.md.
- Settings shows the play count row, screenshot looked at.
- `play_counts` and the most-played strip behave exactly as before.
- docs/ARCHITECTURE.md: one short paragraph on the listens table and the service-side `ListenTracker`.
- PR body `## Catatan rilis` (plain Indonesian) includes the reminder Fadli asked for, e.g.: "Sonata sekarang mencatat setiap lagu yang kamu dengar (minimal 30 detik atau separuh lagu). Jumlahnya terlihat di Pengaturan. Rilis ini menambah tabel database baru; favorit dan playlist tidak diubah, tapi cadangkan datamu dulu sebelum memasang." (Fitur ekspor/impor belum ada, so no in-app backup button to point to.)

NOT IN THIS SLICE
- No history screen, no statistics, no collections (#53), no recommendations.
- No change to `play_counts`, `PlayCountRepository`, the most-played strip, or `PlaybackController.onUserPick`.
- No backup/export code.
- No new dependency.
