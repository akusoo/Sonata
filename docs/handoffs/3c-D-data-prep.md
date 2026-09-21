Slice: 3c-D
Worktree: data-prep        (branch worktree-data-prep)
Depends on: none
Parallel with: 3c-0m          (3c-0 is already merged)
Gate: Fadli's short device check of playback (queue actions do not break playback)

3c-D DATA PREP (no UI)

SETUP
Follow docs/WORKFLOW.md. Create a git worktree named data-prep (branch worktree-data-prep) off master. Read CLAUDE.md and the usual docs first. The Phase 3c section of docs/ROADMAP.md is current; this prompt refines the 3c-D entry and wins where they differ.
Do NOT edit docs/ROADMAP.md or docs/handoffs/. 3c-0m (restyles MiniPlayer.kt) may run at the same time. Do not touch MiniPlayer.kt or anything under ui/ except the two tiny, named exceptions under SORT DIRECTION. Write docs/status/3c-D.md from the template when you finish.

GOAL
Add the data and playback pieces that the later screens (3c-3 sheets, 3c-4 Library tabs, 3c-5a/5b/5c detail screens and queue) will need, so those slices are pure UI. Nothing in this slice is visible in the app. No screen calls the new code yet.

1. QUEUE: addToQueue AND clearQueue (playback/PlaybackController.kt)
- addToQueue(track: Track): appends the track to the END of the queue. If nothing is loaded yet, start a fresh queue with just that track (same rule as playNext). No-op if the controller is not connected. Follow the structure of playNext: a small pure internal function for the index decision, unit-tested, and a thin controller method. Appending is always at the physical end (mediaItemCount), which is also the play-order end when shuffle is off; when shuffle is on, say in the status file how the appended item is placed in the shuffled order (Media3's default shuffle order inserts it at a random position; check and report, do not invent behavior).
- clearQueue(): removes every queue item except the current one; the current track keeps playing and keeps its position. If nothing is loaded (mediaItemCount 0) or there is no current item, no-op. Implement it with physical window indices, not play-order indices, so shuffle does not matter: remove everything after the current index first, then everything before it (order matters so the current index does not shift under you). Extract the ranges as a pure internal function, for example clearQueueRanges(currentIndex, itemCount): List<IntRange> or two nullable ranges, with tests: current at the start, middle, end, only item, invalid current index, empty queue. Persist behavior: the existing persistence listener should record the cleared queue; confirm it does and note it.
- Both methods sit next to the existing queue methods and use the same guard style. They cannot be unit-tested end to end (needs a real MediaController, the documented limitation in the class kdoc); the pure helpers are what is tested.

2. TRACK DETAILS READER (new file data/library/TrackDetailsReader.kt)
For the Track Info sheet (3c-3). Model: data class TrackDetails(trackId, mimeType: String?, bitrateBps: Int?, sampleRateHz: Int?, sizeBytes: Long?, dateAddedSeconds: Long, path: String?). A one-shot suspend function read(track: Track): TrackDetails that runs its blocking work on an injected dispatcher (constructor parameter, default Dispatchers.IO), following docs/CONVENTIONS.md dispatcher injection. Sources: MediaStore columns MIME_TYPE, SIZE, DATE_ADDED and the path from RELATIVE_PATH plus DISPLAY_NAME (minSdk is 26: on API below 29 fall back to the deprecated DATA column, guarded by a Build.VERSION check); bitrate and sample rate from MediaExtractor on the track's contentUri (MediaFormat.KEY_BIT_RATE and KEY_SAMPLE_RATE, release the extractor in a finally block; both nullable because tags can lack them). Never crash on a missing or unreadable file: return the fields you could read and null for the rest.
- Put the parsing and assembly in pure internal functions (for example turning raw cursor values into TrackDetails, joining RELATIVE_PATH and DISPLAY_NAME, treating a zero or negative bitrate as null) and unit-test those. The MediaStore query and MediaExtractor calls themselves are device-only; say so in the status file.
- Display formatting (kbps, kHz, MB, dates, the FLAC-style format label) is NOT in this slice; that is UI copy for 3c-3. Keep the raw values.
- Known gap for the design chat, not yours to solve: the Track Info board's hero line ("tempo, key, FLAC 24/96") assumes data the files may not have. Tempo and key are not readable from MediaStore, and bit depth is not reliably available. Do not attempt them. Mention in the status file that the hero line needs a design decision.

3. SORT DIRECTION (data/prefs/PreferencesRepository.kt, plus two tiny UI-file exceptions)
- Add enum SortDirection { DEFAULT, REVERSED } next to SortOrder in ui/library/SortOrder.kt (exception 1). DEFAULT means each SortOrder's natural order exactly as the app sorts today (title, artist and album a to z, duration shortest first, DATE_ADDED newest first). REVERSED flips it. This keeps today's behavior unchanged and lets the 3c-3 sheet word the two options per field ("z to a", "oldest first", and so on).
- PreferencesRepository: val sortDirection: Flow<SortDirection> (default DEFAULT, tolerant of an unknown stored value the same way sortOrder is) and suspend fun setSortDirection(direction). New DataStore key, no other key touched. Extend PreferencesRepositoryTest in the same style (default, round trip, unknown value falls back, other keys unaffected).
- sortAndFilterTracks in ui/library/LibraryViewModel.kt (exception 2): add a direction parameter with a DEFAULT default value and apply it as comparator.reversed() when REVERSED. Existing callers and tests must compile and pass unchanged. Add tests for each SortOrder x REVERSED. Do NOT wire the direction into LibraryViewModel's combine, LibraryUiState or any screen; that happens in 3c-3 and 3c-4. No other UI changes.

4. ALBUM AND ARTIST FIELDS (data/model, data/library/MediaLibraryRepository.kt)
The Albums grid, Artists rows and the album/artist detail headers need: a representative track for the art, a total duration, and for albums a year.
- Track gets year: Int? = null (new default parameter at the END, so no existing constructor call needs to change). Read MediaStore.Audio.Media.YEAR in the projection and TrackColumns; a value of 0 or negative becomes null.
- Album gets: representativeTrackId: Long, representativeTrackUri: Uri, durationMs: Long, year: Int?. Artist gets: representativeTrackId: Long, representativeTrackUri: Uri, durationMs: Long. Give every new field a default value (0L, Uri.EMPTY, null) declared after the existing parameters, so no call site outside data/ has to change; deriveAlbums and deriveArtists fill them in for real. If a default cannot be made to compile without touching a file outside data/ or the tests, stop and write it up in the status file instead of editing UI.
- Rules, all deterministic and unit-tested in MediaLibraryRepositoryMappingTest style: album representative track = the album's lowest track number (nulls last), ties by title then id; album duration = sum of its tracks; album year = the most common non-null year among its tracks, ties to the earliest (null if none). Artist representative track = the representative track of the artist's first album by title (case-insensitive), duration = sum of all the artist's tracks. Existing sort order of the derived lists (by title, by name) must not change.
- Keep art loading in mind: the art composables load from a track's content URI, which is why the representative track is stored, not the legacy albumArtUri.

RULES
- TDD, tests written first, for everything above that has logic. Room: no schema change in this slice, so no migration; if you find you need one, stop and write it up instead.
- Use dispatcher injection anywhere you add flowOn or withContext (TrackDetailsReader).
- Use test-writer first, then implementer, then code-reviewer over the whole diff. Run ./gradlew testDebugUnitTest and ./gradlew assembleDebug with JAVA_HOME set to the Android Studio JBR. All existing tests must keep passing.
- Commit on the worktree branch only. Do not merge and do not touch master.

REPORT (docs/status/3c-D.md)
Files changed, tests added, what you verified versus what needs the phone (queue methods and the reader need a real device), the shuffle-order finding for addToQueue, every deviation with the reason, adjacent problems noticed.

GATE (Fadli's own)
A short check on his phone: play something, confirm playback, next and previous still work, and the app still opens and the library still loads and sorts as before (nothing in this slice is visible, so the risk is regression, not looks). No TalkBack needed. Nothing merges before that.
