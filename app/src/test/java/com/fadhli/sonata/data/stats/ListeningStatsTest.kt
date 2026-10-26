package com.fadhli.sonata.data.stats

import android.net.Uri
import com.fadhli.sonata.data.db.ListenEntity
import com.fadhli.sonata.data.library.syntheticArtistId
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import org.junit.Test

/**
 * [computeStats] over already-loaded inputs: the listened plays (as `ListenDao` returns them) and the
 * library map. Pure: no Room, no Flow. The fixed "now" is Wednesday 28 October 2026 15:00 in Jakarta, so
 * the WEEK range runs from Monday 26 October 00:00. Listen times are Jakarta local times unless noted.
 */
class ListeningStatsTest {

    // --- empty and out-of-range input -------------------------------------------------------------

    @Test
    fun `no listened plays is Empty`() {
        assertThat(compute(emptyList(), emptyList())).isEqualTo(StatsResult.Empty)
    }

    @Test
    fun `listens before the week start are ignored and a listen at exactly the start counts`() {
        val tracks = listOf(track(1L), track(2L))
        val listens = listOf(
            listen(1L, jakarta(2026, 10, 25, 23, 59), listenedMs = 60_000L), // Sunday night, last week
            listen(2L, jakarta(2026, 10, 26, 0, 0), listenedMs = 45_000L), // Monday 00:00 exactly
        )

        val result = loaded(compute(listens, tracks))

        assertThat(result.listenCount).isEqualTo(1)
        assertThat(result.totalMs).isEqualTo(45_000L)
        assertThat(result.topTracks.map { it.trackId }).containsExactly(2L)
    }

    @Test
    fun `listens after now are ignored`() {
        val tracks = listOf(track(1L), track(2L))
        val listens = listOf(
            listen(1L, jakarta(2026, 10, 28, 15, 1), listenedMs = 60_000L), // a minute after now
            listen(2L, jakarta(2026, 10, 28, 14, 0), listenedMs = 30_000L),
        )

        val result = loaded(compute(listens, tracks))

        assertThat(result.listenCount).isEqualTo(1)
        assertThat(result.topTracks.map { it.trackId }).containsExactly(2L)
    }

    @Test
    fun `ALL_TIME counts every listen back to the first one while WEEK does not`() {
        val tracks = listOf(track(1L), track(2L))
        val listens = listOf(
            listen(1L, jakarta(2025, 3, 3, 12, 0), listenedMs = 90_000L),
            listen(2L, jakarta(2026, 10, 27, 10, 0), listenedMs = 30_000L),
        )

        val allTime = loaded(compute(listens, tracks, StatsRange.ALL_TIME))
        assertThat(allTime.listenCount).isEqualTo(2)
        assertThat(allTime.totalMs).isEqualTo(120_000L)

        val week = loaded(compute(listens, tracks, StatsRange.WEEK))
        assertThat(week.listenCount).isEqualTo(1)
        assertThat(week.totalMs).isEqualTo(30_000L)
    }

    // --- library membership -----------------------------------------------------------------------

    @Test
    fun `listens for unknown track ids are ignored everywhere`() {
        val tracks = listOf(track(1L))
        val listens = listOf(
            listen(1L, jakarta(2026, 10, 27, 10, 0), listenedMs = 30_000L),
            listen(99L, jakarta(2026, 10, 27, 11, 0), listenedMs = 500_000L), // deleted file
            listen(99L, jakarta(2026, 10, 27, 12, 0), listenedMs = 500_000L),
        )

        val result = loaded(compute(listens, tracks))

        assertThat(result.listenCount).isEqualTo(1)
        assertThat(result.totalMs).isEqualTo(30_000L)
        assertThat(result.topTracks.map { it.trackId }).containsExactly(1L)
        assertThat(result.busiestDay.listenCount).isEqualTo(1)
        assertThat(result.busiestDay.listenedMs).isEqualTo(30_000L)
    }

