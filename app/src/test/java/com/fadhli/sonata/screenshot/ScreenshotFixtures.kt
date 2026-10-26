package com.fadhli.sonata.screenshot

import android.net.Uri
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Artist
import com.fadhli.sonata.data.model.Folder
import com.fadhli.sonata.data.model.Genre
import com.fadhli.sonata.data.model.NO_GENRE_ID
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.playback.PlaybackUiState
import com.fadhli.sonata.playback.QueueItem
import com.fadhli.sonata.playback.RepeatMode

/** Fake library data for the screenshot tests; nothing here touches MediaStore. */
internal object ScreenshotFixtures {

    fun track(id: Long, title: String, artist: String, durationMs: Long) = Track(
        id = id,
        title = title,
        artist = artist,
        artistId = 10 + id,
        album = "Album $id",
        albumId = 100 + id,
        durationMs = durationMs,
        trackNumber = id.toInt(),
        dateAddedSeconds = 1_234_567_890 + id,
        contentUri = Uri.parse("content://media/external/audio/media/$id"),
        albumArtUri = Uri.parse("content://media/external/audio/albumart/${100 + id}"),
    )

    val tracks = listOf(
        track(1, "Song Title One", "Artist Name", 225_000),
        track(2, "Another Song", "Different Artist", 180_000),
        track(3, "Yet Another Track", "Yet Another Artist", 300_000),
        track(4, "Evening Drive", "Night Radio", 251_000),
        track(5, "A Considerably Longer Track Title That Has To Truncate", "Artist With A Long Name", 199_000),
    )

    val albums = (1L..6L).map { id ->
        Album(
            id = id,
            title = "Album Title Number $id",
            artist = "Artist $id",
            artistId = id,
            trackCount = 10,
            albumArtUri = Uri.parse("content://media/external/audio/albumart/$id"),
            representativeTrackId = id,
            representativeTrackUri = Uri.parse("content://media/external/audio/media/$id"),
        )
    }

    val artists = (1L..5L).map { id ->
        Artist(
            id = id,
            name = "Artist Number $id",
            trackCount = (id * 6).toInt(),
            albumCount = id.toInt(),
            representativeTrackId = id,
            representativeTrackUri = Uri.parse("content://media/external/audio/media/$id"),
        )
    }

    /**
     * The Folders tab (i54-b): the storage root (name ""), a top-level folder, a nested one and one with a long
     * path, whose parent is ellipsized at the start. Sorted by path, as the repository emits them.
     */
    val folders = listOf(
        Folder(id = 201L, path = "", name = "", parentPath = "", trackCount = 2, durationMs = 420_000L, representativeTrackId = 5L, representativeTrackUri = Uri.parse("content://media/external/audio/media/5")),
        Folder(id = 202L, path = "Music/", name = "Music", parentPath = "", trackCount = 4, durationMs = 1_100_000L, representativeTrackId = 1L, representativeTrackUri = Uri.parse("content://media/external/audio/media/1")),
        Folder(id = 203L, path = "Music/Ambient/", name = "Ambient", parentPath = "Music/", trackCount = 12, durationMs = 2_900_000L, representativeTrackId = 2L, representativeTrackUri = Uri.parse("content://media/external/audio/media/2")),
        Folder(id = 204L, path = "Music/Recordings/Field Notes/2024 Winter Sessions/Disc 2/", name = "Disc 2", parentPath = "Music/Recordings/Field Notes/2024 Winter Sessions/", trackCount = 9, durationMs = 3_600_000L, representativeTrackId = 3L, representativeTrackUri = Uri.parse("content://media/external/audio/media/3")),
        Folder(id = 205L, path = "Podcasts/", name = "Podcasts", parentPath = "", trackCount = 6, durationMs = 5_400_000L, representativeTrackId = 4L, representativeTrackUri = Uri.parse("content://media/external/audio/media/4")),
    )

    /** The Genres tab: square art, "N tracks", the "No genre" entry (null name) last. */
    val genres = listOf(
        Genre(id = 101L, name = "Ambient", trackCount = 12, representativeTrackId = 1L, representativeTrackUri = Uri.parse("content://media/external/audio/media/1"), durationMs = 2_900_000),
        Genre(id = 102L, name = "Electronic", trackCount = 24, representativeTrackId = 2L, representativeTrackUri = Uri.parse("content://media/external/audio/media/2"), durationMs = 5_400_000),
        Genre(id = 103L, name = "Post-Punk", trackCount = 6, representativeTrackId = 3L, representativeTrackUri = Uri.parse("content://media/external/audio/media/3"), durationMs = 1_300_000),
        Genre(id = 104L, name = "Rock", trackCount = 31, representativeTrackId = 4L, representativeTrackUri = Uri.parse("content://media/external/audio/media/4"), durationMs = 7_200_000),
        Genre(id = NO_GENRE_ID, name = null, trackCount = 2, representativeTrackId = 5L, representativeTrackUri = Uri.parse("content://media/external/audio/media/5"), durationMs = 420_000),
    )

    fun playback(title: String, artist: String, isPlaying: Boolean) = PlaybackUiState(
        isConnected = true,
        currentTrack = QueueItem(
            trackId = 1,
            title = title,
            artist = artist,
            album = "Album Name",
            artworkUri = null,
        ),
        isPlaying = isPlaying,
        currentPositionMs = 125_000,
        durationMs = 225_000,
        shuffleModeEnabled = false,
        repeatMode = RepeatMode.OFF,
    )
}
