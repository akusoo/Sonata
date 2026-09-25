Slice: 3c-D
Branch: worktree-data-prep
Commit: 53364ff8d743e17e6cff6642ff048fce09a124ec
Status: ready-for-review
Updated: 2026-09-21

Summary: Data and playback pieces for the later 3c screens; nothing is visible in the app and no screen calls the new code. Added `PlaybackController.addToQueue` and `clearQueue`, a `TrackDetailsReader`, a sort-direction preference with a REVERSED sort, and the album/artist/track fields (year, representative track, duration).

Files changed:
- `playback/PlaybackController.kt`: `addToQueue(track)`, `clearQueue()`, pure helpers `addToQueueInsertIndex` and `clearQueueRanges`.
- `data/library/TrackDetailsReader.kt` (new): `TrackDetails`, `TrackDetailsReader.read`, pure helpers `joinRelativePathAndDisplayName`, `normalizePositiveInt`, `assembleTrackDetails`.
- `data/prefs/PreferencesRepository.kt`: `sortDirection` flow and `setSortDirection`, one new DataStore key (`sort_direction`), no other key touched.
- `ui/library/SortOrder.kt` (exception 1): `enum SortDirection { DEFAULT, REVERSED }`.
- `ui/library/LibraryViewModel.kt` (exception 2): `sortAndFilterTracks(..., direction = DEFAULT)` applies `comparator.reversed()` when REVERSED. Not wired into the ViewModel's combine, the UI state or any screen.
- `data/model/Track.kt` (`year: Int? = null`, last parameter), `Album.kt` (`representativeTrackId`, `representativeTrackUri`, `durationMs`, `year`), `Artist.kt` (`representativeTrackId`, `representativeTrackUri`, `durationMs`), all with defaults after the existing parameters.
- `data/library/MediaLibraryRepository.kt`: YEAR in the projection and `TrackColumns`, `yearOrNull`, and `deriveAlbums`/`deriveArtists` fill the new fields. List ordering is unchanged.
- Tests: `PlaybackControllerTest`, `PreferencesRepositoryTest`, `LibraryViewModelTest`, `MediaLibraryRepositoryMappingTest` extended; `TrackDetailsReaderTest` (unit, new); `androidTest/.../data/library/TrackDetailsReaderTest.kt` (new, instrumented).
- Not touched: `MiniPlayer.kt`, any screen, Room (no schema change, no migration), `docs/ROADMAP.md`, `docs/handoffs/`, dependencies.

Tests: written first. `0450330` (queue helpers, sort direction) and `bde79d1` (reader, album/artist/year) hold the tests with the logic stubbed (`TODO()`), and I confirmed they failed for the right reason (NotImplementedError; 21 in the first stage). Caveat on history: the first test-writer run implemented some logic while "stubbing" (the queue helpers, the sort-direction preference, the REVERSED comparator), so those tests never failed as delivered. I temporarily reverted those implementations to stubs, re-ran (21 failed), committed that state as `0450330`, then restored the implementations in `b7590f1`. The ARTIST/ALBUM/DATE_ADDED reversed-sort tests were added in `b7590f1`, after the implementation. `./gradlew testDebugUnitTest assembleDebug compileDebugAndroidTestKotlin` (JAVA_HOME = Android Studio JBR): BUILD SUCCESSFUL, 491 unit tests, 0 failures, 0 errors. The two "no-ops safely before connect()" controller tests also pass against the stub (the guard returns first); they are regression guards only.