    @Test
    fun `listens for tracks no longer in the library give Empty for every range`() {
        val tracks = listOf(track(1L))
        val listens = listOf(
            listen(7L, jakarta(2026, 10, 27, 10, 0)),
            listen(8L, jakarta(2026, 10, 27, 11, 0)),
        )

        assertThat(compute(listens, tracks, StatsRange.WEEK)).isEqualTo(StatsResult.Empty)
        assertThat(compute(listens, tracks, StatsRange.ALL_TIME)).isEqualTo(StatsResult.Empty)
    }

    // --- top lists: cut-off ------------------------------------------------------------------------

    @Test
    fun `top tracks keep the five most listened and cut the rest`() {
        // Track k gets 8 - k listens, so the counts run 7, 6, 5, 4, 3, 2, 1.
        val tracks = (1L..7L).map { track(it) }
        val listens = (1L..7L).flatMap { id -> List((8 - id).toInt()) { listen(id, jakarta(2026, 10, 27, 9, 0)) } }

        val result = loaded(compute(listens, tracks))

        assertThat(result.topTracks.map { it.trackId }).containsExactly(1L, 2L, 3L, 4L, 5L).inOrder()
        assertThat(result.topTracks.map { it.listenCount }).containsExactly(7, 6, 5, 4, 3).inOrder()
    }

    @Test
    fun `top artists and albums also keep five`() {
        // Each track has its own artist and album; counts 7 down to 1 as in the tracks test.
        val tracks = (1L..7L).map { track(it) }
        val listens = (1L..7L).flatMap { id -> List((8 - id).toInt()) { listen(id, jakarta(2026, 10, 27, 9, 0)) } }

        val result = loaded(compute(listens, tracks))

        assertThat(result.topArtists.map { it.name }).containsExactly("Artist 1", "Artist 2", "Artist 3", "Artist 4", "Artist 5").inOrder()
        assertThat(result.topAlbums.map { it.albumId }).containsExactly(1L, 2L, 3L, 4L, 5L).inOrder()
    }

    @Test
    fun `fewer than five rows shows only the rows that exist`() {
        val tracks = listOf(track(1L), track(2L))
        val listens = listOf(listen(1L, jakarta(2026, 10, 27, 10, 0)), listen(2L, jakarta(2026, 10, 27, 11, 0)))

        val result = loaded(compute(listens, tracks))

        assertThat(result.topTracks).hasSize(2)
        assertThat(result.topArtists).hasSize(2)
        assertThat(result.topAlbums).hasSize(2)
    }

    // --- top lists: tie-break order ----------------------------------------------------------------

    @Test
    fun `more listens rank above more listened time`() {
        val tracks = listOf(track(1L), track(2L))
        val listens = listOf(
            listen(1L, jakarta(2026, 10, 27, 10, 0), listenedMs = 170_000L), // one long listen: most time
            listen(2L, jakarta(2026, 10, 27, 10, 0), listenedMs = 30_000L),
            listen(2L, jakarta(2026, 10, 27, 10, 0), listenedMs = 30_000L), // two listens
        )

        val result = loaded(compute(listens, tracks))

        assertThat(result.topTracks.map { it.trackId }).containsExactly(2L, 1L).inOrder()
    }

    @Test
    fun `equal listens rank by listened time`() {
        val tracks = listOf(track(1L), track(2L))
        val listens = listOf(
            listen(1L, jakarta(2026, 10, 27, 10, 0), listenedMs = 30_000L),
            listen(1L, jakarta(2026, 10, 27, 10, 0), listenedMs = 30_000L), // 60 s
            listen(2L, jakarta(2026, 10, 27, 10, 0), listenedMs = 40_000L),
            listen(2L, jakarta(2026, 10, 27, 10, 0), listenedMs = 40_000L), // 80 s
        )

        val result = loaded(compute(listens, tracks))

        assertThat(result.topTracks.map { it.trackId }).containsExactly(2L, 1L).inOrder()
    }

    @Test
    fun `equal listens and time rank by the most recent listen`() {
        val tracks = listOf(track(1L), track(2L))
        val listens = listOf(
            listen(1L, jakarta(2026, 10, 26, 10, 0), listenedMs = 30_000L),
            listen(2L, jakarta(2026, 10, 27, 10, 0), listenedMs = 30_000L), // later
        )

        val result = loaded(compute(listens, tracks))

        assertThat(result.topTracks.map { it.trackId }).containsExactly(2L, 1L).inOrder()
    }

