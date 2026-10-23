Slice: i67-b
Branch: claude/i67-b-learned-smart-shuffle
Issue: #67 (Fadli, "Smart shuffle berbobot"). Last slice: PR body `Closes #67`.
Depends on: i67-a. Also runs after i49-b and i50-b in ROADMAP order if they are still open: all of them add rows to the Settings screen (`SettingsSections.kt`, `SettingsViewModel.kt`, `PreferencesRepository.kt`). Build on whatever has merged; never undo it.
Besar: Friday rule applies.
Gate: the automated gate in docs/WORKFLOW.md. Fadli checks the release on his phone.

I67-B SMART SHUFFLE LEARNS FROM FADLI'S HABITS

WHAT FADLI WANTS
On top of i67-a's base: (1) learn which genres/artists he usually listens to one after another, so a switch he almost never makes (rock -> K-pop) gets a low weight even if the tags look close; (2) a smart-shuffle pick he skips right away gets a lower weight, a little also for its genre and artist in that session; (3) a setting "how similar": strict, balanced (default), free, changing the share of picks from outside the genre family. Fully local, no ML model, no network.

PM DECISIONS
1. Learned transitions (from i52's LISTENED plays only, oldest to newest):
   - A transition is a pair of consecutive listened plays A -> B where B started at most 30 minutes after A's start plus A's listened time (same listening session). Plays from any source count.
   - Count family -> family transitions (families from i67-a, OTHER keyed by genre name, no genre keyed as NONE) and primary-artist -> artist transitions.
   - Learned family weight for a candidate family F given the reference family C: smoothed share `(count(C->F) + 1) / (count(C->*) + K)` with K = number of families. Blend it with i67-a's static rule by confidence `n / (n + 50)` where n = count(C->*): with little history the static family rule decides, with plenty of history the learned shares do.
   - Use it in two places: (a) the related / unrelated split of i67-a becomes per-family: the out-of-family share is distributed over the other families in proportion to their learned weight (so rarely-made switches almost never happen) and the related share is scaled down when Fadli often leaves C; (b) within a pool, a candidate whose artist Fadli often plays after the reference artist gets a boost of up to x2 (artist count >= 3, linear up to 10).
   - Computed off the main thread when the history changes (not per pick), inside `SmartShuffleSignalsSource` or a sibling, as part of the snapshot. Injected dispatcher.
2. Skip signal: a play from i52 with source `SMART_SHUFFLE` whose status is SKIPPED (i52's rule) is a skipped suggestion.
   - Persistent, per track: each skipped suggestion in the last 60 days halves that track's weight (floor x0.125); a later LISTENED play of the track (any source) clears it.
   - Session only, per artist and per genre: each skipped suggestion during the current smart-shuffle session multiplies the weight of candidates sharing an artist by 0.5 and sharing the exact genre by 0.75 (floors 0.25 and 0.5). A session = from smart shuffle turning on (or being restored on cold start) until it turns off or the queue is redefined (the existing `smartShuffleActive` lifetime). Keep the session start time in memory in the controller and pass it into the pick.
   - Known lag, accepted: the skipped row's final listenedMs is written on the transition, the same moment the top-up runs, so a skip affects the picks from the next top-up on. Say so in the status file.
3. Setting "Seberapa mirip" (strict / balanced / free), stored in `PreferencesRepository` (DataStore), default balanced. Out-of-family share: strict 0.05, balanced 0.15, free 0.40 (one table of constants; balanced equals i67-a's default, so nothing changes for Fadli until he picks another value). Learned weights (decision 1) shape how that share is distributed, not its size.
4. Settings UI: Settings > Audio (where the ReplayGain row lives or will live), one row "smart shuffle" with the value "strict" / "balanced" / "free", opening the same option sheet pattern the other choice rows use (i49-b / i50-b, or the Sort & Filter sheet's option rows if those are not merged yet). Short helper line in the sheet: how many songs come from other genres. App strings are English like the rest of the app. 48dp targets, accentStrong for text/icons. The value is read at each pick, so a change applies from the next top-up.
5. Fallback stays: no history -> i67-a behaviour; no genres -> artist/year, then random.

SCOPE
- Pure logic (test-writer first, then playback-engineer): `learnTransitions(listenedPlays, tracksById): LearnedTransitions`, the skip penalties, and the extended pick function from i67-a taking learned data, skips, session start and the similarity level. No Android or Media3 types.
- Signals: extend `SmartShuffleSignals` / `SmartShuffleSignalsSource` with learned transitions and skipped suggestions (needs i52's raw rows: `allPlaysNewestFirst` or a narrower DAO query; no schema change).
- Controller: session start time, pass the setting and the snapshot into each pick.
- Settings: preference key + flow + setter, ViewModel state, section row, option sheet (ui-implementer, after the logic).
- docs/ARCHITECTURE.md: extend the "Smart shuffle selection" paragraph with learned transitions, skip penalties and the setting.

TESTS FIRST (test-writer)
- `learnTransitions`: counts only listened plays, ignores pairs more than 30 minutes apart, keys OTHER by name and no-genre as NONE, artist pairs counted.
- With a history where rock -> rock is common and rock -> pop never happens, a rock reference with ample history gets almost no pop picks even in "free"; with an empty history the shares equal i67-a's static split.
- Confidence blend: n = 0 equals static; large n follows the learned shares.
- Skip: a track skipped twice as a suggestion in the last 60 days is picked about a quarter as often as an equal neighbour; a later listen restores it; skips older than 60 days are ignored.
- Session penalty: after a skipped suggestion by artist X in this session, X's other tracks are picked about half as often; the penalty does not carry into a new session.
- Similarity level: out-of-family share near 0.05 / 0.15 / 0.40 with an empty history.
- `PreferencesRepository`: default balanced, round-trip, unknown stored value -> balanced.
- `buildSettingsSections`: the row sits in Audio with the right value. Settings screenshot baselines re-recorded (Audio section and the sheet) and looked at against the concept-c rules.

DONE MEANS
- `ci` green.
- The setting exists in Settings > Audio, default balanced, persists, and changes the share of other-genre picks.
- Learned transitions and skip penalties feed the pick; with no history the behaviour equals i67-a.
- docs/status/i67-b.md says plainly what is unit-tested and what can only be judged on the phone ("feels right", the skip lag, real tag quality).
- ROADMAP: tick the i67-b line. ARCHITECTURE.md updated.
- PR `## Catatan rilis`, e.g. "Smart shuffle belajar dari kebiasaanmu: perpindahan genre yang jarang kamu lakukan makin jarang muncul, dan lagu saran yang langsung kamu lewati diturunkan. Pengaturan > Audio punya pilihan 'smart shuffle': strict, balanced, free."

NOT IN THIS SLICE
- No "start radio from this song" action (Fadli's optional idea; a separate issue if he wants it).
- No Room schema change, no new dependency, no network, no ML model, no audio analysis.

ASSUMPTIONS (PM, 2026-10-23)
- 30 minutes between plays ends a listening session for the transition count.
- Confidence constant 50 transitions; skip memory 60 days; penalty factors as above. All constants in one place so they can be tuned after Fadli's feedback.
- Setting labels in English (strict / balanced / free) like the rest of the app; the issue's Indonesian words are Fadli's description.
