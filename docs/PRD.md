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
- **Aesthetic**: always dark, no light mode — one considered visual world
  instead of two. Editorial, glass-surfaced UI in the neighborhood of Apple
  Music (blurred/translucent surfaces, serif display type for track titles,
  a single restrained accent color) but with its own identity, not a clone —
  reference mockup: https://claude.ai/artifact/HEZasgYLvZTKSw4rrGvbEt. Comfortable,
  spacious layout over dense lists. Motion is expressive and springy, not a
  linear fade — most visible in the mini-player → Now Playing expansion.
  Real attention to empty states and typography, not just "Material
  components dropped on a screen." Accessibility is not optional even though
  there's one user — that's what `design:accessibility-review` is for.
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
- Playlists: create, rename, delete, add/remove tracks, reorder.
- Favorites/liked songs.
- Always-dark theming (no light mode, no Material You dynamic color) — editorial/glass visual identity, see Design principles above.
- Album art loading with in-memory + disk caching (no jank on scroll).

## Phase 2+ (post-MVP, roughly in priority order)

- Sleep timer.
- Playback speed control.
- Gapless playback & crossfade.
- Folder-browsing view (for people who organize by folder, not tags).
- Tag/metadata editing (title/artist/album/art) for files with messy tags.
- Lyrics display (embedded lyrics tags, then `.lrc` sidecar files).
- Home screen widget (mini-player + play/pause/skip).
- Android Auto support.
- Equalizer / audio effects (bass boost, reverb presets).
- Playlist import/export (`.m3u`) for backup.

## Explicitly out of scope

- Streaming service integration (Spotify/YouTube Music/etc.) — local files only.
- Online metadata/album-art fetching, unless explicitly revisited later as an
  opt-in.
- Accounts, sign-in, multi-user profiles.
- Ads, in-app purchases, analytics/telemetry.
- iOS or any non-Android platform.

## Success looks like

The owner reaches for Sonata over every other player because it opens
faster, looks better, and has exactly the features they use — nothing they
have to scroll past to get to play/pause.
