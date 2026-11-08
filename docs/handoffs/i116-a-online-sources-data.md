Slice: i116-a
Branch: claude/i116-a-online-sources-data
Issue: #116 (Fadli, "Sumber online opsional dan cover album dari Cover Art Archive"). PR body: `Refs #116` (i116-c closes the issue).
Depends on: nothing (master at Room v5).
Besar (new feature, INTERNET permission, Room schema change): Friday rule applies.
Gate: the automated gate in docs/WORKFLOW.md. Real API matching, speed and offline behaviour can only be judged on Fadli's phone: say so in the status file.

I116-A ONLINE SOURCES, DATA LAYER (no UI yet)

WHAT FADLI WANTS
Album art for albums that have no embedded art, fetched from MusicBrainz (match) and the Cover Art Archive (image), strictly opt-in. This is the ONLY network feature in Sonata (PRD, "Online sources"). This slice builds everything below the UI: settings values, the HTTP client, the album matcher, the cache tables and files, the background queue and "clear online data". i116-b adds the Settings rows and shows the art; i116-c adds per-album actions, backup and README.

FIXED RULES (from the issue, not negotiable)
- Switch "Online sources", default OFF. While it is off, NOTHING here makes a request and nothing cached is shown (the app behaves exactly as today). "Wi-Fi only", default ON.
- Official APIs only: MusicBrainz web service v2 (JSON) to match, Cover Art Archive for the image (the 500 px thumbnail). No other source, no scraping.
- Match per ALBUM, never per track. Below the confidence threshold: no art. "Not found" is cached too.
- MusicBrainz at most 1 request per second, process-wide (one limiter shared by every caller, including i117-a later).
- Never write to the music files. Images live in the app's cache dir.
- Network work never on the main thread and never on the cold-start path. Every failure is silent (no toast, snackbar or dialog); offline the app works as today.

