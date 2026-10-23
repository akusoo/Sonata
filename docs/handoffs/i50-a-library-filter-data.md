Slice: i50-a
Branch: claude/i50-a-library-filter-data
Issue: #50 (Fadli, "Filter library: durasi minimum dan folder yang dikecualikan")
Depends on: nothing on master.
Gate: the automated gate in docs/WORKFLOW.md. Fadli checks the release on his phone.

i50-a LIBRARY FILTER, DATA LAYER

BACKGROUND
Voice notes and recordings end up in Fadli's library. He wants two filters, both set in Settings (slice i50-b): hide tracks shorter than a minimum length (default 30 s, changeable), and a list of excluded folders. Per his note the filter is applied ONCE, in `MediaLibraryRepository`, on the shared `tracks()` flow, so every screen (Tracks, Albums, Artists, Search, album/artist detail, favorites, playlists, most played, shuffle, Settings track count) follows it without per-screen code. Stored in DataStore, not Room. Hidden tracks are only not shown: no favorite, playlist or play-count row is ever deleted or rewritten because of the filter, and turning the filter off brings everything back exactly as it was.

SCOPE
1. Folder on `Track`: add `folder: String` (a relative folder path, normalized to forward slashes with a trailing slash, e.g. `Music/Recordings/`).
   - API 29+: from `MediaStore.Audio.Media.RELATIVE_PATH`.
   - API 26-28: from `MediaStore.Audio.Media.DATA` (absolute path): drop the file name and the storage-volume prefix (`/storage/emulated/<n>/` or `/storage/<VOLUME-ID>/`, and `/sdcard/` if seen) so both paths produce the same key for the same folder. Put this in a pure, JVM-tested function (e.g. `folderFromDataPath(path)`); null/blank/odd paths give "" (root), never a crash.
   - Add the right column to the projection per `Build.VERSION.SDK_INT`. Keep `toTrack`/`TrackColumns` testable on the JVM as they are now (inject the SDK level or pass the column choice in, your call, state it).
   - Default value for `folder` in the data class (e.g. "") so existing test fixtures keep compiling.
2. Filter settings in `PreferencesRepository` (DataStore, `sonata_prefs`):
   - `minDurationSeconds: Flow<Int>`, default 30, setter. 0 means off.
   - `excludedFolders: Flow<Set<String>>`, default empty, setters to add and remove one folder (a `stringSetPreferencesKey` is fine).
   - Ideally one combined `libraryFilter: Flow<LibraryFilter>` (data class with both values) so the repository subscribes to one flow.
3. `MediaLibraryRepository`:
   - Keep exactly ONE MediaStore query and ONE `ContentObserver` (the existing shared flow). Expose the unfiltered list as `allTracks()` and make `tracks()` the filtered one: the shared list combined with the filter flow. The filter flow comes in through the constructor (a `Flow<LibraryFilter>`, default "no filter" so tests and other callers stay simple), not by reading DataStore inside the repository. Dispatcher injection for the `combine` (hard rule). The filtered flow should be shared too (same `shareIn` settings), so N screens do not run N filters.
   - Pure function `applyLibraryFilter(tracks, filter)`: a track is hidden when `minDurationSeconds > 0 && durationMs > 0 && durationMs < minDurationSeconds * 1000`, or when its `folder` equals an excluded folder or is inside one (prefix match on whole path segments: excluding `Music/Rec/` hides `Music/Rec/2024/` but not `Music/Records/`). Tracks with an unknown duration (`durationMs <= 0`) are NOT hidden by the length filter.
   - Changing the filter re-emits immediately (no re-query needed, it is a combine).
   - `albums()`, `artists()`, `tracksForAlbum()`, `tracksForArtist()` keep deriving from the filtered `tracks()`.
4. Callers that look a track up by id for something already playing switch to `allTracks()`, so a playing track that the filter hides still works: `MainActivity` Now Playing "more" lookup (around line 538) and `QueueViewModel` (line ~43). Everything that lists tracks keeps `tracks()`. Cold-start restore keeps what it does today (a hidden track in the saved queue is simply not restored; see assumptions).
5. Wire it in the Application/`MainActivity` where `MediaLibraryRepository` is constructed: pass `PreferencesRepository.libraryFilter`.
6. No UI in this slice. With the default of 30 s, short tracks are hidden as soon as this ships; that is what Fadli asked for (the Settings controls follow in i50-b, same Friday).

TESTS (test-writer first)
- `folderFromDataPath`: emulated storage, SD card volume, file in volume root, null/blank, backslash-free normal paths.
- `applyLibraryFilter`: length threshold (just under, equal, over), 0 = off, unknown duration kept, exact folder, subfolder, sibling-with-same-prefix not hidden, both filters together, empty filter returns the list unchanged.
- `PreferencesRepository` (temp-file DataStore like the existing test): defaults 30 and empty, round trips, add/remove folder.
- `MediaLibraryRepository`: changing the filter flow re-emits a filtered list without a second query; `allTracks()` stays unfiltered; one query for several subscribers still holds.
- Favorites/playlists: a test that a favorite/playlist entry for a hidden track is still in the DAO after filtering and reappears when the filter is cleared (resolution goes through `tracks()`, nothing is deleted).

DONE MEANS
- Filter applied in one place, one MediaStore query, `ci` green, no Room change, no new dependency.
- `docs/status/i50-a.md` says plainly: the API 26-28 `DATA` path and the API 29+ `RELATIVE_PATH` path are only unit-tested against fake cursors; which one Fadli's phone uses and whether real folder values look as expected cannot be verified without a device.
- ROADMAP: tick the i50-a line. One line in docs/ARCHITECTURE.md (data layer): `tracks()` is the filtered library, `allTracks()` the raw one; new screens use `tracks()`.
- PR body: `Refs #50` (i50-b closes the issue), `## Catatan rilis` in Indonesian, e.g. "Lagu yang lebih pendek dari 30 detik (pesan suara, rekaman) tidak lagi tampil di library. Pengaturannya menyusul."

ASSUMPTIONS (PM)
- Unknown duration (0) is kept visible: a real song with broken metadata is worse to lose than a voice note to see.
- Excluding a folder also excludes its subfolders.
- A hidden track that is in the saved queue is not restored on cold start; a track already playing keeps playing.
- Favorites and playlists show only visible tracks (Fadli: "lagu hanya tidak tampil"); their stored rows are untouched. The playlist song count on the add-to-list sheet keeps counting stored entries, as today.
