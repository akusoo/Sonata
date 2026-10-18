Slice: i13 (issue #13)
Branch: claude/i13-favorite-mark
Commit: see the last commit on the branch
Status: ready-for-review
Updated: 2026-10-18

Summary: favorite tracks now show a small filled heart (12dp, accentStrong via colorScheme.primary) left of the duration, in Library Tracks, Search Songs, album detail and artist detail. Display only: no touch target, so a tap still plays the row; favoriting stays in the ⋯ sheet. New shared composable `FavoriteMark` in `ui/common`; `LedgerTrackRow` takes `isFavorite`. `AlbumDetailViewModel` and `ArtistDetailViewModel` take `FavoriteRepository` and carry `favoriteTrackIds` in `Loaded`, combined into the existing flow (dispatcher injection unchanged). Playlist detail, queue and Most Played are not included, per the plan.

Files changed / deleted: `ui/common/FavoriteMark.kt` (new), `LedgerTrackRow.kt`, `LibraryScreen.kt`, `SearchScreen.kt`, `ui/detail/{Album,Artist}Detail{Screen,UiState,ViewModel}.kt`, `MainActivity.kt`, `strings.xml`, ROADMAP, screenshot test and baselines (`library_tracks`, `library_tracks_most_played`, `search_with_results` changed; `album_detail_with_favorite` new).

Tests: VM tests for `favoriteTrackIds` (carried, stays Loading until the favorites flow emits, updates on change) written first in both detail VM test files and seen failing (compile red: missing param/field), then green. Ran `./gradlew testDebugUnitTest assembleDebug assembleRelease lintDebug verifyRoborazziDebug`; results are in the PR's `ci` check. I looked at the recorded PNGs: duration and ⋯ stay aligned between favorite and non-favorite rows, heart is accentStrong.

Verified on an emulator or device: nothing (no device in this session).
Not verified (needs Fadli's device or TalkBack): TalkBack reads "Favorite" for the mark; real-device look at the heart with very long titles; artist detail screen has no screenshot (same trailing code as album detail).

Deviations from the handoff, with the reason: the "stays Loading" tests use a replay=1 flow, because an un-replayed emit before the combine subscribes was lost. Artist detail has no screenshot baseline of its own.

Adjacent problems noticed: issue #22 duplicates #13 (same title).

