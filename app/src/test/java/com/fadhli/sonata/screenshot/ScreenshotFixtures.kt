package com.fadhli.sonata.screenshot

import android.net.Uri
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Artist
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
