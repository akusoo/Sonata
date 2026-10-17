Slice: 3c-12
Worktree: library-polish        (branch worktree-library-polish)
Depends on: nothing on master.
Parallel with: 3c-14 (artists-and-search) is mostly file-disjoint; if both run, `MainActivity.kt` is shared in separate blocks and merge order is handled at merge time. Do NOT run alongside 3c-13 (both change how navigation to Now Playing behaves in `MainActivity.kt`).
Gate: Fadli's device look at all four items.

3c-12 LIBRARY POLISH (Fadli's feedback after daily use, 2026-10-18)

ITEM 1 — SORT ICON TOO BIG
`LibraryFilterBar.kt`'s `SortIconButton` draws `SonataIcons.Sort` at the default 24dp glyph size, next to sub-tab labels that are 12sp (`LibrarySubTabRow.kt`). It reads oversized and out of scale with the tabs. Shrink the glyph (not the 48dp touch target) to sit visually with the 12sp labels — roughly 16-18dp, your call, state the value. Keep its right edge on the 22dp margin (the existing 12dp nudge comment explains the alignment; re-check it still lines up at the new glyph size). If the active-filter line (`LibraryFilterLine`) has any icon of its own, keep it consistent.

ITEM 2 — ALBUMS GRID: BIG MIDDLE GAP AND MISALIGNED COLUMNS
`AlbumsGrid.kt`: tiles are a fixed `ALBUM_TILE_SIZE = 140.dp` with each tile hugging the outer edge of its cell, so on a 390dp screen there is a 66dp gap in the middle; and `ALBUM_RIGHT_COLUMN_OFFSET = 13.dp` drops the right column (the design's "broken grid"). Fadli finds both distracting. Fix:
- Tiles fill their column instead of a fixed 140dp: tile size = (available width - 2 x SCREEN_SIDE_PADDING - one middle gap) / 2, with a middle gap of about 16dp (your call, state it). Keep the 22dp outer margins.
- Remove the right-column drop: both columns top-aligned, rows level.
- Re-check the halftone cell (`ALBUM_TILE_CELL = 9.dp`) still looks right at the bigger tile; if the dot count changes noticeably, use `cellSizeForTile()` or adjust and say what you did.
- Update `AlbumGridMath.kt` / its tests if `isRightColumnTile` or related math is no longer needed (delete dead code rather than leave it).

ITEM 3 — "MOST PLAYED" QUICK ACCESS ROW ON THE TRACKS TAB
Fadli wants a quick-access row of his most-played songs at the top of the Tracks tab. Decisions (his, 2026-10-18):
- Only "most played" (not a "recently played" row).
- A play counts ONLY when he taps a specific track himself. Auto-advance through the queue, smart-shuffle top-ups, play all and detail-screen shuffle do NOT count.

There is no persisted play data today (the queue HISTORY from 3c-5c is in-memory only). Build it:
- New Room entity (e.g. `PlayCountEntity(trackId: Long PK, count: Int, lastTappedAt: Long)`), DAO, small repository. `SonataDatabase` is version 2 with exported schemas and `AutoMigration(1, 2)`; adding a table should be `AutoMigration(2, 3)` — never a destructive migration (hard rule).
- Record a play at the tap: the cleanest hook is wherever a user taps a track row to start playback (Library, Search, Album/Artist/Playlist detail, and the new row itself) — i.e. the `playQueue(tracks, index)` call made from a row tap, counting `tracks[index]`. Do not count from `onMediaItemTransition` (that would count auto-advance). Your call whether this lives in `PlaybackController` (e.g. a `playQueue(..., countAsUserPick = true)` flag) or at the call sites; keep it in one place, not copy-pasted into every screen.
- The row: a horizontal strip at the top of the Tracks tab under the sub-tab row, with a small section label (mono, uppercase, like `SectionHeader`; copy e.g. "most played"), up to 10 tracks ordered by count (ties: most recent tap first), each a square torn halftone art tile with the title under it (1 line, ellipsis). Tile size your call (somewhere around 96-112dp reads well; use `cellSizeForTile()`). Tapping a tile plays that track with the strip's tracks as the queue (same "tapped list becomes the queue" rule as everywhere else) and counts as a tap.
- Hidden entirely when there is no play data yet, and hidden while the favorites-only filter is active (the row is not filtered, so it would contradict the filter). Tracks no longer in the library are skipped.
- Counts are keyed by MediaStore track id; if a file is deleted its row just stops appearing (no cleanup job needed; mention if you add one).

ITEM 4 — TAPPING A SONG OPENS NOW PLAYING, EVERYWHERE
Decision (Fadli's): everywhere a track row is tapped to start playback — Library Tracks tab, the new most-played row, Search results, Album/Artist/Playlist detail — after starting playback, navigate to Now Playing (`navController.navigate(ROUTE_NOW_PLAYING) { launchSingleTop = true }`, same as the mini player tap). Not for: play all / shuffle buttons on detail screens, overflow-sheet actions (play next, add to queue), queue row taps (already inside the player context), and history rows. Back from Now Playing returns to wherever the tap came from.

RULES
- TDD for real logic: the play-count ordering/selection (top 10, tie-break, skip missing tracks, hidden-when-empty), the count recording rule (tapped track counted, auto-advance not), and any grid-size math you keep. UI layout itself untested per convention.
- Room: migration test for 2 -> 3 if this codebase has a migration-test setup; if not, say so and at least verify the exported schema JSON is generated.
- `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` (JAVA_HOME = Android Studio JBR). Commit on worktree-library-polish only. Do not merge, do not touch master, docs/ROADMAP.md or docs/handoffs/.

REPORT (docs/status/3c-12.md)
Per item: what you built and the values you picked (icon glyph size, grid gap and tile size at 390dp, strip tile size). Where play counting is hooked and proof that auto-advance does not count. The DB version and migration. Which call sites now open Now Playing. What needs Fadli's look: all four, plus that existing favorites and playlists survived the DB migration on his real device.

GATE (Fadli's own)
His device look at all four items, and that his existing favorites/playlists are intact after updating.
