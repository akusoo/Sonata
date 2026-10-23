Slice: i54-b
Branch: claude/i54-b-browse-by-folder
Issue: #54. PR body: `Closes #54` (last slice).
Depends on: i54-a (same files: `LibrarySubTabRow.kt`, `LibraryScreen.kt`, `MainActivity.kt`, `Routes.kt`) and i50-a (it adds `Track.folder`, from RELATIVE_PATH on API 29+ and DATA on API 26-28). If i50-a has not merged, this slice does not start.
Gate: the automated gate in docs/WORKFLOW.md. Fadli checks the release on his phone.

I54-B BROWSE BY FOLDER

WHAT FADLI WANTS
A folder view: browse songs per folder, for music organized by folder rather than tags. PRD Phase 2+ "Folder-browsing view". No network, no Room change, no new dependency.

PART 1 — DATA (test-writer first, then playback-engineer or top level)
- Reuse `Track.folder` from i50-a (relative path, forward slashes, trailing slash, "" = storage root). Do not read RELATIVE_PATH/DATA a second way.
- New `data/model/Folder.kt`: `path` (the key), `name` (last path segment, "" for root), `parentPath`, `trackCount`, `durationMs`, `representativeTrackId`, `representativeTrackUri`. `id` = stable synthetic id from the path (same FNV helper as i54-a) for the route.
- `MediaLibraryRepository.folders(): Flow<List<Folder>>` derived from `tracks()` (the filtered list, so folders excluded by i50 do not show), one entry per folder that DIRECTLY holds songs, sorted by path case-insensitive (so a folder and its subfolders sit together). `tracksForFolder(folderId)`: only the songs directly in it, sorted by album title, album id, track number, title, id (`ARTIST_TRACK_ORDER`).

PART 2 — UI (ui-implementer)
- `LibraryTab.FOLDERS` after `GENRES` (label "folders", TalkBack "Folders"). The scrollable tab row from i54-a must handle five tabs; check it at 390dp and 1.3x.
- FOLDERS tab: a flat list (no drilling into a tree), one `LedgerRow` per folder: title = folder name ("storage root" for ""), secondary = parent path (dimmed, ellipsized at the START so the end of the path stays visible) and "N tracks". Leading icon: a new `SonataIcons.Folder` (24x24, 2px stroke, same feather style as the set; only `FolderOff` exists today), not art; 48dp row target. Empty state like the other tabs with the rescan action. No sort icon.
- Folder detail: route `folderDetail/{folderId}`, `ScreenHeader.Back`, title = folder name, the full relative path under it, ghost word in the existing style (suggestion "FOLDER"), `headerForRoute` extended and tested. Body = the genre/artist detail pattern from i54-a: play all / shuffle, `LedgerTrackRow` list, tap plays the folder from that track and opens Now Playing. Unknown id -> the existing not-found pattern.

TESTS (test-writer first)
- `deriveFolders`: grouping, counts, name/parent split (nested, top level, root ""), sort order, excluded folders absent when the filter hides them.
- `tracksForFolder`: only direct songs (a subfolder's songs are not included), order, unknown id -> empty.
- `headerForRoute` for the folder route.
- Screenshots: FOLDERS tab at 390dp 1x and 1.3x (long path ellipsized), folder detail. Look at them yourself.

DONE MEANS
- Library has a folders tab; every folder with songs is listed once; tapping opens and plays its songs; folders hidden by the i50 filter do not appear.
- `ci` green; `docs/status/i54-b.md` says plainly that real folder paths on Fadli's phone (and the API 26-28 DATA path) can only be checked on the device.
- ROADMAP: tick i54-b. PR `## Catatan rilis`, e.g. "Library punya tab baru: folders. Lihat dan putar lagu per folder."

ASSUMPTIONS (PM, 2026-10-23)
- A flat list of folders with songs, not a tree you drill into: one tap to the songs, and the path shows where it is. A tree can come later if Fadli wants it.
- A folder's screen shows only its own songs, not its subfolders' (subfolders have their own row right below it).
- Songs in a folder are ordered by album and track number, not by file name (there is no file-name column in the shared query; adding one is a separate change).
