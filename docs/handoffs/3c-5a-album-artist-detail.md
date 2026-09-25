Slice: 3c-5a
Worktree: album-artist-detail        (branch worktree-album-artist-detail)
Depends on: 3c-4 (merged), 3c-D (merged)
Parallel with: worktree-playlist-detail (3c-5b), worktree-queue (3c-5c) — only `MainActivity.kt` overlaps, in disjoint blocks; see the MainActivity note below
Gate: Fadli's look (Album detail, Artist detail, grouped Search — art sizes, section headers, the horizontal Albums strip's scroll, empty query state unchanged)

3c-5a ALBUM DETAIL, ARTIST DETAIL, GROUPED SEARCH

SETUP
Follow docs/WORKFLOW.md. Create a git worktree named album-artist-detail (branch worktree-album-artist-detail) off master. Write docs/status/3c-5a.md from the template when you finish.

GOAL
Three new pushed destinations plus a rework of one existing screen, all reachable from the now-merged 3c-4 Library tabs and from Search:
- `ALBUM / detail` (design: concept-c-screen-plan.md §5.1) — header, play all / shuffle, track list.
- `ARTIST / detail` (§5.2) — header, play all / shuffle, an Albums strip, a Tracks section.
- `SEARCH / results` regrouped into Songs / Artists / Albums sections instead of tracks-only (design-spec.md's "Section header (Search results)" row plus screen-plan.md's board-5 revision note).