Verified on an emulator or device: nothing. Headless session, no emulator.
Not verified (needs Fadli's device):
- Queue: `addToQueue` on an empty queue starts playback and otherwise appends at the end; `clearQueue` from the start, middle and end keeps the current track playing at its position; next and previous still work afterwards; the persisted queue after a kill and relaunch is only the current track.
- Reader: real MIME, size, date and path on API 29+; whether bitrate and sample rate exist per format (MP3 often omits `KEY_BIT_RATE`, so expect a null bitrate for many MP3s); a track whose file was deleted (stale MediaStore row) does not crash; the API 26 to 28 `DATA` path cannot be tried on a modern device.
- `androidTest/.../TrackDetailsReaderTest` compiles but was not run.
- Regression gate: play something; next and previous work; the library loads and sorts as before; `year` reads for tracks with and without a year tag; album and artist lists look unchanged.

Findings the handoff asked for:
- Shuffle order for `addToQueue` (Media3 1.5.1, default shuffle order, `PlaybackService` sets no custom one): `DefaultShuffleOrder.cloneAndInsert` picks the slot with `random.nextInt(shuffled.length + 1)`. With shuffle on, an appended item lands at a uniformly random position in the play order, including before the current track and after the last one. So "add to queue" does not mean "plays last" while shuffling. `playNext` behaves the same way today. The queue UI wording in 3c-3/3c-5c should account for this. With shuffle off it is at the end, as intended.
- Persistence: `playerListener.onEvents` reacts to `EVENT_TIMELINE_CHANGED`, which both `addMediaItem` and `removeMediaItems` trigger, so the queue changes are recorded. `clearQueue` makes two removals and so two writes; DataStore serializes them and the last one wins. The shuffle order itself is never persisted (existing behavior), so a restored queue re-shuffles.
- `clearQueue` removes the tail then the head by physical window index. Removing non-current items keeps the current window and position and raises no position discontinuity (read from Media3 1.5.1's `removeMediaItemsInternal`).

Deviations from the handoff, with the reason:
- The placeholder JVM test `read returns TrackDetails with device-only data` was deleted: it can never pass on the JVM (unmocked `Uri.parse`, `Log.w`), and the handoff says the query and extractor are device-only. Replaced by the instrumented test above (missing track returns nulls and keeps the track's date added instead of crashing).
- `Uri.EMPTY` defaults (per the handoff) are null in JVM unit tests (android.jar stubs), so constructing an `Album` or `Artist` without the new arguments in a unit test throws a NullPointerException. `deriveAlbums`/`deriveArtists` always pass the real track URI, so nothing in the app or the current tests hits it. A later test that builds an `Album` or `Artist` fixture directly must pass `representativeTrackUri` (a `mockk<Uri>()`, as the track tests do).
- `sortAndFilterTracks` REVERSED uses `comparator.reversed()` as specified, so the `thenBy { id }` tie-break flips too (equal titles come out in descending id). Say if a stable id order is wanted instead.
- Artist representative track: it is the first album's representative among the artist's own tracks, so on a compilation it can differ from that album's own representative track (album tile art). If two of an artist's albums have identical titles, the lower album id wins, so the result is deterministic. Representative-track title tie-break is case-insensitive. Both are my calls where the spec was silent.
- `TrackDetails.path` is volume-relative on API 29+ (`RELATIVE_PATH` + `DISPLAY_NAME`) and absolute below that (`DATA`). The 3c-3 UI should not assume one form.

Adjacent problems noticed:
- The Track Info board's hero line ("tempo, key, FLAC 24/96") needs a design decision: tempo and key are not in MediaStore and bit depth is not reliably available. Not attempted, as the handoff said.
- Media3 removals use cached controller state, so a track transition landing between reading the index and the command could target the wrong window. Inherent to the controller API; `removeFromQueue` has the same window.
- `addToQueueInsertIndex` takes `currentMediaItemIndex` but never uses it (spec-shaped like `playNextInsertIndex`); kept, and the compiler may warn.
- `MediaLibraryRepositoryMappingTest` does not assert `representativeTrackUri`, null-track-number-last ordering or the artist tie-breaks; the ids and sums are covered.
- `clearQueueRanges` tests and the controller have no end-to-end test (needs a real `MediaController`, the documented class limitation).
