Slice: i67-a
Branch: claude/i67-a-weighted-smart-shuffle
Issue: #67 (Fadli, "Smart shuffle berbobot"). PR body: `Refs #67` (i67-b closes the issue).
Depends on: i52 (listening history, `listens` table with raw rows), i54-a (`Track.genre`), and the slice of issue #66 that adds the rating store (the ROADMAP line for #66 that creates the Room rating table and its repository; check its id in docs/ROADMAP.md, likely `i66-a`). Do not start before all three are ticked.
Besar (two slices, new playback logic): Friday rule applies.
Gate: the automated gate in docs/WORKFLOW.md. Fadli checks the release on his phone; whether the picks "feel right" can only be judged there.

I67-A WEIGHTED SMART SHUFFLE, THE BASE (no learning yet)

WHAT FADLI WANTS
Smart shuffle (3c-8, #17) fills Up Next with random tracks from the whole library, so a rock song can be followed by K-pop. He wants the next picks to feel connected, like a radio, fully local: no network, no ML model, no audio analysis. This slice builds the filters, genre families, spread rule and Symfonium-style baskets. i67-b adds learning from his history, the skip signal and the "how similar" setting.

FIXED RULES (unchanged from today)
- Entry point, lifetime and restore of smart shuffle are unchanged: the Now Playing shuffle toggle with Up Next empty, top-up to `SMART_SHUFFLE_TARGET` (20) on every track change, off keeps what is queued, restored on cold start (#17).
- Never a track that is current, in Up Next or in this session's queue (today's exclusion set, unchanged).
- Media3 `shuffleModeEnabled` stays off while smart shuffle runs (3c-8 decision).
- Tap-to-play, play all and detail-screen shuffle are untouched.
- When the signals are missing, picks degrade step by step to today's plain random pick. A library with no genres, no ratings and no history must behave like today.

PM DECISIONS
1. Reference track: each pick is chosen relative to the track that is PLAYING at the moment of the pick (the initial fill and every top-up), as Fadli wrote. The spread rule (decision 6) uses the track the pick will directly follow in the queue.
2. Hard filters, in this order:
   a. Rating 1 or 2 (from #66): never picked. Not relaxed, even if it leaves fewer than 20 (a short Up Next is fine, today's small-library behaviour).
   b. Already in the session (today's exclusion set).
   c. Cooldown: tracks with a LISTENED play (i52's rule) in the last 24 hours. If fewer than `SMART_SHUFFLE_TARGET` candidates remain after (a)-(c), relax the cooldown to 6 hours, then drop it. Constants in one place.
3. Genre families: one static table in `playback/SmartShuffleFamilies.kt` (or inside `SmartShuffle.kt`; one place either way), mapping a normalized genre (`Track.genre`, lowercased) to a family by keyword. Families and their keywords (a starting list; the engineer may add obvious synonyms, listed in the status file):
   - ROCK: rock, metal, punk, alternative, grunge, indie, emo, hardcore, shoegaze, post-rock
   - POP: pop, k-pop, kpop, j-pop, jpop, c-pop, mandopop, dance-pop, idol, dangdut
   - HIPHOP_RNB: hip hop, hip-hop, hiphop, rap, trap, r&b, rnb, soul, funk
   - ELECTRONIC: electronic, electronica, edm, house, techno, trance, dubstep, drum and bass, dnb, synth, ambient, lo-fi, lofi
   - JAZZ_BLUES: jazz, blues, swing, bossa nova
   - CLASSICAL_SOUNDTRACK: classical, soundtrack, score, ost, orchestral, opera, anime, game
   - FOLK_ACOUSTIC: folk, acoustic, singer-songwriter, country, keroncong
   Matching: whole-word / hyphen-aware contains, the table is checked in a FIXED order and the first family that matches wins (so "synthpop" and "j-rock" land deterministically; write the order down and test those two). A genre that matches nothing is family OTHER, which matches only the exact same genre name (case-insensitive), never other OTHER genres.
4. Relatedness of a candidate to the reference:
   - Both have a family (not OTHER): related when the family is the same.
   - OTHER: related when the genre name is the same.
   - Reference or candidate without a genre (Fadli: untagged songs do not match everything): related when they share an artist (any name in `Track.artists`, case-insensitive) or both have a year and the years are at most 5 apart. Without artist and year overlap: not related.
   - If the reference itself has no genre, no artist overlap anywhere and no year: there is no related pool, use the whole filtered pool (fallback step, see 7).
5. Pool split and the out-of-family share: per pick, with probability `OUT_OF_FAMILY_SHARE` (default 0.15, one constant; i67-b turns it into the setting) the pick comes from the unrelated pool, otherwise from the related pool. If the chosen pool is empty, use the other one.
6. Spread: the pick must not have the same primary artist (case-insensitive, `Track.artists`; any shared artist counts) or the same album (`albumId`) as the track it directly follows in the queue. If every candidate in the chosen pool breaks this, ignore the spread rule for that pick rather than leave a gap.
7. Baskets (Symfonium-style), within the chosen pool, per pick:
   - HIGH, weight 0.5: favorite, OR rating 4-5, OR "often listened" = at least 3 LISTENED plays (i52).
   - MID, weight 0.3: at least one LISTENED play, or a tap play count (`play_counts`) above 0, and not HIGH.
   - NEW, weight 0.2 (about 1 of 5 slots, Fadli's "discovery"): never listened and never tapped, and not HIGH.
   - Rating 3 and unrated tracks are neutral: their basket comes from favorite/listens only.
   - Pick a basket by weight among the NON-EMPTY baskets (renormalized), then a track uniformly at random within it. Weights are constants in one place.
   - Fallback ladder, each step only when the previous gives nothing: related pool -> unrelated pool -> whole filtered pool -> plain random over the session-excluded library (today's behaviour, still never rating 1-2 and never in the session).
8. Determinism: everything takes an injected `Random` and an injected `now` (epoch millis), as today's `pickSmartShuffleTracks` does.

SCOPE
Pure logic (playback/, test-writer first, then playback-engineer):
- Replace the body of `pickSmartShuffleTracks` (keep the name or rename it; keep `smartShuffleTopUpCount` / `isUpNextEmpty`) with the weighted pick. It picks `count` tracks ONE AT A TIME, each pick's reference = the playing track, each pick's "follows" track = the previous pick (or the last queued track for the first one), each pick added to the exclusion set before the next.
- Inputs as one plain data class, e.g. `SmartShuffleSignals(ratings: Map<Long, Int>, favorites: Set<Long>, listens: Map<Long, ListenStat>, tapCounts: Map<Long, Int>)` with `ListenStat(listenedCount: Int, lastListenedAt: Long?)`, plus library, exclusion set, playing track, last queued track, count, now, random. No Android or Media3 types.
- Genre family table and `familyOf(genre: String?)` pure and tested.

Signals (data/ + wiring):
- A small `SmartShuffleSignalsSource` (data side, constructed in `SonataApplication` like the other repositories) that combines the rating repository (#66), `FavoriteRepository`, `play_counts` and the i52 listened plays into a `StateFlow<SmartShuffleSignals>` (aggregate per track in Kotlin or with one DAO query, your call; state it). Injected dispatcher for any `combine`/`flowOn` (hard rule). Starts collecting lazily; an empty snapshot until loaded (picks then fall back, as above).
- `PlaybackController` reads the current snapshot (`.value`) at each pick (initial fill, top-ups and the cold-start restore refill). Pass it in the same place the library snapshot is passed today (NowPlayingViewModel / MainActivity restore path), or give the controller the source; keep the public API small and say what you picked.
- No Room schema change in this slice. If you need a new DAO query on `listens`, add it without changing the schema.

Docs:
- docs/ARCHITECTURE.md: a short "Smart shuffle selection" paragraph: filters, families table location, relatedness, baskets, constants, fallback ladder.

TESTS FIRST (test-writer)
- `familyOf`: "Rock", "Alternative Rock", "Heavy Metal", "K-Pop", "J-Pop", "synthpop" and "j-rock" (land per the fixed order), "Hip-Hop", "R&B", "Soundtrack", "Keroncong", unknown "Gamelan" -> OTHER, null -> no genre.
- Same-family candidates win clearly more often than other families over many seeded picks (for example over 1000 picks with a balanced library: related share near 0.85, out-of-family near 0.15, with a tolerance).
- Rating 1-2 never appears, even when nothing else is left (fewer than `count` returned).
- No track repeats within one call and nothing from the exclusion set appears.
- No two consecutive picks share an artist or album when an alternative exists; the rule gives way when no alternative exists.
- Cooldown: a track listened 2 hours ago is skipped while enough others exist, and is used again after the relax steps when the library is small.
- Baskets: with HIGH/MID/NEW all populated, shares near 0.5 / 0.3 / 0.2; an empty basket renormalizes.
- Untagged reference: same-artist or close-year candidates are preferred; untagged candidates are not "related" to a tagged rock reference.
- Fallback: empty signals and no genres anywhere -> uniform random over the non-excluded library (today's behaviour); a library with nothing left returns empty without crashing.
- `SmartShuffleSignalsSource`: combines the sources into the right per-track snapshot (fake repositories, injected test dispatcher).

DONE MEANS
- `ci` green (unit tests, assembleDebug, assembleRelease, lint, Roborazzi; no UI change, so no new screenshots).
- Turning smart shuffle on fills Up Next with picks that follow the rules above; top-ups and the cold-start restore use the same weighted pick.
- With no genres, ratings or history the behaviour equals today's.
- docs/status/i67-a.md says plainly: the selection logic is unit-tested, but whether the picks feel connected depends on Fadli's genre tags and history and can only be judged on his phone; the controller wiring (top-up timing) cannot be unit-tested without a real MediaController, as 3c-8 already noted.
- ROADMAP: tick the i67-a line. ARCHITECTURE.md paragraph added.
- PR `## Catatan rilis`, e.g. "Smart shuffle sekarang memilih lagu yang nyambung dengan lagu yang sedang diputar (genre, artis, tahun), lebih sering memutar favorit dan lagu berating tinggi, tidak memutar lagu berating 1-2, dan sesekali menyelipkan lagu yang belum pernah kamu dengar."

NOT IN THIS SLICE
- No learning from listening order, no skip penalty, no setting (i67-b).
- No "start radio from this song" action (optional idea after i67-b, not planned).
- No UI change, no new string, no Room schema change, no new dependency, no network.

ASSUMPTIONS (PM, 2026-10-23)
- Cooldown 24 h, relaxed to 6 h then off when the library runs short (Fadli asked the PM to choose).
- "Often listened" = 3 or more listened plays; tap counts alone make a track MID, not HIGH.
- Out-of-family share 0.15 (about 1 of 7 picks) until i67-b makes it a setting.
- Year closeness for untagged songs: 5 years.
- Fadli wrote "riwayat issue 13"; #13 is the favorite heart, the dated history is #52 (i52). This plan uses i52.
- Ratings come from #66 (in-app rating stored in Room), not from file tags.