PM DECISIONS
1. No new dependency. Use `java.net.HttpURLConnection` for both MusicBrainz (JSON, parsed with `org.json` as `data/backup/BackupJson.kt` already does) and the CAA image download (write the bytes to a file). The downloaded file is then loaded by Coil as a plain `File`, which core Coil already supports, so the Coil network module (`coil-network-okhttp`) is NOT needed. If you find a concrete reason it is needed after all, use `io.coil-kt.coil3:coil-network-okhttp` at the same version as `coil` (3.3.0) and state the reason and the OkHttp version it pulls in, in the PR and status file.
2. Permissions: add `android.permission.INTERNET` and `android.permission.ACCESS_NETWORK_STATE` (the second is needed to tell Wi-Fi from mobile data; both are normal permissions, no prompt). Update `OpenSourceLicenses` only if a dependency changes (it should not).
3. User-Agent on every request: `Sonata/<versionName> ( https://github.com/akusoo )`. Fadli chose his public GitHub profile URL (#116 comment). Never his email. Read the version from the existing app-version source (`ui/settings/AppVersion.kt` / `PackageVersionProvider`), or pass it in; keep one function `onlineUserAgent(versionName)` and test it.
4. Network gate, one pure function: allowed = switch on AND (not wifiOnly OR on an unmetered/Wi-Fi network). Checked before every request, not once per queue run. No network: the queue waits; it retries when the app next becomes active or the network returns (a `ConnectivityManager` callback is fine), never in a tight loop.
5. Album key: one pure function `onlineAlbumKey(albumTitle, albumArtist)` = lowercase, trimmed, whitespace collapsed, joined by a separator, from `Album.title` and the album's primary artist (the same artist `deriveAlbums` shows). Not the MediaStore album id (it can change on rescan). Albums with no title, "Unknown"/`<unknown>` title or no artist are never queried.
6. Matching (pure, test-first with recorded JSON in `app/src/test/resources/musicbrainz/`): query `/ws/2/release/?query=release:"<title>" AND artist:"<artist>"&fmt=json&limit=10` (escape Lucene special characters). A release is a candidate only when ALL hold:
   - MusicBrainz `score` >= 90;
   - normalized title equal (lowercase, punctuation and spaces folded; a trailing edition suffix in brackets such as "(Deluxe Edition)" or "[Remastered]" may be ignored on either side; write the exact rule down and test it);
   - some credited artist name equal after the same normalization;
   - local track count of the album <= the release's track count (local albums are often incomplete; a release with fewer tracks than we hold is wrong);
   - the release has front art (`cover-art-archive.front == true`).
   Order candidates: exact track count first, then higher score, then the earliest date. Best candidate wins; no candidate = NOT_FOUND. Keep up to 8 candidates' release ids for i116-c's "change cover". When in doubt (two candidates from different release groups with the same rank), NOT_FOUND: Fadli prefers no cover to a wrong one.
7. Image: `https://coverartarchive.org/release/<mbid>/front-500` (follows redirects; HttpURLConnection does not follow cross-protocol redirects, handle the redirect yourself). Save as `cacheDir/online-art/<sha1(albumKey)>.jpg` written to a temp file then renamed. Any non-200 or failure: treat as a temporary error (not NOT_FOUND), retry later with backoff.
8. Room v5 -> v6, new table `online_album_art` (AutoMigration, schema JSON exported, migration test in `SonataDatabaseMigrationTest` that keeps favorites, playlists, ratings, play counts and listens): `albumKey` (PK), `status` (FOUND, NOT_FOUND, REMOVED; REMOVED is used by i116-c), `releaseId` (nullable), `releaseGroupId` (nullable, i117-a reuses it), `candidateIds` (nullable, comma-joined), `fetchedAt`. The image path is derived from the key, not stored. NOT_FOUND rows are retried after 90 days (one constant); FOUND and REMOVED are never re-queried automatically.
9. Queue (`data/online/OnlineArtQueue` or similar, constructed in `SonataApplication` like the other repositories, app-scoped coroutine on an injected dispatcher): a priority queue of album keys, one in flight at a time. `requestVisible(album)` puts an album at the front (i116-b calls it when a tile with no embedded art is shown, newest request first). After the visible requests, a low-priority sweep walks the rest of the library, one album at a time, but only albums whose embedded art is missing (probe through the same thumbnail path as `AlbumArtFetcher` at a small size, off the main thread) and that have no row yet. The sweep starts at the earliest 10 s after app start, so cold start is untouched. It stops as soon as the gate (decision 4) says no. In-process only (no WorkManager, not in deps); work left over continues on the next app start.
10. "Clear online data": one repository function that deletes every `online_album_art` row (REMOVED rows included; i116-c decides whether REMOVED survives, see there) and the whole `online-art` folder. i117-a will extend the same function. Turning the switch OFF does not delete anything; it only stops requests and hides the data (i116-b).
11. Preferences in `PreferencesRepository` (DataStore): `onlineSourcesEnabled` (false), `onlineWifiOnly` (true), `onlineExplainerShown` (false, for i116-b). Exposed as flows like the other settings. Not part of the backup in this slice.
12. Licence check (docs only, in this PR): read https://musicbrainz.org/doc/About/Data_License and the Cover Art Archive pages and write the result in `docs/ARCHITECTURE.md` under a new "Online sources" section: what licence the MusicBrainz match data has, what the CAA says about image rights, and what that means for an APK Fadli also gives to friends (personal, non-commercial). The session may read these pages with its own web tool; the app itself still only calls the two APIs.

SCOPE
- test-writer first: album key, title/artist normalization, candidate filter and ordering (from recorded JSON: exact match, edition suffix, wrong artist, fewer tracks, no front art, ambiguous tie, empty result), network gate, user agent, rate limiter (injected clock: two calls within 1 s wait), NOT_FOUND retry age, migration test.
- playback-engineer for the client, queue, Room and wiring (concurrency and lifecycle sensitive).
- Docs: `docs/ARCHITECTURE.md` "Online sources" section (module, queue, gate, cache, licence result).

NOT IN THIS SLICE
Settings UI, showing the art, change/remove cover, backup, README. No genre work (i117-a).

DONE MEANS
- All new logic covered by JVM tests on recorded responses; no test hits the network.
- With the switch off (the default), no request is made and nothing new runs at start (state how you checked: for example a test on the gate plus a look at what `SonataApplication.onCreate` starts).
- `ci` green; status file lists what only a phone can show (real matches, speed, offline, Wi-Fi only).
