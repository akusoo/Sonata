Slice: i66-a
Branch: claude/i66-a-track-rating
Issue: #66 (Fadli, "Rating bintang 1-5 per lagu"). Not the last slice: PR body uses `Refs #66`.
Depends on: i52 (it takes Room v4 with the `listens` table). This slice is Room v4 -> v5. If i52 has not merged, this slice does not start.
Gate: the automated gate in docs/WORKFLOW.md, including the Room gate (migration, JVM migration test, exported schema). Fadli checks the release on his phone.

I66-A TRACK RATING: DATA + GIVING A RATING

WHAT FADLI WANTS
A 1 to 5 star rating per song, given from Now Playing and from the track info sheet. Tapping the star that is already the rating clears it. A rating is NOT a favorite: favorites stay exactly as they are. Drawn in Concept C (ink glyphs, accent only as a line), not a Material RatingBar.

PM DECISIONS
1. Where to rate: one rating row in `TrackOverflowSheet` (the "more" sheet; Now Playing's `more` link already opens it for the playing track, and every Library/Search/detail row's kebab opens it too) and the same row in `TrackInfoSheet`. Same component, same behaviour in both. No new link on Now Playing itself: the screen stays as is.
2. Tapping star N sets rating N. Tapping star N when the rating already is N clears it (row deleted, track unrated). The overflow sheet stays open after a rating tap (rating is not an action that leaves the sheet, unlike the other rows).
3. No marker in list rows in this issue (Fadli marked it optional). Rows keep only the favorite heart. A later kecil issue can add it.
4. Smart shuffle using ratings is issue #67, not this issue. Nothing in `SmartShuffle.kt` changes here.
5. Rating is never written to the file's tags (tag editing is a separate, deferred feature).
6. Backup: export/import does not exist yet. docs/PRD.md now records that the backup file must include ratings when it is built. Nothing to build for backup now.

SCOPE
Data (data/db, data/rating):
- New `RatingEntity`, table `ratings`: `trackId` (Long, MediaStore `_ID`, primary key, NOT a foreign key, same reason as `FavoriteEntity.trackId`), `rating` (Int, 1..5), `updatedAt` (Long, epoch millis, supplied by the caller like `FavoriteEntity.addedAt`).
- `RatingDao`: upsert, delete by trackId, `ratingFor(trackId): Flow<Int?>`, `all(): Flow<List<RatingEntity>>` (the read API i66-b sorts and filters with).
- `SonataDatabase` version 4 -> 5, `AutoMigration(from = 4, to = 5)` added, a comment line in the style of the existing ones. No `fallbackToDestructiveMigration`, ever. Commit `app/schemas/com.fadhli.sonata.data.db.SonataDatabase/5.json`; 1.json to 4.json are never edited.
- `RatingRepository` (data/rating/), built in `SonataApplication` with `by lazy` like `FavoriteRepository`: `rating(trackId): Flow<Int?>`, `ratings(): Flow<Map<Long, Int>>`, `onStarTapped(trackId, star)` implementing decision 2 (pure toggle rule in a small testable function), values outside 1..5 rejected.

UI:
- `SonataIcons.StarOutline` and `SonataIcons.StarFilled`, 24x24, same 2px stroke style as the existing icons (look at `HeartOutline`/`HeartFilled` and follow them).
- A `RatingStars` composable in ui/common: five 48dp touch targets in one row, ink glyphs (filled up to the rating, outline after it), accent only as a line (e.g. the 2dp accentStrong underline under the filled run, as the sheets use elsewhere), no Material RatingBar, no `Modifier.clip` on torn shapes. Text/icons use accentStrong #CF003C, never #FF2F6B.
- Accessibility: each star is its own TalkBack stop with content description in the app's English copy (strings.xml, e.g. "rate 3 of 5"; Fadli asked for the equivalent of "rating 3 dari 5"), and the row states the current value ("rating 3 of 5" / "not rated"). Use a plurals/format string, no hard-coded text.
- `TrackOverflowSheet`: rating row under the header, above the action rows. `TrackInfoSheet`: rating row under the hero line. Both get `rating: Int?` and `onRate: (star: Int) -> Unit` from `MainActivity` (collect `ratingRepository.rating(track.id)` like `isFavorite` is collected there).

TESTS FIRST (test-writer)
- Toggle rule: no rating + tap 3 -> 3; 3 + tap 5 -> 5; 3 + tap 3 -> cleared; out-of-range star rejected.
- `RatingDao` on Robolectric in-memory Room: upsert replaces, delete clears, `ratingFor` flow emits null/value, `all()`.
- `SonataDatabaseMigrationTest`: 4 -> 5 keeps seeded playlists, playlist tracks, favorites, play_counts and listens rows; `ratings` exists and is empty; full 1 -> 5 path opens.
- Screenshots (Roborazzi): overflow sheet unrated and rated 3, info sheet rated. Record, then LOOK at the PNGs.

DONE MEANS
- `ci` green. Room v5, AutoMigration 4 -> 5, 5.json committed, migration test proves existing data survives.
- From Now Playing `more` and from the info sheet a song can be rated 1-5 and cleared by tapping the same star; the rating is kept after the app restarts (persisted in Room; on-device behaviour stated as unverified in docs/status/i66-a.md).
- Favorites untouched.
- docs/ARCHITECTURE.md: one short line on the `ratings` table and `RatingRepository`.
- PR `## Catatan rilis` (plain Indonesian) includes the backup reminder Fadli asked for, e.g.: "Sekarang kamu bisa memberi rating 1-5 bintang lewat tombol more di Now Playing atau di info lagu. Tap bintang yang sama untuk menghapus. Rilis ini menambah tabel database baru: cadangkan datamu dulu sebelum memasang."

NOT IN THIS SLICE
- Sort and filter by rating (i66-b). Row markers. Smart shuffle (#67). Backup code. Writing tags. No new dependency.
