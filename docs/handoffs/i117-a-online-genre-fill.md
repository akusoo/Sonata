Slice: i117-a
Branch: claude/i117-a-online-genre-fill
Issue: #117 (Fadli, "Genre dari MusicBrainz untuk mengisi tag genre yang kosong"). PR body: `Closes #117`.
Depends on: i116-c (uses i116-a's client, limiter, gate, album key, `online_album_art.releaseGroupId` and "Clear online data"; runs after the #116 slices so the Room version and Settings files do not collide).
Besar (network data, Room schema change): Friday rule applies.
Gate: the automated gate in docs/WORKFLOW.md. Whether the filled genres are right can only be judged on Fadli's phone.

I117-A FILL EMPTY GENRES FROM MUSICBRAINZ

FIXED RULES (from the issue)
- Fill ONLY tracks whose own genre is empty (`Track.genre == null` after `normalizeGenre`). Never override a genre from the file's tag.
- Map online genres to the existing families in `playback/SmartShuffleFamilies.kt` with `familyOf` as it is. An online genre whose family is OTHER (unknown) is not used: the track stays "No genre", nothing is guessed.
- Stored in a separate cache with a source marker, deleted by "Clear online data".
- No new switch: follows "Online sources" and "Wi-Fi only". Same 1 request/s limiter as #116.
- Switch OFF (the default): Genres tab, genre detail and smart shuffle give EXACTLY today's results. Lock this with a test.

PM DECISIONS
1. Source of the genre, per album (all tracks of an album with an empty genre get the same fill):
   a. Album matched by i116-a (FOUND, `releaseGroupId` set): look up `/ws/2/release-group/<id>?inc=genres&fmt=json`.
   b. Otherwise (NOT_FOUND, not queried, or REMOVED; REMOVED only means "no cover", the match itself may still be used if a release group id is stored): look up the album's primary artist: `/ws/2/artist/?query=artist:"<name>"&fmt=json&limit=5`, accept only when exactly one result has score 100 and its normalized name equals ours, and no second result has score >= 90 (common names are ambiguous: leave empty). Then `/ws/2/artist/<id>?inc=genres&fmt=json`.
   If i116-a never queried the album, this slice may run the same album match first (reuse the function, store its row) so release-group genres are preferred.
2. Choosing the genre: from the returned genres (each has a vote `count`), drop those with `familyOf == OTHER`, take the one with the highest count (ties: alphabetical, deterministic). Store that MusicBrainz genre name. Display it in title case in the Genres tab (so "indie rock" shows as "Indie Rock" and groups with a file tag "Indie Rock"; `deriveGenres` already groups case-insensitively). Nothing usable: store a NOT_FOUND row (retried after 90 days, the same constant as i116-a).
3. Room v6 -> v7, table `online_genre`: `key` (PK: album key from `onlineAlbumKey`), `genre` (nullable), `source` (`RELEASE_GROUP` or `ARTIST`), `mbid`, `fetchedAt`. AutoMigration, schema exported, migration test keeping all user data. The source marker "file tag vs online" is: a file genre is never in this table; an online genre is.
4. Applying it: one overlay on the shared tracks flow in `MediaLibraryRepository` (the one place Genres and smart shuffle read `Track.genre`): when the switch is on, a track with `genre == null` whose album key has a non-null `online_genre` row gets that genre. Add a small marker on `Track` if the UI or tests need to tell online from tag (for example `genreSource`), defaulted so nothing else changes. Combine with an injected dispatcher (hard rule); the overlay must not delay the first emission of the library (emit the plain list first if the cache is not loaded yet).
5. Queue: genre lookups go through i116-a's queue at the lowest priority (after visible covers and the cover sweep), one album at a time, only for albums that have at least one track with an empty genre.
6. "Clear online data" also deletes every `online_genre` row.
7. Measure: in the status file, write how many tracks change family after the fill on the recorded sample data used by the tests (for example "of the 40 sample tracks with no genre, 27 get a family, 13 stay No genre"). Real numbers only come from Fadli's library.
8. Licence: MusicBrainz genres come from tags, which may fall under the supplementary-data licence rather than CC0. Check https://musicbrainz.org/doc/About/Data_License and add the result to the "Online sources" section of `docs/ARCHITECTURE.md` and, if it requires attribution, to the offline licenses screen as a plain text entry (no dependency change).

SCOPE
- test-writer first (Fadli asked): genre choice and family mapping (OTHER dropped, ties, empty), "never override a tag" overlay rule, switch-off identity (Genres list and a smart shuffle pick are identical with the switch off and a full cache), artist ambiguity rule on recorded JSON, migration test.
- playback-engineer for the lookups, Room, overlay and queue.
- README: one line in the Online sources part of Privacy that genres for untagged albums are fetched too.

DONE MEANS
- Issue #117 closes. Status file: family change count on sample data, and what only a phone shows (real artist matches, how many of Fadli's songs get a genre).
