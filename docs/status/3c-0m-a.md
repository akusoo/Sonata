Slice: 3c-0m-a
Branch: worktree-mini-player-scale
Commit: 29474bd63e47b1031b4f86bdef2c21d70a597cfa
Status: ready-for-review
Updated: 2026-09-25 (scaled 1.5x after Fadli saw 2x: "too big")

Summary: The mini-player bar is scaled 1.5x, with everything inside it scaled to match (Fadli's request after his device look at 3c-0m). The handoff asked for 2x; Fadli said that was too big and asked for 1.5x, so this branch is 1.5x (the 2x build existed in two earlier commits on this branch and is superseded). Only `ui/nowplaying/MiniPlayer.kt` changed (plus one new unit test file). The 22dp side margin stays, so the bar's content still lines up horizontally with the rest of the app.

Constants, old (3c-0m) to new (1.5x), all in `MiniPlayer.kt`:
| Constant | 3c-0m | Now (1.5x) | (2x, superseded) |
|---|---|---|---|
| `BAR_HEIGHT` | 58dp | 87dp | 116dp |
| `WAVE_AMPLITUDE` | 6dp | 9dp | 12dp |
| `WAVE_PERIOD` | 48dp | 72dp | 96dp |
| `THUMBNAIL_SIZE` | 34dp | 51dp | 68dp |
| `TOUCH_TARGET` (play/pause) | 48dp | 72dp | 96dp |
| `PLAY_CIRCLE_SIZE` | 24dp | 36dp | 48dp |
| `TitleStyle` | 12sp / line 15sp | 18sp / line 22.5sp | 24sp / 30sp |
| `ArtistStyle` | 10sp / line 13sp | 15sp / line 19.5sp | 20sp / 26sp |
| `EqualizerBars` height | 14dp | 21dp | 28dp |
| Spacers: thumbnail to text / text to EQ / EQ to edge | 10 / 10 / 4dp | 15 / 15 / 6dp | 20 / 20 / 8dp |
| Pause glyph: bar width x height, gap | 2 x 14dp, 5dp | 3 x 21dp, 7.5dp | 4 x 28dp, 10dp |
| Play glyph: width x height, right nudge | 9 x 12dp, 1dp | 13.5 x 18dp, 1.5dp | 18 x 24dp, 2dp |
| `SIDE_PADDING` | 22dp | 22dp (unchanged, on purpose) | 22dp |
| `ARTIST_ALPHA`, `DISABLED_ALPHA` | 0.7, 0.4 | unchanged (opacities) | |
The thumbnail's halftone cell comes from `cellSizeForTile(THUMBNAIL_SIZE)`, so it scaled with the tile with no separate change (still about 10.7 dots across, each dot 1.5x as large). The torn-edge maths (`tornBarPath`, `TornEdge.kt`) is unchanged; only the amplitude and period passed in changed. `MainActivity.kt` is untouched (the Scaffold's bottomBar sizes to whatever the bar reports).

The PlayPauseButton end-offset arithmetic (the sanity check the handoff asked for). The old formula was `padding(end = SIDE_PADDING - (TOUCH_TARGET - PLAY_CIRCLE_SIZE) / 2)`.
- At 1.5x: `22dp - (72dp - 36dp) / 2 = 22dp - 18dp = 4dp`. That is positive, so the handoff's formula would have worked as written: the 72dp touch target sits 4dp inside the screen edge, and the 36dp circle in it (18dp of air each side) lands exactly 22dp from the edge, where the design wants it. No problem at this size.
- At 2x it was `22dp - 24dp = -2dp`, and `Modifier.padding` throws on a negative value (it would have crashed the bar), which is why the placement became an offset. I kept the offset at 1.5x because it is tested and does not depend on the sign: `Modifier.offset(x = playPauseOffset(SIDE_PADDING, TOUCH_TARGET, PLAY_CIRCLE_SIZE))`, with `playPauseOffset = (touchTarget - circle) / 2 - sidePadding`, a small pure function written test first. It gives -4dp for the current sizes (identical placement to the 4dp end padding) and -10dp for the original 3c-0m sizes. Side effect versus padding: the offset does not reserve layout space, so the info area no longer loses 22dp on the right; the bar's content is otherwise laid out as before. Same "target bigger than the glyph, nudge so the glyph sits on the margin" idea as `SortIconButton` and the Tracks trailing cluster.
- Deviation from "just scale the constants": the padding is now an offset (above), because the arithmetic is only safe at some sizes.

Tests: `PlayPauseOffsetTest`, written first (the stub threw NotImplementedError and 5 tests failed before the implementation), covers the original sizes (-10dp), the 1.5x sizes (-4dp), the 2x sizes (+2dp), target equal to circle, air equal to margin, and a zero margin. `./gradlew testDebugUnitTest assembleDebug compileDebugAndroidTestKotlin` (JAVA_HOME = Android Studio JBR): BUILD SUCCESSFUL, 592 unit tests, 0 failures. The existing `MiniPlayerTextTest` is unchanged and passes; the instrumented `MiniPlayerSemanticsTest` (48dp minimum for the play/pause target: it is 72dp now) compiles but was not run. No code review round: this is scaling constants plus a three-line pure function.

Verified on an emulator or device: nothing. Headless session, no emulator.
Not verified (needs Fadli's look):
- Proportions at 1.5x: "the same mini-player, just bigger", not stretched or empty; thumbnail, text, EQ and play circle bigger together.
- Room for the title: on a 411dp screen the info area leaves about 213dp for the text (411 - 22 margin - 51 thumbnail - 15 - 15 - about 17 EQ - 6 - 72 play target), and JetBrains Mono at 18sp is about 10.8dp per character, so about 19 characters of the title fit before the ellipsis (about 15 on a 360dp screen). Long titles are still cut, but far less than at 2x.
- The play circle's position against the screen edge: it should sit 22dp in, like everything else.
- The bar's bottom against the system inset: the bar has no navigation-bar inset handling (the known 3c-0m follow-up: the gesture pill or 3-button nav sits over the bottom of the bar; Fadli's earlier screenshot shows the gesture pill over it). The bar is 87dp now instead of 58dp, so it has more to cover. I could not check a device profile headlessly. Worth its own small slice.
- Whether 87dp of bar over the screen bottom costs too much list space (the Scaffold's inner padding grows by 29dp).

Adjacent problems noticed: the 3c-0m nav-bar inset issue (above) is still open.
