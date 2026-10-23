Slice: i55-b
Branch: claude/i55-b-m3u-ui
Issue: #55 (Fadli, "Impor dan ekspor playlist .m3u")
Depends on: i55-a.
Gate: the automated gate in docs/WORKFLOW.md. Fadli checks the release on his phone.

i55-b M3U IMPORT AND EXPORT, UI

BACKGROUND
i55-a built the parser, writer, matcher and `M3uImporter`/exporter. This slice adds the two entry points, the system file picker and the preview/confirm dialogs. Files are picked through the Storage Access Framework (`ActivityResultContracts.CreateDocument` / `OpenDocument`), so no storage permission, no network and no new dependency.

SCOPE
1. Export: Playlist overflow sheet (`ui/sheets/PlaylistOverflowSheet.kt`) gets one row "export .m3u", after "rename" and before "delete", styled like the other `SheetActionRow`s. It closes the sheet and opens the system "save as" picker with the file name `<playlist name>.m3u` (characters `/\:*?"<>|` replaced by `_`) and mime `audio/x-mpegurl`. Writing happens off the main thread (exporter on IO). Snackbar after: "exported N songs" (plurals) or "couldn't save the file". An empty playlist shows "playlist is empty" and opens no picker. The same sheet is used from the Lists screen and from Playlist detail, so both get it.
2. Import: on the Lists screen, a second underline link "import .m3u" next to (or under, if it does not fit at 360dp) the existing "+ new playlist" link. It opens the system "open" picker with mime types `audio/x-mpegurl`, `audio/mpegurl`, `application/vnd.apple.mpegurl` (not `.pls`, a different format), plus `application/octet-stream` and `text/plain` because many file managers label .m3u that way. Reading the bytes and `M3uImporter.preview` run on IO with the loader state if it takes more than a moment.
3. Preview dialog (built on `ConfirmationDialog` / the existing dialog components, no new visual language): title "import playlist", an `UnderlineTextField` with the name (prefilled from the file name, editable, blank not allowed), then two lines: "N songs found" and "M not found" (plurals). When M > 0, a "show" toggle lists the not-found lines (first 20, then "+K more"), scrollable. Buttons: "import" and "cancel". Nothing is written before "import".
   - N = 0: no import button, the dialog says "no songs from this file are on your phone" with "close".
4. Name conflict: when "import" is pressed and a playlist with that name already exists (i55-a's lookup), a second dialog: "a playlist named "<name>" already exists" with three choices: "replace" (calls `save(REPLACE)`, which swaps its songs and keeps its name and pin), "keep both" (saves as new with the name `<name> (2)`, `(3)`, … first free one), "cancel" (back to the preview). Replace is the only path that changes an existing playlist and it needs that explicit tap (Fadli: no overwrite without confirmation).
5. After saving: snackbar "imported N songs into <name>" and the Lists screen shows the playlist (it is a normal playlist from then on: rename, reorder, pin, delete all work).
6. ViewModel: a small `M3uViewModel` (or extend `PlaylistsViewModel`; your call, state it) owning the preview state, the conflict state and one-shot snackbar messages, so the dialogs are JVM-testable. `MainActivity` only hosts the launchers and passes the `Uri`'s bytes / output stream through. Watch the file-overlap rule: this slice touches `MainActivity`, `PlaylistsScreen`, `PlaylistOverflowSheet`, `strings.xml`; it runs alone.
7. English strings in `strings.xml` like the rest of the app, plurals where a number is shown. 48dp touch targets. Accent rules from WORKFLOW hard rules.

TESTS (test-writer first)
- ViewModel: preview state from a picked file; blank name blocks import; N = 0 state; import with no conflict creates and emits the snackbar; conflict → replace calls REPLACE; conflict → keep both picks the first free "(n)" name; cancel writes nothing; export of an empty playlist emits "playlist is empty" without asking for a file; export failure emits the error message.
- File name sanitizing (pure function).
- Screenshots (record, then LOOK): overflow sheet with the new row; Lists header with both links at 360dp width; preview dialog with some not found and the list expanded; N = 0 dialog; conflict dialog.

DONE MEANS
- Export and import work end to end in JVM tests and screenshots, `ci` green, no new permission, no network, no new dependency, no Room schema change.
- `docs/status/i55-b.md` says plainly what needs the phone: the system pickers themselves, whether Fadli's file manager offers .m3u files under these mime types, and whether other apps (e.g. the one he exports from) read Sonata's exported file. No session can verify those.
- ROADMAP: tick the i55-b line, tick the Phase 4 "Playlist import/export (`.m3u`)" parent line, add the "Autonomous changes" line for #55.
- PR body: `Closes #55`, `## Catatan rilis`, e.g. "Playlist bisa diekspor ke file .m3u (menu ⋯ playlist) dan file .m3u dari app lain bisa diimpor (tautan 'import .m3u' di Lists). Sebelum menyimpan, kamu lihat berapa lagu yang cocok dan yang tidak ditemukan."

ASSUMPTIONS (PM)
- Export is one playlist at a time (from its menu); no "export all".
- Import entry sits on the Lists screen, not in Settings, because it is about playlists; the separate full backup (docs/issue-drafts.md item 1) will live in Settings.
- Replacing keeps the playlist's name and pin; only its songs change.
