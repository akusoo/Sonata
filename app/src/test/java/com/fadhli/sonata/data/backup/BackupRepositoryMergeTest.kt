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
 * [BackupRepository.apply] in [BackupRestoreMode.MERGE] (i99) against a real in-memory Room database.
 *
 * The merge rules under test: favorites are a union (existing `addedAt` kept); an existing rating wins;
 * play counts take the max of the count and of the last tap; listens already present (same track and start
 * time) are skipped; a playlist with the exact same name gets the file's missing tracks appended in file
 * order, and a pin on either side is kept; a new name creates a playlist. Nothing that exists only on the
 * device is deleted. Running a merge twice gives the same result as running it once.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BackupRepositoryMergeTest {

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

    private fun repositoryFor(db: SonataDatabase, prefs: FakeBackupPreferences) = BackupRepository(
        database = db,
        libraryTracks = { flowOf(library) },
        preferences = prefs,
        ioDispatcher = Dispatchers.Unconfined,
    )

    /** One existing row of every kind, keyed to MediaStore id 5 ("Epsilon"), that the merge must leave alone. */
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

    /** Previews [bytes] and merges them in; the preview is recomputed each time, as a real second restore would be. */
    private suspend fun merge(bytes: ByteArray) {
        repository.apply(ready(repository.preview(bytes)), BackupRestoreMode.MERGE)
    }

    private val alpha = backupTrack("t1", 1L, "Alpha")
    private val beta = backupTrack("t2", 2L, "Beta")
    private val gamma = backupTrack("t3", 3L, "Gamma")
    private val epsilon = backupTrack("t5", 5L, "Epsilon")

    // --- idempotence --------------------------------------------------------------------------------

    @Test
    fun `merging the same file twice gives the same database as merging it once`() = runBlocking<Unit> {
        seedExisting()
        val bytes = BackupJson.write(
            backupData(
                tracks = listOf(alpha, beta),
                favorites = listOf(BackupFavorite(ref = "t1", addedAt = 2_000L), BackupFavorite(ref = "t2", addedAt = 2_100L)),
                playlists = listOf(
                    BackupPlaylist(name = "Road", createdAt = 2_000L, pinnedAt = 2_500L, tracks = listOf("t2", "t1")),
                    BackupPlaylist(name = "Old", createdAt = 500L, pinnedAt = null, tracks = listOf("t1")),
                ),
                ratings = listOf(BackupRating(ref = "t1", rating = 4, updatedAt = 2_000L)),
                playCounts = listOf(BackupPlayCount(ref = "t2", count = 3, lastTappedAt = 2_200L)),
                listens = listOf(BackupListen(ref = "t1", startedAt = 2_000L, listenedMs = 9_000L, durationMs = 200_000L, source = "USER")),
                settings = fullSettings(),
            ),
        )

        merge(bytes)
        val once = stateOf(database)
        merge(bytes)
        val twice = stateOf(database)

        assertThat(twice).isEqualTo(once)
    }

    // --- favorites ----------------------------------------------------------------------------------

    @Test
    fun `merge keeps the existing favorite time and adds the new favorites`() = runBlocking<Unit> {
        seedExisting()
        database.favoriteDao().addFavorite(FavoriteEntity(trackId = 1L, addedAt = 1_000L))

        merge(
            BackupJson.write(
                backupData(
                    tracks = listOf(alpha, beta),
                    favorites = listOf(BackupFavorite(ref = "t1", addedAt = 9_000L), BackupFavorite(ref = "t2", addedAt = 2_000L)),
                ),
            ),
        )

        assertThat(stateOf(database).favorites).isEqualTo(
            listOf(
                FavoriteEntity(trackId = 1L, addedAt = 1_000L),
                FavoriteEntity(trackId = 2L, addedAt = 2_000L),
                FavoriteEntity(trackId = 5L, addedAt = 1_000L),
            ),
        )
    }

    // --- ratings ------------------------------------------------------------------------------------

    @Test
    fun `merge keeps the rating already on the device even when the file's is newer`() = runBlocking<Unit> {
        seedExisting()
        database.ratingDao().upsert(RatingEntity(trackId = 1L, rating = 2, updatedAt = 100L))

        merge(
            BackupJson.write(
                backupData(
                    tracks = listOf(alpha, beta),
                    ratings = listOf(
                        BackupRating(ref = "t1", rating = 5, updatedAt = 900L),
                        BackupRating(ref = "t2", rating = 4, updatedAt = 50L),
                    ),
                ),
            ),
        )

        assertThat(stateOf(database).ratings).isEqualTo(
            listOf(
                RatingEntity(trackId = 1L, rating = 2, updatedAt = 100L),
                RatingEntity(trackId = 2L, rating = 4, updatedAt = 50L),
                RatingEntity(trackId = 5L, rating = 3, updatedAt = 1_000L),
            ),
        )
    }

    // --- play counts --------------------------------------------------------------------------------

    @Test
    fun `merge takes the larger play count and the later last tap for each track, not their sum`() = runBlocking<Unit> {
        seedExisting()
        database.playCountDao().insert(PlayCountEntity(trackId = 1L, count = 7, lastTappedAt = 500L))
        database.playCountDao().insert(PlayCountEntity(trackId = 2L, count = 2, lastTappedAt = 800L))

        merge(
            BackupJson.write(
                backupData(
                    tracks = listOf(alpha, beta),
                    playCounts = listOf(
                        BackupPlayCount(ref = "t1", count = 3, lastTappedAt = 900L),
                        BackupPlayCount(ref = "t2", count = 9, lastTappedAt = 100L),
                    ),
                ),
            ),
        )

        assertThat(stateOf(database).playCounts).isEqualTo(
            listOf(
                PlayCountEntity(trackId = 1L, count = 7, lastTappedAt = 900L),
                PlayCountEntity(trackId = 2L, count = 9, lastTappedAt = 800L),
                PlayCountEntity(trackId = 5L, count = 2, lastTappedAt = 1_000L),
            ),
        )
    }

    // --- listens ------------------------------------------------------------------------------------

    @Test
    fun `merge skips a listen already on the device with the same track and start time`() = runBlocking<Unit> {
        seedExisting()
        database.listenDao().insert(ListenEntity(trackId = 1L, startedAt = 1_000L, listenedMs = 5_000L, durationMs = null, source = "USER"))

        merge(
            BackupJson.write(
                backupData(
                    tracks = listOf(alpha),
                    listens = listOf(
                        BackupListen(ref = "t1", startedAt = 1_000L, listenedMs = 9_000L, durationMs = 200_000L, source = "QUEUE"),
                        BackupListen(ref = "t1", startedAt = 2_000L, listenedMs = 30_000L, durationMs = 200_000L, source = "SMART_SHUFFLE"),
                    ),
                ),
            ),
        )

        assertThat(stateOf(database).listens).isEqualTo(
            listOf(
                ListenEntity(trackId = 1L, startedAt = 1_000L, listenedMs = 5_000L, durationMs = null, source = "USER"),
                ListenEntity(trackId = 1L, startedAt = 2_000L, listenedMs = 30_000L, durationMs = 200_000L, source = "SMART_SHUFFLE"),
                ListenEntity(trackId = 5L, startedAt = 1_000L, listenedMs = 5_000L, durationMs = null, source = "USER"),
            ),
        )
    }

    // --- playlists ----------------------------------------------------------------------------------

    @Test
    fun `merge appends the new tracks of a same-named playlist at the end in file order`() = runBlocking<Unit> {
        seedExisting()
        database.playlistDao().importPlaylist(PlaylistEntity(name = "Road", createdAt = 500L), listOf(1L, 2L))

        merge(
            BackupJson.write(
                backupData(
                    tracks = listOf(gamma, beta, epsilon),
                    playlists = listOf(BackupPlaylist(name = "Road", createdAt = 2_000L, pinnedAt = null, tracks = listOf("t3", "t2", "t5"))),
                ),
            ),
        )

        val playlists = stateOf(database).playlists.associate { it.name to it.trackIds }
        assertThat(playlists).containsExactly("Old", listOf(5L), "Road", listOf(1L, 2L, 3L, 5L))
    }

    @Test
    fun `merge keeps a pin when either the device or the file has it`() = runBlocking<Unit> {
        val keepId = database.playlistDao().importPlaylist(PlaylistEntity(name = "Keep", createdAt = 500L), emptyList())
        database.playlistDao().setPlaylistPinnedAt(keepId, 1_000L)
        database.playlistDao().importPlaylist(PlaylistEntity(name = "Free", createdAt = 400L), emptyList())

        merge(
            BackupJson.write(
                backupData(
                    playlists = listOf(
                        BackupPlaylist(name = "Keep", createdAt = 500L, pinnedAt = null, tracks = emptyList()),
                        BackupPlaylist(name = "Free", createdAt = 400L, pinnedAt = 3_000L, tracks = emptyList()),
                    ),
                ),
            ),
        )

        val pins = stateOf(database).playlists.associate { it.name to it.pinnedAt }
        assertThat(pins).containsExactly("Free", 3_000L, "Keep", 1_000L)
    }

    @Test
    fun `merge creates a playlist whose name is new`() = runBlocking<Unit> {
        seedExisting()

        merge(
            BackupJson.write(
                backupData(
                    tracks = listOf(alpha, beta),
                    playlists = listOf(BackupPlaylist(name = "Mix", createdAt = 3_000L, pinnedAt = null, tracks = listOf("t2", "t1"))),
                ),
            ),
        )

        val playlists = stateOf(database).playlists.associate { it.name to it.trackIds }
        assertThat(playlists).containsExactly("Old", listOf(5L), "Mix", listOf(2L, 1L))
    }

    @Test
    fun `playlist names match exactly, so a different case creates a second playlist`() = runBlocking<Unit> {
        database.playlistDao().importPlaylist(PlaylistEntity(name = "road", createdAt = 500L), listOf(5L))

        merge(
            BackupJson.write(
                backupData(
                    tracks = listOf(alpha),
                    playlists = listOf(BackupPlaylist(name = "Road", createdAt = 2_000L, pinnedAt = null, tracks = listOf("t1"))),
                ),
            ),
        )

        val playlists = stateOf(database).playlists.associate { it.name to it.trackIds }
        assertThat(playlists).containsExactly("road", listOf(5L), "Road", listOf(1L))
    }

    // --- nothing on the device is deleted ----------------------------------------------------------

    @Test
    fun `merge never deletes what exists only on the device`() = runBlocking<Unit> {
        seedExisting()
        val before = stateOf(database)

        merge(BackupJson.write(backupData()))

        assertThat(stateOf(database)).isEqualTo(before)
    }

    // --- settings -----------------------------------------------------------------------------------

    @Test
    fun `merge applies the settings from the file`() = runBlocking<Unit> {
        merge(BackupJson.write(backupData(settings = fullSettings())))

        assertThat(preferences.restored).containsExactly(fullSettings())
    }

    // --- unmatched items ------------------------------------------------------------------------------

    @Test
    fun `merge skips unmatched items and never stores them under their original MediaStore id`() = runBlocking<Unit> {
        // Track 9 is "Unrelated" in the library. The file's "Missing" at id 9 must be skipped, not stored under 9.
        val missing = backupTrack("t9", 9L, "Missing", artist = "Nobody", durationMs = 1_000L, fileName = "Missing.mp3")

        merge(
            BackupJson.write(
                backupData(
                    tracks = listOf(alpha, missing),
                    favorites = listOf(BackupFavorite(ref = "t1", addedAt = 1_000L), BackupFavorite(ref = "t9", addedAt = 1_000L)),
                    ratings = listOf(BackupRating(ref = "t9", rating = 5, updatedAt = 1_000L)),
                    playCounts = listOf(BackupPlayCount(ref = "t9", count = 1, lastTappedAt = 1_000L)),
                    listens = listOf(BackupListen(ref = "t9", startedAt = 1_000L, listenedMs = 1_000L, durationMs = null, source = "USER")),
                ),
            ),
        )

        val state = stateOf(database)
        assertThat(state.favorites).containsExactly(FavoriteEntity(trackId = 1L, addedAt = 1_000L))
        assertThat(state.ratings).isEmpty()
        assertThat(state.playCounts).isEmpty()
        assertThat(state.listens).isEmpty()
    }

    // --- failure -------------------------------------------------------------------------------------

    @Test
    fun `a failure while applying a merge changes nothing`() = runBlocking<Unit> {
        seedExisting()
        val before = stateOf(database)
        val preview = ready(
            repository.preview(
                BackupJson.write(
                    backupData(
                        tracks = listOf(alpha, beta),
                        favorites = listOf(BackupFavorite(ref = "t2", addedAt = 2_000L)),
                        playlists = listOf(BackupPlaylist(name = "Old", createdAt = 500L, pinnedAt = 700L, tracks = listOf("t1"))),
                        ratings = listOf(BackupRating(ref = "t1", rating = 4, updatedAt = 2_000L)),
                        settings = fullSettings(),
                    ),
                ),
            ),
        )
        preferences.restoreFailure = IllegalStateException("disk full")

        assertThrows(IllegalStateException::class.java) {
            runBlocking { repository.apply(preview, BackupRestoreMode.MERGE) }
        }

        assertThat(stateOf(database)).isEqualTo(before)
    }
}
