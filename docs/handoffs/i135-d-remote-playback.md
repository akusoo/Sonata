Slice: i135-d
Branch: claude/i135-d-remote-playback
Issue: #135. Last slice: PR body uses `Closes #135`.
Depends on: i135-c.
Gate: the automated gate in docs/WORKFLOW.md. No Room change. `androidx.media3:media3-datasource` and `media3-database` are already on the classpath through `media3-exoplayer`; if you reference their classes directly, add them to `gradle/libs.versions.toml` at the SAME `media3` version (1.5.1) and state that in the PR and status file (not a new library, only an explicit declaration). Changes the playback setup: say so in the PR.

I135-D STREAMING PLAYBACK AND CACHE

BACKGROUND
Issue #135, PRD "Own music server". Remote songs are in the library with `contentUri = sonata-remote://song/<remoteId>` (i135-c). This slice plays them through the existing `PlaybackService` (MediaSessionService, unchanged architecture), caches what was played, and finishes the leftovers.

SCOPE
1. Data source (`playback/`): build ExoPlayer with a `DefaultMediaSourceFactory` whose data source is `ResolvingDataSource` over `CacheDataSource` over `DefaultDataSource` (which keeps `content://` local playback working unchanged). The resolver turns `sonata-remote://song/<id>` into the real `stream` URL with fresh auth params at load time, picking the quality from the CURRENT network (unmetered -> ORIGINAL; metered -> `remoteMobileQuality`). Credentials never appear in a `MediaItem`, the session, the notification or logs.
2. Cache: one `SimpleCache` (app singleton, `cacheDir/remote-audio/`, `StandaloneDatabaseProvider`, `LeastRecentlyUsedCacheEvictor` 1 GB). Custom `CacheKeyFactory`: `remote:<remoteId>:<quality>` (NOT the URL, which changes with every salt; otherwise nothing is ever reused). Local `content://` items bypass the cache (`FLAG_IGNORE_CACHE_ON_ERROR` is not enough: route only `sonata-remote` through the cache). Implement i135-b's cache size/clear interface and i135-c's `isFullyCached(remoteId)` (any quality key fully cached, using the cached content length from `ContentMetadata`). Playing from cache while the server is unreachable must work.
3. Wake mode: `WAKE_MODE_NETWORK` while the current item is remote, `WAKE_MODE_LOCAL` otherwise (`setWakeMode` on media item transition), so local playback does not hold a Wi-Fi lock.
4. Errors: a remote item that fails to load (network, 401, 404) is skipped silently to the next playable item, like a missing local file today; the server state goes UNREACHABLE/AUTH_FAILED as appropriate. No error dialog.
5. ReplayGain: when the stream has no ReplayGain tags (transcoded Opus often loses them), use the server values carried on the `Track` (i135-c) through `MediaItem` extras or the existing `ReplayGainInfo` path. Tags in the stream still win when present.
6. Notification and lock screen art for remote songs: set `artworkUri` to the cached cover file from i135-c (a `content://` URI through the existing approach, or `artworkData` bytes for the current item only) when available; otherwise no art. Never the authenticated getCoverArt URL.
7. Leftovers:
   - M3U export skips remote songs and counts them in the existing "not exported"/skipped message; M3U import matches remote songs by artist + title through the existing `M3uMatcher` path (they are in the library list it receives).
   - Backup: format unchanged. Check that `BackupTrackMatcher` matches remote songs by title/artist/duration on restore (add a test with a remote track in the library); fix only if it does not.
   - README privacy section: describe the Remote library (off by default, only the user's own server, what is sent).
8. Docs: extend the ARCHITECTURE "Remote library" section (data source chain, cache key rule, wake mode rule, error rule).

TESTS (test-writer first)
- Resolver: remote URI -> stream URL with auth and the right quality per network; non-remote URIs untouched; no credentials in the MediaItem.
- Cache key factory: same key for different salts, different key per quality.
- `isFullyCached` with a fake cache; wake mode choice per item; skip-on-error policy; ReplayGain fallback order (stream tags, then server values, then none).
- M3U export skip count; backup restore matches a remote track.

DONE MEANS
- `ci` green.
- `docs/status/i135-d.md` says plainly what needs Fadli's phone and server: real streaming on Wi-Fi and mobile data, Opus transcoding on his Navidrome, playback with the screen off, cache reuse and offline play of cached songs, notification art, seeking in a stream. Fadli checks the first release with a backup made first.
- ROADMAP tick of i135-d and of the parent line. `## Catatan rilis` e.g. "Lagu dari server Navidrome bisa diputar, juga saat layar mati. Lagu yang sudah diputar disimpan di cache dan tidak diunduh ulang."
