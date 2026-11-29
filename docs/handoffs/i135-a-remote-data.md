Slice: i135-a
Branch: claude/i135-a-remote-data
Issue: #135 (Fadli, "Streaming dari server musik sendiri (Navidrome/Subsonic)"). Not the last slice: PR body uses `Refs #135`.
Depends on: nothing (master at Room v7).
Besar (new feature, Room schema change, new network host): Friday rule applies.
Gate: the automated gate in docs/WORKFLOW.md. No new dependency. Real server behaviour can only be judged on Fadli's phone against his Navidrome: say so in the status file.

I135-A REMOTE LIBRARY, DATA LAYER (no UI yet)

WHAT FADLI WANTS
Play songs from his own Navidrome server (Subsonic API + OpenSubsonic extensions) next to the local files, opt-in, off by default. Read the issue body: its "Catatan teknis" are Fadli's own analysis and are part of this plan unless a PM decision below says otherwise. This slice builds everything below the UI: preferences and credentials, the Subsonic client, the Room catalog with stable ids, the sync and the reachability state. i135-b adds Settings, i135-c shows remote songs in the library, i135-d plays them.

FIXED RULES (from the issue, not negotiable)
- Switch "Remote library", default OFF. While it is off, NOTHING here makes a request (the app behaves exactly as today).
- Requests go only to the base URL Fadli typed. No telemetry, no other host. Every failure is silent.
- The password is never sent in clear: Subsonic token auth, `u`, `t = md5(password + s)`, `s` a fresh random salt per request (at least 6 chars, hex), `v=1.16.1`, `c=sonata`, `f=json`. MD5 through `MessageDigest`.
- Network work never on the main thread and never on the cold-start path.

PM DECISIONS
1. Package `data/remote/`. HTTP through the existing `OnlineHttpClient` (reuse it; add a constructor parameter or method only if needed, keep the MusicBrainz/updater paths unchanged) and `org.json`. User-Agent: the existing `onlineUserAgent(versionName)`.
2. Base URL: Fadli enters e.g. `https://<host>.ts.net:8443/<key>`. Normalize (trim, drop trailing `/`), require `https://` (reject `http://` with a validation result, i135-b shows it; no network security config). Endpoint URL = base + `/rest/<name>.view?` + auth params + endpoint params, all URL-encoded. One pure function builds it; test it. Never log a full URL (it carries the token); log at most the endpoint name.
3. Credentials: `serverUrl`, `serverUsername` in `PreferencesRepository` (DataStore). The password is encrypted with an AES/GCM key in the Android Keystore (alias `sonata_server_password`, no new dependency) and the ciphertext + IV are stored in DataStore. If decryption fails (for example after Android auto-backup restored DataStore onto a new phone without the Keystore key), treat it as "no password" and report state `NEEDS_PASSWORD`; never crash. Keep the Keystore code behind a small `SecretCipher` interface so the rest is JVM-testable with a fake. Server settings and credentials are NOT part of Sonata's backup file.
4. Other preferences: `remoteLibraryEnabled` (false), `remoteExplainerShown` (false, for i135-b), `remoteMobileQuality` (SMALLER default, ORIGINAL; used by i135-d), `remoteLastSyncAt`, `remoteLastSyncResult` (OK with song count, AUTH_FAILED, UNREACHABLE, SERVER_ERROR).
5. Client (`SubsonicApi` interface + HttpURLConnection implementation): `ping()` -> OK / AUTH_FAILED (Subsonic error code 40/41/44) / UNREACHABLE / SERVER_ERROR; `songsPage(offset, count)` via `search3` with `query=""`, `songCount=500`, `songOffset`, `artistCount=0`, `albumCount=0`. Before relying on empty-query `search3`, the engineer checks Navidrome's docs/source (it is documented to return all songs for an empty query); if that is not true, page through `getAlbumList2?type=alphabeticalByName` + `getAlbum` instead and say so in the status file. Builders (no request) for `getCoverArt?id=&size=` and `stream?id=` (`format=opus&maxBitRate=128` for SMALLER, no params for ORIGINAL), used by i135-c/d. Parse the `subsonic-response` envelope (`status`, `error.code`) once. `scrobble` is NOT used (Sonata's own listening history covers it).
6. Song fields kept (parse defensively, every field optional except `id`, `title`): `id`, `title`, `artist`, `album`, `albumId`, `coverArt`, `duration` (seconds -> ms), `track`, `discNumber`, `year`, `genre`, `suffix`, `bitRate`, `size`, `created` (ISO date -> epoch seconds, the "date added"), OpenSubsonic `replayGain` (`trackGain`, `albumGain`, `trackPeak`, `albumPeak`), OpenSubsonic `artists[]` names when present (else split `artist` with the existing `splitArtists`).
7. Room v7 -> v8, new table `remote_track` (AutoMigration, schema JSON exported, migration test in `SonataDatabaseMigrationTest` that keeps favorites, playlists, ratings, play counts, listens, online art and online genre rows):
   - `id` INTEGER PK, always NEGATIVE, assigned once per `remoteId` and never reused or changed (new id = `min(min(id), 0) - 1`, inside a transaction). This is the id every existing feature (favorites, playlists, ratings, listens, play counts, smart shuffle) stores, so it must stay stable across syncs, URL changes and app restarts.
   - `remoteId` TEXT unique index; the song fields from decision 6; `lastSeenAt`; `missing` (boolean).
   - Rows are never deleted by a sync: a song not returned by a complete sync gets `missing = 1` (hidden by i135-c), and returns with the same id if it comes back. Only a successful COMPLETE sync (all pages fetched) may mark rows missing; a partial or failed sync changes no `missing` flag.
