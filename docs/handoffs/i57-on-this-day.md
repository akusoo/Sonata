Slice: i57
Branch: claude/i57-on-this-day
Issue: #57 (Fadli, "“Pada hari ini”: lagu yang saya dengar di tanggal ini tahun lalu")
Depends on: issue #52 (dated listen history). Every `i52-*` line in docs/ROADMAP.md must be ticked, and at least one must exist. If #52 has no ROADMAP lines yet, or any of them is unticked, this slice is not eligible: skip it.
Gate: the automated gate in docs/WORKFLOW.md. Fadli checks the release on his phone.

i57 ON THIS DAY, LIBRARY STRIP

BACKGROUND
Fadli wants a small section in the Library that shows the songs he listened to around today's date (a few days either side) in earlier years, read from the dated listen history of issue #52. (The issue text says "riwayat issue 13"; #13 is the favorite mark and records no history. The dated history is #52, opened two minutes earlier; this plan assumes that is what he meant.) Tapping a song plays it like any other row. The section is completely hidden when there is nothing to show. History only starts when #52 ships, so in practice the section first appears about a year after that release. Fadli accepted this explicitly: NO fake, seeded or sample history in the app, not in debug builds either. Test fixtures and Compose previews may use made-up data; app code paths may not.

SCOPE
1. Pure function for the date windows (JVM-tested), e.g. `onThisDayWindows(today: LocalDate, zone: ZoneId, earliest: Instant?, radiusDays: Int = 3): List<LongRange>` (epoch-millis, half-open or closed, state which).
   - One window per earlier year Y, from the year of `earliest` up to last year: the same month/day as `today` in year Y, plus and minus `radiusDays` days, from local start of the first day to local end of the last day in `zone`.
   - 29 February in a non-leap year maps to 28 February.
   - Windows may cross a year boundary (today 1 January: last year's window runs from 29 December two years ago to 4 January last year). The current year never contributes a window; a window is only for years strictly before `today.year`.
   - `earliest == null` (no history) gives an empty list; the query layer then does nothing.
   - Radius 3 days (PM default for "plus-minus beberapa hari", one constant).
2. Data, against whatever #52 built (table/DAO names come from #52's handoff, read them, do not rename them):
   - Add DAO queries only, no schema change: the earliest listen timestamp, and the listens in a timestamp range (or a count per track id in a range). Run one range query per window (a handful of years), not a scan of the whole table in Kotlin.
   - Do NOT change the #52 table or add an index in this slice. If the timestamp column has no index and this matters, write it in the status file as a follow-up; a Room version bump belongs in its own planned slice.
   - A repository function, e.g. `onThisDay(): Flow<List<Track>>`, in the same style as `PlayCountRepository.mostPlayed()`: listen rows resolve against the live library `tracks()` (the filtered list once i50 lands), a track no longer in the library is skipped and does not cost a slot. Re-emits when the history or the library changes. Dispatcher injection for any `combine`/`flowOn` (hard rule). The clock and zone are injected (a `Clock`/`() -> Instant` plus `ZoneId`), so tests are deterministic.
   - Selection: distinct tracks, ordered by number of listens across all windows (desc), ties by the most recent listen first; at most 10 (one constant, like `MOST_PLAYED_LIMIT`). Pure function, JVM-tested, like `selectMostPlayed`.
   - "Today" is read from the clock each time the flow computes. It does not need to tick over at midnight while the app stays open; the next emission (history or library change) or the next app start picks up the new date. State that in the status file.
3. UI, Library Tracks tab:
   - A horizontal strip directly below the "most played" strip, with the same tile look and spacing as `MostPlayedRow` (extract a shared strip composable if that is the clean way; keep `MostPlayedRow`'s screenshot unchanged). Section title: "pada hari ini" (lowercase like the other Concept C labels; string resource, Indonesian/English copy follows the existing strings file, check how "most played" is spelled there and match its language).
   - Visibility, one pure tested function like `showsMostPlayedRow`: shown only when the list is not empty and the favorites-only filter is off. Empty means NO title, NO placeholder, NO empty state, nothing; the Tracks list looks exactly like today.
   - Tap: same as a most-played tile: `playbackController.playQueue(onThisDay, index, countAsUserPick = true)` then open Now Playing. The strip's own tracks are the queue.
   - Collected in `MainActivity` the same way as `mostPlayed` (`collectAsStateWithLifecycle(initialValue = emptyList())`), passed into `LibraryScreen` as `onThisDay: List<Track> = emptyList()` with `onOnThisDayClick`. Off the main thread; nothing on the cold-start path waits for it.
   - TalkBack: the section title is a heading like the most-played title (check what that one does and match it); tiles read title and artist.
4. Docs: one line in docs/ARCHITECTURE.md (data layer) only if a new reusable pattern comes out of it (e.g. the shared strip composable). PRD already has the entry (added by the PM).

TESTS (test-writer first)
- `onThisDayWindows`: normal date; window crossing New Year (today 1 Jan and 30 Dec); 29 Feb today with a non-leap earlier year; earliest listen in the current year gives no windows; earliest listen three years back gives three windows; null earliest gives none; window bounds in a non-UTC zone (e.g. Asia/Jakarta) start and end at local midnight.
- Selection: ordered by listen count, ties by most recent; distinct tracks; tracks missing from the library skipped without costing a slot; limit 10; empty input gives empty output.
- Repository (in-memory Room like the existing DAO tests, fixed clock): a listen exactly a year ago appears; a listen 5 days off the date does not; a listen from this year (e.g. 3 days ago) does not; a deleted track disappears; a new listen row re-emits.
- Visibility function: empty list hidden, favorites-only hidden, otherwise shown.
- Screenshot (Roborazzi): Library Tracks tab with both strips filled (fixture data in the test only). Confirm the existing Library baseline with no on-this-day data is unchanged (that proves "hidden when empty").

DONE MEANS
- `ci` green, no Room version change, no new dependency, no fake data anywhere in `app/src/main`.
- The new screenshot looked at and judged against the concept-c rules (accentStrong for any text/icon, accent decorative only, 22dp margin, 48dp touch targets).
- `docs/status/i57.md` says plainly: with no real history older than a year, the section can only be verified through tests and the screenshot fixture; on Fadli's phone it stays invisible until about a year after #52's release. Not verified on a device.
- ROADMAP: tick the i57 line. PR body: `Closes #57`, `## Catatan rilis` in Indonesian, e.g. "Bagian baru “pada hari ini” di Library: lagu yang kamu dengar sekitar tanggal ini di tahun-tahun sebelumnya. Baru muncul setelah riwayat dengar berumur setahun."

ASSUMPTIONS (PM)
- "Riwayat issue 13" means the dated listen history of issue #52.
- Window plus or minus 3 days around the same month/day, every earlier year combined into one list.
- At most 10 songs, most listened first; songs no longer in the library (or hidden by the library filter) are skipped.
- Placed under "most played" on the Tracks tab, hidden with it when favorites-only is on, same tap behaviour.
- The date is computed in the phone's time zone when the list is computed, not updated live at midnight.
