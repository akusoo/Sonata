# Sonata

Pemutar musik lokal untuk Android, khusus pemakaian pribadi: cepat, tanpa iklan, tanpa akun, tanpa internet.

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
- Settings screen, in sections: Audio (volume normalization, smart shuffle, headset auto-play, a link to Android's system equalizer), Library (minimum track length, excluded folders, listening history, rescan library), Data (backup and restore to one `.json` file) and About (app version and build, track count, "Salin info perangkat", offline open-source licenses). A rescan button also appears on the empty Library states and in the Sort & Filter sheet.
- A local crash report shown once on the next start, with copy; nothing is sent anywhere.
- Most-played ordering, and the last-played state restored on cold start.
- Album art loading with in-memory and disk caching (Coil).

Not built yet (see the open items in [`docs/ROADMAP.md`](docs/ROADMAP.md) and "Phase 2+" in [`docs/PRD.md`](docs/PRD.md)): sleep timer, playback speed, gapless playback and crossfade, tag editing, lyrics, home screen widget, Android Auto, an in-app equalizer (the system one is linked from Settings).

## Design

One fixed light identity, **Concept C ("Deconstructed")**: warm newsprint ground, near-black ink for type and art, and a single shock-pink accent (`#FF2F6B`) spent only as a line, underline or "tape", never a fill. Text and icons that need contrast use `#CF003C`. Archivo Black for display type, JetBrains Mono for everything else. Halftone artwork, text-underline navigation, expressive spring motion. There is no light/dark toggle and no dynamic color. Full rationale in [`docs/PRD.md`](docs/PRD.md#design-principles).

## Install on your phone

Requires Android 8.0 or newer (`minSdk 26`).

Every merged change is built into a signed APK and published as a GitHub Release by the [`release.yml`](.github/workflows/release.yml) workflow. Add this repository (`akusoo/Sonata`) to [Obtainium](https://github.com/ImranR98/Obtainium) as a GitHub source and it will install and update from those releases.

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

Sonata reads the local library only. It makes no network calls, and has no ads, accounts, analytics or telemetry. Out of scope by design: streaming services, online metadata or art fetching, multi-user profiles, and any non-Android platform (see "Explicitly out of scope" in [`docs/PRD.md`](docs/PRD.md)).
