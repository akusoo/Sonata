Slice: 3c-0m-a
Branch: worktree-mini-player-scale
Commit: efab1fa70a3236eebd633263686b6596fc0d2683
Status: ready-for-review
Updated: 2026-09-25

Summary: The mini-player bar is doubled, with everything inside it scaled to match (Fadli's request after his device look at 3c-0m). Only `ui/nowplaying/MiniPlayer.kt` changed (plus one new unit test file). The 22dp side margin stays, so the bar's content still lines up horizontally with the rest of the app.

Constants, old to new (all in `MiniPlayer.kt`):
| Constant | Old | New |
|---|---|---|
| `BAR_HEIGHT` | 58dp | 116dp |
| `WAVE_AMPLITUDE` | 6dp | 12dp |
| `WAVE_PERIOD` | 48dp | 96dp |
| `THUMBNAIL_SIZE` | 34dp | 68dp |
| `TOUCH_TARGET` (play/pause) | 48dp | 96dp |
| `PLAY_CIRCLE_SIZE` | 24dp | 48dp |
| `TitleStyle` | 12sp / line 15sp | 24sp / line 30sp |
| `ArtistStyle` | 10sp / line 13sp | 20sp / line 26sp |
| `EqualizerBars` height | 14dp | 28dp |
| Spacers: thumbnail to text / text to EQ / EQ to edge | 10 / 10 / 4dp | 20 / 20 / 8dp |
| Pause glyph: bar width x height, gap | 2 x 14dp, 5dp | 4 x 28dp, 10dp |
| Play glyph: width x height, right nudge | 9 x 12dp, 1dp | 18 x 24dp, 2dp |
| `SIDE_PADDING` | 22dp | 22dp (unchanged, on purpose) |
| `ARTIST_ALPHA`, `DISABLED_ALPHA` | 0.7, 0.4 | unchanged (opacities) |
The thumbnail's halftone cell comes from `cellSizeForTile(THUMBNAIL_SIZE)`, so it doubled with the tile with no separate change (about 21 dots across a 68dp tile? no: the same ~10.7 across as before, each dot twice the size). The torn-edge maths (`tornBarPath`, `TornEdge.kt`) is unchanged; only the amplitude and period passed in changed. `MainActivity.kt` is untouched (the Scaffold's bottomBar sizes to whatever the bar reports).

The PlayPauseButton end-offset arithmetic (the sanity check the handoff asked for). The old formula was `padding(end = SIDE_PADDING - (TOUCH_TARGET - PLAY_CIRCLE_SIZE) / 2)`. With the new values that is `22dp - (96dp - 48dp) / 2 = 22dp - 24dp = -2dp`. Walking it through:
- Visually, a -2dp end offset would mean the 96dp touch target reaches 2dp past the screen's right edge, while the 48dp circle inside it (centred, so 24dp of air each side) lands exactly 22dp from the edge. So the arithmetic itself does what the design wants: the circle, not the target, is on the 22dp margin. The 2dp of target beyond the edge is just clipped and harmless.
- But it cannot be written as padding: `Modifier.padding` throws `IllegalArgumentException` ("Padding must be non-negative") for a negative value, so applying the formula as-is would have crashed the mini-player on first composition. That is the real problem the arithmetic hid.
- What I did (a deviation from "just double the constants", as the handoff anticipated): replaced the end padding with an offset, `Modifier.offset(x = playPauseOffset(SIDE_PADDING, TOUCH_TARGET, PLAY_CIRCLE_SIZE))`, where `playPauseOffset = (touchTarget - circle) / 2 - sidePadding` (a small pure function, written test first). It gives -10dp for the old sizes (identical placement to the old padding) and +2dp for the new ones (target reaches 2dp past the edge, circle edge on 22dp). This is the same "target bigger than the glyph, nudge so the glyph sits on the margin" idea as `SortIconButton` and the Tracks trailing cluster. One side effect: the offset does not reserve layout space the way padding did, so the info area no longer loses 22dp on the right; the bar's content is otherwise laid out as before.

Tests: written first (commit before the scaling; the stub threw NotImplementedError and 5 tests failed): `PlayPauseOffsetTest` (old sizes -10dp, new sizes +2dp, target equal to circle, air equal to margin, zero margin). `./gradlew testDebugUnitTest assembleDebug compileDebugAndroidTestKotlin` (JAVA_HOME = Android Studio JBR): BUILD SUCCESSFUL, 591 unit tests, 0 failures. The existing `MiniPlayerTextTest` is unchanged and passes; the instrumented `MiniPlayerSemanticsTest` (48dp minimum for the play/pause target: it is 96dp now) compiles but was not run. No code review round: this is scaling constants plus a three-line pure function.

Verified on an emulator or device: nothing. Headless session, no emulator.
Not verified (needs Fadli's look):
- Proportions: does it read as "the same mini-player, just bigger", not stretched or empty; thumbnail, text, EQ and play circle all visibly bigger together.
- Room for the title: on a 411dp screen the info area leaves about 155dp for the text (411 - 22 margin - 68 thumbnail - 20 - 20 - about 22 EQ - 8 - 96 play target), and JetBrains Mono at 24sp is about 14.4dp per character, so only about 10 characters of the title fit before the ellipsis (about 8 on a 360dp screen). Long titles will be cut hard; that is the direct result of doubling everything, not something I changed.
- The play circle's position against the screen edge (the offset above): it should sit 22dp in, like everything else.
- The bar's bottom against the system inset: the 116dp bar has no navigation-bar inset handling (the known 3c-0m follow-up: the gesture pill or 3-button nav sits over the bottom of the bar). It is twice as tall now, so the overlap is proportionally the same size but the bar has more to cover. I could not check a device profile headlessly.
- Whether 116dp of bar over the screen bottom costs too much list space (the Scaffold's inner padding grows by 58dp).

Deviations from the handoff, with the reason:
- The play/pause end padding became an offset (above), because the handoff's formula is negative and would crash.
- Kdoc/comments quoting the old sizes updated; previews unchanged (they use the composables' own constants).

Adjacent problems noticed: the 3c-0m nav-bar inset issue (above) is still open and is worth its own small slice now that the bar is bigger.
