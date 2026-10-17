Slice: 3c-14
Worktree: artists-and-search        (branch worktree-artists-and-search)
Depends on: nothing on master.
Parallel with: 3c-12 or 3c-13. This slice owns the library data layer's artist derivation, the artist detail flow and Search; if `MainActivity.kt` needs touching (artist navigation), it's a separate block from theirs and merge order is handled at merge time.
Gate: Fadli's device look at artist pages and search on his real library.

3c-14 ARTISTS AND SEARCH (Fadli's feedback after daily use, 2026-10-18)

ITEM 1 — COLLABORATION TRACKS CREATE FAKE "COMBINED" ARTISTS
Fadli: a track tagged e.g. "Daniel Caesar & <other artist>" gets its own artist page named after the combined string, instead of appearing under each real artist. Root cause (read in `data/library/MediaLibraryRepository.kt`): `deriveArtists` groups by `Track.artistId`, which is MediaStore's `ARTIST_ID` for the raw artist tag string, and `tracksOfArtist` filters by that same id. So any distinct tag string is a distinct artist. The data comes from file metadata, but the grouping is the app's choice.

Decision (Fadli's, 2026-10-18): split artist names. A collaboration track appears on each participating artist's page. Accepted trade-off: a band whose real name contains a separator (e.g. "Simon & Garfunkel") would be split too; not handling exceptions now.

Build:
- A pure `splitArtists(raw: String): List<String>` with real tests. Separators, case-insensitive, with surrounding spaces: `&`, `,`, `;`, `/`, `x` and `×` (only as a standalone word, never inside a name like "Xavier"), `feat.`, `feat`, `ft.`, `ft`, `featuring`, `with`? — your call on `with` (it's common in credits but also inside real names; leave it out unless you find it safe, and say which you chose). Also handle parenthesised forms in the artist field like "A (feat. B)". Trim, drop empties, de-duplicate case-insensitively keeping the first spelling. A blank/unknown artist (`UNKNOWN_TAG`) stays one "unknown" artist.
- Artist identity is no longer MediaStore's `ARTIST_ID`: give each split name a stable synthetic `Long` id derived from its normalized form (lowercased, trimmed) so it's the same across launches and process deaths (navigation routes carry `artistId: Long`, and the saved back stack must still resolve after a restart). Document the collision risk you accept.
- `Track` gains the list of its artists (names + ids, or ids only with names looked up — your call). Keep `Track.artist` as the original display string for rows (rows should still show "Daniel Caesar & X" as tagged). Anything that today keys on `Track.artistId` must be updated: `deriveArtists`, `tracksOfArtist`/`tracksForArtist`, `ArtistDetailViewModel`, the artist's album strip on the artist page, the artist representative art, and the track overflow sheet's "go to artist" (when a track has several artists, go to the FIRST listed one; flag in the report that a chooser could come later). Grep for every `artistId` use and account for each in the status file.
- Artists list (Library Artists tab) counts: an artist's track and album counts include the collaboration tracks.
- Albums are unchanged (still grouped by album id).

ITEM 2 — SEARCH: ARTISTS AND ALBUMS FIRST
Fadli: searching "red" to find Red Velvet shows every matching song first (`SearchScreen.kt` renders Songs, uncapped, then Artists, then Albums; and `matchesQuery` matches a track whenever its artist contains the query, so all Red Velvet songs come first), so he has to scroll far to reach the artist. Fix:
- Section order: Artists, then Albums, then Songs.
- Rank within each section by match quality, then the existing order: exact match first, then the name starting with the query, then a word inside the name starting with the query, then plain contains. E.g. "red" puts "Red Velvet" above "Simply Red" above "Fred Again..". Pure, tested `matchRank(text, query)`.
- Artist results use the split artists from item 1 (so "Daniel" finds Daniel Caesar on his own, not the combined string).
- Keep the existing caps on Artists/Albums from the view model; Songs stays uncapped.

RULES
- No Room changes (artists are derived, not stored). No changes to Now Playing or the mini player (other slices own them).
- TDD: `splitArtists` (separators, standalone-x rule, parentheses, dedupe, unknown), synthetic id stability, `deriveArtists`/`tracksOfArtist` with collaboration tracks, `matchRank` and section ordering.
- `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` (JAVA_HOME = Android Studio JBR). Commit on worktree-artists-and-search only. Do not merge, do not touch master, docs/ROADMAP.md or docs/handoffs/.

REPORT (docs/status/3c-14.md)
The separator list you settled on (and whether `with` is in), the id scheme and collision note, every `artistId` call site and what it became, the search ranking rule with examples. What needs Fadli's look: a few collaboration tracks on his library showing under each artist (and no combined-name artist pages left), any band name that got wrongly split, "go to artist" from a collab track, and searching "red" (or similar) putting the artist first.

GATE (Fadli's own)
His device look at artist pages and search on his real library.
