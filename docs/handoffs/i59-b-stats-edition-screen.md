Slice: i59-b
Branch: claude/i59-b-stats-edition-screen
Issue: #59 (Fadli, "Halaman statistik gaya koran (“edisi”)")
Depends on: i59-a (and through it i52). Besar: Friday rule applies.
Gate: the automated gate in docs/WORKFLOW.md. Fadli checks the release on his phone, and he asked to judge this screen's look himself: there is no Figma board for it.

i59-b LISTENING STATS, THE "EDITION" SCREEN

BACKGROUND
i59-a gives `StatsRepository.stats(range)`. This slice is the screen: one page laid out like the front page of a newspaper, built from the Concept C pieces that already exist (ghost word, accent rule, dashed dividers, Archivo Black display type, JetBrains Mono for data, ledger rows). No share or export image, no network.

PM DECISIONS
1. Entry point: the read-only "listening history · N plays" row that i52 adds to Settings > Library becomes tappable and opens this screen (the same pattern as the Licenses row). No new link in the Library/Lists nav header, and no change to the Lists screen (#53 adds its own "auto" section there). If the i52 row is not on master when this starts, the slice is blocked: label `perlu-pm`.
2. Copy is in English and lowercase like the rest of the UI. Back header with ghost word "EDITION" and title "stats". The back link goes to Settings (`BackTarget.SETTINGS`, like Licenses).
3. Range picker: four underline links in one row, "week", "month", "year", "all time" (text-underline navigation, no chips or boxes). The selected one is ink with the 2dp underline, the others are muted. Default is "month". The choice is kept in the ViewModel for the life of the screen only, not saved.
4. Layout, top to bottom (newspaper front page):
   - Masthead line in mono: the range in words and dates, e.g. "edition · 1–23 oct 2026" (all time: "since <date of the first listen>").
   - Lead: the total listening time in big Archivo Black ("12 h", under an hour "45 min"), with a mono line under it: "about · <N> plays". Then one accent rule (decorative #FF2F6B line, never a fill).
   - "busiest day": the date in words ("friday 23 oct") with its time and plays on the right.
   - Three sections with `SectionHeader`: "top tracks", "top artists", "top albums", up to 5 ledger-style rows each: a rank number in mono, name and secondary line (artist, or album artist), the play count on the right. Dashed dividers between rows and between sections, like the existing ledger lists.
   - Rows are display only in this slice (no tap, no overflow). Opening the album or artist from here is a possible later wish, not part of #59.
5. Empty state: when the selected range is `Empty`, the range picker stays and the rest is the existing `EmptyState` with the ghost word behind it, e.g. "No listens yet" + "Songs you play for at least 30 seconds show up here." (this week: "...this week."). Never a blank page. While loading, the existing loading treatment.
6. Accessibility: the rank, name and count of each row are read as one TalkBack item ("1, Song, Artist, 14 plays"); the range links are selectable with the selected state announced; 48dp touch targets on the links.

SCOPE
- `ui/stats/StatsScreen.kt` (stateless), `StatsViewModel` (+ Factory, UiState Loading / Empty(range) / Loaded(range, ...)), a small pure formatter file for the hours/minutes, the masthead dates and the plural counts (JVM-tested, like `NowPlayingFormat.kt`).
- `Routes.kt` + `ScreenChrome.kt` (header for the new route) + `MainActivity.kt` NavHost entry with the same transitions as Licenses.
- `SettingsSections.kt` / `SettingsScreen.kt`: the i52 row becomes a tappable row (keeps its value), wired to the route.
- Strings in `strings.xml`, plurals for "plays".
- Concept C hard rules: accent #FF2F6B decorative only, text and icons accentStrong #CF003C, 48dp touch targets, no `Modifier.clip` on torn shapes.

TESTS (test-writer first)
- Formatter: "45 min", "1 h", "12 h", hundreds of hours; masthead for each range incl. a month boundary and all time; plurals 1 / N plays.
- `StatsViewModel`: default range month; switching range re-collects `stats(range)`; Empty and Loaded mapping.
- `buildSettingsSections`: the history row is now the tappable kind.
- `headerForRoute`: the stats route gives the back header with "EDITION" and the Settings back link.
- Screenshots (Roborazzi): Loaded month with a full 5/5/5, Loaded with only 1–2 rows per list, Empty this week. Record, then LOOK at them against the concept-c rules in `docs/` and this handoff, and fix what looks off before the PR.

DONE MEANS
- Settings > Library > listening history opens the edition page; all four ranges switch; the empty state shows when a range has no listens; `ci` green; screenshots looked at.
- `docs/status/i59-b.md` says plainly, as Fadli asked: the look still needs Fadli's eye on his phone, because there is no Figma board for this screen. Also that the numbers on real data, and how the screen feels at large font sizes, could not be checked without a device. Listening time is an estimate (see i59-a).
- ROADMAP: tick i59-b and add the "Autonomous changes" line for #59.
- PR body: `Closes #59`, `## Catatan rilis` in plain Indonesian, e.g. "Halaman statistik baru bergaya koran: lagu, artis, dan album teratas, total jam dengar, dan hari paling ramai, untuk minggu, bulan, tahun, dan seluruh waktu. Buka lewat Pengaturan → listening history. Tampilannya belum final, mohon dicek."

NOT IN THIS SLICE
- No share or export image, no network, no new dependency, no Room change.
- No tap actions on the top rows.
