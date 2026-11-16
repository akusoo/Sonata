# Android in the 2026-11 identity (design handoff)

Date: 2026-11-16. Source: the design chat ("mandor"), from the Sonata Desktop design work.
Status: design only. Nothing in `app/` changes in the PR that adds this folder. The PM plans the work from this file (see the issue that links it); the engineer builds it.

Sonata Desktop was redesigned in November 2026 on top of Concept C. Fadli decided on 16 Nov 2026 that the phone app follows it:

1. Type: same as desktop. Archivo Black for screen titles, Archivo for names, labels, buttons and body text, JetBrains Mono only for data (times, counts, dates, sizes, paths, section labels).
2. Dark theme: added, same tokens as desktop. Settings gets Theme: Light, Dark, System.
3. App icon: "S misprinted", the same icon as desktop. It replaces the violin icon from 3c-10.

This changes one line in `docs/PRD.md`: the Aesthetic principle says there is no light/dark toggle. That is now Fadli's decision the other way (dark theme with a toggle). Dynamic color (Material You wallpaper colors) stays off.

## What is in this folder

| Path | What |
|---|---|
| `boards/png/` | 19 phone boards at 2x (390×844 dp frames, some taller). The visual source of truth for this change. |
| `boards/html/` | The same boards as HTML, linked to each other. They load the fonts from Google Fonts for preview only; the app bundles its fonts. |
| `tokens/sonata-tokens.json`, `.css` | Desktop token export, light and dark. Colors, spacing, type, motion. |
| `motion-desktop.md` | Desktop motion spec. The phone uses the same character; phone values are below. |
| `brand/svg/` | `android_fg.svg` (adaptive foreground, S in the 66 % safe zone), `android_mono.svg` (themed icon), wordmarks. |
| `brand/png/` | 432 px renders of the foreground and monochrome layers, 512 px legacy icon (Play-style square). |
| `brand/res/` | Ready VectorDrawables: `ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`, `ic_launcher_background.xml`. Generated from the SVGs and checked against them. Copy into `app/src/main/res/drawable/`; the existing `mipmap-anydpi-v26/ic_launcher*.xml` already point at these names. |
| `fonts/archivo.ttf` | Archivo variable font (weight 100–900, width 62–125), SIL OFL 1.1, same file as desktop. Goes to `app/src/main/res/font/archivo.ttf`. The OFL text is already in `res/raw/ofl_1_1.txt`; add Archivo to the Open-source licenses list. |

Boards (file → screen):

| Board | Shows |
|---|---|
| PLibrary | Library › Tracks: header, level-1 and level-2 tabs, Most played and On this day strips, song rows (one playing), mini player |
| PAlbums | Library › Albums grid, 2 columns |
| PSearch | Search results: Artists, Albums, Songs |
| PAlbumDetail | Album detail with Play all / Shuffle and a snackbar above the mini player |
| PNowPlaying | Now Playing |
| PQueue | Queue: History, Now playing, Up next with drag handles and Remove |
| PLists | Lists: New playlist, Import .m3u, Pinned, Auto, All playlists |
| PTrackSheet | Track bottom sheet with the rating row |
| PTrackInfo | Track info sheet over Now Playing |
| PSortFilter | Sort & filter sheet |
| PDialog | Delete playlist dialog |
| PStats | Stats, week view |
| PSettings | Settings, Appearance › Theme as the first section |
| PIcon | Launcher icon in three masks, themed icon, splash |
| *Dark | PLibrary, PNowPlaying, PTrackInfo, PLists, PSettings in the dark theme |

The boards show the look. They are not a new feature list: where a board shows a row or a screen differently from the app today (for example the exact rows in Settings), keep the app's current content and apply the look. The only new control is Theme.

## Colors

Two values change in light, and a dark set is added. Everything else in `Color.kt` keeps its value.

| Token | Light | Dark | Use | Contrast |
|---|---|---|---|---|
| paper | `#E9E6DF` | `#141311` | Screen ground | |
| paper-2 | `#DEDAD0` | `#24221E` | Pressed and selected rows, search field, skeletons, auto-collection icon tiles | |
| raised | `#E9E6DF` | `#24221E` | Sheets and dialogs over the scrim (one step up in dark, no shadow) | |
| ink | `#111111` | `#ECE8DF` | Text, icons, rules, inverse surfaces (mini player, snackbar, primary button) | 15:1 |
| ink-soft | `#5E5950` (was `#6B665D`) | `#A39D92` | Secondary text: artist, times, counts, section labels, inactive tabs | 5.6 / 5.0 on paper-2 (dark 6.9 / 5.9) |
| accent | `#FF2F6B` | `#FF2F6B` | Decoration only: active level-1 tab underline, progress fill, rule under the cover, middle equalizer bar, tape, play disc | never text |
| accent-strong | `#BE0038` (was `#CF003C`) | `#FF5C85` | Accent as text or icon: favorite heart, Remove, Clear, destructive button | 5.2 / 4.6 on paper-2 (dark 6.3 / 5.4) |
| rule | `rgba(17,17,17,0.28)` | `rgba(236,232,223,0.24)` | Dashed hairline between rows | |
| rule-soft | `rgba(94,89,80,0.35)` | `rgba(163,157,146,0.35)` | Scrubber track | |
| scrim | `rgba(17,17,17,0.45)` | `rgba(0,0,0,0.60)` | Behind sheets and dialogs | |
| play-disc | `#111111` | `#FF2F6B` | Now Playing play/pause disc | |
| play-glyph | `#FF2F6B` | `#141311` | Glyph on the disc | 5.3 / 5.2 |
| on-accent | `#111111` | `#141311` | Glyph on the pink mini-player disc | 5.3 / 5.2 |

