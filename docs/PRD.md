# Sonata — Product Requirements

## Vision

A local music/MP3 player for Android that feels fast and considered — the
opposite of the bloated, ad-laden players on the Play Store. Built for one
person's own library, so it can skip everything a general-audience app has
to carry (accounts, ads, monetization, multi-user support, cloud sync).

## Who this is for

Just the owner (Fadli), on their own Android phone(s), running Android 8.0+
(`minSdk 26`). No other users, ever, by design — that's what keeps the scope
small enough to actually finish.

## Design principles

- **Fast**: cold start should feel instant, scrolling a large library must
  stay smooth (no jank on a few thousand tracks), tapping play should respond
  immediately even before art/metadata finishes loading.
- **Aesthetic**: one deliberate visual identity, in a light and a dark theme
  with the same roles — **Concept C ("Deconstructed")**: warm off-white
  newsprint ground (`#E9E6DF` / `#DEDAD0`; dark `#141311` / `#24221E`) with
  near-black ink (`#111111`; dark `#ECE8DF`) for type and art, and a single
  shock-pink accent (`#FF2F6B`) spent only as a line, underline, or "tape" —
  never a fill, never text. Text and icons that need the accent use
  accent-strong `#BE0038` (dark `#FF5C85`). Archivo Black for display type,
  Archivo for names, labels, buttons and body text, JetBrains Mono only for
  data (times, counts, dates, sizes, paths). Settings has Theme = Light /
  Dark / System (default Light); dynamic color (Material You) stays off. The
  launcher icon is "S misprinted" (adaptive and themed), the same as Sonata
  Desktop; the splash uses it too. Design:
  `docs/design/identity-2026-11/README.md`. Halftone-dot artwork with
  torn/cut clip-path edges, print registration marks in the corners,
  text-underline navigation instead of boxed buttons or cards, no offset
  drop-shadows — reference: https://claude.ai/artifact/6SKsunGKuqYY31bPp5tM4r.
  History: Concept C was chosen 2026-09-17 over the "always dark" Concept A;
  the dark theme, Archivo and the new icon came with issue #125 (2026-11-16),
  replacing the earlier "no light/dark toggle", mono-first type and violin icon.
  Comfortable, spacious layout over
  dense lists. Motion is expressive and springy, not a linear fade — most
  visible in the mini-player → Now Playing expansion; exactly how that
  reads against paper/ink/torn-edge visuals (spring/bounce vs. a more
  "flip/tear" physicality) is still open, to be settled in the Phase 3
  motion pass. Real attention to empty states and typography, not just
  "Material components dropped on a screen." Accessibility is not optional
  even though there's one user — that's what `design:accessibility-review`
  is for (verify shock-pink-on-paper and ink-on-paper contrast on real
  screens, not just the mockup).
- **Decent feature set, not maximal**: every feature below earns its place
  because it's something the owner will actually use daily. Resist scope
  creep — check here before adding anything not listed.

## MVP scope ("Solid v1")

- Local library scan via `MediaStore` — songs, albums, artists.
- Library browsing: list/grid by song, album, artist; search; sort (title,
  artist, album, date added, duration) and basic filter.
- Now Playing screen: cover art, transport controls, seek/scrub, queue view.
- Persistent mini-player across all screens, expandable to Now Playing.
- Background playback via Media3 `MediaSessionService`: survives app close,
  shows a media notification, and exposes lockscreen/quick-settings controls.
