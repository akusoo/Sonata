Slice: i15-a
Branch: claude/i15-a-settings-screen
Depends on: nothing. Runs after 3c-13 and 3c-14 in ROADMAP order (Friday rule, one slice at a time).
Issue: #15 (Refs #15 in the PR, not Closes: i15-b is the last slice).
Gate: the automated gate in docs/WORKFLOW.md. Fadli asked to look at the screen himself; say so in the status file.

I15-A SETTINGS SCREEN (Tentang + Perpustakaan)

What Fadli asked (issue #15): a basic Settings screen so the app feels proper. This slice builds the screen, its entry point and the first two sections. Licenses come in i15-b.

ENTRY POINT (PM decision)
- Do NOT add a third tab to the Library / Lists nav row; the two-peer model (`NavTab`, `navTabAction`) stays as is.
- Add a small text link "settings" (JetBrains Mono, ink, same style family as the nav links but not a tab, not selectable) at the top-right of `NavHeader`, on the same line as the big title, on the Library and Lists headers only (not Search). 48dp touch target, TalkBack label "Settings". Tapping it navigates to a new route `ROUTE_SETTINGS` with `launchSingleTop = true`.
- Settings uses `ScreenHeader.Back` with a new `BackTarget` (or `BACK`) and a new `ScreenTitle.SETTINGS`; pick a ghost word in the existing style (suggestion: "SETUP"). Back pops to wherever the user came from. Extend `headerForRoute` and its tests.

SCREEN STRUCTURE
- Built only from existing components: `BackHeader`, `SectionHeader`, `LedgerRow`, the dashed divider used between ledger rows. No new visual language, no cards, no toggles. There is no Figma board for Settings on purpose.
- Model the content as an ordered list of sections, each a list of rows (pure Kotlin, e.g. `SettingsSection(title, rows)`), built by a pure function from a small state object. Future sections ("Backup" export/import, "Crash log" from docs/issue-drafts.md) must be addable as one more entry, without touching the screen composable. Do not add those sections now.
- No theme toggle (PRD: one fixed Concept C identity).

SECTION "About"
- Rows: app name ("Sonata"), version name, version code. Optional single row "Version 0.2.31 (131)" if that reads better; your call, say which.
- Read version name and code at runtime from `PackageManager.getPackageInfo(packageName, 0)` (`versionName`, `PackageInfoCompat.getLongVersionCode`), not a hardcoded string and not a copy of the default in `app/build.gradle.kts`. The release workflow passes `-PsonataVersionName=0.2.<run>` and `-PsonataVersionCode=<100+run>`, the same numbers it puts in the tag `v0.2.<run>`, so the installed release shows exactly its tag. A local/debug build shows the Gradle defaults (0.1.0 / 1); that is expected, mention it in the status file.
- Wrap the lookup in a tiny injectable provider so the ViewModel test does not need a real PackageManager.

SECTION "Library"
- Row: number of tracks found, from `MediaLibraryRepository.tracks()` (count updates live through the existing ContentObserver flow). Loading state shows a neutral placeholder, not "0".
- Rescan row: issue #14 ("Tombol pindai ulang perpustakaan") adds a rescan action. If #14 has already merged when you start, add a "Rescan library" row here that calls the same action. If not, do not build rescan here; #14's slice adds the row to this list later. Say which case happened.

SECTION "Audio"
- Only if issue #16 (system equalizer) has merged when you start: add its "Equalizer" row here, calling the same action. Otherwise no Audio section at all (no empty header). #16 adds it later.

RULES
- No Room change, no new dependency, no network. Strings in English like the rest of the app (`strings.xml`).
- Accent #FF2F6B decorative only; text/icons in ink or accentStrong. 48dp targets. Dispatcher injection for any `combine`/`flowOn`.
- Don't break the shared-element / screen transitions of other routes; Settings uses the same transition as the other Back-header routes.

TDD
- `headerForRoute(ROUTE_SETTINGS)` and that the nav row's `navTabAction` is unchanged for Settings.
- The pure section builder: sections in order, About rows from a given version, Library track count (and loading), Audio absent when no equalizer is available.
- `SettingsViewModel` with a fake version provider and a fake track flow.
- Screenshot test (Roborazzi) of the Settings screen with a fixed fake version (e.g. 0.2.31 / 131) and track count, plus the Library header with the new "settings" link. Record, then LOOK at both PNGs.

DONE MEANS
- Library and Lists headers show the "settings" link; tapping it opens Settings; back returns.
- Settings shows About (name, version name, version code) and Library (track count), plus Rescan/Equalizer rows only per the rules above.
- Unit + screenshot tests pass; `ci` green.

REPORT (docs/status/i15-a.md)
Entry-point placement as built, how version is read, which of #14/#16 were wired, the screenshots you looked at. Not verifiable without a device: that the installed release shows the same number as its GitHub tag (Fadli checks this after Obtainium updates), and the overall look (Fadli asked to see it himself).
