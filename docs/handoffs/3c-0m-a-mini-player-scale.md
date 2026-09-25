Slice: 3c-0m-a
Worktree: mini-player-scale        (branch worktree-mini-player-scale)
Depends on: 3c-0m (merged)
Parallel with: worktree-library-tabs (Library tabs, different file), worktree-np-art-size (Now Playing art, different file) — no overlap
Gate: Fadli's look (the bar's new size and everything scaled inside it, on a real screen)

3c-0m-a MINI PLAYER SCALE (follow-up to 3c-0m, Fadli's own device look)

SETUP
Follow docs/WORKFLOW.md. Create a git worktree named mini-player-scale (branch worktree-mini-player-scale) off master. Touch only `ui/nowplaying/MiniPlayer.kt`. Write docs/status/3c-0m-a.md from the template when you finish.

GOAL
Fadli's request: double the mini-player bar and scale everything inside it to match — a bigger bar with a bigger thumbnail, bigger text, a bigger EQ and a bigger play/pause circle, not just a taller empty bar.

THE CHANGE
Every dp/sp constant in MiniPlayer.kt that describes the bar's own size or its internal content doubles. One deliberate exception: `SIDE_PADDING` (22.dp) is the same screen-edge margin every other screen uses (`SCREEN_SIDE_PADDING` in ui/common) — it stays 22.dp so the bar's content still lines up with the rest of the app horizontally; only the bar's height and what's inside it get bigger.

Double these:
- `BAR_HEIGHT`: 58.dp -> 116.dp
- `WAVE_AMPLITUDE`: 6.dp -> 12.dp
- `WAVE_PERIOD`: 48.dp -> 96.dp
- `THUMBNAIL_SIZE`: 34.dp -> 68.dp
- `TOUCH_TARGET`: 48.dp -> 96.dp
- `PLAY_CIRCLE_SIZE`: 24.dp -> 48.dp
- `TitleStyle`: fontSize 12.sp -> 24.sp, lineHeight 15.sp -> 30.sp
- `ArtistStyle`: fontSize 10.sp -> 20.sp, lineHeight 13.sp -> 26.sp
- `EqualizerBars(... height = 14.dp ...)` call: 14.dp -> 28.dp
- The three `Spacer` widths in the info row (thumbnail-to-text, text-to-EQ, EQ-to-edge): 10.dp -> 20.dp, 10.dp -> 20.dp, 4.dp -> 8.dp
- Inside `PlayPauseButton`'s hand-drawn glyphs (the pause bars and the triangle): every dp value doubles too (bar width 2.dp -> 4.dp, bar height 14.dp -> 28.dp, gap 5.dp -> 10.dp; triangle width 9.dp -> 18.dp, height 12.dp -> 24.dp, the 1.dp nudge -> 2.dp) — these are hand-tuned shapes, not derived from another constant, so they need to be changed individually, by the same 2x factor, to keep looking like the same glyph at the new size.

Leave unchanged: `SIDE_PADDING` (see above), `ARTIST_ALPHA`, `DISABLED_ALPHA` (opacity values, not sizes), the torn-edge wave math logic in `tornBarPath`/`TornEdge.kt` itself (only the amplitude/period values passed into it change, not the function), and the `cellSizeForTile()` call for the thumbnail's halftone (it already derives the dot cell from whatever tile size it's given, so doubling `THUMBNAIL_SIZE` automatically doubles the dot cell too — no separate change needed there, unlike Now Playing's art tile which uses a different, non-derived formula).

Sanity check before you finish: `PlayPauseButton`'s modifier does `end = SIDE_PADDING - (TOUCH_TARGET - PLAY_CIRCLE_SIZE) / 2` — with the new values that's `22.dp - (96.dp - 48.dp) / 2 = 22.dp - 24.dp = -2.dp`, a small negative offset. Walk through what that means visually (whether the touch target now extends 2dp past the screen margin, and whether the 48dp circle inside it still lands where a 22dp margin from the circle's edge would put it) and say so plainly in the status file — don't just apply the arithmetic and move on. If it looks wrong once built, adjust `SIDE_PADDING`'s use in that one formula (not the constant itself) so the play circle's own edge, not the touch target's, sits 22dp from the screen edge — matching how `SortIconButton` and the old `TrackOverflowMenu` nudge already handle the same "touch target bigger than the visible glyph" problem elsewhere in this codebase. Flag whichever you do as a deviation with the reason.

Nothing about `MainActivity.kt` needs to change — `MiniPlayer` sits in the Scaffold's `bottomBar` slot, which sizes itself to whatever height the bar reports, so a taller bar is handled automatically.

RULES
- No new logic here (this is scaling existing constants), so no new unit tests are required unless the PlayPauseButton offset sanity check above leads you to change the *formula*, not just its inputs — in that case, treat it like a small pure-function extraction and cover it, same as other constant-math fixes in this repo have been.
- 48dp minimum touch target still applies — `TOUCH_TARGET` only grows, so this isn't at risk.
- `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` (JAVA_HOME = the Android Studio JBR). All existing tests (including `miniPlayerTextLines`, if it has its own test file) must keep passing — this slice doesn't touch that function's logic, only sizes and styles around it.
- Commit on the worktree branch only. Do not merge, do not touch master, docs/ROADMAP.md or docs/handoffs/.

REPORT (docs/status/3c-0m-a.md)
Every constant's old and new value in one place (easy for Fadli to sanity-check against what he sees), what you found and did about the `PlayPauseButton` end-offset arithmetic above, and confirmation the bar still fits comfortably above the safe-area/nav-bar inset on a real device profile if you can check that headlessly (if not, flag it as needing Fadli's look, same as the existing 3c-0m follow-up about the 3-button nav-bar inset).

GATE (Fadli's own)
His look at the new bar on his phone: proportions still read as "the same mini-player, just bigger" rather than stretched or empty-feeling, the thumbnail/text/EQ/play-circle all visibly bigger together, and the play/pause circle's positioning relative to the screen edge (the offset math flagged above) looks right in practice. No TalkBack needed — no new accessibility surface, same structure just resized.