    @Test
    fun `equal everything ranks by title ignoring case`() {
        // Case-sensitive order would put "Banana" first; case-insensitive puts "apple" first.
        val tracks = listOf(track(1L, title = "Banana"), track(2L, title = "apple"))
        val listens = listOf(
            listen(1L, jakarta(2026, 10, 27, 10, 0)),
            listen(2L, jakarta(2026, 10, 27, 10, 0)),
        )

        val result = loaded(compute(listens, tracks))

        assertThat(result.topTracks.map { it.trackId }).containsExactly(2L, 1L).inOrder()
    }

    @Test
    fun `equal everything and equal titles rank by the lower id`() {
        val tracks = listOf(track(9L, title = "Same"), track(4L, title = "Same"))
        val listens = listOf(
            listen(9L, jakarta(2026, 10, 27, 10, 0)),
            listen(4L, jakarta(2026, 10, 27, 10, 0)),
        )

        val result = loaded(compute(listens, tracks))

        assertThat(result.topTracks.map { it.trackId }).containsExactly(4L, 9L).inOrder()
    }

    @Test
    fun `artists break ties by name ignoring case`() {
        val tracks = listOf(track(1L, artist = "Banana"), track(2L, artist = "apple"))
        val listens = listOf(
            listen(1L, jakarta(2026, 10, 27, 10, 0)),
            listen(2L, jakarta(2026, 10, 27, 10, 0)),
        )

        val result = loaded(compute(listens, tracks))

        assertThat(result.topArtists.map { it.name }).containsExactly("apple", "Banana").inOrder()
    }

    // --- artists and albums ------------------------------------------------------------------------

    @Test
    fun `artist credit splits across artists and counts once per listen`() {
        val tracks = listOf(
            track(1L, artist = "Alpha & Beta", artists = listOf("Alpha", "Beta")),
            track(2L, artist = "Alpha feat. Gamma", artists = listOf("Alpha", "Gamma")),
        )
        val listens = listOf(
            listen(1L, jakarta(2026, 10, 26, 10, 0)),
            listen(2L, jakarta(2026, 10, 27, 10, 0)),
        )

        val result = loaded(compute(listens, tracks))

        assertThat(result.listenCount).isEqualTo(2)
        assertThat(result.topArtists.associate { it.name to it.listenCount })
            .isEqualTo(mapOf("Alpha" to 2, "Beta" to 1, "Gamma" to 1))
        assertThat(result.topArtists.first { it.name == "Alpha" }.artistId).isEqualTo(syntheticArtistId("Alpha"))
    }

    @Test
    fun `artist names group case-insensitively, as the Artists tab does`() {
        val tracks = listOf(track(1L, artist = "alpha"), track(2L, artist = "Alpha"))
        val listens = listOf(
            listen(1L, jakarta(2026, 10, 26, 10, 0)),
            listen(2L, jakarta(2026, 10, 27, 10, 0)),
        )

        val result = loaded(compute(listens, tracks))

        assertThat(result.topArtists).hasSize(1)
        assertThat(result.topArtists.single().listenCount).isEqualTo(2)
    }

    @Test
    fun `albums group by albumId, not by title`() {
        // Same album title on two different album ids: two rows.
        val tracks = listOf(
            track(1L, artist = "Band", album = "Greatest", albumId = 10L),
            track(2L, artist = "Band", album = "Greatest", albumId = 10L),
            track(3L, artist = "Band", album = "Greatest", albumId = 11L),
        )
        val listens = listOf(
            listen(1L, jakarta(2026, 10, 26, 10, 0), listenedMs = 30_000L),
            listen(2L, jakarta(2026, 10, 27, 10, 0), listenedMs = 40_000L),
            listen(3L, jakarta(2026, 10, 27, 11, 0), listenedMs = 30_000L),
        )

        val result = loaded(compute(listens, tracks))

        assertThat(result.topAlbums).hasSize(2)
        val first = result.topAlbums.first()
        assertThat(first.albumId).isEqualTo(10L)
        assertThat(first.title).isEqualTo("Greatest")
        assertThat(first.artist).isEqualTo("Band")
        assertThat(first.listenCount).isEqualTo(2)
        assertThat(first.listenedMs).isEqualTo(70_000L)
        assertThat(result.topAlbums.single { it.albumId == 11L }.listenCount).isEqualTo(1)
    }

