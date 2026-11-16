Slice: i125-b
Branch: claude/i125-b-dark-theme
Issue: #125. Not the last slice: PR body uses `Refs #125`.
Depends on: i125-a.
Gate: the automated gate in docs/WORKFLOW.md, including reviewed light and dark screenshots. No Room change, no new dependency.

I125-B DARK THEME AND THE THEME SETTING

BACKGROUND
Issue #125, design `docs/design/identity-2026-11/README.md` (sections Colors, Dark theme behaviour, Components › Settings) and the five dark boards (`boards/png/*Dark.png`). Fadli wants a dark theme with the same tokens as desktop and a Theme choice in Settings: Light, Dark, System.

SCOPE
1. Setting (data, test-first):
   - `ThemeMode { LIGHT, DARK, SYSTEM }` stored in `PreferencesRepository` (DataStore) like the other settings, default LIGHT. Unknown/missing stored value reads as LIGHT.
   - Include it in the backup's "key settings" if that list is how other display settings are handled (check `BackupPreferences`; if adding it changes the backup format, keep old backups importable and test that).
   - Include it in "Salin info perangkat" only if the other appearance-like settings are listed there; otherwise leave that text alone.
2. Theme:
   - `SonataTheme(darkTheme: Boolean = false, content)`; `darkColorScheme` with the same role mapping as the light one, using the dark values (README: surfaceContainer* = paper-2 dark, inverseSurface = ink dark, inverseOnSurface = paper dark, primary = accent-strong dark, onPrimary = paper dark). `SonataShock` stays out of every Material role.
   - Decorative colors that are not Material roles (accent/shock, rule, rule-soft, scrim, play-disc, play-glyph, on-accent, paper-2 for halftone) go through a small `SonataExtraColors` (or similar) provided with a CompositionLocal from `SonataTheme`, so call sites read the active theme. Note the pattern in docs/ARCHITECTURE.md.
   - Replace every direct read of the light constants outside `ui/theme` (13 files today: PlaylistsScreen, PinnedPlaylistsSection, PlaylistDetailScreen, AlbumDetailScreen, StatsScreen, EqualizerBars, ScreenHeader, MiniPlayer, NowPlayingScreen, ScrubLine, BottomSheetFrame, TrackInfoSheet, SortFilterSheet; grep again, the list may have grown) with `MaterialTheme.colorScheme` or the extra colors. Previews may keep constants.
   - Halftone covers: the halftone background must use the active theme's paper-2, so covers do not vanish in dark (desktop had exactly this bug). Album art itself never changes with the theme.
3. App wiring: `MainActivity` collects the theme mode, resolves SYSTEM with `isSystemInDarkTheme()`, passes `darkTheme` into `SonataTheme`. Switching applies at once, no restart, no activity recreate. System bar icons: dark on light, light on dark (`enableEdgeToEdge` with the matching `SystemBarStyle`, re-applied when the theme changes). Do not block cold start on reading the setting: the first frame may use LIGHT until the value arrives only if that cannot flash visibly; prefer reading it the way other startup prefs are read and state what you chose.
4. Settings: new first section "Appearance" with "Theme" and a three-way choice Light · Dark · System, plus the help line "System follows the phone's dark theme. Album art never changes." Use the existing segmented/choice component used in Settings or Sort & Filter (i125-d restyles it); 48 dp targets. English labels, matching the other Settings rows after #123.
5. Splash: Android 12+ splash shows the icon on paper in both themes (the icon has its own paper background). Do not add a values-night splash that changes this.

TESTS (test-writer first)
- Preferences: default LIGHT; each value round-trips; an unknown stored string reads LIGHT.
- Pure resolver `resolveDarkTheme(mode, systemDark)`: LIGHT -> false, DARK -> true, SYSTEM follows systemDark.
- Settings ViewModel (if it holds the value): selecting a mode writes it.
- Backup, only if touched: old backup without the field imports with LIGHT.
- Screenshots: add dark variants for Library, Now Playing, Track info sheet, Lists and Settings (the five dark boards), plus one dark screen with halftone covers (Albums grid or Album detail). Compare each with `boards/png/*Dark.png`. Existing light baselines must change only in the Settings screenshot (new section); any other light change is a regression.

DONE MEANS
- `ci` green; light baselines unchanged except Settings; dark baselines added and looked at.
- Contrast: no text uses `SonataShock`; text and icons in dark use ink-dark, ink-soft-dark or accent-strong-dark.
- `docs/status/i125-b.md` lists as unverified on a device: live switching, System following the phone, system bar icon colors, splash in dark mode.
- ROADMAP tick of i125-b. PR `Refs #125`. `## Catatan rilis` e.g. "Tema gelap! Di Pengaturan › Appearance pilih Light, Dark, atau System (ikut tema ponsel). Sampul album tidak berubah warna."

ASSUMPTIONS (PM)
- Default is Light, the same as desktop (the design's assumption). Fadli can ask for System as the default in the issue and it is a one-line change.
- Dynamic color (Material You wallpaper colors) stays off.
