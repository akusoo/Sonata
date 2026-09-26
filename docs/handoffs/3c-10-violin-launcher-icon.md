Slice: 3c-10
Worktree: violin-launcher-icon        (branch worktree-violin-launcher-icon)
Depends on: 3c-7 (System and brand — merged 2026-09-26). This replaces the launcher icon/splash content 3c-7 just built; do not start until 3c-7's own worktree/branch is gone (it already is).
Parallel with: 3c-9 (now-playing-mini-player-polish) — files are fully disjoint (this touches only launcher/splash drawables and the icon-authoring code, 3c-9 touches Now Playing/mini player Kotlin), safe to run alongside it.
Gate: Fadli's own look at the new launcher icon (home screen, app switcher, circle mask, Android 13+ themed icon) and the splash at cold start, same two checks 3c-7's gate called out.

3c-10 VIOLIN LAUNCHER ICON + SPLASH (new request, replacing 3c-7's letterform)

BACKGROUND
Fadli asked directly, after using the app for a while: an aesthetic violin for the app icon, and the splash screen shows the same icon with "Sonata" as text underneath it. This replaces 3c-7's launcher icon content (a torn-corner Archivo Black "S") — not the icon SET from 3c-7 (the 28 in-app feather icons stay exactly as they are; this is launcher/splash only.

DESIGN DIRECTION (PM chat's call — flag your read of it in the status file so Fadli can correct on his device look, same as any other visual call in this project)
Keep the same visual language 3c-7 already established for the launcher, applied to a violin instead of a letter: flat `paper` background, a single `ink`-colored violin shape (silhouette or clean line-art — your call which reads better at launcher-icon sizes; a violin's f-holes and scroll are fussy detail that may not survive down to a 48dp home-screen icon, so simplify aggressively, favor a bold recognizable outline over literal detail), sized to occupy roughly 55-65% of the frame (matching the "S" mark's ~60% figure from 3c-7), positioned within the adaptive icon's 66% safe zone exactly as before. Carry over the existing brand motifs from 3c-7 if they still read well on a violin shape: the torn-corner cut (pick whichever corner suits the violin's silhouette — it doesn't have to be the bottom-right the "S" used), the 3px `accent` (#FF2F6B) stripe, and the small `+` registration mark. If any of those fight the violin's own shape (e.g. a torn corner cutting through the scroll or f-holes in a way that reads as broken rather than deliberate), drop that element and say so rather than forcing it — legibility of "this is a violin" at small sizes matters more than preserving every brand flourish.

WHAT TO BUILD
- `ic_launcher_foreground.xml`: replace the "S" path data with the violin shape, same construction approach 3c-7 used (hand-authored vector path; no font-outline trick needed here since there's no letterform, this is drawn geometry — reuse `TornEdge`'s zigzag-generation spirit for the torn corner if you keep one, same as 3c-7 did, not a literal call to it from XML).
- `ic_launcher_monochrome.xml`: the violin alone, solid ink silhouette, no stripe/tear/plus — same simplification rule 3c-7 applied to the "S" for Android 13+ themed icons.
- `ic_launcher_background.xml`: unchanged (flat paper fill, already correct from 3c-7).
- Splash: same violin asset, PLUS "Sonata" as text beneath it (Archivo Black, uppercase-or-not your call — the app's other headlines are uppercase but a wordmark reads fine either way, pick and note it). Two platform paths, both already wired by 3c-7 and needing the same treatment:
  - Android 12+ platform splash (`values-v31/themes.xml`, the `windowSplashScreenAnimatedIcon`/background): the platform API's icon slot doesn't take arbitrary text, but it does support a `windowSplashScreenBrandingImage` — a small image pinned near the bottom of the splash, meant for exactly this (a wordmark under the icon). Render "Sonata" as a vector/image asset for that slot. If the branding-image API turns out unsuitable on investigation (rendering constraints, OEM quirks you hit), say so plainly in the status file and propose the fallback you used instead — don't silently drop the text requirement.
  - Pre-12 fallback (`values/themes.xml` -> `drawable/splash_window_background.xml`, the layer-list 3c-7 built): this one is fully custom-drawn, so add the "Sonata" text as a second layer under the icon directly — no platform API constraint here, most flexible of the two paths.
- Legacy per-density webp mipmaps: stay removed (3c-7's call, still valid — `minSdk 26` always uses the adaptive path).

RULES
- Do not touch the 28-icon in-app set from 3c-7 (`ui/icons/SonataIcons.kt`) — this slice is launcher/splash assets only.
- No behavior changes — this is asset-only, like 3c-7 was. No new tests required for the icon/splash swap itself, consistent with this codebase's convention for visual/asset-only changes.
- `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` (JAVA_HOME = Android Studio JBR). Commit on worktree-violin-launcher-icon only. Do not merge, do not touch master, docs/ROADMAP.md or docs/handoffs/.

REPORT (docs/status/3c-10.md)
The violin shape you drew (silhouette vs. line-art, which brand motifs you kept or dropped and why), the exact "Sonata" text treatment (font, case, size, position relative to the icon) on both splash paths, and whether the Android 12+ branding-image API worked as expected or needed a fallback. Confirmation tests/build pass. What needs Fadli's look: the launcher icon on the home screen, app switcher, circle mask and Android 13+ themed icon; the splash at cold start showing the violin plus "Sonata" beneath it.

GATE (Fadli's own)
His look at the launcher icon and the splash at cold start, per the Gate line above — same two checks 3c-7 already needed, since this replaces exactly that content.