    @Test
    fun `top track entries carry the id, title, display artist, count and listened time`() {
        val tracks = listOf(track(1L, title = "Night Drive", artist = "Alpha & Beta", artists = listOf("Alpha", "Beta")))
        val listens = listOf(
            listen(1L, jakarta(2026, 10, 26, 10, 0), listenedMs = 30_000L),
            listen(1L, jakarta(2026, 10, 27, 10, 0), listenedMs = 40_000L),
        )

        val result = loaded(compute(listens, tracks))

        assertThat(result.topTracks).containsExactly(
            TopTrack(trackId = 1L, title = "Night Drive", artist = "Alpha & Beta", listenCount = 2, listenedMs = 70_000L),
        )
    }

    // --- totals and busiest day --------------------------------------------------------------------

    @Test
    fun `total is the sum of listened time, not the track length`() {
        val tracks = listOf(track(1L, durationMs = 180_000L), track(2L))
        val listens = listOf(
            listen(1L, jakarta(2026, 10, 26, 10, 0), listenedMs = 45_000L),
            listen(1L, jakarta(2026, 10, 27, 10, 0), listenedMs = 30_000L),
            listen(1L, jakarta(2026, 10, 20, 10, 0), listenedMs = 99_000L), // last week
            listen(99L, jakarta(2026, 10, 27, 11, 0), listenedMs = 50_000L), // unknown track
        )

        val result = loaded(compute(listens, tracks))

        assertThat(result.totalMs).isEqualTo(75_000L)
    }

    @Test
    fun `busiest day is the day with the most listened time, not the most listens`() {
        val tracks = listOf(track(1L))
        val listens = listOf(
            listen(1L, jakarta(2026, 10, 26, 10, 0), listenedMs = 30_000L),
            listen(1L, jakarta(2026, 10, 26, 11, 0), listenedMs = 30_000L),
            listen(1L, jakarta(2026, 10, 26, 12, 0), listenedMs = 30_000L), // Monday: 3 listens, 90 s
            listen(1L, jakarta(2026, 10, 27, 10, 0), listenedMs = 120_000L), // Tuesday: 1 listen, 120 s
        )

        val result = loaded(compute(listens, tracks))

        assertThat(result.busiestDay).isEqualTo(BusiestDay(LocalDate.of(2026, 10, 27), listenedMs = 120_000L, listenCount = 1))
    }

    @Test
    fun `busiest day ties go to the most recent date`() {
        val tracks = listOf(track(1L))
        val listens = listOf(
            listen(1L, jakarta(2026, 10, 26, 10, 0), listenedMs = 30_000L),
            listen(1L, jakarta(2026, 10, 26, 11, 0), listenedMs = 30_000L), // Monday: 60 s
            listen(1L, jakarta(2026, 10, 27, 10, 0), listenedMs = 60_000L), // Tuesday: 60 s
        )

        val result = loaded(compute(listens, tracks))

        assertThat(result.busiestDay).isEqualTo(BusiestDay(LocalDate.of(2026, 10, 27), listenedMs = 60_000L, listenCount = 1))
    }

    @Test
    fun `a listen at 23 59 and one at 00 01 fall on different local days`() {
        // In UTC, 23:59 and 00:01 Jakarta are both 27 October, which would make 27 October the busiest day
        // (90 s, two listens). In Jakarta, 28 October holds 00:01 and 12:00 (70 s, two listens) and wins.
        val tracks = listOf(track(1L))
        val listens = listOf(
            listen(1L, jakarta(2026, 10, 27, 23, 59), listenedMs = 50_000L),
            listen(1L, jakarta(2026, 10, 28, 0, 1), listenedMs = 40_000L),
            listen(1L, jakarta(2026, 10, 28, 12, 0), listenedMs = 30_000L),
        )

        val result = loaded(compute(listens, tracks))

        assertThat(result.busiestDay).isEqualTo(BusiestDay(LocalDate.of(2026, 10, 28), listenedMs = 70_000L, listenCount = 2))
    }