The old accent-strong `#CF003C` was 4.05:1 on paper-2; `#BE0038` passes 4.5:1 on both paper and paper-2.

Suggested Kotlin (names follow the current `Color.kt`):

```kotlin
// Light (Concept C, 2026-11 identity)
val SonataPaper = Color(0xFFE9E6DF)
val SonataPaper2 = Color(0xFFDEDAD0)
val SonataInk = Color(0xFF111111)
val SonataInkSoft = Color(0xFF5E5950)        // was 0xFF6B665D
val SonataShock = Color(0xFFFF2F6B)          // accent, decoration only
val SonataAccentStrong = Color(0xFFBE0038)   // was 0xFFCF003C

// Dark: same roles, second set
val SonataPaperDark = Color(0xFF141311)
val SonataPaper2Dark = Color(0xFF24221E)
val SonataInkDark = Color(0xFFECE8DF)
val SonataInkSoftDark = Color(0xFFA39D92)
val SonataAccentStrongDark = Color(0xFFFF5C85)
```

`Theme.kt` gets a `darkColorScheme` with the same role mapping as today, using the dark values (`surfaceContainer*` = paper-2 dark, `inverseSurface` = ink dark, `inverseOnSurface` = paper dark, `primary` = accent-strong dark, `onPrimary` = paper dark). `SonataShock` stays out of every Material role, as now. Decorative call sites that read colors directly (tape, equalizer, halftone, rules) must read them from the theme, not from the light constants, or they stay light in the dark theme. Album art never changes with the theme.

Halftone covers: the desktop had a bug where covers vanished in dark (the halftone canvas painted its background with the light paper-2). Draw the halftone background with the active theme's paper-2 and check a dark screenshot of every screen with covers.

## Type

| Material role | Font | Size / weight | Used for |
|---|---|---|---|
| displaySmall … headlineLarge | Archivo Black | 32–44 sp | Screen titles (LIBRARY., PLAYLISTS., QUEUE., SETTINGS., STATS.), big stat number |
| headlineSmall | Archivo Black | 28 sp | Now Playing title, album title |
| titleLarge | Archivo Black | 24 sp | Sheet and dialog titles |
| titleMedium | Archivo SemiBold (600) | 15 sp | Song, album, playlist names in rows and tiles |
| titleSmall | Archivo Bold (700) | 13 sp | Tile captions, tabs |
| bodyLarge / bodyMedium | Archivo Regular (400) | 15 / 13 sp | Body text, settings rows, help lines, artist under title |
| labelLarge | Archivo Bold (700) | 15 sp | Buttons, text links |
| labelMedium | Archivo Bold (700) | 13 sp | Level-2 tabs, small links |
| labelSmall | JetBrains Mono Bold | 13 sp | Section labels (Most played, Up next · smart shuffle) |
| (new) `SonataData` | JetBrains Mono Regular, tabular figures | 13 sp | Times, counts, dates, sizes, paths, version |

Rules: 13 sp is the smallest text. Screen titles are upper case with a period; everything else is sentence case. Archivo is registered like JetBrains Mono today: one variable file, `FontVariation.weight(400/500/600/700)` for the four weights, width axis left at 100. Archivo Black stays its own file.

## Copy

- Sentence case for every label, tab, button, link and section label ("rescan library" → "Rescan library", "♡ save" → heart icon + "Save", "queue" → "Queue", "now playing" → "Now playing"). Only the case changes; keep the words in `strings.xml`.
- Remove the ghost words: `ScreenChrome.kt` ("LOOSE", "SETUP", "EDITION") and `stats_empty_ghost_word` ("QUIET").
- Settings › Data and Copy device info are English, per issue #123 (planned separately). The boards already show the English labels.

## Components (Android signatures stay)

Kept from the phone app because they are Android: 48 dp touch targets, 72 dp song rows, the wave-topped mini player, bottom sheets with a handle, snackbars, system back, edge-to-edge.

