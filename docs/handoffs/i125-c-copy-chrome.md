Slice: i125-c
Branch: claude/i125-c-copy-chrome
Issue: #125. Not the last slice: PR body uses `Refs #125`.
Depends on: i125-b. Also issue #123 (English copy in Settings › Data and Copy device info) must be closed before this slice starts, because both change `strings.xml` and the Settings screen; if #123 is still open, skip this slice and continue with i125-e.
Gate: the automated gate in docs/WORKFLOW.md, including reviewed light and dark screenshots. No Room change, no new dependency.

I125-C COPY, HEADER, TABS, ROWS AND STRIPS

BACKGROUND
Issue #125, design `docs/design/identity-2026-11/README.md` sections Copy and Components (Header, Song row, Strips, Buttons), boards PLibrary, PAlbums, PSearch, PAlbumDetail, PLists, PStats, PSettings (light and dark). The boards show the look, not a new feature list: keep the app's current content and apply the look.

SCOPE
1. Copy: sentence case for every label, tab, button, link and section label in `strings.xml` ("rescan library" -> "Rescan library", "queue" -> "Queue", "now playing" -> "Now playing", "♡ save" -> heart icon + "Save"). Only the case changes; keep the words. Screen titles stay upper case with a period (LIBRARY., PLAYLISTS., QUEUE., SETTINGS., STATS.). Check code that upper- or lower-cases strings at runtime (`uppercase()`, `lowercase()`) and remove it where it fights the new rule.
2. Ghost words: remove all of them, not only the four named in the issue: `ScreenChrome.kt` STACK, LOOSE, FIND, SETUP, EDITION, the preview in `ScreenHeader.kt`, and `stats_empty_ghost_word` (QUIET) plus whatever draws it. Remove the ghost-word parameter from the header model if nothing uses it any more. The #108 inset fix must keep working (titles not clipped during transitions).
3. Header: title left (Archivo Black 32, upper case with period), Search icon button and a "Settings" text link right. Level-1 tabs Library · Lists (labelLarge, accent 2 dp underline on the active one). Level-2 tabs Tracks · Albums · Artists · Genres · Folders (labelMedium, ink 2 dp underline) with the sort icon at the end. Every tab at least 48 dp wide and tall. The #106 pager swipe and underline-follows-page must keep working.
4. Song row (72 dp): cover 48, name titleMedium, artist bodyMedium ink-soft, favorite heart 13 dp accent-strong, duration `SonataData`, overflow button 48 dp. Playing row: live equalizer after the name. Pressed: paper-2. Dashed `rule` hairline between rows. Whole row plays; overflow is a separate button. Apply to every list that uses the shared row (Library, Search, Album/Artist detail, Playlist detail, collections).
5. Strips (Most played, On this day): 104 dp tiles, name under each (titleSmall); On this day shows the year in `SonataData` and the date at the right of the section label. Section labels labelSmall (JetBrains Mono Bold).
6. Buttons and links: one filled primary button per screen (ink fill, paper text, 48 dp tall, no radius, no shadow), secondary actions as text links with a dashed underline. Lists screen and Album detail (Play all / Shuffle) per the boards.
7. Settings rows at least 56 dp; section labels as in PSettings. Stats page per PStats (type and labels only; the data is unchanged).

TESTS
- Mostly visual. If you change a pure function (for example the header model in `ScreenChrome.kt` or a label formatter), update or add its JVM test first.
- Accessibility: tabs and the Settings link keep their roles and content descriptions; existing semantics tests must still pass (update the expected text only where the case changed).
- Screenshots: re-record; look at Library (Tracks and Albums), Search, Album detail, Lists, Stats, Settings in light and dark and compare with the boards.

DONE MEANS
- `ci` green; screenshots looked at and judged against the boards. Status file lists differences you left on purpose.
- No ghost words anywhere in the app.
- `docs/status/i125-c.md`; ROADMAP tick of i125-c. PR `Refs #125`. `## Catatan rilis` e.g. "Tampilan header, tab, dan daftar lagu disamakan dengan Sonata Desktop. Teks pakai huruf kapital di awal saja, kata hiasan besar di belakang judul dihapus."

ASSUMPTIONS (PM)
- "Ghost words removed" covers STACK and FIND too: none of the boards show any ghost word.
- Indonesian strings that already exist stay Indonesian; only #123 changes language.
