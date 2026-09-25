Answers / revision (round 3 — REVERT round 2) for: 3c-6a (docs/handoffs/3c-6a-np-art-size.md)
Branch: the EXISTING worktree-np-art-size (currently at commit 609b9a6, status ready-for-review with the round-2 1.5x change applied: NOW_PLAYING_ART_MAX 720.dp, NOW_PLAYING_ART_CELL 12.dp). Do NOT create a new worktree — resume on worktree-np-art-size, add one more commit.

WHAT HAPPENED
Fadli misspoke in the PM chat — the "make it 1.5x bigger on top of the 2x" request (round 2 of this slice) was meant for the mini-player, not Now Playing. Revert round 2 entirely; Now Playing should end up back at exactly what round 1 built.

THE REVERT
In NowPlayingScreen.kt:
- `NOW_PLAYING_ART_MAX`: 720.dp back to 480.dp.
- `NOW_PLAYING_ART_CELL`: 12.dp back to 8.dp.

That's it — round 1's values, nothing else. If round 2 touched anything besides these two constants (check its own commit, "Now Playing art max 720dp and halftone cell 12dp (3c-6a round 2)"), revert that too so the diff against round 1 is clean. If a test was updated for the round-2 values, revert it back to asserting the round-1 values.

RULES
Same as before: `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` (JAVA_HOME = the Android Studio JBR). Commit on worktree-np-art-size only.

REPORT
Update docs/status/3c-6a.md: a short "Revision 3: reverted round 2, back to round 1's 480dp/8dp — round 2 was a miscommunication, not a real request" note, new commit id.
