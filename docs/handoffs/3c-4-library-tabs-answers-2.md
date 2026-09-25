Answers / revision (round 2) for: 3c-4 (docs/handoffs/3c-4-library-tabs.md)
Branch: the EXISTING worktree-library-tabs (currently at commit 4439f84, status ready-for-review — the sort-icon repositioning and the FAVORITES ONLY color fix from round 1 both landed and Fadli confirmed the sort icon now sits correctly on the sub-tab row). Do NOT create a new worktree — resume on worktree-library-tabs, add one more commit, update docs/status/3c-4.md's commit id.

WHAT FADLI SAW
With the sort icon now on the sub-tab row, he noticed the Tracks list's trailing column (duration, heart, `⋮`) doesn't line up with it: "the sort button doesnt align with the 3 point on the tracklist... move those track length, like button and 3 point to align with the sort button so everything look universal alignment."

THE CAUSE (confirmed by reading the code, not guessing)
`SortIconButton` (LibraryFilterBar.kt) is deliberately nudged `Modifier.offset(x = 12.dp, y = 6.dp)` — its own comment explains why: a 48dp `IconButton`'s 24dp icon sits centred in its touch target, so the icon's visible right edge is naturally ~12dp inboard of the target's edge; the nudge cancels that out so the *glyph*, not just the target, lines up with the 22dp screen margin.
`LedgerTrackRow`'s trailing content (`Text` duration, `TrackFavoriteButton`, `TrackOverflowMenu`, all in `LibraryScreen.kt`) has no such nudge — `TrackOverflowMenu`'s `IconButton` is plain. `LedgerRow`'s own `contentPadding` already uses the same `SCREEN_SIDE_PADDING` (22dp) as the sub-tab row, so the row's content box right edge does match — it's specifically the `⋮` glyph inside its button that sits ~12dp further left than the sort icon's glyph above it. That's the misalignment.

THE FIX
In `LedgerTrackRow`'s `trailing` lambda, wrap the three items (duration `Text`, `TrackFavoriteButton`, `TrackOverflowMenu`) in one `Row` with `Modifier.offset(x = 12.dp)` and keep `Arrangement.spacedBy(12.dp)` inside it — the same nudge amount and direction as `SortIconButton`, applied to the whole cluster so all three (not just the `⋮`) shift right together, matching Fadli's "move those track length, like button and 3 point" wording. Do not change `TrackOverflowMenu`, `TrackFavoriteButton` or the duration `Text` themselves — only wrap and nudge the group. Do not touch the plain `TrackRow` (Search's row) — this is Tracks-tab-only, same file scope as round 1.
Leave `LedgerRow` itself untouched (generic, reused by nothing else yet) — the fix belongs entirely in `LedgerTrackRow`'s call site.

RULES
Same as before: 48dp targets stay met (the nudge moves the visible glyph, not the touch target math), dispatcher injection n/a here, TDD n/a (pure layout, no new logic) — if an existing instrumented test asserts exact row layout/positions, update it; otherwise a quick manual note in the status file is enough since this is visual alignment, not new behavior. Re-run `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` (JAVA_HOME = the Android Studio JBR). Commit on worktree-library-tabs only.

REPORT
Update docs/status/3c-4.md: a short "Revision 2 after Fadli's device look" note, new commit id, confirm the trailing cluster's right edge now matches the sort icon's.
