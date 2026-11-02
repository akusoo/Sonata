package com.fadhli.sonata.data.backup

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.fadhli.sonata.data.db.FavoriteEntity
import com.fadhli.sonata.data.db.ListenEntity
import com.fadhli.sonata.data.db.PlayCountEntity
import com.fadhli.sonata.data.db.PlaylistEntity
import com.fadhli.sonata.data.db.RatingEntity
import com.fadhli.sonata.data.db.SonataDatabase
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * [BackupRepository] (i99) against a real in-memory Room database (Robolectric), so the transactional DAO
 * work runs as SQL. The library and the preferences are fakes at their boundary.
 *
 * Covers preview (writes nothing, counts matched and not found), Replace, export, and a failure mid-apply.
 * Merge rules and merge idempotence are in [BackupRepositoryMergeTest].
 *
 * The mid-apply failure is injected through [FakeBackupPreferences.restoreFailure]. The settings restore is
 * the last step of an apply, after the database writes, so the test shows that a throw there rolls the
 * database back. The implementer must keep the restore inside the same `withTransaction` block.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupRepositoryTest {

    private lateinit var database: SonataDatabase
    private lateinit var preferences: FakeBackupPreferences
    private lateinit var library: List<Track>
    private lateinit var repository: BackupRepository

    @Before
    fun openInMemoryDatabase() {
        database = openDatabase()
        preferences = FakeBackupPreferences()
        library = standardLibrary() + libraryTrack(9L, "Unrelated", artist = "Other", durationMs = 60_000L)
        repository = repositoryFor(database, preferences)
    }

    @After
    fun closeDatabase() {
        database.close()
    }

    private fun openDatabase(): SonataDatabase = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext(),
        SonataDatabase::class.java,
    ).build()

    /** Repositories read the library lazily, so a test can change [library] after construction. */
    private fun repositoryFor(db: SonataDatabase, prefs: FakeBackupPreferences) = BackupRepository(
        database = db,
        libraryTracks = { flowOf(library) },
        preferences = prefs,
        ioDispatcher = Dispatchers.Unconfined,
    )

    /** One existing row of every kind, keyed to MediaStore id 5 ("Epsilon"), so a restore visibly changes them. */
    private fun seedExisting() {
        runBlocking {
            database.favoriteDao().addFavorite(FavoriteEntity(trackId = 5L, addedAt = 1_000L))
            database.playlistDao().importPlaylist(PlaylistEntity(name = "Old", createdAt = 1_000L), listOf(5L))
            database.ratingDao().upsert(RatingEntity(trackId = 5L, rating = 3, updatedAt = 1_000L))
            database.playCountDao().insert(PlayCountEntity(trackId = 5L, count = 2, lastTappedAt = 1_000L))
            database.listenDao().insert(
                ListenEntity(trackId = 5L, startedAt = 1_000L, listenedMs = 5_000L, durationMs = null, source = "USER"),
            )
        }
    }

    private suspend fun stateOf(db: SonataDatabase): DbState = readDbState(db)

    private fun ready(result: BackupPreviewResult): BackupPreview =
        (result as? BackupPreviewResult.Ready)?.preview ?: throw AssertionError("expected a readable backup but was $result")

    private fun failedError(result: BackupPreviewResult): BackupReadError =
        (result as? BackupPreviewResult.Failed)?.error ?: throw AssertionError("expected a failure but was $result")

    private val alpha = backupTrack("t1", 1L, "Alpha")
    private val beta = backupTrack("t2", 2L, "Beta")

    // --- preview --------------------------------------------------------------------------------

    @Test
    fun `preview writes nothing to the database or the settings`() = runBlocking<Unit> {
        seedExisting()
        val before = stateOf(database)
        val bytes = BackupJson.write(
            backupData(
                tracks = listOf(alpha, beta),
                favorites = listOf(BackupFavorite(ref = "t2", addedAt = 2_000L)),
                ratings = listOf(BackupRating(ref = "t1", rating = 4, updatedAt = 2_000L)),
                settings = fullSettings(),
            ),
        )

        repository.preview(bytes)

        assertThat(stateOf(database)).isEqualTo(before)
        assertThat(preferences.restored).isEmpty()
        assertThat(preferences.current).isEqualTo(noSettings())
    }

    @Test
    fun `preview counts matched and not found items of each kind`() = runBlocking<Unit> {
        val gone = backupTrack("t9", 9L, "Missing", artist = "Nobody", durationMs = 1_000L, fileName = "Missing.mp3")
        val bytes = BackupJson.write(
            backupData(
                tracks = listOf(alpha, beta, gone),
                favorites = listOf(
                    BackupFavorite(ref = "t1", addedAt = 1_000L),
                    BackupFavorite(ref = "t9", addedAt = 1_000L),
                ),
                playlists = listOf(
                    BackupPlaylist(name = "Road", createdAt = 1_000L, pinnedAt = null, tracks = listOf("t2", "t9", "t1")),
                ),
                ratings = listOf(
                    BackupRating(ref = "t1", rating = 4, updatedAt = 1_000L),
                    BackupRating(ref = "t9", rating = 2, updatedAt = 1_000L),
                ),
                playCounts = listOf(BackupPlayCount(ref = "t2", count = 3, lastTappedAt = 1_000L)),
                listens = listOf(
                    BackupListen(ref = "t1", startedAt = 1_000L, listenedMs = 1_000L, durationMs = null, source = "USER"),
                    BackupListen(ref = "t9", startedAt = 2_000L, listenedMs = 1_000L, durationMs = null, source = "QUEUE"),
                ),
            ),
        )

        val preview = ready(repository.preview(bytes))

        assertThat(preview.tracks).isEqualTo(BackupCount(matched = 2, notFound = 1))
        assertThat(preview.favorites).isEqualTo(BackupCount(matched = 1, notFound = 1))
        assertThat(preview.playlistCount).isEqualTo(1)
        assertThat(preview.playlistTracks).isEqualTo(BackupCount(matched = 2, notFound = 1))
        assertThat(preview.ratings).isEqualTo(BackupCount(matched = 1, notFound = 1))
        assertThat(preview.playCounts).isEqualTo(BackupCount(matched = 1, notFound = 0))
        assertThat(preview.listens).isEqualTo(BackupCount(matched = 1, notFound = 1))
    }

    @Test
    fun `preview of a file that is not a backup returns the read error and writes nothing`() = runBlocking<Unit> {
        seedExisting()
        val before = stateOf(database)

        val result = repository.preview("#EXTM3U\nMusic/a.mp3\n".toByteArray(Charsets.UTF_8))

        assertThat(failedError(result)).isEqualTo(BackupReadError.MALFORMED)
        assertThat(stateOf(database)).isEqualTo(before)
    }

    @Test
    fun `preview of a newer backup returns the newer-version error`() = runBlocking<Unit> {
        val result = repository.preview("""{"format": "sonata-backup", "version": 2}""".toByteArray(Charsets.UTF_8))

        assertThat(failedError(result)).isEqualTo(BackupReadError.NEWER_VERSION)
    }

    // --- replace ----------------------------------------------------------------------------------

    @Test
    fun `replace deletes everything that was there and fills from the file`() = runBlocking<Unit> {
        seedExisting()
        val preview = ready(
            repository.preview(
                BackupJson.write(
                    backupData(
                        tracks = listOf(alpha, beta),
                        favorites = listOf(BackupFavorite(ref = "t2", addedAt = 2_000L)),
                        playlists = listOf(BackupPlaylist(name = "Road", createdAt = 2_000L, pinnedAt = null, tracks = listOf("t2", "t1"))),
                        ratings = listOf(BackupRating(ref = "t1", rating = 4, updatedAt = 2_000L)),
                        playCounts = listOf(BackupPlayCount(ref = "t2", count = 7, lastTappedAt = 3_000L)),
                        listens = listOf(BackupListen(ref = "t1", startedAt = 2_000L, listenedMs = 9_000L, durationMs = 200_000L, source = "SMART_SHUFFLE")),
                    ),
                ),
            ),
        )

        repository.apply(preview, BackupRestoreMode.REPLACE)

        assertThat(stateOf(database)).isEqualTo(
            DbState(
                favorites = listOf(FavoriteEntity(trackId = 2L, addedAt = 2_000L)),
                playlists = listOf(PlaylistState(name = "Road", createdAt = 2_000L, pinnedAt = null, trackIds = listOf(2L, 1L))),
                ratings = listOf(RatingEntity(trackId = 1L, rating = 4, updatedAt = 2_000L)),
                playCounts = listOf(PlayCountEntity(trackId = 2L, count = 7, lastTappedAt = 3_000L)),
                listens = listOf(
                    ListenEntity(trackId = 1L, startedAt = 2_000L, listenedMs = 9_000L, durationMs = 200_000L, source = "SMART_SHUFFLE"),
                ),
            ),
        )
    }

    @Test
    fun `replace applies the settings from the file`() = runBlocking<Unit> {
        val preview = ready(repository.preview(BackupJson.write(backupData(tracks = listOf(alpha), settings = fullSettings()))))

        repository.apply(preview, BackupRestoreMode.REPLACE)

        assertThat(preferences.restored).containsExactly(fullSettings())
    }

    @Test
    fun `replace with an empty backup clears every kind of data`() = runBlocking<Unit> {
        seedExisting()
        val preview = ready(repository.preview(BackupJson.write(backupData())))

        repository.apply(preview, BackupRestoreMode.REPLACE)

        assertThat(stateOf(database)).isEqualTo(emptyDbState)
    }

    @Test
    fun `replace skips items whose track is not in the library and does not reuse their original id`() = runBlocking<Unit> {
        // Track 9 is in the library as an unrelated song. The file's "Missing" at id 9 must not be stored under 9.
        val missing = backupTrack("t9", 9L, "Missing", artist = "Nobody", durationMs = 1_000L, fileName = "Missing.mp3")
        val preview = ready(
            repository.preview(
                BackupJson.write(
                    backupData(
                        tracks = listOf(alpha, missing),
                        favorites = listOf(BackupFavorite(ref = "t9", addedAt = 1_000L)),
                        playlists = listOf(BackupPlaylist(name = "Road", createdAt = 1_000L, pinnedAt = null, tracks = listOf("t9", "t1"))),
                        ratings = listOf(BackupRating(ref = "t9", rating = 5, updatedAt = 1_000L)),
                        playCounts = listOf(BackupPlayCount(ref = "t9", count = 1, lastTappedAt = 1_000L)),
                        listens = listOf(BackupListen(ref = "t9", startedAt = 1_000L, listenedMs = 1_000L, durationMs = null, source = "USER")),
                    ),
                ),
            ),
        )

        repository.apply(preview, BackupRestoreMode.REPLACE)

        val state = stateOf(database)
        assertThat(state.favorites).isEmpty()
        assertThat(state.ratings).isEmpty()
        assertThat(state.playCounts).isEmpty()
        assertThat(state.listens).isEmpty()
        assertThat(state.playlists).containsExactly(PlaylistState(name = "Road", createdAt = 1_000L, pinnedAt = null, trackIds = listOf(1L)))
    }

    // --- a failure part-way through leaves the database as it was ---------------------------------

    @Test
    fun `a failure while applying a replace changes nothing`() = runBlocking<Unit> {
        seedExisting()
        val before = stateOf(database)
        val preview = ready(
            repository.preview(
                BackupJson.write(
                    backupData(
                        tracks = listOf(alpha, beta),
                        favorites = listOf(BackupFavorite(ref = "t2", addedAt = 2_000L)),
                        playlists = listOf(BackupPlaylist(name = "Road", createdAt = 2_000L, pinnedAt = null, tracks = listOf("t2"))),
                        settings = fullSettings(),
                    ),
                ),
            ),
        )
        preferences.restoreFailure = IllegalStateException("disk full")

        assertThrows(IllegalStateException::class.java) {
            runBlocking { repository.apply(preview, BackupRestoreMode.REPLACE) }
        }

        assertThat(stateOf(database)).isEqualTo(before)
    }

    // --- export -----------------------------------------------------------------------------------

    @Test
    fun `export of an empty database is an empty backup that carries the current settings`() = runBlocking<Unit> {
        preferences.current = fullSettings()

        val bytes = repository.exportBackup(createdAt = 1_767_000_000_000L, appVersionCode = 12)

        val read = BackupJson.read(bytes) as? BackupReadResult.Success ?: throw AssertionError("export did not read back")
        assertThat(read.data.favorites).isEmpty()
        assertThat(read.data.playlists).isEmpty()
        assertThat(read.data.ratings).isEmpty()
        assertThat(read.data.playCounts).isEmpty()
        assertThat(read.data.listens).isEmpty()
        assertThat(read.data.createdAt).isEqualTo(1_767_000_000_000L)
        assertThat(read.data.appVersionCode).isEqualTo(12)
        assertThat(read.data.settings).isEqualTo(fullSettings())
    }

    @Test
    fun `export then replace into an empty database reproduces every kind of data`() = runBlocking<Unit> {
        // Source: one of every kind, a pinned playlist, and a settings snapshot.
        database.favoriteDao().addFavorite(FavoriteEntity(trackId = 1L, addedAt = 1_000L))
        database.favoriteDao().addFavorite(FavoriteEntity(trackId = 3L, addedAt = 1_500L))
        val roadId = database.playlistDao().importPlaylist(PlaylistEntity(name = "Road", createdAt = 1_100L), listOf(2L, 1L))
        database.playlistDao().setPlaylistPinnedAt(roadId, 1_700L)
        database.ratingDao().upsert(RatingEntity(trackId = 1L, rating = 5, updatedAt = 1_000L))
        database.ratingDao().upsert(RatingEntity(trackId = 2L, rating = 1, updatedAt = 1_100L))
        database.playCountDao().insert(PlayCountEntity(trackId = 2L, count = 4, lastTappedAt = 1_200L))
        database.playCountDao().insert(PlayCountEntity(trackId = 3L, count = 1, lastTappedAt = 1_300L))
        database.listenDao().insert(ListenEntity(trackId = 1L, startedAt = 1_400L, listenedMs = 120_000L, durationMs = 215_000L, source = "USER"))
        database.listenDao().insert(ListenEntity(trackId = 3L, startedAt = 1_500L, listenedMs = 4_000L, durationMs = null, source = "QUEUE"))
        preferences.current = fullSettings()
        val source = stateOf(database)

        val bytes = repository.exportBackup(createdAt = 1_767_000_000_000L, appVersionCode = 12)

        val destination = openDatabase()
        try {
            val destinationPreferences = FakeBackupPreferences()
            val destinationRepository = repositoryFor(destination, destinationPreferences)
            val preview = ready(destinationRepository.preview(bytes))
            assertThat(preview.favorites).isEqualTo(BackupCount(matched = 2, notFound = 0))
            assertThat(preview.playlistTracks).isEqualTo(BackupCount(matched = 2, notFound = 0))
            assertThat(preview.listens).isEqualTo(BackupCount(matched = 2, notFound = 0))

            destinationRepository.apply(preview, BackupRestoreMode.REPLACE)

            assertThat(stateOf(destination)).isEqualTo(source)
            assertThat(destinationPreferences.current).isEqualTo(fullSettings())
        } finally {
            destination.close()
        }
    }
}