- Header: screen title left (Archivo Black 32, upper case with period), Search icon button and "Settings" text link right. Level-1 tabs Library · Lists (Archivo Bold 15, accent 2 dp underline on the active one). Level-2 tabs Tracks · Albums · Artists · Genres · Folders (Archivo Bold 13, ink 2 dp underline) with the sort icon at the end. Every tab at least 48 dp wide and tall.
- Song row, 72 dp: cover 48, name (titleMedium), artist (bodyMedium, ink-soft), favorite heart 13 dp in accent-strong, duration (`SonataData`), overflow button 48 dp. Playing row: live equalizer after the name. Pressed: paper-2. Dashed `rule` hairline between rows. The whole row is one button that plays; the overflow is a separate button.
- Strips (Most played, On this day): 104 dp tiles, name under each (titleSmall), On this day shows the year in `SonataData` and the date at the right of the section label.
- Mini player: ink surface with the wave top edge (unchanged shape), cover 48 with a slight tilt, name + artist, live equalizer, pink 36 dp disc with an `on-accent` glyph inside a 48 dp target. In dark the inverse surface becomes the light ink (`#ECE8DF`) with dark text; the wave follows it.
- Now Playing: cover 320 dp, tilted about 1°, accent rule 3 dp under it (276 dp), title Archivo Black 28 upper case, artist 17 sp SemiBold with the equalizer, scrubber with a 48 dp touch height and the triangle head, times in `SonataData`, transport row (shuffle, previous, play disc 72, next, repeat), then the text row Queue · ♥ Saved · More. The eyebrow "now playing" moves to the top bar as a quiet label.
- Bottom sheets: raised surface, zigzag top edge (as on desktop), handle, scrim behind. Titled sheets (Track info, Sort & filter) use titleLarge. The track sheet puts the rating row (Rating 3 of 5 + five 48 dp stars) right under the track header.
- Dialogs: raised, titleLarge title, body 15 sp ink-soft, a 2 dp ink rule above the actions, Cancel as a text link, the destructive action as a 2 dp accent-strong outline button. No filled destructive buttons.
- Buttons: one filled primary button per screen (ink fill, paper text, 48 dp tall, no corner radius, no shadow). Secondary actions are text links with a dashed underline.
- Snackbar: ink surface, sits above the mini player, message left, detail in `SonataData` right.
- Segmented control (Theme, Minimum rating): square cells, 1 dp ink border, selected = ink fill, 48 dp tall and at least 48 dp wide.
- Switch: square track with a 1.5 dp ink outline, filled ink when on.
- Settings: Appearance first (Theme segmented control + help line "System follows the phone's dark theme. Album art never changes."), then the existing sections. Rows at least 56 dp.

## Dark theme behaviour

- Setting: Theme = Light · Dark · System, stored like the other settings (DataStore). Default: Light, the same as desktop. (Assumption; the PM may ask Fadli if he wants System as the default.)
- System bars: icons dark on light, light on dark; edge-to-edge stays.
- Switching the theme applies at once, without a restart.
- Splash (Android 12+): the icon on paper in both themes (the icon carries its own paper background).
- Screenshot tests: add dark variants for at least Library, Now Playing, a sheet, Lists and Settings (the five dark boards).

## Launcher icon

Adaptive icon: background paper `#E9E6DF`, foreground = ink S over a pink halftone S printed slightly off register, monochrome layer = the S alone (Android 13+ themed icons). Use the three files in `brand/res/`. The foreground VectorDrawable merges the 506 visible halftone dots into one path inside a clip, so it is one draw call. Legacy (pre-26) icon: render `brand/png/android_legacy_512.png` to the mipmap densities, or keep the adaptive one only (minSdk is 26, so the adaptive icon covers every device). This replaces the violin (3c-10); the splash lockup should show the new icon.

## Motion (phone values)

Same character as desktop (`motion-desktop.md`): calm UI, spring only in the player.

- Bottom sheet in: 280 ms spring (damping 0.78); out: 140 ms ease-in.
- Screen push: 260 ms shared axis X.
- Mini player → Now Playing: 380 ms container transform; back the same.
- Now Playing cover: sways ±2° over 6 s while playing, rests when paused.
- List rows on first load: fade-up, 20 ms stagger, first 12 rows only.
- Tabs and toggles: 160 ms cross-fade; snackbar in 220 ms.
- Animator duration scale 0 / Remove animations: fades only, no sway.

The existing player motion (3c-13) stays where it already matches.

## Suggested slices (the PM decides)

1. Tokens and type: the two color changes, the dark palette, `Type.kt` with Archivo, the font file, `SonataData`. Re-record all screenshots and look at them.
2. Dark theme: Theme setting, `SonataTheme(darkTheme)`, system bars, decorative colors read from the theme, halftone in dark, dark screenshot tests.
3. Copy and chrome: sentence case, ghost words removed, header and tabs, song rows, strips, buttons and links per the boards.
4. Sheets, dialogs, mini player, Now Playing row, snackbar, switch, segmented control.
5. Launcher icon and splash.
6. Motion values where they differ from today.

Verification without a device: Roborazzi screenshots in light and dark compared with `boards/png/`, contrast of every text color as in the table above, 48 dp checks on interactive elements. Theme switching, system bars, the themed icon on a real launcher and the motion need a device and should be listed as unverified.
