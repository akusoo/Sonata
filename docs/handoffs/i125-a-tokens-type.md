Slice: i125-a
Branch: claude/i125-a-tokens-type
Issue: #125. Not the last slice: PR body uses `Refs #125`.
Depends on: nothing.
Gate: the automated gate in docs/WORKFLOW.md, including reviewed screenshots. No Room change, no new dependency (one new font file under res/font, OFL, already licensed in res/raw).

I125-A COLOR TOKENS AND TYPE (ARCHIVO)

BACKGROUND
Fadli decided on 16 Nov 2026 that the phone app takes the Sonata Desktop identity (issue #125). The full design is `docs/design/identity-2026-11/README.md` (read the Colors and Type sections in full) and the boards in `docs/design/identity-2026-11/boards/png/`. This first slice changes only the foundations: two light color values, the dark palette as constants (not used yet), and the type scale. Everything else follows in later slices: dark theme i125-b, copy and chrome i125-c, components i125-d, icon i125-e, motion i125-f.

SCOPE
1. `ui/theme/Color.kt`:
   - `SonataInkSoft` 0xFF6B665D -> 0xFF5E5950; `SonataAccentStrong` 0xFFCF003C -> 0xFFBE0038. Update the comments (contrast now 4.5:1 or better on paper and paper-2, per the README table).
   - Add the dark constants from the README (`SonataPaperDark`, `SonataPaper2Dark`, `SonataInkDark`, `SonataInkSoftDark`, `SonataAccentStrongDark`) plus the rule/scrim/play-disc values both themes need, named so i125-b can map them. They are not wired anywhere in this slice. Leave the comment that says there is no dark theme until i125-b changes it.
2. Font: copy `docs/design/identity-2026-11/fonts/archivo.ttf` to `app/src/main/res/font/archivo.ttf`. Register it in `Type.kt` as `Archivo` the same way `JetBrainsMono` is registered: one variable file, `FontVariation.weight(400/500/600/700)` for Normal/Medium/SemiBold/Bold. Leave the width axis at its default. `ArchivoBlack` stays its own file.
3. `Type.kt` `SonataTypography` per the README Type table:
   - displaySmall … headlineLarge Archivo Black (32 to 44 sp); headlineSmall Archivo Black 28; titleLarge Archivo Black 24.
   - titleMedium Archivo SemiBold 15; titleSmall Archivo Bold 13.
   - bodyLarge / bodyMedium Archivo Regular 15 / 13. bodySmall: Archivo Regular 13 (13 sp is the smallest text).
   - labelLarge Archivo Bold 15; labelMedium Archivo Bold 13; labelSmall JetBrains Mono Bold 13.
   - New `SonataData` TextStyle: JetBrains Mono Regular 13 sp with tabular figures (`fontFeatureSettings = "tnum"`). Exposed so call sites can use it (a top-level val or a small `SonataTextStyles` object; pick one and note it in docs/ARCHITECTURE.md).
   - Rewrite the Type.kt header comment (Archivo for UI text, JetBrains Mono for data only).
4. Data call sites: switch the places that show times, counts, dates, sizes, paths and the version to `SonataData` where they currently rely on a body/label style that is now Archivo (durations in song rows, scrub times, queue times, stats numbers, settings version/track count, folder paths, crash report text). Search for the usages; do not restyle anything else in this slice.
5. Open-source licenses: add "Archivo" (SIL OFL 1.1, same `ofl_1_1.txt`) to `OpenSourceLicenses.kt` next to Archivo Black.

NOT IN THIS SLICE
Dark theme wiring, the Theme setting, copy/case changes, ghost words, component restyling, icon, motion.

TESTS
- Logic: the type mapping is data, so no test-writer step is needed unless you add logic. If you add a helper (for example a function that picks the data style), test it.
- Screenshots: every baseline changes (font). Run `./gradlew recordRoborazziDebug`, then LOOK at a representative set (Library, Now Playing, Queue, Settings, Stats, a sheet, a dialog) and compare with `boards/png/` for the type only. Check that nothing truncates or overflows now that the body font is proportional instead of mono (titles in 72 dp rows, tabs, settings rows), and that durations still line up.

DONE MEANS
- `ci` green. Fonts bundled, no network font loading.
- Screenshots re-recorded and looked at; write in the status file which ones you checked and anything that looks off.
- `docs/status/i125-a.md`; ROADMAP tick of the i125-a line.
- PR `Refs #125`, `## Catatan rilis` e.g. "Huruf baru: Archivo untuk teks, JetBrains Mono hanya untuk angka. Warna teks sekunder dan aksen sedikit lebih gelap supaya lebih mudah dibaca."

ASSUMPTIONS (PM)
- bodySmall is not in the README table; it becomes Archivo Regular 13 to respect the 13 sp minimum.
- The type change alone ships as one release; the screens keep their current layout and copy until i125-c.