DATA LAYER (add to `MediaLibraryRepository.kt`, alongside `albums()`/`artists()`)
Two new flows, same derivation approach as `albums()`/`artists()`:
- `fun tracksForAlbum(albumId: Long): Flow<List<Track>>` — `tracks().map { it.filter { t -> t.albumId == albumId } }`, sorted by `trackNumber` (nulls last) then title, matching `REPRESENTATIVE_TRACK_ORDER`'s tie-breaking so track order agrees with which track `deriveAlbums` already picked as representative.
- `fun tracksForArtist(artistId: Long): Flow<List<Track>>` — same shape, filtered on `artistId`, sorted by album title then track number (groups an artist's tracks by album, matching how the strip above them is ordered).
Add `.distinctUntilChanged()` to both, same as `albums()`/`artists()`. No new Room table, no migration — these are still MediaStore-derived, same trust model as everything else in this file.

Album/Artist detail also need the single `Album`/`Artist` row itself (for the header) — get it from `albums()`/`artists()` filtered to one id in the ViewModel (`combine`), not a new repository method; `LibraryCollectionsViewModel` already does the equivalent for the grid/list, follow its pattern.

NEW SHARED COMPONENT: `ui/common/SectionHeader.kt`
Per screen-plan.md §3's `Section Header` component (used by Artist detail's `ALBUMS`/`TRACKS` labels below, and by grouped Search's `SONGS`/`ARTISTS`/`ALBUMS` labels): mono 700 10.5, uppercase, 0.12em letter-spacing, `onSurfaceVariant` (`ink-soft`), a trailing 1px `onSurfaceVariant`-at-35%-opacity rule filling the remaining row width. Static, no interaction, no touch target needed. `@Composable fun SectionHeader(text: String, modifier: Modifier = Modifier)`.
This is the first slice that needs it. 3c-5c (Queue) also wants one for its `NOW PLAYING`/`UP NEXT` labels but runs in parallel off the same master — do NOT coordinate with it. If `ui/common/SectionHeader.kt` doesn't exist when you start, build it here. (3c-5c's own handoff is written to check for it and reuse it if present, or build a local equivalent inline if not — so there's no file collision either way regardless of merge order.)

ALBUM DETAIL (new `ui/detail/AlbumDetailScreen.kt` + `AlbumDetailViewModel.kt` + `AlbumDetailUiState.kt`)
Per §5.1. `BackHeader` (reuse the existing component, ghost word `PRESS`, label `‹ library` — see the back-label call below), no Search Field (design call 4, already how `BackHeader` is used elsewhere).
Header block: `AlbumArt` at 140dp (`cellSizeForTile(140.dp)`, same helper `AlbumsGrid.kt` already uses for its own 140dp tiles — do not hand-pick a new cell value), the album's title (Archivo Black, uppercase, matches the app's other big titles — reuse whatever text style `PlaylistDetailScreen`'s title or `NowPlayingScreen`'s title composable already uses rather than inventing a new one), artist name, `N tracks · Mm Ss` meta line (duration formatting: reuse whatever the codebase already has — check `PlaylistDetailScreen`/`QueueScreen`'s `formatDuration`-shaped helpers before writing a new one; there may already be one in `ui/common`). A 3px `accentStrong`-colored... no — the design's "3px accent rule" here is decorative (§4 of the design spec: `accent`/`SonataShock` is fine for decorative rules, never for text/icon fill), so this rule uses `SonataShock`, not `colorScheme.primary`. Width matches the art tile (140dp).
Action row: `UnderlineButton("play all", style = Neutral)`, `UnderlineButton("shuffle", style = Muted)` (the "Dashed" style in the design docs is this codebase's `Muted` — see `UnderlineButtonStyle`'s kdoc). No heart icon, no `⋯` — see the two design calls below.
Track list: `LedgerRow` per track, `leading` = the track's index number (mono, `ink-soft`) not per-row art (§5.1: "no per-row art — the album art is the header"), `trailing` = duration text. Reuse `LedgerRow` from `ui/common` (merged in 3c-4) rather than building a new row type.

DESIGN CALLS (both reversible, flag them in the status file for the design chat)
1. No favorite heart on the action row. The design shows one, but favoriting is track-level only in the current data model (`FavoriteDao` is keyed by `trackId`; there's no album/artist favorite concept, and adding one is a Room migration — out of scope for a UI slice). Drop it from the action row entirely rather than building a fake/non-functional one. Flag this as a real gap for the design chat: does "favorite an album" mean something derived (e.g. all its tracks favorited) or does it need its own schema? Not decided here.
2. No `⋯` overflow on the action row. The seven-action track overflow sheet is 3c-3's job; an album/artist-level overflow sheet isn't in the screen plan at all (only track and playlist overflow sheets are specced, §7). Omit the `⋯` rather than wiring it to nothing.
3. Back label is a static `‹ library`, matching the board's own spec text, even though nothing else currently links to Album detail. Same simplification `PlaylistDetailScreen` already uses (`‹ lists`, static, not "wherever you came from") — don't build a dynamic origin-aware back label; that's more machinery than this slice needs.

ARTIST DETAIL (new `ui/detail/ArtistDetailScreen.kt` + `ArtistDetailViewModel.kt` + `ArtistDetailUiState.kt`)
Per §5.2. `BackHeader`, ghost word `NAMES`, label `‹ search` (the board's own spec text — see design call 3 above; same static-label simplification, even though Library/Artists also reaches this screen per the nav map in §11 — that discrepancy between "‹ search" in §5.2's prose and the nav map showing a Library entry point too is pre-existing in the design doc, not something this slice needs to resolve).
Header: circular `AlbumArt` avatar 120dp — `AlbumArt` doesn't have a "circular" variant built in (it draws the torn-shape halftone, not a circle); check whether `Modifier.clip(CircleShape)` is acceptable here. Per `docs/WORKFLOW.md`'s hard rules, "no `Modifier.clip` on torn shapes" — but the design spec's stated exception is "circular elements (play button, artist avatars)" (concept-c-design-spec.md §4), so a circular clip on this one avatar is the documented exception, not a violation. Cell size: same `cellSizeForTile()` helper, at 120dp.
Artist name, `N albums · M tracks · Hh Mm` meta.
Action row: same as Album detail (play all / shuffle only, same two design calls above apply here too — no heart, no `⋯`).
`ALBUMS` `SectionHeader`, then a horizontal-scrolling `LazyRow` of 110×110 `AlbumArt` tiles (own `cellSizeForTile(110.dp)`), title + year beneath each, `onClick` navigates to that album's own Album detail (yes — an artist's albums strip can push into Album detail; this is a legitimate nested push per the nav map, not a lateral swap).
`TRACKS` `SectionHeader`, then `LedgerRow` per track with `leading` = 40dp `AlbumArt` (`cellSizeForTile(40.dp)`) — unlike Album detail, Artist detail's track list *does* show per-row art (§5.2 says `Leading=Art`, not `Leading=Index` — different from §5.1, this is intentional, don't copy Album detail's index-only choice here).

GROUPED SEARCH (rework `ui/search/SearchScreen.kt` + `SearchViewModel.kt` + `SearchUiState.kt`)
Currently tracks-only (`matchesQuery` filters `Track` by title/artist/album substring). Extend to three groups:
- `SearchUiState.Loaded` gains `trackResults: List<Track>`, `artistResults: List<Artist>`, `albumResults: List<Album>` (rename the existing `results` field or keep it as `trackResults` — check for other call sites/tests referencing `.results` before renaming, there's at least `SearchViewModelTest`/similar to update).
- Artist match: substring on `Artist.name`. Album match: substring on `Album.title` (not artist — an album's own artist searchable field is `Album.artist`, but that would make every one of an artist's albums match an artist-name query too, which is redundant with the Artists group already showing that artist; match `Album.title` only).
- `SearchViewModel.uiState`'s `combine` needs `mediaLibraryRepository.albums()` and `.artists()` added alongside the existing `tracks()`/`favoriteTrackIds()`/`query` — four/five-arg `combine` if the stdlib overload covers it, otherwise nest two `combine` calls (check what `LibraryCollectionsViewModel`, which already combines multiple flows, does for precedent). Keep `filterDispatcher`/`flowOn` around the whole combined filter, same reasoning as today (CPU work across the whole library on every keystroke).
- Empty-query and loading states are unchanged (still show `EmptyState`/`LoadingIndicator` before any group renders). No-results state: unchanged wording, now means "all three groups are empty," not just tracks.
- Screen layout when there are results: `SectionHeader("Songs")` + up to N track `LedgerRow`s, `SectionHeader("Artists")` + up to N artist `LedgerRow`s (leading = round `AlbumArt`-avatar-style, matching the round variant Artists tab already uses in Library — reuse whatever component 3c-4's `ArtistsList.kt` uses for its round avatar rather than re-deriving it), `SectionHeader("Albums")` + up to N album entries (reuse a compact version of `AlbumsGrid`'s tile, or a `LedgerRow` with square art — your call, note which in the status file). Cap each group at a small number (5, matching the album strip's "3 tiles + clip" scroll-signal spirit) with the rest reachable by... there's no "see all songs" screen in the design plan, so don't build one — just show everything Songs matches (tracks are usually the largest group and the design doesn't call for truncating it) and cap only Artists/Albums to keep the page from being dominated by long lists if a query happens to match many artist names. Flag your exact choice in the status file; this paragraph is intentionally not prescriptive down to the exact number.
- Tapping a track result: unchanged (`playQueue` with the *track* results as the new queue — not everything across all three groups). Tapping an artist result -> `onArtistClick` -> Artist detail. Tapping an album result -> `onAlbumClick` -> Album detail.

NAVIGATION (new routes in `ui/navigation/Routes.kt`, `ScreenChrome.kt`, wiring in `MainActivity.kt`)
- `ROUTE_ALBUM_DETAIL_PATTERN = "albumDetail/{albumId}"` / `albumDetailRoute(albumId: Long)`, same shape as the existing playlist-detail pattern.
- `ROUTE_ARTIST_DETAIL_PATTERN = "artistDetail/{artistId}"` / `artistDetailRoute(artistId: Long)`.
- `ScreenChrome.kt`'s `headerForRoute`: two more `route.startsWith(...)` branches, `ScreenHeader.Back(BackTarget.LIBRARY, "PRESS", title = null)` and `ScreenHeader.Back(BackTarget.SEARCH, "NAMES", title = null)` — this needs two new `BackTarget` enum values (`LIBRARY`, `SEARCH`) alongside the existing `NOW_PLAYING`/`LISTS`/`BACK`, and two new string resources for their labels/content-descriptions (`‹ library` / `‹ search`) in `RouteHeader.kt`'s `when` block, mirroring the existing three.
- `MainActivity.kt`: pass real `onAlbumClick = { album -> navController.navigate(albumDetailRoute(album.id)) }` and `onArtistClick = { artist -> navController.navigate(artistDetailRoute(artist.id)) }` to `LibraryScreen` (currently the no-op defaults from 3c-4). Add two `composable(...)` destinations for the new routes, each building its own ViewModel via `viewModel(key = "albumDetail_$albumId", factory = ...)` / `"artistDetail_$artistId"`, same keyed-factory pattern `PlaylistDetailViewModel` already uses. Wire `SearchScreen`'s new artist/album click callbacks the same way.
- `MainActivity.kt` file-overlap note: 3c-5b and 3c-5c also touch this file (new Playlist-edit and Queue wiring respectively), all in their own added blocks (new `composable()` entries, new callback params on existing ones) — no shared lines should need editing by more than one slice. If your diff and another slice's diff would touch the exact same line (not just the same file), that's a signal to re-read this section rather than resolve it silently; whichever merges second may need a small manual re-apply at merge time, which the PM chat (not you) will handle.

RULES
- 48dp minimum touch targets throughout (album strip tiles, `SectionHeader` has none since it's non-interactive).
- `accentStrong`/`colorScheme.primary` for any active-state text/icon tint; `SonataShock` only for the decorative rule under the Album detail art (see above) — never for text or icon fill.
- No `Modifier.clip` on torn shapes; the one documented exception is the Artist detail avatar's circular clip (see above).
- Dispatcher injection for any new `combine`/`flowOn` (the grouped-search combine).
- TDD for the new derivation logic: `tracksForAlbum`/`tracksForArtist` filtering, the grouped-search matching/grouping logic (extend or replace the existing `matchesQuery` tests), any new ViewModel combine logic. Pure layout (the screens themselves) doesn't need new unit tests beyond what's already the convention.
- `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` (JAVA_HOME = the Android Studio JBR). Commit on worktree-album-artist-detail only. Do not merge, do not touch master, docs/ROADMAP.md or docs/handoffs/.

REPORT (docs/status/3c-5a.md)
Which design calls you made (the two omissions above, the Search results-per-group cap, the Search Albums-row component choice), confirmation tests pass, and what needs Fadli's look: the two detail screens' proportions and art sizes on a real device, the Artist detail strip's horizontal scroll, and grouped Search reading cleanly with a query that matches all three groups at once.

GATE (Fadli's own)
His look at Album detail, Artist detail (including the Albums strip scrolling and tapping into a nested album), and Search with a query that returns songs, artists, and albums together.
