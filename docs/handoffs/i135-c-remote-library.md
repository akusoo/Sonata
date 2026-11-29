Slice: i135-c
Branch: claude/i135-c-remote-library
Issue: #135. Not the last slice: PR body uses `Refs #135`.
Depends on: i135-a (i135-b is not needed technically, but Fadli can only switch it on once i135-b is in).
Gate: the automated gate in docs/WORKFLOW.md. No Room change, no new dependency (no `coil-network`: covers are downloaded through `OnlineHttpClient` into a file cache, as Online sources does).

I135-C REMOTE SONGS IN THE LIBRARY

BACKGROUND
Issue #135, PRD "Own music server". `remote_track` (i135-a) holds the server catalog with stable negative ids. This slice makes those songs part of the one library every screen already reads, so favorites, ratings, playlists, history, statistics, smart shuffle and search work without per-feature changes. Playback of remote songs is i135-d: in this slice a remote song in the queue may fail to play; that is acceptable only because the switch is off by default and both slices land in the same Friday run. If i135-d is blocked, i135-c must not make remote songs tappable for playback: gate `play` on a constant flipped by i135-d.

SCOPE
1. `Track` gets `source: TrackSource = LOCAL` (enum LOCAL, REMOTE) and, for remote songs, `remoteId`, `coverArtId` and `replayGain` (the server values, nullable; used by i135-d). For a remote song: `id` = the negative `remote_track.id`, `contentUri` = `sonata-remote://song/<remoteId>` (a stable, credential-free URI; i135-d resolves it to the real stream URL at load time), `albumArtUri` = `Uri.EMPTY`, `folder` = "", `fileName` = "", `dataPath` = "", `dateAddedSeconds` = server `created`, `genreSource` = FILE when the server has a genre.
2. Merge (pure function `mergeLibraries(local: List<Track>, remote: List<Track>): List<Track>`, test-first):
   - Remote songs only when `remoteLibraryEnabled` is on and `missing` is false. Switch off -> output identical to today (tested).
   - Dedup: a remote song is dropped when a local song has the same normalized title and normalized primary artist (the normalization `BackupTrackMatcher` uses) and a duration within 2000 ms. The local file wins.
   - Albums: a remote song whose `onlineAlbumKey(album, album artist)` equals a local album's key takes that local `albumId`, so a partly local album is ONE album. Otherwise its `albumId` is a stable negative id derived from the server `albumId` (first 8 bytes of SHA-1, sign bit set; collisions with negative values only, never with MediaStore ids). `artistId`: same rule from the artist name.
3. `MediaLibraryRepository.allTracks()/tracks()` become the merge of the MediaStore flow and a Room flow of `remote_track` gated by the switch, combined on an injected dispatcher (dispatcher injection rule). Everything derived (albums, artists, genres, search, collections, stats, smart shuffle signals, on this day) follows automatically; check each one compiles and its tests pass, do not special-case them. The library filter's minimum length applies to remote songs; excluded folders do not.
4. Exclusions: `deriveFolders` and folder browsing ignore REMOTE (no "" root folder full of server songs); rescan stays MediaStore-only; the Online sources art queue and genre fill skip REMOTE (the server has its own covers and genres); the track info sheet hides file fields (path, file name, folder, size on disk) for remote songs and shows "Source: Server" plus format/bitrate from the server.
5. Unavailable state: a remote song is unavailable when `RemoteServerState` is not REACHABLE and the song is not fully cached (`isFullyCached(remoteId)` behind an interface; returns false until i135-d implements it). Unavailable rows use the existing disabled/muted row style (ink-soft, no new color), are not playable (tap does nothing or shows the existing snackbar style with "Server not reachable"), and are skipped by smart shuffle and auto-advance. Never an error dialog.
6. Covers: `AlbumArtModel` gets an optional remote target (`coverArtId`). `AlbumArtFetcher` for remote songs downloads `getCoverArt?id=<coverArtId>&size=<px>` (size bucketed to 300 or 600 to keep the cache small) through `OnlineHttpClient` into `cacheDir/remote-art/<sha1(coverArtId)>-<size>.jpg` (temp file then rename), then decodes it like an online-art file; halftone unchanged. Download only while the switch is on and the server is REACHABLE; failure = placeholder, silent, retried on a later bind (not in a loop). "Clear stream cache" (i135-b) and "Forget server" also delete `remote-art/`.
7. Docs: extend the ARCHITECTURE "Remote library" section (merge rule, dedup, album ids, exclusions, unavailable rule, cover cache).

TESTS (test-writer first)
- `mergeLibraries`: switch off identical, dedup within/outside 2 s, local wins, missing hidden, shared album id with a local album, stable derived ids, min-length filter applies, folders ignore remote.
- Repository: the merged flow updates when `remote_track` changes and when the switch flips (fake DAO, virtual time).
- Unavailable rule truth table; smart shuffle and auto-advance skip unavailable songs.
- Existing favorites/ratings/playlists tests still pass with a negative id in the fixture (add one case each where cheap).
- Screenshots: Library songs list with a remote song and an unavailable remote song, Album detail of a mixed album, track info sheet of a remote song; light and dark. Look at them.

DONE MEANS
- `ci` green; screenshots looked at.
- `docs/status/i135-c.md`: real catalog size and scroll performance with thousands of remote songs, real covers and the unavailable state when the server drops all need Fadli's phone.
- ROADMAP tick of i135-c. `## Catatan rilis` e.g. "Lagu dari server muncul di Library, Album, Artis, Genre dan Search. Lagu yang ada di HP dan di server tampil sekali."
