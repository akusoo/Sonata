Slice: i55-a
Branch: claude/i55-a-m3u-data
Issue: #55 (Fadli, "Impor dan ekspor playlist .m3u")
Depends on: i50-a (it adds `Track.folder` and `MediaLibraryRepository.allTracks()`, which this slice uses). If i50-a is not ticked, this slice does not start.
Gate: the automated gate in docs/WORKFLOW.md. Fadli checks the release on his phone.

i55-a M3U PLAYLIST FORMAT, DATA LAYER

BACKGROUND
Fadli wants to export a playlist to a `.m3u` file and import `.m3u` files made by other apps. This is ONLY for exchanging playlists with other apps; the full backup of favorites and playlists is a separate, not yet filed item (docs/issue-drafts.md, item 1) and is not built here. This slice is the pure logic plus the repository write; slice i55-b adds the buttons, file picker and dialogs. No UI, no network, no new dependency, no Room schema change.

SCOPE
1. File identity on `Track`: add `fileName: String` (MediaStore `DISPLAY_NAME`, default "" so fixtures keep compiling) next to i50-a's `folder`. Add the column to the projection (it exists on API 26+). Also keep (or derive) an absolute path for export: `DATA` when it is non-blank (still populated on API 29+, deprecated but readable for audio), else `/storage/emulated/0/` + `folder` + `fileName`. Put the derivation in a pure function. Still ONE MediaStore query.
2. New package `data/m3u/` (pure Kotlin, JVM-tested):
   - `M3uWriter`: `fun write(tracks: List<Track>): String`. Extended M3U: first line `#EXTM3U`, then per track `#EXTINF:<seconds>,<artist> - <title>` and the absolute path line. `\n` line endings, UTF-8 (the caller writes bytes as UTF-8, no BOM). Seconds = durationMs / 1000 rounded down, `-1` when unknown.
   - `M3uParser`: `fun parse(text: String): List<M3uEntry>` where `M3uEntry(path: String, extTitle: String?, extArtist: String?, durationSeconds: Int?)`. Must handle: UTF-8 BOM at the start; `\r\n`, `\n` and `\r`; blank lines; comment lines (`#...`) other than `#EXTINF` ignored; `#EXTINF` with or without `artist - title` (split on the FIRST " - "); missing `#EXTM3U` header (plain M3U); `file://` URIs (percent-decoded, `file:///storage/...` → `/storage/...`); Windows paths (backslashes → `/`, drive letter `C:` kept only for matching as a normal segment); relative paths (`song.mp3`, `Album/song.mp3`, `../Music/song.mp3`, `./song.mp3`); `http(s)://` lines are skipped and counted as not found (never fetched). Decoding bytes: the caller decodes as UTF-8; if the bytes are not valid UTF-8, fall back to ISO-8859-1 (Windows playlists often are). Put that decision in a pure function (`decodeM3uBytes(bytes): String`) and test it.
   - `M3uMatcher`: `fun match(entries: List<M3uEntry>, library: List<Track>): M3uMatchResult` with `matched: List<Track>` (in file order, duplicates removed, first occurrence kept) and `notFound: List<String>` (the original path line, or file name, for display) plus `duplicates: Int`. Matching per entry, first hit wins:
     a. path-suffix match: normalize both sides (lowercase, `/`, drop `.`/`..`/empty segments and the storage-volume prefix like i50-a's `folderFromDataPath`), then pick the library track whose `folder + fileName` shares the LONGEST run of trailing segments with the entry, at least the file name; if two tracks tie on the longest run, go to c.
     b. (covered by a: a bare file name is a one-segment suffix.)
     c. tie-break / fallback: `#EXTINF` artist + title equal (case-insensitive, trimmed) to exactly one of the candidates (or, when nothing matched by file name at all, to exactly one track in the library). Otherwise not found.
     Build the lookup maps once (by lowercase file name), not a scan per entry: a 2000-line file against a 10 000-track library must stay fast (state a rough timing from a JVM test in the status file).
3. Library to match against: `MediaLibraryRepository.allTracks()` (unfiltered), so a track hidden by i50's filter still matches and stays in the playlist rows; it is only hidden from view, as #50 promised.
4. `PlaylistRepository`:
   - `suspend fun importPlaylist(name: String, trackIds: List<Long>): Long` creates a new playlist with those tracks in that order, in ONE `@Transaction` (DAO method), positions 0..n-1.
   - `suspend fun replacePlaylistTracks(playlistId: Long, trackIds: List<Long>)` removes every row of that playlist and inserts the new ones in order, in ONE `@Transaction`. Only i55-b calls it, and only after Fadli confirmed "replace". The playlist row itself (name, pin, createdAt) is kept.
   - `suspend fun playlistByName(name: String): PlaylistEntity?` (case-insensitive, trimmed) for i55-b's conflict check, or an equivalent; your call, state it.
   - `suspend fun exportTracks(playlistId: Long): List<Track>` or reuse `playlistTracks(id).first()`; export uses the playlist's resolved tracks in their order. Tracks no longer on the phone are simply not written.
5. A small use-case class tying it together, e.g. `data/m3u/M3uImporter` (`preview(bytes, suggestedName) → ImportPreview(name, matched, notFound, duplicates, existingPlaylistId?)` and `save(preview, mode = NEW | REPLACE)`), with the dispatcher injected (IO). `ImportPreview.name` defaults to the file name without extension. i55-b only talks to this class and a matching exporter (`export(playlistId): ByteArray`).

TESTS (test-writer first, all JVM)
- Parser: every bullet in 2 above, each its own test (BOM, CRLF, CR, no header, EXTINF with/without " - ", title containing " - ", file:// with %20 and UTF-8 %-escapes, backslashes, relative with `..`, http line skipped, Indonesian/Japanese characters survive).
- `decodeM3uBytes`: valid UTF-8 with and without BOM, Latin-1 bytes (e.g. `é` as 0xE9) fall back correctly.
- Writer: header, EXTINF line, unknown duration `-1`, round trip writer → parser → matcher gives back the same tracks in the same order.
- Matcher: absolute path from another phone (`/storage/emulated/0/Music/a.mp3` vs. SD card volume), relative path, bare file name, case differences, same file name in two folders resolved by longer suffix, true tie resolved by EXTINF, true tie without EXTINF → not found, duplicates removed and counted, hidden-by-filter track still matched.
- Repository (Robolectric in-memory Room like the existing DAO tests): import creates playlist with exact order; replace keeps name/pin and swaps tracks atomically; existing other playlists untouched.
- Performance: 2000 entries x 10 000 tracks completes well under a second on the JVM.

DONE MEANS
- All of the above, `ci` green, ONE MediaStore query still, no Room schema change (new DAO methods only), no new dependency, no network.
- `docs/status/i55-a.md`: says plainly that matching is only tested against made-up paths; whether paths written by Fadli's other apps match, and whether `DATA` is populated on his phone, can only be checked on the device (after i55-b ships the buttons).
- ROADMAP: tick the i55-a line. One line in docs/ARCHITECTURE.md (data layer): `data/m3u/` parser/writer/matcher, matches against `allTracks()`.
- PR body: `Refs #55`, `## Catatan rilis`: "Persiapan impor/ekspor playlist .m3u (belum ada tombolnya)."

ASSUMPTIONS (PM)
- Export writes absolute paths (`/storage/emulated/0/Music/...`): the form other Android players read most reliably, wherever the .m3u is saved.
- File extension `.m3u`, encoded UTF-8 (Fadli asked for .m3u; `.m3u8` files are imported too, same parser).
- A playlist holds a track once (Room primary key), so duplicate lines in an imported file are dropped and counted.
- Tracks not found are not stored anywhere; re-importing after copying the missing songs picks them up.
