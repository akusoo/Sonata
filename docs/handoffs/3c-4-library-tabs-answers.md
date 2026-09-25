Answers / revision for: 3c-4 (docs/handoffs/3c-4-library-tabs.md)
Branch: the EXISTING worktree-library-tabs, already at ready-for-review (commit a8ce641 plus the status-file commit 1ba1e99). Do NOT create a new worktree or a new branch for this — resume work on worktree-library-tabs, add one more commit, and update docs/status/3c-4.md's commit id and Updated date when done. It goes back to ready-for-review after this fix, for another look.

WHAT FADLI SAW ON HIS DEVICE
A screenshot of the built Tracks tab: the sort icon (the icon-only state from section 2 of the handoff, since nothing is filtered/sorted away from default) sits in its own row, well below the `TRACKS ALBUMS ARTISTS` sub-tab row, with visibly more vertical space around it than the rhythm of the rest of the screen. His words: "look at the sort button it doesn't align with the rest of it - track album artist."

THE FIX
The handoff's section 2 had the icon-only state rendering in its own row below the sub-tabs (inherited from the old interim row's position, which made sense back when it held a FilterChip alongside the icon). With the chip gone, that leftover row just floats. Restructure it instead of just tightening padding:

- Icon-only state (nothing active): put the sort icon ON THE SAME ROW as the sub-tab row itself, right-aligned, vertically centered against the `TRACKS`/`ALBUMS`/`ARTISTS` labels. No separate row at all in this state — remove the floating row entirely.
- Active state (something is on — the `sort: …` / `FAVORITES ONLY` / `clear` line from section 2): keeps its own row directly under the sub-tabs, exactly as board 27 and the original handoff describe. That part was never the complaint and doesn't change.
- So concretely: the sub-tab row becomes a `Row` with the three tabs on the left and, conditionally, the sort icon on the right (`Arrangement.SpaceBetween` or a trailing icon after a `Spacer(Modifier.weight(1f))`, matching the pattern `NavHeader` already uses for its own tabs-plus-search-field row). Only when `showEntryLine` flips true does the icon disappear from that row and the separate text-line row appear beneath it.
- Keep the icon at 48dp touch target and its existing content description/behavior (opens the same interim sort/favorites dropdown) — only its position changes.

ALSO FIX (from the scheduled review, docs/status/review-library-tabs-1ba1e99.md — blocking)
`LibraryFilterBar.kt`: the `FAVORITES ONLY` label's underline is drawn in `SonataShock` (`#FF2F6B`, the decorative-only accent). It should be `MaterialTheme.colorScheme.primary` (accentStrong, `#CF003C`) — this is an active-filter indicator, the same category as the selected sort check (which the code already renders correctly with `colors.primary` in the same file's `CheckMark()`), not decoration. One-line fix: swap the color in that `drawLine` call. The label text itself is already correct (ink/`onBackground`); only the underline's color changes. Roll this into the same commit as the sort-icon repositioning above — no need for a separate one.

RULES
Same as the original handoff: 48dp target, accentStrong for any active tint, dispatcher injection if you touch any flow, TDD for anything with real logic (this is layout-only, so likely just an instrumented-test update if one already asserts the icon's position/row structure). Re-run the full pipeline (test-writer/implementer/code-reviewer isn't required to restart from scratch for a change this size, but do re-run `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`, JAVA_HOME = the Android Studio JBR). Commit on worktree-library-tabs only.

REPORT
Update docs/status/3c-4.md in place: note this fix under a short "Revision after Fadli's device look" addition (don't rewrite the whole file), new commit id, confirm the icon-only state now shares the sub-tab row.
