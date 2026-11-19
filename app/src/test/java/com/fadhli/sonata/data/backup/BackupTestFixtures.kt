package com.fadhli.sonata.data.backup

import app.cash.turbine.test
import com.fadhli.sonata.data.db.FavoriteEntity
import com.fadhli.sonata.data.db.ListenEntity
import com.fadhli.sonata.data.db.PlayCountEntity
import com.fadhli.sonata.data.db.RatingEntity
import com.fadhli.sonata.data.db.SonataDatabase
import com.fadhli.sonata.data.m3u.m3uTrack
import com.fadhli.sonata.data.model.Track
import kotlinx.coroutines.flow.Flow

/*
 * Shared builders and fakes for the i99 backup tests (data layer only).
 *
 * The library is built with `m3uTrack` (the M3U fixtures, `internal`, same module), so the Uri fields are
 * faked and these work on the plain JVM as well as under Robolectric.
 *
 * The backup model types (`BackupData`, `BackupTrackRef`, ...) and `BackupPreferences` are the contract
 * described in the test-writer report; the implementer defines them in `data/backup/`.
 */

/** A library track: artist "Artist", 200 s, file name "<title>.mp3" unless overridden. */
internal fun libraryTrack(
    id: Long,
    title: String,
    artist: String = "Artist",
    durationMs: Long = 200_000L,
    fileName: String = "$title.mp3",
): Track = m3uTrack(id = id, title = title, artist = artist, durationMs = durationMs, fileName = fileName)

/** A backup track reference that matches [libraryTrack] with the same [mediaStoreId] and [title]. */
internal fun backupTrack(
    ref: String,
    mediaStoreId: Long,
    title: String,
    artist: String = "Artist",
    durationMs: Long = 200_000L,
    fileName: String = "$title.mp3",
): BackupTrackRef = BackupTrackRef(
    ref = ref,
    mediaStoreId = mediaStoreId,
    title = title,
    artist = artist,
    fileName = fileName,
    durationMs = durationMs,
)

/** The library the repository tests run against: ids 1, 2, 3, 5 plus "Unrelated" at id 9 (a trap for unmatched refs). */
internal fun standardLibrary(): List<Track> = listOf(
    libraryTrack(1L, "Alpha"),
    libraryTrack(2L, "Beta"),
    libraryTrack(3L, "Gamma"),
    libraryTrack(5L, "Epsilon"),
)

/** A settings block with every field set to a non-default value. */
internal fun fullSettings(): BackupSettings = BackupSettings(
    sortOrder = "ARTIST",
    sortDirection = "REVERSED",
    replayGainMode = "ALBUM",
    smartShuffleSimilarity = "FREE",
    autoPlayOnHeadset = true,
    favoritesOnly = true,
    minRating = 3,
    minDurationSeconds = 45,
    excludedFolders = listOf("Music/Recordings/", "Podcasts/"),
    themeMode = "DARK",
)

/** A settings block with every field absent (what a fresh install snapshots to). */
internal fun noSettings(): BackupSettings = BackupSettings(
    sortOrder = null,
    sortDirection = null,
    replayGainMode = null,
    smartShuffleSimilarity = null,
    autoPlayOnHeadset = null,
    favoritesOnly = null,
    minRating = null,
    minDurationSeconds = null,
    excludedFolders = emptyList(),
)

internal fun backupData(
    createdAt: Long = 1_767_000_000_000L,
    appVersionCode: Int = 12,
    tracks: List<BackupTrackRef> = emptyList(),
    favorites: List<BackupFavorite> = emptyList(),
    playlists: List<BackupPlaylist> = emptyList(),
    ratings: List<BackupRating> = emptyList(),
    playCounts: List<BackupPlayCount> = emptyList(),
    listens: List<BackupListen> = emptyList(),
    settings: BackupSettings = noSettings(),
    removedOnlineCovers: List<String> = emptyList(),
): BackupData = BackupData(
    createdAt = createdAt,
    appVersionCode = appVersionCode,
    tracks = tracks,
    favorites = favorites,
    playlists = playlists,
    ratings = ratings,
    playCounts = playCounts,
    listens = listens,
    settings = settings,
    removedOnlineCovers = removedOnlineCovers,
)

