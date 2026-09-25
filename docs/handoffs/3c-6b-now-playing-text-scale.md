Slice: 3c-6b
Worktree: now-playing-text-scale        (branch worktree-now-playing-text-scale)
Depends on: none (3c-6 and 3c-6a are already on master)
Parallel with: worktree-back-link-scale (3c-0-a — different file), worktree-queue (3c-5c's revision — different file)
Gate: Fadli's look (queue/save links, title/artist, and the elapsed/remaining time labels, all on a real device, checked for wrapping/overflow now that they're bigger)

3c-6b NOW PLAYING TEXT SCALE (follow-up after Fadli's device look; `NowPlayingScreen.kt` only)

SETUP
Follow docs/WORKFLOW.md. Create a git worktree named now-playing-text-scale (branch worktree-now-playing-text-scale) off master. Touches `ui/nowplaying/NowPlayingScreen.kt` only. Write docs/status/3c-6b.md from the template when you finish.

GOAL
Fadli's request, in his own words: "1.5x bigger on queue and save button on now playing, now playing text. make time stamp a bit bigger." Three separate text treatments in this one file, two scaled the same factor and one left to judgment:

THE CHANGE
1. Queue/save links — `LinkStyle` (used by both the `queue` and `save`/`unfavorite` text links in `QueueSaveRow`): `fontSize = 11.sp` -> `16.5.sp` (1.5x). The underline stroke in `TextLink`'s `drawBehind` (`val stroke = 1.dp.toPx()`) scales the same 1.5x -> `1.5.dp.toPx()`. Leave `QueueSaveRow`'s `Arrangement.spacedBy(10.dp, ...)` gap alone for now — it was tuned against the old, smaller text width; check on a device whether the two links now sit too close together or overlap, and only adjust the gap if they visibly do (say so either way in the status file, don't change it speculatively).
2. "Now playing text" — the track title and artist name, `TitleStyle` and `ArtistStyle`: `TitleStyle`'s `fontSize = 28.sp` -> `42.sp`, and its `lineHeight = 26.6.sp` (documented as "0.95 x the font size") scales with it -> `39.9.sp`, keeping that same 0.95 ratio. `ArtistStyle`'s `fontSize = 12.5.sp` -> `18.75.sp`. Both keep everything else (font family, weight, letter spacing, center alignment) unchanged.
3. Timestamp — the elapsed/remaining labels under the scrub line, `TimeLabelStyle`: Fadli said "a bit bigger," not a specific multiplier like the other two — treat this as a smaller bump, not 1.5x. `fontSize = 10.5.sp` -> `13.sp` (roughly 1.24x) is a reasonable "a bit," but this one is explicitly a judgment call: if it reads too small or too large next to the now-larger scrub line and title above it, adjust and say what you landed on and why in the status file.

Everything else in the file (the scrub line itself, transport control sizes, the play/pause circle, artwork, ghost word, ink rules) is untouched — this slice is these three text treatments only.

THINGS TO CHECK, NOT ASSUME
- The title at 42sp may now wrap to more lines than before on a long track title, or need more vertical space than the layout currently allocates around it — the file already handles multi-line titles (the doc comments mention marquee/wrap behavior), but re-check that a long title still looks intentional rather than cramped at the new size.
- The queue/save row's 48dp touch targets are unaffected by font size (they're already `heightIn(min = 48.dp)`/`widthIn(min = 48.dp)` boxes), but do check the two links don't visually crowd each other now that the text inside each box is wider (see point 1 above).

RULES
- 48dp minimum touch targets still hold throughout (unaffected by these changes, but verify).
- No new logic — pure style-constant changes — so no new unit tests required, matching this codebase's precedent for constant-scaling slices (3c-6a, 3c-0m-a). Update an existing test only if one hardcodes any of these sp/dp values directly.
- `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` (JAVA_HOME = the Android Studio JBR). Commit on worktree-now-playing-text-scale only. Do not merge, do not touch master, docs/ROADMAP.md or docs/handoffs/.

REPORT (docs/status/3c-6b.md)
Every old/new value in one place (11sp -> 16.5sp, 1dp -> 1.5dp stroke; 28sp/26.6sp -> 42sp/39.9sp; 12.5sp -> 18.75sp; 10.5sp -> whatever you landed on for "a bit bigger," with your reasoning), whether the queue/save gap needed adjusting, whether a long title's wrapping still looks right, confirmation tests pass.

GATE (Fadli's own)
His look at Now Playing with a real track: the queue/save links, the title/artist block, and the timestamp, together, on a real screen.
