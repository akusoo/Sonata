Slice: i53-b
Branch: claude/i53-b-never-played
Issue: #53 (Fadli, "Koleksi otomatis: Baru ditambahkan, Belum pernah diputar, Paling sering diputar")
Depends on: i53-a, and the #52 slice that records listening history (the dated "listened" table). That slice id is set when #52 is planned (look for the i52-* line in docs/ROADMAP.md that says it records listens). Until that line is ticked, this slice is NOT eligible: skip it.
Gate: the automated gate in docs/WORKFLOW.md. Fadli checks the release on his phone.

i53-b AUTO COLLECTION "NEVER PLAYED"

BACKGROUND
Fadli wants a page of songs he has never listened to ("lagu yang belum pernah didengar"). His issue says "berdasarkan riwayat issue 13"; #13 is the favorite mark, so the PM reads this as the listening history of #52 ("fondasi untuk koleksi otomatis"). Tap counts are not enough: songs heard through shuffle or autoplay are never tapped and would wrongly show as never played. So this slice waits for #52's history and adds no table of its own.

SCOPE
1. Pure function (in the i53-a collections file) `selectNeverPlayed(tracks, listenedTrackIds)`: library tracks whose id has no row in #52's listening history, newest date added first (same tie rule as recently added). No limit (it is the point of the page to see all of them); the screen is a `LazyColumn` so a large list is fine.
2. A flow of "track ids with at least one listen" from #52's DAO/repository (a `SELECT DISTINCT trackId` query, or whatever #52 exposes; do not change #52's schema here). If #52 kept tap counts separately, do NOT use them here.
3. Add `NEVER_PLAYED` to the i53-a `AutoCollection` enum and ViewModel, and its row in the Lists "auto" section (order: recently added, never played, most played). Empty state: "All caught up" + "You've listened to every song in your library."

TESTS (test-writer first)
- `selectNeverPlayed`: tracks with a listen excluded, tracks only tapped-but-never-listened depend on #52's definition (follow it), deleted tracks in history ignored, order, empty library.
- ViewModel: re-emits when a new listen is recorded (the song leaves the list).
- Screenshot: Lists auto section with three rows, never played page. Record and LOOK.

DONE MEANS
- `ci` green, no schema change in this slice, no new dependency.
- `docs/status/i53-b.md`: that a song leaves the list after being listened to past #52's threshold can only be checked on a device.
- ROADMAP: tick the i53-b line. PR body `Closes #53`, `## Catatan rilis` e.g. "Koleksi baru 'never played' di layar Lists: semua lagu yang belum pernah kamu dengarkan."

ASSUMPTIONS (PM)
- "Belum pernah diputar" = no listen recorded since #52 shipped. Songs heard before #52 shipped will show as never played until heard again; there is no older data to fill this in. Mention it in the release note.