/** A backup with at least one item of every kind, including a non-ASCII title and a pinned playlist. */
internal fun everyKindBackup(): BackupData = backupData(
    tracks = listOf(
        backupTrack("t1", 101L, "Sunspot", artist = "Sample Artist", durationMs = 215_000L, fileName = "Sunspot.mp3"),
        backupTrack("t2", 102L, "Malam di Jalan", artist = "Pemain Contoh", durationMs = 187_500L, fileName = "malam.flac"),
        backupTrack("t3", 103L, "Ünïcode ✓", artist = "Artist Three", durationMs = 301_000L, fileName = "unicode.mp3"),
    ),
    favorites = listOf(
        BackupFavorite(ref = "t1", addedAt = 1_766_000_000_000L),
        BackupFavorite(ref = "t3", addedAt = 1_766_100_000_000L),
    ),
    playlists = listOf(
        BackupPlaylist(name = "Road Trip", createdAt = 1_766_000_000_000L, pinnedAt = 1_766_500_000_000L, tracks = listOf("t2", "t1")),
        BackupPlaylist(name = "Kosong", createdAt = 1_766_100_000_000L, pinnedAt = null, tracks = emptyList()),
    ),
    ratings = listOf(
        BackupRating(ref = "t1", rating = 5, updatedAt = 1_766_900_000_000L),
        BackupRating(ref = "t2", rating = 1, updatedAt = 1_766_910_000_000L),
    ),
    playCounts = listOf(
        BackupPlayCount(ref = "t2", count = 4, lastTappedAt = 1_766_920_000_000L),
        BackupPlayCount(ref = "t3", count = 1, lastTappedAt = 1_766_930_000_000L),
    ),
    listens = listOf(
        BackupListen(ref = "t1", startedAt = 1_766_950_000_000L, listenedMs = 120_000L, durationMs = 215_000L, source = "USER"),
        BackupListen(ref = "t3", startedAt = 1_766_960_000_000L, listenedMs = 4_000L, durationMs = null, source = "QUEUE"),
    ),
    settings = fullSettings(),
)

/**
 * In-memory [BackupPreferences]. [restored] records every successful restore; [restoreFailure] makes
 * [restore] throw (used to fail an apply after its database writes).
 */
internal class FakeBackupPreferences(initial: BackupSettings = noSettings()) : BackupPreferences {
    var current: BackupSettings = initial
    val restored = mutableListOf<BackupSettings>()
    var restoreFailure: Throwable? = null

    override suspend fun snapshot(): BackupSettings = current

    override suspend fun restore(settings: BackupSettings) {
        restoreFailure?.let { throw it }
        restored += settings
        current = settings
    }
}

/** One collected value of [this] Flow, read with Turbine and then cancelled. */
internal suspend fun <T> Flow<T>.latest(): T {
    var value: T? = null
    test {
        value = awaitItem()
        cancelAndIgnoreRemainingEvents()
    }
    return value ?: throw AssertionError("flow emitted nothing")
}

internal data class PlaylistState(
    val name: String,
    val createdAt: Long,
    val pinnedAt: Long?,
    val trackIds: List<Long>,
)

/**
 * The user-data tables in a comparable form. Rows are sorted so two databases compare equal regardless of
 * insert order; listen IDs are zeroed (they are autoincrement and not part of the backup).
 */
internal data class DbState(
    val favorites: List<FavoriteEntity>,
    val playlists: List<PlaylistState>,
    val ratings: List<RatingEntity>,
    val playCounts: List<PlayCountEntity>,
    val listens: List<ListenEntity>,
)

internal val emptyDbState = DbState(emptyList(), emptyList(), emptyList(), emptyList(), emptyList())

internal suspend fun readDbState(database: SonataDatabase): DbState {
    val playlists = database.playlistDao().playlists().latest().map { playlist ->
        PlaylistState(
            name = playlist.name,
            createdAt = playlist.createdAt,
            pinnedAt = playlist.pinnedAt,
            trackIds = database.playlistDao().playlistTracks(playlist.id).latest().map { it.trackId },
        )
    }.sortedWith(compareBy({ it.name }, { it.createdAt }))
    return DbState(
        favorites = database.favoriteDao().all().latest().sortedBy { it.trackId },
        playlists = playlists,
        ratings = database.ratingDao().all().latest().sortedBy { it.trackId },
        playCounts = database.playCountDao().all().latest().sortedBy { it.trackId },
        listens = database.listenDao().allPlaysNewestFirst().latest()
            .map { it.copy(id = 0L) }
            .sortedWith(compareBy({ it.trackId }, { it.startedAt })),
    )
}
