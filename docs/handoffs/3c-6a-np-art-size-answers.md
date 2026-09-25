Answers / revision for: 3c-6a (docs/handoffs/3c-6a-np-art-size.md)
Branch: the EXISTING worktree-np-art-size (currently at commit 1f6d537, status ready-for-review — the 240dp to 480dp change landed as specified). Do NOT create a new worktree — resume on worktree-np-art-size, add one more commit, update docs/status/3c-6a.md's commit id.

WHAT FADLI WANTS
Having seen the 2x version, his ask: "i want it a bit more bigger like 1.5x, whats in it also scale 1.5x bigger" — one more 1.5x pass on top of what's already built, applied to both the tile's max size AND its halftone dot texture (which the first pass deliberately left alone, so the dots got relatively finer as the tile grew — see below).

THE CHANGE (both in NowPlayingScreen.kt, both a straight 1.5x of the CURRENT value)
- `NOW_PLAYING_ART_MAX`: 480.dp -> 720.dp.
- `NOW_PLAYING_ART_CELL`: 8.dp -> 12.dp. This one matters: the halftone cell formula is `cellSize = NOW_PLAYING_ART_CELL * (artSize / NOW_PLAYING_ART_MAX)`, a ratio against the max, so the first pass (doubling only ART_MAX) left the dots the same absolute size as before at full size — meaning more, finer dots on the bigger tile rather than the same coarse print scaled up. Scaling ART_CELL by the same 1.5x as ART_MAX keeps the dot-to-tile ratio exactly what it is in the current (already-2x) build, just enlarged 1.5x further along with everything else — which is what "what's in it also scale 1.5x bigger" is asking for.

Everything else about this constant's behavior still holds from the first pass and needs no new work: `artMax = minOf(NOW_PLAYING_ART_MAX.roundToPx(), width)` already caps the tile to the screen's content width, and the layout already scrolls if the bigger tile plus controls don't fit the viewport. Worth saying plainly in the status file: at a 720dp target, the tile will almost always be width-capped on a real phone (content width after padding is typically in the 340-390dp range) — so in practice this reads as "as big as the screen allows," not literally 720dp. That's expected, not a bug; note it so Fadli isn't surprised the number in the code is much bigger than what he sees.

RULES
Same as the original handoff: if a test hardcodes either constant's old value, update it; `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` (JAVA_HOME = the Android Studio JBR). Commit on worktree-np-art-size only.

REPORT
Update docs/status/3c-6a.md: the new constants, the old/new art size at a couple of representative content widths (same as the first pass reported), and confirm the dot density (cell-to-tile ratio) matches the current build's look, just scaled up.
