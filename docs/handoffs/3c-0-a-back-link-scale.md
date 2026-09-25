Slice: 3c-0-a
Worktree: back-link-scale        (branch worktree-back-link-scale)
Depends on: none (3c-0 is already on master)
Parallel with: worktree-queue (3c-5c's revision — different file), worktree-now-playing-text-scale (3c-6b, if running at the same time — different file)
Gate: Fadli's look (every "‹ ..." back link across the app, now noticeably bigger, still lines up against the 22dp screen margin)

3c-0-a BACK LINK SCALE (follow-up after Fadli's device look; every back-header screen uses this one component)

SETUP
Follow docs/WORKFLOW.md. Create a git worktree named back-link-scale (branch worktree-back-link-scale) off master. Touches `ui/common/ScreenHeader.kt` only — every screen with a "‹ ..." back link (Queue, Playlist detail, Album detail, Artist detail, Now Playing) renders it through this one file's `BackLink` composable, so one change here reaches all of them. Write docs/status/3c-0-a.md from the template when you finish.

GOAL
Fadli's screenshots show the "‹ back" link (and by the same component, "‹ lists", "‹ library", "‹ search", "‹ now playing" everywhere else it appears) reading too small. Scale it 2x.

THE CHANGE
In `ScreenHeader.kt`'s `BackLink` composable:
- The label `Text`'s style currently reads `fontSize = 11.5.sp` (mono bold, no explicit line height set) — double it to `23.sp`.
- Its underline (`drawBehind`, a solid 1px-equivalent line under the text) currently uses `val stroke = 2.dp.toPx()` — double it to `4.dp.toPx()`.
- The touch target (`.heightIn(min = TOUCH_TARGET)` / `.widthIn(min = TOUCH_TARGET)`, `TOUCH_TARGET = 48.dp`) stays 48dp — `heightIn`/`widthIn` already just grow to fit whatever's bigger, so the now-larger text at 23sp will naturally push the box past 48dp tall if it needs to; nothing to change here, but check it during your own look (see below) rather than assuming.
- Leave `HeaderTitle` (the big Archivo Black screen title under the back link on screens that have one, e.g. "Queue.") and `GhostWord` untouched — Fadli's screenshots show only the small back-link line, not the title or the ghost word, and neither was mentioned. Don't scale those.

Nothing else in this file changes: `NavHeader`, `SearchField`, and every other composable in `ScreenHeader.kt` are untouched.

RULES
- 48dp minimum touch target still holds (see above).
- No new logic here — pure style-constant changes — so no new unit tests are required. If an existing instrumented test asserts the back link's exact size/position, update it; a layout-only screenshot/manual check is otherwise enough, matching this codebase's precedent for pure constant-scaling slices (3c-6a, 3c-0m-a).
- `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` (JAVA_HOME = the Android Studio JBR). Commit on worktree-back-link-scale only. Do not merge, do not touch master, docs/ROADMAP.md or docs/handoffs/.

REPORT (docs/status/3c-0-a.md)
Old and new values (11.5sp -> 23sp, 2dp -> 4dp stroke), confirmation tests pass, and what needs Fadli's look: the back link's new size against the header title beside it and the ghost word behind it (does it now read as a mismatched size against the untouched title, since only the link itself was asked to scale — if it looks obviously wrong side by side, say so plainly rather than silently also scaling the title), and that the link still lands correctly against the 22dp screen margin on a real device across all five screens that use it (Queue, Playlist detail, Album detail, Artist detail, Now Playing).

GATE (Fadli's own)
His look at the back link on all five screens that carry one, checked against the screenshots he flagged this from.