- Queue management: play next, add to queue, shuffle, repeat (off/one/all).
- Weighted smart shuffle (added 2026-10-23, issue #67): smart shuffle's picks stay connected to the playing track (static genre families, artist and year for untagged songs), favour favorites, high ratings and often-listened songs, skip low-rated and recently heard songs, leave room for unheard songs, learn from listening order and skipped suggestions, and have a strict/balanced/free setting. All on-device: no network, no ML model, no audio analysis.
- Playlists: create, rename, delete, add/remove tracks, reorder.
- Favorites/liked songs.
- Pinned playlists (added 2026-09-20): pin a playlist to surface it as a tile at the top of the Playlists screen; unpin from the tile or the list. Not in the original scope — added at the owner's decision during the Concept C component pass (see `docs/ROADMAP.md`, Phase 3b).
- Concept C ("Deconstructed") theming — light identity plus, since 2026-11-16 (issue #125), a dark theme with the same roles and a Theme choice Light / Dark / System in Settings (no Material You dynamic color): newsprint ground, ink type, shock-pink accent used only as a line/underline. See Design principles above.
- Album art loading with in-memory + disk caching (no jank on scroll).
- Settings screen (added 2026-10-18, issue #15): About (app name, version name and code as installed), Library (track count, rescan), Audio (system equalizer, once it exists), open-source licenses shown offline. Room for Backup (export/import) and Crash log later. Local crash report (added 2026-11-02, issue #97): an uncaught crash leaves one report on the phone (time, Sonata version, phone model, Android version, database version, stack trace without exception messages, so no song titles, playlist names or file paths); the next app start shows it once in a small dialog with a copy button so it can be pasted into a chat by hand. Never sent anywhere by the app (not telemetry), no crash-reporting library. Fadli may hand test builds to a few friends; the app is still built for him alone, with no multi-user features. A Theme choice (Light / Dark / System, issue #125) is the one appearance setting; no toggles for behaviour that is always on. Library filters (added 2026-10-23, issue #50): hide tracks shorter than a minimum length (default 30 s) and tracks in excluded folders, so voice notes and recordings stay out of the library.
- Listening history (added 2026-10-23, issue #52, revised the same day): every play is recorded on the device as raw data (track, start date and time, milliseconds actually listened, track duration, and source: own tap, queue/auto-advance, or smart shuffle). "Listened" (at least 30 seconds or half the track, whichever is shorter) and "skipped" are derived from those numbers, never stored, so the threshold can change without a migration. Foundation for later automatic collections, statistics, recommendations and skip signals. Kept forever, never leaves the phone (this is not analytics/telemetry). The tap-only play counts behind the "most played" strip stay a separate, unchanged signal. When Backup (export/import) is built, its versioned file must include the listening history (all raw fields) and play counts as well as favorites and playlists.
- Auto collections (added 2026-10-23, issue #53): "recently added" (MediaStore date added), "never played" (from the listening history of issue #52) and "most played" as full pages, opened from the Lists screen. Derived from existing data, no extra table.
- Online sources (added 2026-11-08, issues #116 and #117; the in-app updater and the own-server library below are the only other network features): a Settings switch "Online sources", default off, with a one-time explainer of what is sent (artist name, album name and the IP address through an ordinary HTTP request) and to whom (MusicBrainz and the Cover Art Archive); the songs themselves are never sent. "Wi-Fi only" default on, "Clear online data". Fills album covers (500 px, matched per album with a confidence threshold, never overriding embedded art, kept in the app cache and halftoned like other art, change/remove per album) and genres for tracks whose tag is empty (mapped to the smart-shuffle families, unknown genres left empty, never overriding a file tag). Official APIs only, MusicBrainz at most 1 request per second, User-Agent `Sonata/<version> ( https://github.com/akusoo )`. Off means the app behaves exactly as before; every network failure is silent and the app works fully offline.
- In-app updates (added 2026-11-29, issue #133, Fadli chose "check, download and install"): a Settings section "Updates" with a switch "Check for updates" (default on) and a "Check now" row showing the last result. While the switch is on, Sonata asks GitHub at most once a day (on app start) for the latest release of the PUBLIC repo `akusoo/Sonata-releases`, which holds only the signed APKs mirrored by the release workflow; the source repo stays private and no token is ever stored in the app or the repo. A newer version shows one dialog per version with the release notes and "Download & install" / "Later". The APK is downloaded inside the app, checked (same package, same signing certificate as the installed app, higher version) and handed to the Android installer, which always asks for confirmation; Android asks once for "install unknown apps". Same signature, so favorites, playlists and history are kept. What is sent: the IP address and the User-Agent with the Sonata version, nothing about the library. Every network failure is silent. Works for friends' test builds too (same signed APK). Obtainium keeps working against the same public repo. Debug/local builds (versionCode 1) never check.
- Own music server, "Remote library" (added 2026-11-29, issue #135, Fadli's decision): Sonata can also play songs from Fadli's OWN Subsonic-compatible server (Navidrome at home, reachable over HTTPS). Settings section "Server": URL, username, password (stored encrypted on the phone, never sent in clear: Subsonic token auth `md5(password + salt)`), "Test connection", switch "Remote library" (default off), mobile-data stream quality (Original on Wi-Fi always; on mobile data "Smaller" 128 kbps Opus by default or "Original"), refresh, clear stream cache, forget server, and a one-time explainer of what is sent (username, auth token, song/cover ids, the IP address) and where (only the server URL Fadli typed). Off means the app behaves exactly as before and makes no request to the server. The server catalog is synced into Room on app start (not on the cold-start path) and on refresh; remote songs appear with local ones in Library, Albums, Artists, Genres and Search and can be played, favorited, rated, added to playlists, and count in history, statistics and smart shuffle. A song present both locally and on the server (same title, artist and duration within 2 s) is shown once, the local file wins. Played songs are cached on the phone (size-capped) and not downloaded again. When the server can't be reached, remote songs that are not fully cached are shown as unavailable, never as an error; every network failure is silent. Not for remote songs: folder browsing, library filter by folder, rescan, file details, online genre/cover filling. Each phone has its own server settings (family members use their own account on the same server); there are still no accounts in Sonata itself and no multi-user features. Commercial streaming services stay out of scope.

## Phase 2+ (post-MVP, roughly in priority order)

- Sleep timer.
- Playback speed control.
- Gapless playback & crossfade.
- Folder-browsing view (for people who organize by folder, not tags), and browsing by genre (added 2026-10-23, issue #54): genre and folder sub-tabs in Library.
- Tag/metadata editing (title/artist/album/art) for files with messy tags.
- Lyrics display (embedded lyrics tags, then `.lrc` sidecar files).
- Home screen widget (mini-player + play/pause/skip).
- Android Auto support.
- Equalizer / audio effects (bass boost, reverb presets).
- Volume normalization from existing ReplayGain tags (track/album, off by choice in Settings), added 2026-10-23 at the owner's request (issue #49). No loudness analysis of our own yet.
- Listening stats, a newspaper-style "edition" page (added 2026-10-23, issue #59): top tracks, artists and albums, total listening time and busiest day for this week, month, year or all time, computed on the device from the listening history (issue #52). Nothing is stored or sent anywhere (not analytics/telemetry), no sharing or image export.
- "On this day" strip in the Library (songs listened to around today's date in earlier years), added 2026-10-23 at the owner's request (issue #57). Built only on the dated listen history of issue #52; hidden when there is no such history, never filled with sample data.
- Track rating 1-5 stars (added 2026-10-23, issue #66): rated from the track overflow sheet (Now Playing `more`) and the track info sheet, tapping the same star clears it; sort by rating and a minimum-rating filter in Sort & Filter. Separate from favorites, which stay. Stored on the device only, never written to file tags. When Backup (export/import) is built, its versioned file must include ratings too.
- Auto-play when headphones connect (added 2026-10-23, issue #51), limited by choice: a Settings switch (default off) that resumes the current queue when wired/USB/Bluetooth headphones connect, only while the app process is alive. No new permission (no BLUETOOTH_CONNECT), never starts over another app playing or with an empty queue.
- Playlist import/export (`.m3u`) for exchanging playlists with other apps (issue #55): export one playlist, import a file with a found / not-found preview, never overwrite an existing playlist without confirmation. The full backup of favorites and playlists is a separate item.

## Explicitly out of scope

- Streaming service integration (Spotify/YouTube Music/etc.) — local files, plus Fadli's own Subsonic/Navidrome server (issue #135), only.
- Online metadata/album-art fetching, except the opt-in "Online sources"
  feature below (revisited by Fadli on 2026-11-08, issues #116 and #117).
  No other online source, no scraping, no streaming except from the
  user's own server (issue #135, "Remote library"). The in-app updater
  (issue #133) talks to GitHub only and only about Sonata's own releases.
- Accounts, sign-in, multi-user profiles.
- Ads, in-app purchases, analytics/telemetry.
- iOS or any non-Android platform.

## Success looks like

The owner reaches for Sonata over every other player because it opens
faster, looks better, and has exactly the features they use — nothing they
have to scroll past to get to play/pause.
