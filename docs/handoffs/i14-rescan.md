Slice: i14
Branch: claude/i14-rescan
Issue: #14 (Fadli, "Tombol pindai ulang perpustakaan")
Depends on: nothing on master. Listed after 3c-14 in ROADMAP so it runs after it on a Friday (both touch the library screen and `data/library/`); it does not need 3c-14's changes.
Gate: the automated gate in docs/WORKFLOW.md. Fadli checks the release on his phone.

i14 RESCAN LIBRARY

BACKGROUND
When Fadli copies new songs onto the phone, they do not show up until Android's media scanner indexes them on its own schedule, and there is no way to ask for it. `MediaLibraryRepository.tracks()` already re-queries whenever the MediaStore audio collection changes (its `ContentObserver`), so the missing piece is only the trigger: ask the system scanner to scan the music folder, and let the existing flow refresh the list. 3c-1/2 deliberately left the Library empty state's "rescan library" button out because no such action existed (docs/status/3c-1-2.md); this slice adds it.

SCOPE
1. A rescan trigger in the data layer, new file `data/library/LibraryRescanner.kt` (or a clearly separate method if it reads better; your call, state it).
   - Scans the public Music folder (`Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MUSIC)`) through `MediaScannerConnection.scanFile(context, paths, null, callback)`. No other folders (assumption below).
   - Paths: walk the folder and pass the audio files you find (by extension: mp3, m4a, aac, flac, ogg, opus, wav). If the walk finds nothing or cannot list the folder (e.g. scoped storage on API 29), pass the folder path itself. Check `minSdk 26` behaviour of both.
   - `suspend fun rescan(): RescanResult` that returns when the scanner has called back for every path, with a timeout (around 30 s) so the UI can never get stuck "scanning". Return at least: how many paths were sent, and whether it finished or timed out. Runs on the injected IO dispatcher.
   - Wrap the Android call behind a small injectable function/interface so the logic is JVM-testable (same reason `MediaLibraryRepository` takes its `Handler` as a parameter).
   - Do NOT add a MediaStore query. The list refreshes through the existing shared `tracks()` flow and its `ContentObserver` (Fadli asked for this explicitly). No new permission, no network, no new dependency, no Room change.
2. ViewModel: `LibraryViewModel` (the one behind the Tracks tab and the sort sheet) gets `rescan()` and exposes whether a scan is running plus a one-shot result for the feedback message. A second `rescan()` while one is running is ignored.
3. UI, two entry points:
   - Library empty state (Tracks tab, the non-favorites "No tracks found" branch): `EmptyState` gets `actionLabel` "rescan library" (lowercase, the board's label) and `onAction` = rescan. Do the same on the Albums and Artists empty states, they show the same condition.
   - Sort & Filter sheet (`ui/sheets/SortFilterSheet.kt`): one row at the bottom, below the existing sections, labelled "rescan library", styled like the sheet's other action rows (`SheetParts.kt`). Tapping it closes the sheet and starts the scan. 48dp touch target.
   - Feedback: a short transient message (snackbar, reuse the existing snackbar pattern in `MainActivity.kt` if one fits, otherwise a Library-level `SnackbarHost`): "scanning your library…" when it starts, then "library updated" when it finishes, or "scan took too long, try again" on timeout. English strings in `strings.xml` like the rest of the app. While a scan runs the actions are disabled (or ignored), not duplicated.
4. When the Settings screen (issue #15) exists, the same action can be linked from there. Not in this slice.

TESTS (test-writer first)
- Rescanner: sends the found audio files; falls back to the folder path when nothing is found; returns only after every callback; times out instead of hanging; empty/missing folder does not crash.
- ViewModel: rescan sets running -> done with the right result; a second call while running is ignored; timeout result surfaces as the timeout message.
- Screenshots: record new baselines for the Tracks empty state with the button and the Sort & Filter sheet with the new row, and look at them.

DONE MEANS
- Both entry points exist, the feedback shows, no new MediaStore query, `ci` green, screenshots reviewed.
- `docs/status/i14.md` says plainly what needs a device: whether the system scanner really picks up newly copied files on Fadli's phone, and how long it takes. No session can verify that.
- ROADMAP: tick the i14 line and add the "Autonomous changes" line for #14. Update the ROADMAP note "rescan is automatic through the MediaStore ContentObserver" (Phase 3c, Decisions) to say a manual rescan now exists. If `LibraryRescanner` is a new data-layer piece, one line about it in docs/ARCHITECTURE.md.
- PR body: `Closes #14`, `## Catatan rilis` in Indonesian (e.g. "Tombol 'rescan library' di Library kosong dan di menu Urut & Filter untuk memindai lagu baru.").

ASSUMPTIONS (PM)
- Only the public Music folder is scanned. Files copied somewhere else (e.g. Download) are not covered; easy to widen later if Fadli asks.
- English UI labels, like every other string in the app.
- besar because it is a new feature with a data-layer piece; one slice is enough.
