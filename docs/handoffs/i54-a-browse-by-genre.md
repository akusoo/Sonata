Slice: i54-a
Branch: claude/i54-a-browse-by-genre
Issue: #54 (Fadli, "Jelajah berdasarkan genre dan folder"). PR body: `Refs #54` (i54-b closes the issue).
Depends on: nothing on master. Runs after i50-a and i50-b in ROADMAP order: all three edit `MediaLibraryRepository.kt` (projection, `TrackColumns`, `toTrack`) and i50-b also touches `MainActivity.kt`. If i50-a has merged, build on its `Track.folder`/`allTracks()` changes; never undo them.
Gate: the automated gate in docs/WORKFLOW.md. Fadli checks the release on his phone (real genre values can only be seen there).

I54-A BROWSE BY GENRE

WHAT FADLI WANTS
A GENRES sub-tab in Library: a list of genres, tap one to see its songs. Genre comes from MediaStore, ID3v1 number codes such as "(17)" are turned into names, songs without a genre go into one "no genre" entry. The normalized genre lives in ONE shared place (the data layer), not recomputed per screen, so later features (smart collections #53, anything else) reuse it. No network, no Room change, no new dependency.

PART 1 — DATA (data/, playback-engineer, test-writer first)
1. Reading the raw genre, still inside the ONE existing shared MediaStore query and ContentObserver (`observeTracks`/`queryTracks`):
   - API 30+: add `MediaStore.Audio.Media.GENRE` to the projection (the column exists from API 30 only, so the projection is chosen per `Build.VERSION.SDK_INT`; follow whatever SDK-injection approach i50-a used for its column, or inject the SDK level yourself; state it).
   - API 26-29: there is no GENRE column. In the same `queryTracks` call, read `MediaStore.Audio.Genres.EXTERNAL_CONTENT_URI` (`_ID`, `NAME`), then for each genre `MediaStore.Audio.Genres.Members.getContentUri("external", genreId)` (`AUDIO_ID`), building a map audioId -> raw genre name. A track in several genres gets the one with the lowest genre `_ID` (deterministic). Put the map building in a function that takes the resolver/cursors so it is testable with fake cursors (Robolectric or a fake `ContentResolver`, your call). A failing genre query must not lose the track list: log it and treat every track as having no genre.
2. Normalization, pure and JVM-tested, in a new `data/library/Genres.kt`:
   - `normalizeGenre(raw: String?): String?` returns the display name or null for "no genre".
   - Trim. Null, blank, "Unknown", "<unknown>" (case-insensitive) -> null.
   - ID3v1 numeric codes: "(17)", "17", "(17)Rock" -> "Rock". Use the standard ID3v1 + Winamp extension table 0..191 as a constant list in that file (0 "Blues", 1 "Classic Rock", ... 17 "Rock", ... 191). When a code is followed by text ("(17)Rock", "(4)Eurodance"), the text wins. Out-of-range numbers are kept as the trimmed raw text. Special refinements "(RX)" -> "Remix", "(CR)" -> "Cover".
   - Do not split multi-genre strings ("Rock; Pop" stays one genre). Say so in the status file.
   - Grouping is case-insensitive ("rock" and "Rock" are one genre; the name shown is the first spelling met in the library's order, like artists).
3. Model: `Track.genre: String? = null` (already normalized, set in `toTrack`; default keeps existing fixtures compiling). New `data/model/Genre.kt`: `id`, `name`, `trackCount`, `durationMs`, `representativeTrackId`, `representativeTrackUri` (same shape as `Artist`). `id` = a stable synthetic id from the lowercased name (reuse the FNV approach of `syntheticArtistId`, e.g. a shared helper or `syntheticGenreId`); the "no genre" entry has a fixed id constant (e.g. `NO_GENRE_ID = 0L`) and `name` null or a flag, so the UI supplies the localized label.
4. `MediaLibraryRepository`:
   - `genres(): Flow<List<Genre>>` = `tracks().map(::deriveGenres).distinctUntilChanged()`, like `albums()`/`artists()`. Sorted by name case-insensitive, the "no genre" entry LAST. Representative track = that of the genre's first album by title (same rule as artists).
   - `tracksForGenre(genreId: Long): Flow<List<Track>>` = filter + sort by album title (case-insensitive), album id, then track number/title/id (the existing `ARTIST_TRACK_ORDER`).
   - Both derive from `tracks()` (the filtered list once i50-a has landed), so no extra query.
5. One line in `docs/ARCHITECTURE.md` (data layer): genre is normalized once in `toTrack` (`Track.genre`) and grouped by `genres()`; nothing else parses genre strings.

PART 2 — UI (ui-implementer, after part 1)
1. `LibraryTab` gets `GENRES` after `ARTISTS` (label "genres", TalkBack "Genres", strings in `res/values/strings.xml`; the app's strings are English).
2. The sub-tab row must stay readable at 390dp and at 1.3x font: four tabs plus the sort icon do not fit at 1.3x. Make the tab labels part of `LibrarySubTabRow` horizontally scrollable when they do not fit, with the trailing sort icon pinned at the right (not scrolling), the selected tab scrolled into view on select, and the sliding underline still correct while scrolled. Do not shrink the 12sp labels, the 22dp gap or the 48dp targets. When everything fits nothing scrolls and nothing looks different from today.
3. GENRES tab content: a list like `ArtistsList` (`LedgerRow`), one row per genre: name (or "No genre" for the no-genre entry), secondary line "N tracks" (reuse the existing track-count plural), leading 48dp art from the representative track, square with the existing art treatment (not round: round means artist). Empty state like the Artists tab with a genres-specific title/body and the rescan action. No sort icon on this tab (like Albums/Artists). The list comes from `LibraryCollectionsViewModel` (add `genresState` the same lazy way).
4. Genre detail screen: route `genreDetail/{genreId}` in `Routes.kt`, `ScreenHeader.Back` back to Library, title = genre name, a ghost word in the existing style (suggestion "GENRE"), extend `headerForRoute` and its tests. Body follows the artist detail screen pattern (`ui/detail/`): play all / shuffle and the track list with `LedgerTrackRow` (favorite mark, overflow sheet, tap plays the genre's list from that track and opens Now Playing, like elsewhere). New `GenreDetailViewModel` reading `tracksForGenre`. An id that no longer exists shows the existing "not found"/empty pattern used by artist detail.
5. Search, Albums, Artists, Now Playing: unchanged.

TESTS (test-writer first)
- `normalizeGenre`: "(17)", "17", "(17)Rock", "(4)Eurodance", "(RX)", "(CR)", "(999)", " Jazz ", "", null, "Unknown", "<unknown>", plain names untouched.
- API 26-29 genre map from fake cursors: member of one genre, of two (lowest id wins), of none, a throwing genre query keeps the tracks with no genre.
- Projection per SDK: GENRE present on 30+, absent below.
- `deriveGenres`: case-insensitive grouping with first spelling, counts, duration, no-genre last, empty library.
- `tracksForGenre` order; unknown id -> empty.
- `headerForRoute` for the genre route.
- Screenshots: Library GENRES tab (390dp, 1x and 1.3x font, the tab row scrolled so GENRES is visible), the Tracks tab at 1.3x showing the row, genre detail. Look at the PNGs yourself against the concept-c rules.

DONE MEANS
- Library shows tracks / albums / artists / genres; genres lists every genre once with "No genre" last; tapping opens its songs, which play.
- Still one MediaStore track query per change on API 30+; on 26-29 the extra genre queries happen inside the same scan, never per screen.
- `ci` green, `docs/status/i54-a.md` says plainly: the API 26-29 Genres-table path and the API 30+ GENRE column were tested only against fake cursors; which genre values Fadli's files really have, and how they look, can only be checked on his phone.
- ROADMAP: tick the i54-a line.
- PR `## Catatan rilis`, e.g. "Library punya tab baru: genres. Pilih genre untuk melihat dan memutar lagu-lagunya."

ASSUMPTIONS (PM, 2026-10-23)
- The label for songs without a genre is English "No genre", like the rest of the app's English text (Fadli wrote "Tanpa genre" in the issue; his app is in English everywhere else). Easy to change if he wants Indonesian.
- A song has one genre. Multi-genre tags ("Rock; Pop") are not split.
- Genre detail sorts by album, then track number, like artist detail.
- The tab row scrolls rather than the tabs getting smaller.
- Fadli's note says genre "will also be used by issue 19". #19 is a finished queue fix, so this is read as "a later feature"; the shared `Track.genre` + `genres()` is that reusable place.
