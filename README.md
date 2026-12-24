# Sonata

Pemutar musik lokal untuk Android, khusus pemakaian pribadi: cepat, tanpa iklan, tanpa akun. Tanpa internet kecuali fitur opsional **Online sources** dinyalakan di Settings (mati secara default; lihat [Privacy](#privacy-and-non-goals)).

Sonata is a local music/MP3 player for Android, built for one person's own library. It is judged on two things: it is **fast** (cold start, scrolling, playback response) and it is **considered** (one deliberate visual identity, deliberate motion). Single user, no accounts, no cloud, no monetization.

## Screenshots

These are the Roborazzi baselines rendered on the JVM (not photos of a phone), taken from `app/src/test/screenshots/`.

| Library | Albums | Now Playing | Search |
|---|---|---|---|
| ![Library tracks](app/src/test/screenshots/library_tracks.png) | ![Library albums](app/src/test/screenshots/library_albums.png) | ![Now Playing](app/src/test/screenshots/now_playing_playing.png) | ![Search](app/src/test/screenshots/search_with_results.png) |

| Queue | Settings | Genres | Lists |
|---|---|---|---|
| ![Queue](app/src/test/screenshots/queue_history_above_now_playing.png) | ![Settings](app/src/test/screenshots/settings_screen.png) | ![Genres](app/src/test/screenshots/library_genres.png) | ![Lists](app/src/test/screenshots/lists_auto_section_with_playlists.png) |

Mini-player (cropped from the Roborazzi baseline, `app/src/test/screenshots/mini_player_short_title.png`):

![Mini-player](docs/images/mini_player.png)

## Features

Built and ticked in [`docs/ROADMAP.md`](docs/ROADMAP.md):

- Local library scan through `MediaStore`: songs, albums, artists; album and artist detail screens.
- Library browsing with sort (title, artist, album, date added, duration, rating), filter (favorites, minimum rating) and live search across the library. Sub-tabs Tracks, Albums, Artists, Genres and Folders, with genre and folder detail screens; swipe left or right to move between sub-tabs.
- Now Playing: cover art, transport controls, scrub bar, a `more` menu for the track, and a queue view with reorder, jump to item, play next, add to queue. The Queue screen shows HISTORY above the playing song (five newest rows, older ones by scrolling; tap one to replay it).
- Persistent mini-player on every screen, expandable to Now Playing.
- Background playback through a Media3 `MediaSessionService`: survives closing the app, media notification, lockscreen controls.
- Swipe down on Now Playing to go back.
- Shuffle (including smart shuffle that fills Up Next, follows the playing song and learns your habits; strict, balanced or free in Settings), repeat off/one/all, play history that can be replayed.
- Playlists: create, rename, delete, add/remove tracks, reorder, pin to the top of the Playlists screen. Import and export as `.m3u`.
- Auto collections on Lists: recently added, never played, most played.
- Favorites, shown as a small heart on track rows, and a 1-5 star rating per track.
- Listening history, with a newspaper-style "edition" stats page (week, month, year, all time) and an "On this day" strip on Tracks.
- ReplayGain volume normalization (off, track or album).
- Auto-play when headphones connect (an opt-in setting; see its note in Settings for the limit).
- Online sources (opt-in, Settings → Online, off by default, Wi-Fi only by default): album art for albums that have no art of their own, from MusicBrainz and the Cover Art Archive. On an album's `more` menu you can change its cover (pick one of the other matches, shown as halftone thumbnails) or remove the online cover; removed covers stay removed. "Clear online data" deletes the downloaded art and the lookup records. See [Privacy](#privacy-and-non-goals).
- Settings screen: Audio (volume normalization, smart shuffle, headset auto-play, a link to Android's system equalizer), Library (minimum track length, excluded folders, listening history, rescan library), Data (backup and restore to one `.json` file), Online (Online sources, Wi-Fi only, clear online data), About (app version and build, track count, "Salin info perangkat"), and offline open-source licenses. A rescan button also appears on the empty Library states and in the Sort & Filter sheet.
- A local crash report shown once on the next start, with copy; nothing is sent anywhere.
- Most-played ordering, and the last-played state restored on cold start.
- Album art loading with in-memory and disk caching (Coil).

Not built yet (see the open items in [`docs/ROADMAP.md`](docs/ROADMAP.md) and "Phase 2+" in [`docs/PRD.md`](docs/PRD.md)): sleep timer, playback speed, gapless playback and crossfade, tag editing, lyrics, home screen widget, Android Auto, an in-app equalizer (the system one is linked from Settings).

## Design

**Concept C ("Deconstructed")**, in a light and a dark theme with the same roles: warm newsprint ground, near-black ink for type and art, and a single shock-pink accent (`#FF2F6B`) spent only as a line, underline or "tape", never a fill and never text. Text and icons that need the accent use accent-strong `#BE0038` (`#FF5C85` in dark). Archivo Black for big titles, Archivo for names, labels, buttons and body text, JetBrains Mono only for data (times, counts, dates, sizes, paths). Settings → Theme is Light / Dark / System (default Light); there is no dynamic color (Material You). The launcher icon is "S misprinted" (adaptive and themed), and the splash uses the same icon. Sentence case, no ghost words, halftone artwork, text-underline navigation, expressive spring motion. Rationale in [`docs/PRD.md`](docs/PRD.md#design-principles), design source in [`docs/design/identity-2026-11/README.md`](docs/design/identity-2026-11/README.md).

## Install on your phone

Requires Android 8.0 or newer (`minSdk 26`).

Every merged change is built into a signed APK and published as a GitHub Release by the [`release.yml`](.github/workflows/release.yml) workflow. Add this repository (`akusoo/Sonata`) to [Obtainium](https://github.com/ImranR98/Obtainium) as a GitHub source and it will install and update from those releases.

### Updates

Every release is also mirrored to the public, APK-only repository [`akusoo/Sonata-releases`](https://github.com/akusoo/Sonata-releases) (same tag, same APK, same notes). That is the address for Obtainium and for friends who test builds: it needs no token, and the source repository can stay private.

**Do not uninstall Sonata or try to roll back to an older release.** Android refuses to install an older version over a newer one unless the app is uninstalled, and uninstalling deletes your favorites and playlists. A broken release is fixed by a newer release. See "Hard rules" in [`docs/WORKFLOW.md`](docs/WORKFLOW.md).

## Build from source

You need a JDK, the Android SDK with platform 36 (`compileSdk`/`targetSdk` 36), and the checked-in Gradle wrapper (Gradle 9.4.1). Open the folder in Android Studio and let it sync, or use the command line:

```sh
./gradlew assembleDebug              # compile the app
./gradlew testDebugUnitTest          # unit tests, including JVM Room migration tests
./gradlew verifyRoborazziDebug       # screenshot tests against app/src/test/screenshots/
./gradlew recordRoborazziDebug       # re-record baselines after an intended UI change, then look at the PNGs
```

Exactly what the `ci` check runs:

```sh
./gradlew testDebugUnitTest assembleDebug assembleRelease lintDebug verifyRoborazziDebug
```

Release signing and version come from environment or Gradle properties only (`SONATA_KEYSTORE_*`, `-PsonataVersionCode`, `-PsonataVersionName`), so a local `assembleRelease` is unsigned. No keystore is in the repo.

## Tech stack

Versions are pinned in [`gradle/libs.versions.toml`](gradle/libs.versions.toml).

- Kotlin 2.2.10, Android Gradle Plugin 9.2.1, KSP
- Jetpack Compose (BOM 2026.02.01), Material 3, Navigation Compose
- Media3 1.5.1 (`ExoPlayer`, `MediaSessionService`)
- Room 2.8.5 for playlists, favorites, ratings and listening history (database version 5), DataStore for preferences
- Coil 3.3.0 for album art, Kotlin coroutines and Flow
- Tests: JUnit, MockK, Turbine, Truth, Robolectric, Roborazzi

## Documentation

- [`docs/PRD.md`](docs/PRD.md): product scope, feature list, non-goals.
- [`docs/ARCHITECTURE.md`](docs/ARCHITECTURE.md): module layout, playback and data design, performance rules.
- [`docs/ROADMAP.md`](docs/ROADMAP.md): phased task breakdown and the list of autonomous changes.
- [`docs/CONVENTIONS.md`](docs/CONVENTIONS.md): code style, naming, test-driven development.
- [`docs/WORKFLOW.md`](docs/WORKFLOW.md): how development runs, quality gate, hard rules.
- [`CLAUDE.md`](CLAUDE.md): instructions for Claude Code sessions working in this repo.

Source lives under `app/src/main/java/com/fadhli/sonata/` (`data`, `playback`, `ui`).

## How development works

Development is fully autonomous. The owner only uses the app and reports bugs and wishes as GitHub Issues, in Indonesian or English.

1. A new issue starts a PM session that triages it, writes a plan, and labels it `siap-kecil` (small) or `siap-besar` (big, worked on Fridays).
2. The label starts an engineer session that works test-first on a `claude/<id>-<name>` branch and opens a pull request.
3. The `ci` check must be green and the code review must have no blockers. Then the `automerge` workflow merges the PR; sessions never merge or push to master themselves.
4. The merge triggers `release.yml`, which publishes a signed APK that Obtainium picks up.

To stop everything, create `docs/PAUSE` on master or label any open issue `pause`.

## Privacy and non-goals

Sonata has no ads, accounts, analytics or telemetry, and it reads the local library only. **It makes no network calls unless you switch on "Online sources"** in Settings → Online. That switch is **off by default**, and "Wi-Fi only" is on by default. Nothing is fetched until you turn it on, and turning it off stops all requests (it deletes nothing; "Clear online data" does that).

When Online sources is on, Sonata looks up albums that have no cover art of their own, by album title and artist name only:

- **MusicBrainz** (`musicbrainz.org`): a search for the album title and artist name, then a lookup of the matched release to see whether it has a front cover.
- **Cover Art Archive** (`coverartarchive.org`): the front image of the matched release. The archive may send the download on to its image host (archive.org).
- **Genres for untagged albums** are fetched from MusicBrainz too (the matched album's, or its artist's when the match is unique), by the same album title and artist name; they only fill songs that have no genre tag and are never written into your files.

Each request carries the album title and artist name, plus your phone's IP address and a User-Agent that names Sonata, its version and its project page. Songs, file names and paths, playlists, favorites, ratings and listening history are never sent. Downloaded covers stay in the app's cache on your phone, are shown only next to albums you already own, and are never written into your music files.

Backups do not include downloaded covers or lookup records. They do include the list of albums whose online cover you removed, so a restore keeps those decisions.

Out of scope by design: streaming services, any online source other than MusicBrainz and the Cover Art Archive, multi-user profiles, and any non-Android platform (see "Explicitly out of scope" in [`docs/PRD.md`](docs/PRD.md)).
