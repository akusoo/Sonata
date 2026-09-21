Slice: 3c-0m
Worktree: mini-player        (branch worktree-mini-player)
Depends on: none
Parallel with: 3c-D          (3c-0 is already merged)
Gate: Fadli's look on his phone + his TalkBack run (mini-player: bar, play/pause)

3c-0m MINI-PLAYER RESTYLE

SETUP
Follow docs/WORKFLOW.md. Create a git worktree named mini-player (branch worktree-mini-player) off master. Read CLAUDE.md and the usual docs first. The Phase 3c section of docs/ROADMAP.md is current; this prompt refines the 3c-0m entry and wins where they differ.
Do NOT edit docs/ROADMAP.md or docs/handoffs/. 3c-D (data layer and playback controller, tests only) may run at the same time. Do not touch anything under data/ or playback/, MainActivity.kt, or any screen file. Your files are MiniPlayer.kt plus one new shape file in ui/common. Write docs/status/3c-0m.md from the template when you finish.

GOAL
Restyle the persistent mini-player bar to the Concept C design: a dark ink bar with a torn top edge, a small colored halftone thumbnail, paper text, the 3-bar EQ, and an accent play/pause circle. Behavior does not change. The bar still shows on every screen except Now Playing (shouldShowMiniPlayer is untouched), tapping the bar opens Now Playing, and the play/pause button still does not trigger the bar's tap.

DESIGN SOURCE
Figma file RDaMOTkO1uQpSPbUtbbCsJ, component "Mini Player Bar" (instance 8:87 on the Playlists board 7:25, page Screens). It is 390 wide by 58 tall. Fadli has already seen a render of it. Measurements below come from that node; match by eye on the device where they are marked approximate.

VISUAL SPEC
- Bar: full width, about 58dp tall including the torn edge. Fill SonataInk (#111111), no elevation, no corner radius, no border. The bar is dark on purpose (an inverted surface, not a dark theme); do not touch the app theme for it.
- Torn top edge: the top edge of the bar is a gentle irregular wave, not a straight line and not a sharp sawtooth. In the design it swings about 6dp (peaks at the very top, valleys about 5 to 6dp lower) with an irregular period of roughly 40 to 55dp; the paper shows through above the valleys. Draw it as ONE filled Path (bar body plus the wavy top), for example through a custom Shape that builds the path, or drawBehind. Do NOT use Modifier.clip with the wave (docs: clip on torn shapes cost about 6x frame time on lists). Keep the polygon in a pure function, for example tornEdgePoints(widthPx, amplitudePx): List<Offset>, so it can be reused by the bottom sheet frame in 3c-3 ("same polygon as the Mini Player Bar, inverted use"). Put it in a new file ui/common/TornEdge.kt. The points must be deterministic (fixed, not random) so the edge does not shimmer between recompositions.
- Content area (below the wave): thumbnail at 22dp from the left, 34dp square, vertically centered in the space below the edge. Use the existing AlbumArt composable and cellSizeForTile(34.dp) so the dot count stays about 10 to 11 across. It is a colored halftone as everywhere else. On the ink bar the paper-colored tile background is fine; if the tile looks too bright on the dark bar, note that in the status file rather than inventing a filter.
- Text: starts 10dp after the thumbnail (66dp from the left edge in the design). Title: JetBrains Mono Bold about 12sp, SonataPaper, one line, ellipsized. Artist under it: JetBrains Mono Regular about 10sp, paper at roughly 70% opacity, one line, ellipsized. Two lines of text (title, artist) replace today's single "title • artist" line. If artist is empty, show the title alone, centered vertically.
- EQ: keep the current three bars (EqualizerBars), placed just left of the play button, height about 14dp. Color: the two outer bars SonataPaper, the middle bar accent (#FF2F6B, decorative). EqualizerBars today draws the outer bars in ink, which is invisible on the dark bar, so give it a parameter for the base color (default stays ink so no other caller changes). The wave rewrite (5 bars, traveling) is deferred; do not do it here.
- Play/pause: an accent (#FF2F6B) filled circle, 24dp visible, at 22dp from the right edge of the bar, with the pause glyph drawn as two ink (#111111) vertical bars, each about 2dp wide by 14dp tall with a 5dp gap, and the play glyph as an ink triangle about 9dp wide by 12dp tall, nudged about 1dp right for optical centering. Draw the glyphs yourself; do not use the Material icons. The circle is a decorative accent fill; the glyph is ink, so no accent-on-text problem. The touch target stays a full 48dp square (IconButton or clickable with 48dp size) around the visible 24dp circle. Keep it disabled while !state.isConnected, and make the disabled look clearly different (circle at about 40% opacity).
- Whole-bar tap: unchanged (Row sibling structure so the play/pause tap never bubbles). The bar's pressed feedback stays the default for now (the paper-2 stamp is a later motion pass).

ACCESSIBILITY (must not regress)
- The bar is one focus stop that opens Now Playing, with a content description that reads something like "Now playing: <title>, <artist>. Open player" (new string, natural case, no bullets). Today the bar has no explicit description and TalkBack reads the text; make it explicit and keep it one node (use semantics(mergeDescendants = true) or clearAndSetSemantics on the info area, whichever is simpler). Role.Button on the bar.
- The play/pause control is its own second focus stop with the existing play and pause content descriptions (playback_play_content_description, playback_pause_content_description). It must be a real button with 48dp touch target.
- The EQ bars and the thumbnail are decorative: hidden from TalkBack.
- Contrast: paper (#E9E6DF) on ink (#111111) is well above AA. The artist line at 70% paper on ink should still be at least 4.5:1; check it and say so in the status file (if it is below, raise the opacity).

RULES
- Tokens: SonataInk, SonataPaper, SonataInkSoft, SonataShock (decorative only), JetBrainsMono. Text and icons never use SonataShock; the pause and play glyphs are ink on the accent circle.
- TDD for real logic, written first: the torn edge point generator (deterministic, first point at x=0, last at the full width, all y within 0..amplitude, monotonic x, same output on a second call, sensible for very narrow and very wide widths) and the text rule (title alone when the artist is empty, otherwise both lines) if you extract it. Purely declarative composables are exempt; say so explicitly. The existing shouldShowMiniPlayer test must keep passing.
- Update the four previews in MiniPlayer.kt (playing, paused, disconnected, long title) and add one with an empty artist. Add a paper background behind the previews so the torn edge is visible.
- Use ui-implementer for the composable and run code-reviewer over the whole diff. Run ./gradlew testDebugUnitTest and ./gradlew assembleDebug with JAVA_HOME set to the Android Studio JBR.
- The Scaffold bottomBar consumes the bar's height: the torn edge means the bar's top region is transparent, so make sure the screen content above it is not covered by an opaque rectangle and that the list's bottom padding (innerPadding) still clears the full bar height. Say in the status file what you verified about this and what needs the phone.
- Commit on the worktree branch only. Do not merge and do not touch master.

REPORT (docs/status/3c-0m.md)
Files changed, tests added, what you verified on an emulator or device versus what you could not, every deviation from this prompt with the reason, adjacent problems noticed, and the contrast numbers.

GATE (Fadli's own)
His look on his phone: the torn edge over both a short and a long list, the thumbnail on the dark bar, the EQ colors, the play/pause circle in both states, and tapping the bar versus tapping the circle. His TalkBack run: the bar reads as one stop that opens Now Playing, the play/pause is a separate stop with the right label. Nothing merges before that.
