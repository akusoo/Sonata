Slice: 3c-6a
Worktree: np-art-size        (branch worktree-np-art-size)
Depends on: 3c-6 (merged)
Parallel with: 3c-4 (Library tabs — different file, `NowPlayingScreen.kt` only)
Gate: Fadli's look (art size and screen behavior at large font / short screens)

3c-6a NOW PLAYING ART SIZE (follow-up to 3c-6, Fadli's own device look)

SETUP
Follow docs/WORKFLOW.md. Create a git worktree named np-art-size (branch worktree-np-art-size) off master. Touch only `ui/nowplaying/NowPlayingScreen.kt`. Write docs/status/3c-6a.md from the template when you finish.

GOAL
Fadli's request after seeing 3c-6 on his phone: make the album art on Now Playing noticeably bigger — about double today's size — and let the screen accommodate it.

THE CHANGE
`NOW_PLAYING_ART_MAX` (bottom of `NowPlayingScreen.kt`) is currently `240.dp`. Change it to `480.dp` — literally double.

That single constant is already what you need, because of how `ArtAndControlsLayout` uses it (read its kdoc and the surrounding code before touching anything):
- `artMax = minOf(NOW_PLAYING_ART_MAX.roundToPx(), width)` already caps the tile to the screen's content width, so doubling the constant cannot push the tile off-screen horizontally — on a typical phone width the tile will land at whatever `width` allows, not the full 480dp.
- The halftone cell size is already computed as `NOW_PLAYING_ART_CELL * (artSize / NOW_PLAYING_ART_MAX)`, a ratio against the max — so raising the max keeps the same dot density at full size with no separate change needed.
- The whole art-plus-controls column already sits inside a vertical scroll, and the layout's own kdoc says it "is at least [availableHeight] tall (content stays centred) and taller only when the smallest art plus the controls still don't fit, which is what the scroll is for." That's "make it taller" already built in — a bigger art tile that doesn't fit the viewport just makes the screen scroll a bit on a shorter phone; nothing new to build there.

Leave `NOW_PLAYING_ART_MIN` (96.dp), the gap constants (`NOW_PLAYING_ART_GAP` 20dp, `NOW_PLAYING_RULE_GAP` 12dp, `NOW_PLAYING_RULE_HEIGHT` 3dp) and `NOW_PLAYING_RULE_WIDTH_FRACTION` (0.85f) unchanged — they're fixed dp values, not proportional to the art size, so a much bigger tile will have relatively tighter-looking gaps around it than before. That's expected from this one-constant change; flag it in the status file as something for Fadli to eyeball, not something to fix here. If it looks clearly wrong once built, that's a follow-up, not part of this slice.

RULES
- If any existing test hardcodes `240.dp`/`NOW_PLAYING_ART_MAX`'s value, update it to match; if none do, a short new test is enough to confirm `artMax` is capped by width when width is less than 480dp and equals 480dp when there's room (extend the existing `ArtAndControlsLayout`-adjacent test file if one covers this logic; if the sizing math has no unit coverage today, a small pure-function extraction isn't required just for this — check first before adding structure that doesn't already exist).
- `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` (JAVA_HOME = the Android Studio JBR). All existing tests must keep passing.
- Commit on the worktree branch only. Do not merge, do not touch master, docs/ROADMAP.md or docs/handoffs/.

REPORT (docs/status/3c-6a.md)
The old and new art size at a couple of representative widths (e.g. 360dp and 411dp content width after padding), whether the screen now scrolls on a short/large-font device where it didn't before, and confirmation the halftone dot density looks the same as before at full size (ratio-preserved, not eyeballed).

GATE (Fadli's own)
His look at the new art size — big enough, not comically large, gaps still read fine — on his own phone, plus a glance at a short-screen/large-font case (the existing 360x640 short-screen test data point, if easy to reproduce) to confirm the "taller" behavior via scroll rather than clipping. No TalkBack needed (no accessibility surface changes here).