8. Sync (`RemoteLibrarySync`, constructed in `SonataApplication` like the other repositories, app-scoped coroutine on an injected dispatcher, injected clock): runs when the switch is on and credentials are complete: once per app start, at the earliest 10 s after start (same as the online-art sweep, cold start untouched), and on `refresh()` (i135-b). One sync at a time (a second call joins the running one). Pages of 500, upserts per page in a transaction. Stores `remoteLastSyncAt`/`remoteLastSyncResult`. Mobile data allowed (the catalog is small JSON).
9. Reachability: `RemoteServerState` as a `StateFlow` (OFF, NOT_CONFIGURED, NEEDS_PASSWORD, REACHABLE, UNREACHABLE, AUTH_FAILED), updated by every ping/sync result and by a `ConnectivityManager` callback (the existing `OnlineNetworkMonitor` may be reused): network lost -> UNREACHABLE; network back -> one ping. Never a polling loop.
10. Docs: `docs/ARCHITECTURE.md` new section "Remote library (i135, `data/remote/`)": the one host, token auth, encrypted password, the stable negative id rule, the never-delete/missing rule, sync triggers, silent failure, and that `remote_track` is a deliberate exception to "do not cache the library" (the server is not on the phone, so the catalog must be).

TESTS (test-writer first, no test hits the network)
- URL building: normalization, https required, encoding, auth params present, token = md5(password + salt) for a fixed salt, no password in the URL.
- Envelope parsing and song parsing on recorded JSON in `app/src/test/resources/subsonic/` (ping ok, ping wrong password error 40, search3 page with OpenSubsonic fields, page without them, empty page, malformed).
- Id assignment: new songs get decreasing negative ids, an existing `remoteId` keeps its id, ids are never reused after `missing`.
- Sync with a fake API: paging stops on a short page, complete sync marks missing, failed page marks nothing missing, switch off = zero API calls, one sync at a time.
- Credential store with a fake `SecretCipher`, including decryption failure -> NEEDS_PASSWORD.
- Migration 7 -> 8.

NOT IN THIS SLICE
Settings UI, showing remote songs, covers, playback, cache.

DONE MEANS
- `ci` green. With the switch off (default) no request is made and nothing new runs at start (state how you checked).
- `docs/status/i135-a.md` lists what only a phone + Fadli's server can show (real auth, real catalog size and sync time, Keystore on his device).
- ROADMAP tick of i135-a. `## Catatan rilis` e.g. "Persiapan fitur server musik sendiri (belum terlihat di aplikasi)."

ASSUMPTIONS (PM)
- One server per phone. Family members each enter their own account on their own phone; no account switching in Sonata.
- Changing the URL (for example a new Funnel key) keeps the catalog and ids, since Navidrome song ids do not depend on the URL. Pointing at a different server simply marks the old songs missing on the next complete sync.
