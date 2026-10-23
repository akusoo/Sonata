Slice: i59-a
Branch: claude/i59-a-stats-data
Issue: #59 (Fadli, "Halaman statistik gaya koran (“edisi”)")
Depends on: i52 (listening history, the `listens` table; see docs/handoffs/i52-listening-history.md). Besar: Friday rule applies.
Gate: the automated gate in docs/WORKFLOW.md. Fadli checks the release on his phone.

i59-a LISTENING STATS, DATA LAYER

BACKGROUND
Fadli wants one statistics screen in the Concept C newspaper style (the "edisi"): top tracks, artists and albums, total listening hours and the busiest day, for this week, this month, this year and all time. Everything is computed on the device from the listening history of issue #52 (his issue text says "issue 13"; the dated listening history is #52, `listens`, slice i52). This slice is the pure computation and a read API. No UI (i59-b), no Room schema change, no new dependency, no network, no share/export.

What i52 stores (revised handoff, docs/handoffs/i52-listening-history.md): one `ListenEntity(id, trackId, startedAt, listenedMs, durationMs, source)` per play instance, skips included. "A listen" is a LISTENED play by i52's one rule (`ListenRules`: `listenedMs >= min(30 s, durationMs / 2)`), which `ListenDao.allNewestFirst()` already applies in SQL. Skips never count in these stats.

PM DECISIONS
1. Ranges are calendar ranges in the phone's own time zone (`ZoneId.systemDefault()`), not rolling windows:
   - this week: from Monday 00:00 of the current week (Indonesian convention) until now,
   - this month: from the 1st, 00:00,
   - this year: from 1 January, 00:00,
   - all time: everything.
   Put the "now" `Clock`/`ZoneId` in through the constructor so tests are deterministic.
2. Only tracks still in the library count (`MediaLibraryRepository.tracks()`, the filtered list once i50-a has landed). A listen whose track is deleted, or hidden by the library filter (voice notes), is left out of every number. It resolves to nothing, exactly like favorites and play counts. Nothing is deleted.
3. Total listening time = the sum of `listenedMs` of the counted listens (real playing time, as i52 records it; skips are left out like everywhere else here). Not the track length. Do not change the i52 table for this.
4. Top lists: top 5 tracks, top 5 artists, top 5 albums, ranked by number of listens in the range. Ties: more listened time first, then the most recent listen, then name (case-insensitive), then id, so the order is stable.
   - Artists: credit each name in `Track.artists` (the split list from 3c-14) once per listen, so "A feat. B" counts for both, the same way the Artists tab groups them.
   - Albums: group by `albumId`, show the album name and its artist.
5. Busiest day = the calendar date (in the phone's zone) with the most listened time in the range, ties go to the most recent date. Returned as a `LocalDate` plus its time and listen count. For "all time" it is still one date, not a weekday.
6. "Not enough data": a range with 0 counted listens is `Empty`. A range with at least one listen is `Loaded`. Top lists then show only as many rows as exist (fewer than 5 is fine).

SCOPE
1. Pure, JVM-tested functions (new package `data/stats/`, e.g. `ListeningStats.kt`):
   - `enum class StatsRange { WEEK, MONTH, YEAR, ALL_TIME }` and `rangeStart(range, now: Instant, zone: ZoneId): Instant?` (null = all time).
   - `computeStats(listens: List<ListenEntity>, tracksById: Map<Long, Track>, range, now, zone): StatsResult`, where `StatsResult` is `Empty` or `Loaded(listenCount, totalMs, topTracks, topArtists, topAlbums, busiestDay)`. Each top entry carries what the UI needs to draw it (title/name, secondary line, listen count, listened ms, and the track/album/artist id for later use).
2. Read API: add ONE range query to `ListenDao`, `listenedSince(fromMillis: Long, capMs: Long): Flow<List<ListenEntity>>`: listened plays only, with the SAME SQL threshold expression as i52's `allNewestFirst()` (reuse it, do not write a second rule) plus `startedAt >= :fromMillis`, served by i52's index on `startedAt`. The repository wrapper hides `capMs`, as i52's do. All time uses i52's existing `allNewestFirst()`. A new DAO query is not a schema change: the database version stays where i52 left it and no schema JSON changes. If CI says otherwise, stop and say so.
3. `StatsRepository` (data/stats/), constructed in `SonataApplication` `by lazy` like the other repositories: `stats(range): Flow<StatsResult>` = the range query combined with `tracks()`, then `computeStats`. Dispatcher injection for the `combine`/`flowOn` (hard rule); the work runs off the main thread. The range start is worked out when the flow is collected (and again when the range changes in i59-b). A screen left open over midnight on Monday does not need to roll over by itself.
4. Performance: a heavy year is about 20k rows (i52's estimate). One pass grouping in Kotlin is fine. No per-row database lookups; track metadata comes from the in-memory `tracks()` map.

TESTS (test-writer first)
- `rangeStart`: Monday start when today is Monday / Sunday / mid-week; month and year starts; a non-UTC zone (Asia/Jakarta) where the UTC date differs from the local date; all time is null.
- `computeStats`: empty input is Empty; listens outside the range ignored; unknown track ids ignored (and an all-unknown range is Empty); top-5 cut-off; tie-break order; artist credit split across `artists`; album grouping by albumId; total = sum of `listenedMs`; busiest day by time with ties to the most recent date; a listen at 23:59 vs 00:01 lands on the right local date.
- `ListenDao.listenedSince` on Robolectric in-memory Room: time boundary inclusive, newer rows only, skipped plays excluded, and it agrees with `ListenRules` at the threshold boundaries (like i52's test).
- `StatsRepository`: re-emits when tracks change (a deleted track drops out) and when a new listen is inserted.

DONE MEANS
- `ci` green; no Room version bump, no schema JSON change, no new dependency.
- `docs/status/i59-a.md`: what was tested; nothing visible changes for Fadli yet.
- docs/ARCHITECTURE.md (data layer): one line on `StatsRepository`: statistics are derived from the listened plays in `listens` + `tracks()` and never stored.
- ROADMAP: tick the i59-a line.
- PR body: `Refs #59` (i59-b closes it), `## Catatan rilis` in plain Indonesian, e.g. "Persiapan halaman statistik (belum terlihat di app)."

NOT IN THIS SLICE
- No screen, no route, no Settings change.
- No change to `listens`, `play_counts`, the most-played strip or the ListenTracker.
- No share, export or image.
