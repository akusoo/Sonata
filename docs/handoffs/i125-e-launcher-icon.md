Slice: i125-e
Branch: claude/i125-e-launcher-icon
Issue: #125. Not the last slice: PR body uses `Refs #125`.
Depends on: nothing (independent of the other i125 slices; ROADMAP order puts it after i125-d, but it may run earlier if i125-c is skipped while #123 is open).
Gate: the automated gate in docs/WORKFLOW.md. No Room change, no new dependency.

I125-E LAUNCHER ICON "S MISPRINTED" AND SPLASH

BACKGROUND
Issue #125, design `docs/design/identity-2026-11/README.md` section Launcher icon, board PIcon. The "S misprinted" icon (ink S over a pink halftone S printed slightly off register) replaces the violin icon from 3c-10, the same icon as Sonata Desktop.

SCOPE
1. Copy `docs/design/identity-2026-11/brand/res/ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`, `ic_launcher_background.xml` over the files of the same name in `app/src/main/res/drawable/`. The existing `mipmap-anydpi-v26/ic_launcher*.xml` already point at these names; check they reference background, foreground and monochrome.
2. minSdk is 26, so the adaptive icon covers every device: no legacy PNG mipmaps needed. Do not add them.
3. Splash: Android 12+ (`values-v31/themes.xml`) uses the new icon on paper; below 12, `splash_lockup.xml` / `splash_window_background.xml` show the new icon instead of the violin. Same in light and dark (the icon carries its own paper background).
4. Remove violin-only drawables or vectors that nothing references any more (check with grep and lint `UnusedResources`).

TESTS
- No logic. If there is a screenshot of the splash lockup or an icon preview, re-record and look at it. Otherwise render the three VectorDrawables once in a throwaway Robolectric/Compose check or with lint, to prove they inflate (a broken vector path fails the build or lint).

DONE MEANS
- `ci` green (`assembleRelease` and lint inflate the vectors).
- `docs/status/i125-e.md` says plainly: the icon in a real launcher (circle/squircle masks, themed icon on Android 13+) and the splash were not seen on a device.
- ROADMAP tick of i125-e. PR `Refs #125`. `## Catatan rilis` e.g. "Ikon aplikasi baru: huruf S “salah cetak”, sama seperti Sonata Desktop. Mendukung ikon bertema di Android 13+."

ASSUMPTIONS (PM)
- The design's VectorDrawables are used as delivered; they were checked against the SVGs by the design chat.
