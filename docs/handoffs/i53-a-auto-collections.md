Slice: i53-a
Branch: claude/i53-a-auto-collections
Issue: #53 (Fadli, "Koleksi otomatis: Baru ditambahkan, Belum pernah diputar, Paling sering diputar")
Depends on: nothing on master.
Gate: the automated gate in docs/WORKFLOW.md. Fadli checks the release on his phone.

i53-a AUTO COLLECTIONS: SCREEN, LISTS ENTRY, "RECENTLY ADDED" AND "MOST PLAYED"

BACKGROUND
Fadli wants three automatic collections he can open as full pages: recently added, never played, most played. This slice builds the shared collection screen, the entry on the Lists screen, and the two collections that can be derived from data that already exists: date added (MediaStore `dateAddedSeconds` on `Track`) and the tap counts (`PlayCountRepository`, Room `play_count` table from 3c-12). "Never played" needs a real listening history, which is issue #52; it is slice i53-b and waits for that. No new Room table, no schema change, no new dependency.

SCOPE
1. Pure selection functions (new file, e.g. `data/collections/AutoCollections.kt`, JVM-tested):
   - `selectRecentlyAdded(tracks, limit = RECENTLY_ADDED_LIMIT)`: newest `dateAddedSeconds` first, ties by title (case-insensitive), then id, so the order is stable. `RECENTLY_ADDED_LIMIT = 100`.
   - Most played full page: reuse `selectMostPlayed(counts, tracksById, limit)` from `PlayCountRepository.kt` with a page limit `MOST_PLAYED_PAGE_LIMIT = 100`; add `fun mostPlayed(limit: Int = MOST_PLAYED_LIMIT)` to `PlayCountRepository` (the strip keeps 10). Do not duplicate the ordering rule.
   - An `AutoCollection` enum (`RECENTLY_ADDED`, `MOST_PLAYED`, and `NEVER_PLAYED` declared but not shown until i53-b, or added in i53-b; your call, state it) carrying the title string res and the empty-state copy.
2. `AutoCollectionViewModel` (+ `Factory`, + UiState Loading/Loaded(tracks, favoriteTrackIds)): takes the collection kind, `MediaLibraryRepository`, `PlayCountRepository`, `FavoriteRepository`. Dispatcher injection for any `combine`/`flowOn` (hard rule). Re-emits when the library or counts change.
3. `AutoCollectionScreen` (new, e.g. `ui/collection/`), built only from existing pieces:
   - Back header like the album/playlist detail screens (`RouteHeader`/`ScreenChrome`, the back link), title = collection name, a track count line.
   - `play` and `shuffle` underline links like playlist/album detail (shuffle = existing smart-shuffle path the other detail screens use).
   - `LedgerTrackRow` per track, with the favorite mark and the ⋯ overflow sheet exactly as on the Library Tracks tab. Tapping a row plays the whole collection as the queue from that index with `countAsUserPick = true` (same as the Most Played strip).
   - Empty collection: `EmptyState`, never a blank screen. Copy (English, like the rest of the UI): recently added "No songs yet" + "Songs you add to your phone show up here."; most played "Nothing played yet" + "Songs you pick most often show up here."
4. Route: one parameterized route, e.g. `autoCollection/{kind}` in `Routes.kt`, wired in `MainActivity.kt`'s NavHost with the same transitions as the other detail routes.
5. Entry point on the Lists (Playlists) screen, without touching the Library/Lists nav header:
   - Below the pinned section and above the playlist rows, a `SectionHeader` "auto" (lowercase, like "most played") followed by one ledger row per collection: "recently added", "most played" (and in i53-b "never played"). Each row shows the name and the current track count on the right, no ⋯ button, 48dp touch target, tap opens the collection.
   - The rows show also when Fadli has no playlists yet (the empty-playlists state must still show them, above the existing empty state, so the screen is not "empty" while collections exist). Keep the playlists empty-state CTA working.
   - The Library Tracks tab "most played" strip stays as it is (a shortcut). Optional, only if trivial: make the strip's section header tap open the most played page. If it is not trivial, skip it and say so.
6. Strings in `res/values/strings.xml`.

TESTS (test-writer first)
- `selectRecentlyAdded`: order by date desc, ties stable, limit applied, empty in = empty out.
- `PlayCountRepository.mostPlayed(limit)`: page limit 100 respected, strip default still 10, deleted tracks skipped before the limit (existing behaviour).
- `AutoCollectionViewModel`: Loading then Loaded for each kind; re-emits when the library flow changes and when counts change; favorites ids passed through; empty list gives Loaded(empty).
- Screenshot tests (Roborazzi) for: Lists screen with the auto section (with and without playlists), collection page with tracks, collection page empty. Record, then LOOK at the PNGs: 22dp margin, right column aligned with Library rows, accent only as a line.

DONE MEANS
- Both collections open from Lists, play correctly from any row, empty state shows when empty. `ci` green. No Room change, no new dependency.
- `docs/status/i53-a.md` says plainly what needs a device (playing from the page, back navigation feel).
- ROADMAP: tick the i53-a line. One line in docs/ARCHITECTURE.md (UI): auto collections share one parameterized screen/route; a new collection is a new enum value plus a selection function.
- PR body: `Refs #53` (i53-b closes the issue), `## Catatan rilis` in Indonesian, e.g. "Di layar Lists ada bagian baru 'auto': lagu yang baru ditambahkan dan lagu paling sering diputar, masing-masing bisa dibuka sebagai halaman penuh."

ASSUMPTIONS (PM)
- "Recently added" = the 100 newest by MediaStore date added, no time window, so it is only empty when the library is empty.
- "Most played" uses the same source as the Library strip (today: deliberate taps). If #52 later switches the strip to real listens, this page follows automatically because both go through `PlayCountRepository`. That decision belongs to #52's plan.
- Labels follow the app's English UI ("recently added", "most played", "never played"). Fadli can ask for Indonesian names; that is a string change.
- Entry only on Lists (not a new Library tab), so the Library sub-tabs and both nav headers stay unchanged.
