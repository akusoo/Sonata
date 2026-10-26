package com.fadhli.sonata.screenshot

import android.net.Uri
import com.fadhli.sonata.data.model.Album
import com.fadhli.sonata.data.model.Artist
import com.fadhli.sonata.data.model.Folder
import com.fadhli.sonata.data.model.Genre
import com.fadhli.sonata.data.model.NO_GENRE_ID
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.stats.BusiestDay
import com.fadhli.sonata.data.stats.StatsResult
import com.fadhli.sonata.data.stats.TopAlbum
import com.fadhli.sonata.data.stats.TopArtist
import com.fadhli.sonata.data.stats.TopTrack
import com.fadhli.sonata.playback.PlaybackUiState
import com.fadhli.sonata.playback.QueueItem
import com.fadhli.sonata.playback.RepeatMode
import java.time.LocalDate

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

    /** A full month on the stats page (i59-b): 5 rows per list, realistic names, one long title in each list. */
    val statsMonthFull = StatsResult.Loaded(
        listenCount = 96,
        totalMs = 12 * 3_600_000L + 20 * 60_000L,
        topTracks = listOf(
            TopTrack(trackId = 1L, title = "Tadpole Bloom", artist = "Halcyon Pier", listenCount = 14, listenedMs = 3_100_000L),
            TopTrack(trackId = 2L, title = "Nocturne in Grey", artist = "The Lowlands", listenCount = 11, listenedMs = 2_500_000L),
            TopTrack(trackId = 3L, title = "Glass Harbour", artist = "Mira Sol & Friends", listenCount = 9, listenedMs = 2_050_000L),
            TopTrack(
                trackId = 4L,
                title = "A Considerably Longer Track Title That Has To Truncate And Keep Going",
                artist = "Artist With A Long Name",
                listenCount = 7,
                listenedMs = 1_600_000L,
            ),
            TopTrack(trackId = 5L, title = "Paper Lanterns", artist = "Juniper Nine", listenCount = 5, listenedMs = 1_100_000L),
        ),
        topArtists = listOf(
            TopArtist(artistId = 1L, name = "Halcyon Pier", listenCount = 23, listenedMs = 5_000_000L),
            TopArtist(artistId = 2L, name = "The Lowlands", listenCount = 17, listenedMs = 3_900_000L),
            TopArtist(artistId = 3L, name = "Juniper Nine", listenCount = 12, listenedMs = 2_600_000L),
            TopArtist(artistId = 4L, name = "Mira Sol & Friends", listenCount = 9, listenedMs = 2_050_000L),
            TopArtist(artistId = 5L, name = "Artist With A Long Name", listenCount = 7, listenedMs = 1_600_000L),
        ),
        topAlbums = listOf(
            TopAlbum(albumId = 11L, title = "Harbour Sessions", artist = "Halcyon Pier", listenCount = 21, listenedMs = 4_700_000L),
            TopAlbum(albumId = 12L, title = "Night Shift", artist = "The Lowlands", listenCount = 15, listenedMs = 3_300_000L),
            TopAlbum(albumId = 13L, title = "Small Hours, Vol. 2", artist = "Juniper Nine", listenCount = 10, listenedMs = 2_200_000L),
            TopAlbum(albumId = 14L, title = "Ferry Notes", artist = "Mira Sol & Friends", listenCount = 9, listenedMs = 2_050_000L),
            TopAlbum(
                albumId = 15L,
                title = "A Long Album Title That Also Has To Be Ellipsized Somewhere",
                artist = "Artist With A Long Name",
                listenCount = 7,
                listenedMs = 1_600_000L,
            ),
        ),
        busiestDay = BusiestDay(date = LocalDate.of(2026, 10, 23), listenedMs = 4_320_000L, listenCount = 8),
        firstListen = LocalDate.of(2026, 10, 1),
    )

    /** A quiet month: one or two rows per list. */
    val statsSparse = StatsResult.Loaded(
        listenCount = 3,
        totalMs = 2_700_000L,
        topTracks = listOf(
            TopTrack(trackId = 1L, title = "Tadpole Bloom", artist = "Halcyon Pier", listenCount = 2, listenedMs = 1_800_000L),
            TopTrack(trackId = 2L, title = "Paper Lanterns", artist = "Juniper Nine", listenCount = 1, listenedMs = 900_000L),
        ),
        topArtists = listOf(TopArtist(artistId = 1L, name = "Halcyon Pier", listenCount = 2, listenedMs = 1_800_000L)),
        topAlbums = listOf(TopAlbum(albumId = 11L, title = "Harbour Sessions", artist = "Halcyon Pier", listenCount = 2, listenedMs = 1_800_000L)),
        busiestDay = BusiestDay(date = LocalDate.of(2026, 10, 24), listenedMs = 2_700_000L, listenCount = 3),
        firstListen = LocalDate.of(2026, 10, 24),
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
