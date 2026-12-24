package com.fadhli.sonata.data.db

import androidx.test.core.app.ApplicationProvider
import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.platform.app.InstrumentationRegistry
import app.cash.turbine.test
import com.fadhli.sonata.data.listen.ListenRules
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.runner.RunWith
import org.junit.Test
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * JVM (Robolectric) twin of the androidTest of the same name — this is the one
 * CI runs. Proves the version 1 -> 2 migration (`@AutoMigration`, adds
 * `playlists.pinnedAt`) preserves every row of a database that already
 * holds playlists, and that the migrated database behaves correctly.
 *
 * The version 1 database is created from the committed `1.json` schema
 * (`app/schemas`, wired in as androidTest assets in `app/build.gradle.kts`),
 * seeded with raw SQL because the version-1 DAOs no longer exist, then
 * migrated by Room exactly as it would be on a user's device.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SonataDatabaseMigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        SonataDatabase::class.java,
    )

    @Test
    fun migrate1To2_preservesEveryRowAndLeavesPlaylistsUnpinned() {
        helper.createDatabase(TEST_DB, 1).use { db ->
            seedVersion1(db)
        }

        helper.runMigrationsAndValidate(TEST_DB, 2, true).use { db ->
            assertThat(db.rows("SELECT id, name, createdAt, pinnedAt FROM playlists ORDER BY id"))
                .containsExactly(
                    listOf(1L, "Road trip", 1_000L, null),
                    listOf(2L, "Gym", 2_000L, null),
                    listOf(3L, "Sleep", 3_000L, null),
                ).inOrder()
            assertThat(db.rows("SELECT playlistId, trackId, position FROM playlist_tracks ORDER BY playlistId, position"))
                .containsExactly(
                    listOf(1L, 501L, 0L),
                    listOf(1L, 502L, 1L),
                    listOf(1L, 503L, 2L),
                    listOf(2L, 502L, 0L),
                    listOf(2L, 504L, 1L),
                ).inOrder()
            assertThat(db.rows("SELECT trackId, addedAt FROM favorites ORDER BY trackId"))
                .containsExactly(
                    listOf(501L, 9_001L),
                    listOf(504L, 9_002L),
                ).inOrder()
        }
    }

    @Test
    fun migrate1To2_keepsForeignKeyCascadeAndAutoincrement() {
        helper.createDatabase(TEST_DB, 1).use { db -> seedVersion1(db) }

        helper.runMigrationsAndValidate(TEST_DB, 2, true).use { db ->
            db.setForeignKeyConstraintsEnabled(true)
            db.execSQL("DELETE FROM playlists WHERE id = 1")

            assertThat(db.rows("SELECT DISTINCT playlistId FROM playlist_tracks"))
                .containsExactly(listOf(2L))
            assertThat(db.rows("SELECT COUNT(*) FROM playlist_tracks")).containsExactly(listOf(2L))

            // AUTOINCREMENT high-water mark survives: a new playlist must not reuse a deleted id.
            db.execSQL("INSERT INTO playlists (name, createdAt) VALUES ('New', 4000)")
            assertThat(db.rows("SELECT id FROM playlists WHERE name = 'New'")).containsExactly(listOf(4L))
        }
    }

    /**
     * Opens the migrated file through the production [SonataDatabase.build]
     * (so a destructive fallback added there would wipe the seeded rows and
     * fail this test) and drives the version-2 DAO
     * against the migrated rows: pin, rename keeps the pin, unpin, delete.
     */
    @Test
    fun migratedDatabase_supportsPinRenameUnpinAndDelete() = runBlocking {
        helper.createDatabase(TEST_DB, 1).use { db -> seedVersion1(db) }

        val database = SonataDatabase.build(ApplicationProvider.getApplicationContext(), TEST_DB)
        try {
            val dao = database.playlistDao()
            assertThat(dao.playlists().first().map { it.name to it.pinnedAt })
                .containsExactly("Sleep" to null, "Gym" to null, "Road trip" to null).inOrder()

            dao.setPlaylistPinnedAt(2L, 7_000L)
            dao.renamePlaylist(2L, "Gym (renamed)")
            val renamed = dao.playlist(2L).first()!!
            assertThat(renamed.name).isEqualTo("Gym (renamed)")
            assertThat(renamed.pinnedAt).isEqualTo(7_000L)

            dao.setPlaylistPinnedAt(2L, null)
            assertThat(dao.playlist(2L).first()!!.pinnedAt).isNull()

            dao.setPlaylistPinnedAt(1L, 8_000L)
            dao.deletePlaylist(1L)
            assertThat(dao.playlist(1L).first()).isNull()
            assertThat(dao.playlistTracksOnce(1L)).isEmpty()
            assertThat(dao.playlistTracksOnce(2L)).hasSize(2)
        } finally {
            database.close()
        }
    }

    /**
     * 2 -> 3 adds the `play_counts` table (most-played tracking). It must
     * arrive empty and leave every existing playlist, pinned or not, and
     * favorite untouched.
     */
    @Test
    fun migrate2To3_preservesEveryRowAndAddsAnEmptyPlayCountsTable() {
        helper.createDatabase(TEST_DB, 2).use { db -> seedVersion2(db) }

        helper.runMigrationsAndValidate(TEST_DB, 3, true).use { db ->
            assertThat(db.rows("SELECT id, name, createdAt, pinnedAt FROM playlists ORDER BY id"))
                .containsExactly(
                    listOf(1L, "Road trip", 1_000L, 5_000L),
                    listOf(2L, "Gym", 2_000L, null),
                    listOf(3L, "Sleep", 3_000L, null),
                ).inOrder()
            assertThat(db.rows("SELECT playlistId, trackId, position FROM playlist_tracks ORDER BY playlistId, position"))
                .containsExactly(
                    listOf(1L, 501L, 0L),
                    listOf(1L, 502L, 1L),
                    listOf(1L, 503L, 2L),
                    listOf(2L, 502L, 0L),
                    listOf(2L, 504L, 1L),
                ).inOrder()
            assertThat(db.rows("SELECT trackId, addedAt FROM favorites ORDER BY trackId"))
                .containsExactly(
                    listOf(501L, 9_001L),
                    listOf(504L, 9_002L),
                ).inOrder()
            // Selecting from a missing table throws, so this also proves play_counts exists.
            assertThat(db.rows("SELECT COUNT(*) FROM play_counts")).containsExactly(listOf(0L))
        }
    }

    @Test
    fun migrate2To3_acceptsPlayCountRowsAfterMigration() {
        helper.createDatabase(TEST_DB, 2).use { db -> seedVersion2(db) }

        helper.runMigrationsAndValidate(TEST_DB, 3, true).use { db ->
            db.execSQL("INSERT INTO play_counts (trackId, count, lastTappedAt) VALUES (501, 4, 10000)")
            db.execSQL("INSERT INTO play_counts (trackId, count, lastTappedAt) VALUES (504, 1, 11000)")
            db.execSQL("UPDATE play_counts SET count = count + 1, lastTappedAt = 12000 WHERE trackId = 501")

            assertThat(db.rows("SELECT trackId, count, lastTappedAt FROM play_counts ORDER BY trackId"))
                .containsExactly(
                    listOf(501L, 5L, 12_000L),
                    listOf(504L, 1L, 11_000L),
                ).inOrder()
        }
    }

    /**
     * The migrated file opened through the production [SonataDatabase.build]
     * (no destructive fallback) still serves the existing favorites and
     * playlists through their DAOs, so the migration does not hide rows
     * from the app.
     */
    @Test
    fun migrate2To3_productionBuilderOpensTheMigratedFileWithoutLosingRows() {
        runBlocking {
        helper.createDatabase(TEST_DB, 2).use { db -> seedVersion2(db) }

        val database = SonataDatabase.build(ApplicationProvider.getApplicationContext(), TEST_DB)
        try {
            // Ordered by addedAt DESC: 504 was liked after 501.
            assertThat(database.favoriteDao().favoriteTrackIds().first()).containsExactly(504L, 501L).inOrder()
            // Order of the playlists list is not what this test pins; only that every row (and its pin) survives.
            assertThat(database.playlistDao().playlists().first().map { it.name to it.pinnedAt })
                .containsExactly("Road trip" to 5_000L, "Gym" to null, "Sleep" to null)
        } finally {
            database.close()
        }
        }
    }

    /** 1 -> 3 chains the 1 -> 2 and 2 -> 3 migrations on a user who skipped updates. */
    @Test
    fun migrate1To3_chainsBothMigrationsAndPreservesEveryRow() {
        helper.createDatabase(TEST_DB, 1).use { db -> seedVersion1(db) }

        helper.runMigrationsAndValidate(TEST_DB, 3, true).use { db ->
            assertThat(db.rows("SELECT id, name, createdAt, pinnedAt FROM playlists ORDER BY id"))
                .containsExactly(
                    listOf(1L, "Road trip", 1_000L, null),
                    listOf(2L, "Gym", 2_000L, null),
                    listOf(3L, "Sleep", 3_000L, null),
                ).inOrder()
            assertThat(db.rows("SELECT playlistId, trackId, position FROM playlist_tracks ORDER BY playlistId, position"))
                .containsExactly(
                    listOf(1L, 501L, 0L),
                    listOf(1L, 502L, 1L),
                    listOf(1L, 503L, 2L),
                    listOf(2L, 502L, 0L),
                    listOf(2L, 504L, 1L),
                ).inOrder()
            assertThat(db.rows("SELECT trackId, addedAt FROM favorites ORDER BY trackId"))
                .containsExactly(
                    listOf(501L, 9_001L),
                    listOf(504L, 9_002L),
                ).inOrder()
            assertThat(db.rows("SELECT COUNT(*) FROM play_counts")).containsExactly(listOf(0L))
        }
    }

    /**
     * 3 -> 4 adds the `listens` table (raw play history, see `ListenEntity`). Every playlist,
     * playlist track, favorite and play count must survive exactly, and `listens` must arrive
     * empty and accept a row with the expected columns.
     */
    @Test
    fun migrate3To4_preservesEveryRowAndAddsAnEmptyListensTable() {
        helper.createDatabase(TEST_DB, 3).use { db -> seedVersion3(db) }

        helper.runMigrationsAndValidate(TEST_DB, 4, true).use { db ->
            assertThat(db.rows("SELECT id, name, createdAt, pinnedAt FROM playlists ORDER BY id"))
                .containsExactly(
                    listOf(1L, "Road trip", 1_000L, 5_000L),
                    listOf(2L, "Gym", 2_000L, null),
                    listOf(3L, "Sleep", 3_000L, null),
                ).inOrder()
            assertThat(db.rows("SELECT playlistId, trackId, position FROM playlist_tracks ORDER BY playlistId, position"))
                .containsExactly(
                    listOf(1L, 501L, 0L),
                    listOf(1L, 502L, 1L),
                    listOf(1L, 503L, 2L),
                    listOf(2L, 502L, 0L),
                    listOf(2L, 504L, 1L),
                ).inOrder()
            assertThat(db.rows("SELECT trackId, addedAt FROM favorites ORDER BY trackId"))
                .containsExactly(
                    listOf(501L, 9_001L),
                    listOf(504L, 9_002L),
                ).inOrder()
            assertThat(db.rows("SELECT trackId, count, lastTappedAt FROM play_counts ORDER BY trackId"))
                .containsExactly(
                    listOf(501L, 4L, 10_000L),
                    listOf(504L, 1L, 11_000L),
                ).inOrder()
            // Selecting these columns throws if the table or a column is missing, so this also proves the shape.
            assertThat(db.rows("SELECT id, trackId, startedAt, listenedMs, durationMs, source FROM listens"))
                .isEmpty()
        }
    }

    @Test
    fun migrate3To4_acceptsListenRowsAfterMigration() {
        helper.createDatabase(TEST_DB, 3).use { db -> seedVersion3(db) }

        helper.runMigrationsAndValidate(TEST_DB, 4, true).use { db ->
            db.execSQL("INSERT INTO listens (trackId, startedAt, listenedMs, durationMs, source) VALUES (501, 20000, 30000, NULL, 'QUEUE')")
            db.execSQL("INSERT INTO listens (trackId, startedAt, listenedMs, durationMs, source) VALUES (504, 21000, 4000, 180000, 'USER')")

            assertThat(db.rows("SELECT id, trackId, startedAt, listenedMs, durationMs, source FROM listens ORDER BY id"))
                .containsExactly(
                    listOf(1L, 501L, 20_000L, 30_000L, null, "QUEUE"),
                    listOf(2L, 504L, 21_000L, 4_000L, 180_000L, "USER"),
                ).inOrder()
        }
    }

    /**
     * 1 -> 4 chains every migration on a user who skipped updates, then opens the migrated file
     * through the production builder (no destructive fallback) and reads through the DAOs.
     */
    @Test
    fun migrate1To4_chainsEveryMigrationAndOpensWithTheProductionBuilder() = runBlocking {
        helper.createDatabase(TEST_DB, 1).use { db -> seedVersion1(db) }

        helper.runMigrationsAndValidate(TEST_DB, 4, true).use { db ->
            assertThat(db.rows("SELECT id, name, createdAt, pinnedAt FROM playlists ORDER BY id"))
                .containsExactly(
                    listOf(1L, "Road trip", 1_000L, null),
                    listOf(2L, "Gym", 2_000L, null),
                    listOf(3L, "Sleep", 3_000L, null),
                ).inOrder()
            assertThat(db.rows("SELECT COUNT(*) FROM play_counts")).containsExactly(listOf(0L))
            assertThat(db.rows("SELECT COUNT(*) FROM listens")).containsExactly(listOf(0L))
        }

        val database = SonataDatabase.build(ApplicationProvider.getApplicationContext(), TEST_DB)
        try {
            database.favoriteDao().favoriteTrackIds().test {
                assertThat(awaitItem()).containsExactly(504L, 501L).inOrder()
                cancelAndIgnoreRemainingEvents()
            }
            database.listenDao().listenedCount(ListenRules.LISTENED_CAP_MS).test {
                assertThat(awaitItem()).isEqualTo(0)
                cancelAndIgnoreRemainingEvents()
            }
        } finally {
            database.close()
        }
    }

    /**
     * 4 -> 5 adds the `ratings` table (one optional 1..5 star rating per track, i66-a). Every playlist,
     * playlist track, favorite, play count and listen must survive exactly, and `ratings` must arrive empty.
     */
    @Test
    fun migrate4To5_preservesEveryRowAndAddsAnEmptyRatingsTable() {
        helper.createDatabase(TEST_DB, 4).use { db -> seedVersion4(db) }

        helper.runMigrationsAndValidate(TEST_DB, 5, true).use { db ->
            assertThat(db.rows("SELECT id, name, createdAt, pinnedAt FROM playlists ORDER BY id"))
                .containsExactly(
                    listOf(1L, "Road trip", 1_000L, 5_000L),
                    listOf(2L, "Gym", 2_000L, null),
                    listOf(3L, "Sleep", 3_000L, null),
                ).inOrder()
            assertThat(db.rows("SELECT playlistId, trackId, position FROM playlist_tracks ORDER BY playlistId, position"))
                .containsExactly(
                    listOf(1L, 501L, 0L),
                    listOf(1L, 502L, 1L),
                    listOf(1L, 503L, 2L),
                    listOf(2L, 502L, 0L),
                    listOf(2L, 504L, 1L),
                ).inOrder()
            assertThat(db.rows("SELECT trackId, addedAt FROM favorites ORDER BY trackId"))
                .containsExactly(
                    listOf(501L, 9_001L),
                    listOf(504L, 9_002L),
                ).inOrder()
            assertThat(db.rows("SELECT trackId, count, lastTappedAt FROM play_counts ORDER BY trackId"))
                .containsExactly(
                    listOf(501L, 4L, 10_000L),
                    listOf(504L, 1L, 11_000L),
                ).inOrder()
            assertThat(db.rows("SELECT id, trackId, startedAt, listenedMs, durationMs, source FROM listens ORDER BY id"))
                .containsExactly(
                    listOf(1L, 501L, 20_000L, 30_000L, null, "QUEUE"),
                    listOf(2L, 504L, 21_000L, 4_000L, 180_000L, "USER"),
                ).inOrder()
            // Selecting these columns throws if the table or a column is missing, so this also proves the shape.
            assertThat(db.rows("SELECT trackId, rating, updatedAt FROM ratings")).isEmpty()
        }
    }

    @Test
    fun migrate4To5_acceptsRatingRowsAfterMigration() {
        helper.createDatabase(TEST_DB, 4).use { db -> seedVersion4(db) }

        helper.runMigrationsAndValidate(TEST_DB, 5, true).use { db ->
            db.execSQL("INSERT INTO ratings (trackId, rating, updatedAt) VALUES (501, 4, 40000)")
            db.execSQL("INSERT INTO ratings (trackId, rating, updatedAt) VALUES (504, 1, 41000)")
            // A favorite and a rating can sit on the same track; they are independent.
            assertThat(db.rows("SELECT trackId, rating, updatedAt FROM ratings ORDER BY trackId"))
                .containsExactly(
                    listOf(501L, 4L, 40_000L),
                    listOf(504L, 1L, 41_000L),
                ).inOrder()
            assertThat(db.rows("SELECT trackId FROM favorites ORDER BY trackId"))
                .containsExactly(listOf(501L), listOf(504L)).inOrder()
        }
    }

    /**
     * 1 -> 5 chains every migration on a user who skipped updates, then opens the migrated file
     * through the production builder (no destructive fallback) and reads the favorites and the
     * listens through their DAOs.
     */
    @Test
    fun migrate1To5_chainsEveryMigrationAndOpensWithTheProductionBuilder() = runBlocking {
        helper.createDatabase(TEST_DB, 1).use { db -> seedVersion1(db) }

        helper.runMigrationsAndValidate(TEST_DB, 5, true).use { db ->
            assertThat(db.rows("SELECT id, name, createdAt, pinnedAt FROM playlists ORDER BY id"))
                .containsExactly(
                    listOf(1L, "Road trip", 1_000L, null),
                    listOf(2L, "Gym", 2_000L, null),
                    listOf(3L, "Sleep", 3_000L, null),
                ).inOrder()
            assertThat(db.rows("SELECT COUNT(*) FROM play_counts")).containsExactly(listOf(0L))
            assertThat(db.rows("SELECT COUNT(*) FROM listens")).containsExactly(listOf(0L))
            assertThat(db.rows("SELECT COUNT(*) FROM ratings")).containsExactly(listOf(0L))
        }

        val database = SonataDatabase.build(ApplicationProvider.getApplicationContext(), TEST_DB)
        try {
            database.favoriteDao().favoriteTrackIds().test {
                assertThat(awaitItem()).containsExactly(504L, 501L).inOrder()
                cancelAndIgnoreRemainingEvents()
            }
            database.listenDao().listenedCount(ListenRules.LISTENED_CAP_MS).test {
                assertThat(awaitItem()).isEqualTo(0)
                cancelAndIgnoreRemainingEvents()
            }
        } finally {
            database.close()
        }
    }

    /**
     * 5 -> 6 adds the `online_album_art` table (i116-a): one row per album the Online sources feature has matched,
     * ruled out or removed. Every playlist, playlist track, favorite, play count, listen and rating must survive
     * exactly, and the new table must arrive empty. The image path is derived from the key, so it is not a column.
     */
    @Test
    fun migrate5To6_preservesEveryRowAndAddsAnEmptyOnlineAlbumArtTable() {
        helper.createDatabase(TEST_DB, 5).use { db -> seedVersion5(db) }

        helper.runMigrationsAndValidate(TEST_DB, 6, true).use { db ->
            assertThat(db.rows("SELECT id, name, createdAt, pinnedAt FROM playlists ORDER BY id"))
                .containsExactly(
                    listOf(1L, "Road trip", 1_000L, 5_000L),
                    listOf(2L, "Gym", 2_000L, null),
                    listOf(3L, "Sleep", 3_000L, null),
                ).inOrder()
            assertThat(db.rows("SELECT playlistId, trackId, position FROM playlist_tracks ORDER BY playlistId, position"))
                .containsExactly(
                    listOf(1L, 501L, 0L),
                    listOf(1L, 502L, 1L),
                    listOf(1L, 503L, 2L),
                    listOf(2L, 502L, 0L),
                    listOf(2L, 504L, 1L),
                ).inOrder()
            assertThat(db.rows("SELECT trackId, addedAt FROM favorites ORDER BY trackId"))
                .containsExactly(
                    listOf(501L, 9_001L),
                    listOf(504L, 9_002L),
                ).inOrder()
            assertThat(db.rows("SELECT trackId, count, lastTappedAt FROM play_counts ORDER BY trackId"))
                .containsExactly(
                    listOf(501L, 4L, 10_000L),
                    listOf(504L, 1L, 11_000L),
                ).inOrder()
            assertThat(db.rows("SELECT id, trackId, startedAt, listenedMs, durationMs, source FROM listens ORDER BY id"))
                .containsExactly(
                    listOf(1L, 501L, 20_000L, 30_000L, null, "QUEUE"),
                    listOf(2L, 504L, 21_000L, 4_000L, 180_000L, "USER"),
                ).inOrder()
            assertThat(db.rows("SELECT trackId, rating, updatedAt FROM ratings ORDER BY trackId"))
                .containsExactly(
                    listOf(501L, 4L, 40_000L),
                    listOf(504L, 1L, 41_000L),
                ).inOrder()
            // Selecting these columns throws if the table or a column is missing, so this also proves the shape.
            assertThat(db.rows("SELECT albumKey, status, releaseId, releaseGroupId, candidateIds, fetchedAt FROM online_album_art"))
                .isEmpty()
        }
    }

    @Test
    fun migrate5To6_acceptsOnlineAlbumArtRowsAfterMigration() {
        helper.createDatabase(TEST_DB, 5).use { db -> seedVersion5(db) }

        helper.runMigrationsAndValidate(TEST_DB, 6, true).use { db ->
            db.execSQL(
                "INSERT INTO online_album_art (albumKey, status, releaseId, releaseGroupId, candidateIds, fetchedAt) " +
                    "VALUES ('key-found', 'FOUND', 'rel-1', 'rg-1', 'rel-1,rel-2', 50000)",
            )
            db.execSQL(
                "INSERT INTO online_album_art (albumKey, status, releaseId, releaseGroupId, candidateIds, fetchedAt) " +
                    "VALUES ('key-not-found', 'NOT_FOUND', NULL, NULL, NULL, 51000)",
            )
            db.execSQL(
                "INSERT INTO online_album_art (albumKey, status, releaseId, releaseGroupId, candidateIds, fetchedAt) " +
                    "VALUES ('key-removed', 'REMOVED', 'rel-3', NULL, NULL, 52000)",
            )

            assertThat(db.rows("SELECT albumKey, status, releaseId, releaseGroupId, candidateIds, fetchedAt FROM online_album_art ORDER BY albumKey"))
                .containsExactly(
                    listOf("key-found", "FOUND", "rel-1", "rg-1", "rel-1,rel-2", 50_000L),
                    listOf("key-not-found", "NOT_FOUND", null, null, null, 51_000L),
                    listOf("key-removed", "REMOVED", "rel-3", null, null, 52_000L),
                ).inOrder()
            // albumKey is the primary key: a second row for the same album is refused.
            assertThrows(android.database.SQLException::class.java) {
                db.execSQL(
                    "INSERT INTO online_album_art (albumKey, status, releaseId, releaseGroupId, candidateIds, fetchedAt) " +
                        "VALUES ('key-found', 'NOT_FOUND', NULL, NULL, NULL, 60000)",
                )
            }
        }
    }

    /**
     * 5 -> 6 opened through the production builder (no destructive fallback): the favorites, ratings, listens and
     * playlists come back through their DAOs, and the online cache is empty and usable.
     */
    @Test
    fun migrate5To6_productionBuilderOpensTheMigratedFileAndKeepsTheUserData() = runBlocking<Unit> {
        helper.createDatabase(TEST_DB, 5).use { db -> seedVersion5(db) }
        // Migrate explicitly first, so this test exercises the 5 -> 6 step and not just an open at the current version.
        helper.runMigrationsAndValidate(TEST_DB, 6, true).close()

        val database = SonataDatabase.build(ApplicationProvider.getApplicationContext(), TEST_DB)
        try {
            database.favoriteDao().favoriteTrackIds().test {
                assertThat(awaitItem()).containsExactly(504L, 501L).inOrder()
                cancelAndIgnoreRemainingEvents()
            }
            database.ratingDao().all().test {
                val rows = awaitItem()
                assertThat(rows.map { it.trackId to it.rating }).containsExactly(501L to 4, 504L to 1).inOrder()
                cancelAndIgnoreRemainingEvents()
            }
            // Only the 30 s row counts as a listen: the 4 s row of a 3-minute track is under the 30 s cap.
            database.listenDao().listenedCount(ListenRules.LISTENED_CAP_MS).test {
                assertThat(awaitItem()).isEqualTo(1)
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(database.playlistDao().playlists().first().map { it.name to it.pinnedAt })
                .containsExactly("Road trip" to 5_000L, "Gym" to null, "Sleep" to null)
        } finally {
            database.close()
        }
    }

    @Test
    fun migrate6To7_preservesEveryRowAndAddsAnEmptyOnlineGenreTable() {
        helper.createDatabase(TEST_DB, 6).use { db -> seedVersion6(db) }

        helper.runMigrationsAndValidate(TEST_DB, 7, true).use { db ->
            assertThat(db.rows("SELECT id, name, createdAt, pinnedAt FROM playlists ORDER BY id"))
                .containsExactly(
                    listOf(1L, "Road trip", 1_000L, 5_000L),
                    listOf(2L, "Gym", 2_000L, null),
                    listOf(3L, "Sleep", 3_000L, null),
                ).inOrder()
            assertThat(db.rows("SELECT trackId, count, lastTappedAt FROM play_counts ORDER BY trackId"))
                .containsExactly(
                    listOf(501L, 4L, 10_000L),
                    listOf(504L, 1L, 11_000L),
                ).inOrder()
            assertThat(db.rows("SELECT trackId, rating, updatedAt FROM ratings ORDER BY trackId"))
                .containsExactly(
                    listOf(501L, 4L, 40_000L),
                    listOf(504L, 1L, 41_000L),
                ).inOrder()
            // The i116 cache is user-visible state too (the REMOVED row is a decision): every row must survive.
            assertThat(db.rows("SELECT albumKey, status, releaseId, releaseGroupId, candidateIds, fetchedAt FROM online_album_art ORDER BY albumKey"))
                .containsExactly(
                    listOf("key-found", "FOUND", "rel-1", "rg-1", "rel-1,rel-2", 50_000L),
                    listOf("key-not-found", "NOT_FOUND", null, null, null, 51_000L),
                    listOf("key-removed", "REMOVED", "rel-3", null, null, 52_000L),
                ).inOrder()
            // Selecting these columns throws if the table or a column is missing, so this also proves the shape.
            assertThat(db.rows("SELECT \"key\", genre, source, mbid, fetchedAt FROM online_genre")).isEmpty()
        }
    }

    @Test
    fun migrate6To7_acceptsOnlineGenreRowsAfterMigration() {
        helper.createDatabase(TEST_DB, 6).use { db -> seedVersion6(db) }

        helper.runMigrationsAndValidate(TEST_DB, 7, true).use { db ->
            // A genre from the release group, a NOT_FOUND-style row (no genre, no id) and an artist-matched genre.
            db.execSQL("INSERT INTO online_genre (\"key\", genre, source, mbid, fetchedAt) VALUES ('album-a', 'indie rock', 'RELEASE_GROUP', 'rg-1', 60000)")
            db.execSQL("INSERT INTO online_genre (\"key\", genre, source, mbid, fetchedAt) VALUES ('album-b', NULL, 'ARTIST', NULL, 61000)")
            db.execSQL("INSERT INTO online_genre (\"key\", genre, source, mbid, fetchedAt) VALUES ('album-c', 'Jazz', 'ARTIST', 'artist-1', 62000)")

            assertThat(db.rows("SELECT \"key\", genre, source, mbid, fetchedAt FROM online_genre ORDER BY \"key\""))
                .containsExactly(
                    listOf("album-a", "indie rock", "RELEASE_GROUP", "rg-1", 60_000L),
                    listOf("album-b", null, "ARTIST", null, 61_000L),
                    listOf("album-c", "Jazz", "ARTIST", "artist-1", 62_000L),
                ).inOrder()
            // "key" is the primary key: a second row for the same album is refused.
            assertThrows(android.database.SQLException::class.java) {
                db.execSQL("INSERT INTO online_genre (\"key\", genre, source, mbid, fetchedAt) VALUES ('album-a', 'Rock', 'ARTIST', NULL, 70000)")
            }
        }
    }

    /**
     * 6 -> 7 opened through the production builder: every user row and the i116 cache come back through their DAOs,
     * and the new genre cache is empty and usable.
     */
    @Test
    fun migrate6To7_productionBuilderOpensTheMigratedFileAndKeepsTheUserData() = runBlocking<Unit> {
        helper.createDatabase(TEST_DB, 6).use { db -> seedVersion6(db) }
        helper.runMigrationsAndValidate(TEST_DB, 7, true).close()

        val database = SonataDatabase.build(ApplicationProvider.getApplicationContext(), TEST_DB)
        try {
            database.favoriteDao().favoriteTrackIds().test {
                assertThat(awaitItem()).containsExactly(504L, 501L).inOrder()
                cancelAndIgnoreRemainingEvents()
            }
            database.ratingDao().all().test {
                val rows = awaitItem()
                assertThat(rows.map { it.trackId to it.rating }).containsExactly(501L to 4, 504L to 1).inOrder()
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(database.playlistDao().playlists().first().map { it.name to it.pinnedAt })
                .containsExactly("Road trip" to 5_000L, "Gym" to null, "Sleep" to null)
            assertThat(database.onlineAlbumArtDao().allOnce().map { it.albumKey to it.status })
                .containsExactly("key-found" to "FOUND", "key-not-found" to "NOT_FOUND", "key-removed" to "REMOVED")
            // Raw SQL, so this does not depend on the DAO accessor: the table exists with its key column and is empty.
            assertThat(database.openHelper.readableDatabase.rows("SELECT \"key\" FROM online_genre")).isEmpty()
        } finally {
            database.close()
        }
    }

    /**
     * 7 -> 8 (i135-a): adds the `remote_track` catalog (negative stable ids, never deleted, `missing` flag). Every user row
     * and the existing caches must come through unchanged; the new table starts empty.
     */
    @Test
    fun migrate7To8_preservesEveryRowAndAddsAnEmptyRemoteTrackTable() {
        helper.createDatabase(TEST_DB, 7).use { db -> seedVersion7(db) }

        helper.runMigrationsAndValidate(TEST_DB, 8, true).use { db ->
            assertThat(db.rows("SELECT id, name, createdAt, pinnedAt FROM playlists ORDER BY id"))
                .containsExactly(
                    listOf(1L, "Road trip", 1_000L, 5_000L),
                    listOf(2L, "Gym", 2_000L, null),
                    listOf(3L, "Sleep", 3_000L, null),
                ).inOrder()
            assertThat(db.rows("SELECT playlistId, trackId, position FROM playlist_tracks ORDER BY playlistId, position"))
                .containsExactly(
                    listOf(1L, 501L, 0L),
                    listOf(1L, 502L, 1L),
                    listOf(1L, 503L, 2L),
                    listOf(2L, 502L, 0L),
                    listOf(2L, 504L, 1L),
                ).inOrder()
            assertThat(db.rows("SELECT trackId, addedAt FROM favorites ORDER BY trackId"))
                .containsExactly(listOf(501L, 9_001L), listOf(504L, 9_002L)).inOrder()
            assertThat(db.rows("SELECT trackId, count, lastTappedAt FROM play_counts ORDER BY trackId"))
                .containsExactly(listOf(501L, 4L, 10_000L), listOf(504L, 1L, 11_000L)).inOrder()
            assertThat(db.rows("SELECT trackId, rating, updatedAt FROM ratings ORDER BY trackId"))
                .containsExactly(listOf(501L, 4L, 40_000L), listOf(504L, 1L, 41_000L)).inOrder()
            assertThat(db.rows("SELECT trackId, startedAt, listenedMs, durationMs, source FROM listens ORDER BY trackId"))
                .containsExactly(
                    listOf(501L, 20_000L, 30_000L, null, "QUEUE"),
                    listOf(504L, 21_000L, 4_000L, 180_000L, "USER"),
                ).inOrder()
            assertThat(db.rows("SELECT albumKey, status, releaseId, releaseGroupId, candidateIds, fetchedAt FROM online_album_art ORDER BY albumKey"))
                .containsExactly(
                    listOf("key-found", "FOUND", "rel-1", "rg-1", "rel-1,rel-2", 50_000L),
                    listOf("key-not-found", "NOT_FOUND", null, null, null, 51_000L),
                    listOf("key-removed", "REMOVED", "rel-3", null, null, 52_000L),
                ).inOrder()
            assertThat(db.rows("SELECT \"key\", genre, source, mbid, fetchedAt FROM online_genre ORDER BY \"key\""))
                .containsExactly(
                    listOf("album-a", "indie rock", "RELEASE_GROUP", "rg-1", 60_000L),
                    listOf("album-b", null, "ARTIST", null, 61_000L),
                ).inOrder()
            // Selecting these columns throws if the table or a column is missing, so this also proves the shape.
            assertThat(db.rows("SELECT id, remoteId, title, lastSeenAt, missing FROM remote_track")).isEmpty()
        }
    }

    @Test
    fun migrate7To8_acceptsRemoteTrackRowsAndRefusesADuplicateRemoteId() {
        helper.createDatabase(TEST_DB, 7).use { db -> seedVersion7(db) }

        helper.runMigrationsAndValidate(TEST_DB, 8, true).use { db ->
            db.execSQL("INSERT INTO remote_track (id, remoteId, title, artists, lastSeenAt, missing) VALUES (-1, 'sub-song-1', 'Paranoid Android', '[]', 70000, 0)")
            db.execSQL("INSERT INTO remote_track (id, remoteId, title, artists, lastSeenAt, missing) VALUES (-2, 'sub-song-2', 'Karma Police', '[]', 71000, 1)")

            assertThat(db.rows("SELECT id, remoteId, title, lastSeenAt, missing FROM remote_track ORDER BY id"))
                .containsExactly(
                    listOf(-2L, "sub-song-2", "Karma Police", 71_000L, 1L),
                    listOf(-1L, "sub-song-1", "Paranoid Android", 70_000L, 0L),
                ).inOrder()
            // remoteId is unique: a second row for the same Subsonic song is refused.
            assertThrows(android.database.SQLException::class.java) {
                db.execSQL("INSERT INTO remote_track (id, remoteId, title, artists, lastSeenAt, missing) VALUES (-3, 'sub-song-1', 'Again', '[]', 72000, 0)")
            }
        }
    }

    /**
     * 7 -> 8 opened through the production builder: the user's data comes back through the DAOs, and the remote catalog
     * is empty and usable.
     */
    @Test
    fun migrate7To8_productionBuilderOpensTheMigratedFileAndKeepsTheUserData() = runBlocking<Unit> {
        helper.createDatabase(TEST_DB, 7).use { db -> seedVersion7(db) }
        helper.runMigrationsAndValidate(TEST_DB, 8, true).close()

        val database = SonataDatabase.build(ApplicationProvider.getApplicationContext(), TEST_DB)
        try {
            database.favoriteDao().favoriteTrackIds().test {
                assertThat(awaitItem()).containsExactly(504L, 501L).inOrder()
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(database.playlistDao().playlists().first().map { it.name to it.pinnedAt })
                .containsExactly("Road trip" to 5_000L, "Gym" to null, "Sleep" to null)
            assertThat(database.onlineGenreDao().allOnce().map { it.key })
                .containsExactly("album-a", "album-b")
            assertThat(database.openHelper.readableDatabase.rows("SELECT id FROM remote_track")).isEmpty()
        } finally {
            database.close()
        }
    }

    /** Version 7 seed: as [seedVersion6], plus two online genre rows (the `online_genre` table arrived in 6 -> 7). */
    private fun seedVersion7(db: SupportSQLiteDatabase) {
        seedVersion6(db)
        db.execSQL("INSERT INTO online_genre (\"key\", genre, source, mbid, fetchedAt) VALUES ('album-a', 'indie rock', 'RELEASE_GROUP', 'rg-1', 60000)")
        db.execSQL("INSERT INTO online_genre (\"key\", genre, source, mbid, fetchedAt) VALUES ('album-b', NULL, 'ARTIST', NULL, 61000)")
    }

    /** Version 6 seed: as [seedVersion5], plus three online album art rows (the `online_album_art` table arrived in 5 -> 6). */
    private fun seedVersion6(db: SupportSQLiteDatabase) {
        seedVersion5(db)
        db.execSQL("INSERT INTO online_album_art (albumKey, status, releaseId, releaseGroupId, candidateIds, fetchedAt) VALUES ('key-found', 'FOUND', 'rel-1', 'rg-1', 'rel-1,rel-2', 50000)")
        db.execSQL("INSERT INTO online_album_art (albumKey, status, releaseId, releaseGroupId, candidateIds, fetchedAt) VALUES ('key-not-found', 'NOT_FOUND', NULL, NULL, NULL, 51000)")
        db.execSQL("INSERT INTO online_album_art (albumKey, status, releaseId, releaseGroupId, candidateIds, fetchedAt) VALUES ('key-removed', 'REMOVED', 'rel-3', NULL, NULL, 52000)")
    }

    /** Version 5 seed: as [seedVersion4], plus two star ratings (the `ratings` table arrived in 4 -> 5). */
    private fun seedVersion5(db: SupportSQLiteDatabase) {
        seedVersion4(db)
        db.execSQL("INSERT INTO ratings (trackId, rating, updatedAt) VALUES (501, 4, 40000)")
        db.execSQL("INSERT INTO ratings (trackId, rating, updatedAt) VALUES (504, 1, 41000)")
    }

    /** Version 4 seed: as [seedVersion3], plus two listen rows (the `listens` table arrived in 3 -> 4). */
    private fun seedVersion4(db: SupportSQLiteDatabase) {
        seedVersion3(db)
        db.execSQL("INSERT INTO listens (trackId, startedAt, listenedMs, durationMs, source) VALUES (501, 20000, 30000, NULL, 'QUEUE')")
        db.execSQL("INSERT INTO listens (trackId, startedAt, listenedMs, durationMs, source) VALUES (504, 21000, 4000, 180000, 'USER')")
    }

    /** Version 3 seed: as [seedVersion2], plus two play-count rows (the `play_counts` table arrived in 2 -> 3). */
    private fun seedVersion3(db: SupportSQLiteDatabase) {
        seedVersion2(db)
        db.execSQL("INSERT INTO play_counts (trackId, count, lastTappedAt) VALUES (501, 4, 10000)")
        db.execSQL("INSERT INTO play_counts (trackId, count, lastTappedAt) VALUES (504, 1, 11000)")
    }

    /** Version 2 seed: as [seedVersion1], plus one pinned playlist (`pinnedAt` = 5000). */
    private fun seedVersion2(db: SupportSQLiteDatabase) {
        db.execSQL("INSERT INTO playlists (id, name, createdAt, pinnedAt) VALUES (1, 'Road trip', 1000, 5000)")
        db.execSQL("INSERT INTO playlists (id, name, createdAt, pinnedAt) VALUES (2, 'Gym', 2000, NULL)")
        db.execSQL("INSERT INTO playlists (id, name, createdAt, pinnedAt) VALUES (3, 'Sleep', 3000, NULL)")
        db.execSQL("INSERT INTO playlist_tracks (playlistId, trackId, position) VALUES (1, 501, 0)")
        db.execSQL("INSERT INTO playlist_tracks (playlistId, trackId, position) VALUES (1, 502, 1)")
        db.execSQL("INSERT INTO playlist_tracks (playlistId, trackId, position) VALUES (1, 503, 2)")
        db.execSQL("INSERT INTO playlist_tracks (playlistId, trackId, position) VALUES (2, 502, 0)")
        db.execSQL("INSERT INTO playlist_tracks (playlistId, trackId, position) VALUES (2, 504, 1)")
        db.execSQL("INSERT INTO favorites (trackId, addedAt) VALUES (501, 9001)")
        db.execSQL("INSERT INTO favorites (trackId, addedAt) VALUES (504, 9002)")
    }

    private fun seedVersion1(db: SupportSQLiteDatabase) {
        db.execSQL("INSERT INTO playlists (id, name, createdAt) VALUES (1, 'Road trip', 1000)")
        db.execSQL("INSERT INTO playlists (id, name, createdAt) VALUES (2, 'Gym', 2000)")
        db.execSQL("INSERT INTO playlists (id, name, createdAt) VALUES (3, 'Sleep', 3000)")
        db.execSQL("INSERT INTO playlist_tracks (playlistId, trackId, position) VALUES (1, 501, 0)")
        db.execSQL("INSERT INTO playlist_tracks (playlistId, trackId, position) VALUES (1, 502, 1)")
        db.execSQL("INSERT INTO playlist_tracks (playlistId, trackId, position) VALUES (1, 503, 2)")
        db.execSQL("INSERT INTO playlist_tracks (playlistId, trackId, position) VALUES (2, 502, 0)")
        db.execSQL("INSERT INTO playlist_tracks (playlistId, trackId, position) VALUES (2, 504, 1)")
        db.execSQL("INSERT INTO favorites (trackId, addedAt) VALUES (501, 9001)")
        db.execSQL("INSERT INTO favorites (trackId, addedAt) VALUES (504, 9002)")
    }

    /** Every row of [sql] as a list of column values (Long / String / null). */
    private fun SupportSQLiteDatabase.rows(sql: String): List<List<Any?>> =
        query(sql).use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add(
                        List(cursor.columnCount) { i ->
                            when (cursor.getType(i)) {
                                android.database.Cursor.FIELD_TYPE_NULL -> null
                                android.database.Cursor.FIELD_TYPE_INTEGER -> cursor.getLong(i)
                                else -> cursor.getString(i)
                            }
                        },
                    )
                }
            }
        }

    private companion object {
        const val TEST_DB = "migration-test"
    }
}