    @Test
    fun `busiest day for all time is one date, even across months and years`() {
        val tracks = listOf(track(1L))
        val listens = listOf(
            listen(1L, jakarta(2025, 3, 3, 12, 0), listenedMs = 120_000L),
            listen(1L, jakarta(2026, 10, 27, 10, 0), listenedMs = 30_000L),
            listen(1L, jakarta(2026, 10, 27, 11, 0), listenedMs = 30_000L),
        )

        val result = loaded(compute(listens, tracks, StatsRange.ALL_TIME))

        assertThat(result.busiestDay).isEqualTo(BusiestDay(LocalDate.of(2025, 3, 3), listenedMs = 120_000L, listenCount = 1))
    }

    @Test
    fun `first listen is the local date of the earliest counted listen`() {
        val tracks = listOf(track(1L), track(2L))
        val listens = listOf(
            // 00:30 Jakarta on 4 Mar is still 3 Mar in UTC: the phone's date wins.
            listen(1L, jakarta(2025, 3, 4, 0, 30), listenedMs = 60_000L),
            listen(1L, jakarta(2026, 10, 27, 10, 0), listenedMs = 60_000L),
            // Not in the library: never counts, even though it is the earliest play.
            listen(99L, jakarta(2024, 1, 1, 9, 0), listenedMs = 60_000L),
        )

        val result = loaded(compute(listens, tracks, StatsRange.ALL_TIME))

        assertThat(result.firstListen).isEqualTo(LocalDate.of(2025, 3, 4))
    }

    @Test
    fun `first listen only looks inside the range`() {
        val tracks = listOf(track(1L))
        val listens = listOf(
            listen(1L, jakarta(2025, 3, 4, 12, 0), listenedMs = 60_000L),
            listen(1L, jakarta(2026, 10, 27, 10, 0), listenedMs = 60_000L),
        )

        val result = loaded(compute(listens, tracks, StatsRange.WEEK))

        assertThat(result.firstListen).isEqualTo(LocalDate.of(2026, 10, 27))
    }

    // --- fixtures and helpers ----------------------------------------------------------------------

    private fun compute(
        listens: List<ListenEntity>,
        tracks: List<Track>,
        range: StatsRange = StatsRange.WEEK,
    ): StatsResult = computeStats(listens, tracks.associateBy { it.id }, range, NOW, JAKARTA)

    private fun loaded(result: StatsResult): StatsResult.Loaded {
        assertThat(result).isInstanceOf(StatsResult.Loaded::class.java)
        return result as StatsResult.Loaded
    }

    private fun track(
        id: Long,
        title: String = "Track $id",
        artist: String = "Artist $id",
        artists: List<String> = listOf(artist),
        album: String = "Album $id",
        albumId: Long = id,
        durationMs: Long = 180_000L,
    ): Track = Track(
        id = id,
        title = title,
        artist = artist,
        artistId = 0L,
        album = album,
        albumId = albumId,
        durationMs = durationMs,
        trackNumber = null,
        dateAddedSeconds = 0L,
        contentUri = mockk<Uri>(relaxed = true),
        albumArtUri = mockk<Uri>(relaxed = true),
        artists = artists,
    )

    private fun listen(trackId: Long, at: Instant, listenedMs: Long = 30_000L): ListenEntity =
        ListenEntity(
            trackId = trackId,
            startedAt = at.toEpochMilli(),
            listenedMs = listenedMs,
            durationMs = 180_000L,
            source = "QUEUE",
        )

    private companion object {
        val JAKARTA: ZoneId = ZoneId.of("Asia/Jakarta")
        val NOW: Instant = ZonedDateTime.of(2026, 10, 28, 15, 0, 0, 0, JAKARTA).toInstant()

        fun jakarta(year: Int, month: Int, day: Int, hour: Int = 0, minute: Int = 0): Instant =
            ZonedDateTime.of(year, month, day, hour, minute, 0, 0, JAKARTA).toInstant()
    }
}
