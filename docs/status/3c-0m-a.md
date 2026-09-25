Slice: 3c-0m-a
Branch: worktree-mini-player-scale
Commit: e9d3a948b6d1240efbd0ce7049cd4e789bf351bb
Status: ready-for-review
Updated: 2026-09-25 (scaled 1.4x; Fadli saw 2x, then 1.5x, and asked for 1.4x)

Summary: The mini-player bar is scaled 1.4x, with everything inside it scaled to match (Fadli's request after his device look at 3c-0m). The handoff asked for 2x; Fadli said that was too big, then asked for 1.5x, then 1.4x, so this branch is 1.4x (the 2x and 1.5x builds exist in earlier commits on this branch and are superseded). Only `ui/nowplaying/MiniPlayer.kt` changed (plus one new unit test file). The 22dp side margin stays, so the bar's content still lines up horizontally with the rest of the app.

Constants, old (3c-0m) to new (1.4x), all in `MiniPlayer.kt` (fractional dp/sp are fine: they snap to whole pixels at draw time):
| Constant | 3c-0m | Now (1.4x) | (1.5x / 2x, superseded) |
|---|---|---|---|
| `BAR_HEIGHT` | 58dp | 81.2dp | 87 / 116dp |
| `WAVE_AMPLITUDE` | 6dp | 8.4dp | 9 / 12dp |
| `WAVE_PERIOD` | 48dp | 67.2dp | 72 / 96dp |
| `THUMBNAIL_SIZE` | 34dp | 47.6dp | 51 / 68dp |
| `TOUCH_TARGET` (play/pause) | 48dp | 67.2dp | 72 / 96dp |
| `PLAY_CIRCLE_SIZE` | 24dp | 33.6dp | 36 / 48dp |
| `TitleStyle` | 12sp / line 15sp | 16.8sp / line 21sp | 18 / 22.5, 24 / 30sp |
| `ArtistStyle` | 10sp / line 13sp | 14sp / line 18.2sp | 15 / 19.5, 20 / 26sp |
| `EqualizerBars` height | 14dp | 19.6dp | 21 / 28dp |
| Spacers: thumbnail to text / text to EQ / EQ to edge | 10 / 10 / 4dp | 14 / 14 / 5.6dp | 15 / 15 / 6, 20 / 20 / 8dp |
| Pause glyph: bar width x height, gap | 2 x 14dp, 5dp | 2.8 x 19.6dp, 7dp | 3 x 21, 7.5 / 4 x 28, 10dp |
| Play glyph: width x height, right nudge | 9 x 12dp, 1dp | 12.6 x 16.8dp, 1.4dp | 13.5 x 18, 1.5 / 18 x 24, 2dp |
| `SIDE_PADDING` | 22dp | 22dp (unchanged, on purpose) | 22dp |
| `ARTIST_ALPHA`, `DISABLED_ALPHA` | 0.7, 0.4 | unchanged (opacities) | |
The thumbnail's halftone cell comes from `cellSizeForTile(THUMBNAIL_SIZE)`, so it scaled with the tile with no separate change (still about 10.7 dots across, each dot 1.4x as large). The torn-edge maths (`tornBarPath`, `TornEdge.kt`) is unchanged; only the amplitude and period passed in changed. `MainActivity.kt` is untouched (the Scaffold's bottomBar sizes to whatever the bar reports).

The PlayPauseButton end-offset arithmetic (the sanity check the handoff asked for). The old formula was `padding(end = SIDE_PADDING - (TOUCH_TARGET - PLAY_CIRCLE_SIZE) / 2)`.
- At 1.4x: `22dp - (67.2dp - 33.6dp) / 2 = 22dp - 16.8dp = 5.2dp`. That is positive, so the handoff's formula would have worked as written: the 67.2dp touch target sits 5.2dp inside the screen edge, and the 33.6dp circle in it (16.8dp of air each side) lands exactly 22dp from the edge, where the design wants it. No problem at this size.
- At 2x it was `22dp - 24dp = -2dp`, and `Modifier.padding` throws on a negative value (it would have crashed the bar), which is why the placement became an offset. I kept the offset at 1.5x because it is tested and does not depend on the sign: `Modifier.offset(x = playPauseOffset(SIDE_PADDING, TOUCH_TARGET, PLAY_CIRCLE_SIZE))`, with `playPauseOffset = (touchTarget - circle) / 2 - sidePadding`, a small pure function written test first. It gives -5.2dp for the current sizes (identical placement to a 5.2dp end padding) and -10dp for the original 3c-0m sizes. Side effect versus padding: the offset does not reserve layout space, so the info area no longer loses 22dp on the right; the bar's content is otherwise laid out as before. Same "target bigger than the glyph, nudge so the glyph sits on the margin" idea as `SortIconButton` and the Tracks trailing cluster.
- Deviation from "just scale the constants": the padding is now an offset (above), because the arithmetic is only safe at some sizes.

Tests: `PlayPauseOffsetTest`, written first (the stub threw NotImplementedError and 5 tests failed before the implementation), covers the original sizes (-10dp), the 1.5x sizes (-4dp), the 1.4x sizes (-5.2dp, compared with a float tolerance), the 2x sizes (+2dp), target equal to circle, air equal to margin, and a zero margin. `./gradlew testDebugUnitTest assembleDebug compileDebugAndroidTestKotlin` (JAVA_HOME = Android Studio JBR): BUILD SUCCESSFUL, 593 unit tests, 0 failures. The existing `MiniPlayerTextTest` is unchanged and passes; the instrumented `MiniPlayerSemanticsTest` (48dp minimum for the play/pause target: it is 67.2dp now) compiles but was not run. No code review round: this is scaling constants plus a three-line pure function.

Verified on an emulator or device: nothing. Headless session, no emulator.
Not verified (needs Fadli's look):
- Proportions at 1.4x: "the same mini-player, just bigger", not stretched or empty; thumbnail, text, EQ and play circle bigger together.
- Room for the title: on a 411dp screen the info area leaves about 225dp for the text (411 - 22 margin - 47.6 thumbnail - 14 - 14 - about 16 EQ - 5.6 - 67.2 play target), and JetBrains Mono at 16.8sp is about 10.1dp per character, so about 22 characters of the title fit before the ellipsis (about 17 on a 360dp screen). Long titles are still cut, but far less than at 2x.
- The play circle's position against the screen edge: it should sit 22dp in, like everything else.
- The bar's bottom against the system inset: the bar has no navigation-bar inset handling (the known 3c-0m follow-up: the gesture pill or 3-button nav sits over the bottom of the bar; Fadli's earlier screenshot shows the gesture pill over it). The bar is 81.2dp now instead of 58dp, so it has more to cover. I could not check a device profile headlessly. Worth its own small slice.
- Whether 81.2dp of bar over the screen bottom costs too much list space (the Scaffold's inner padding grows by about 23dp).

Adjacent problems noticed: the 3c-0m nav-bar inset issue (above) is still open.
