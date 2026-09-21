package com.fadhli.sonata.data.library

import android.content.Context
import android.net.Uri
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * Unit tests for pure helper functions in [TrackDetailsReader]:
 * path joining, bitrate/sample rate normalization, and assembly.
 * The device-only MediaStore query and MediaExtractor calls cannot
 * be tested here (they need a real device/emulator).
 */
class TrackDetailsReaderTest {

    @Test
    fun `joinRelativePathAndDisplayName handles both parts present`() {
        val result = joinRelativePathAndDisplayName("Music/Album/", "song.mp3")
        assertThat(result).isEqualTo("Music/Album/song.mp3")
    }

    @Test
    fun `joinRelativePathAndDisplayName handles path without trailing slash`() {
        val result = joinRelativePathAndDisplayName("Music/Album", "song.mp3")
        assertThat(result).isEqualTo("Music/Album/song.mp3")
    }

    @Test
    fun `joinRelativePathAndDisplayName handles null relative path`() {
        val result = joinRelativePathAndDisplayName(null, "song.mp3")
        assertThat(result).isEqualTo("song.mp3")
    }

    @Test
    fun `joinRelativePathAndDisplayName handles blank relative path`() {
        val result = joinRelativePathAndDisplayName("", "song.mp3")
        assertThat(result).isEqualTo("song.mp3")
    }

    @Test
    fun `joinRelativePathAndDisplayName handles null display name`() {
        val result = joinRelativePathAndDisplayName("Music/Album/", null)
        assertThat(result).isNull()
    }

    @Test
    fun `joinRelativePathAndDisplayName handles both null`() {
        val result = joinRelativePathAndDisplayName(null, null)
        assertThat(result).isNull()
    }

    @Test
    fun `normalizePositiveInt keeps positive values`() {
        assertThat(normalizePositiveInt(128_000)).isEqualTo(128_000)
        assertThat(normalizePositiveInt(1)).isEqualTo(1)
    }

    @Test
    fun `normalizePositiveInt converts zero to null`() {
        assertThat(normalizePositiveInt(0)).isNull()
    }

    @Test
    fun `normalizePositiveInt converts negative to null`() {
        assertThat(normalizePositiveInt(-1)).isNull()
        assertThat(normalizePositiveInt(-1_000)).isNull()
    }

    @Test
    fun `assembleTrackDetails assembles all fields correctly`() {
        val result = assembleTrackDetails(
            trackId = 42L,
            mimeType = "audio/mpeg",
            sizeBytes = 5_000_000L,
            dateAddedSeconds = 1_700_000_000L,
            path = "Music/Song.mp3",
            bitrateBps = 320_000,
            sampleRateHz = 44_100,
        )

        assertThat(result.trackId).isEqualTo(42L)
        assertThat(result.mimeType).isEqualTo("audio/mpeg")
        assertThat(result.bitrateBps).isEqualTo(320_000)
        assertThat(result.sampleRateHz).isEqualTo(44_100)
        assertThat(result.sizeBytes).isEqualTo(5_000_000L)
        assertThat(result.dateAddedSeconds).isEqualTo(1_700_000_000L)
        assertThat(result.path).isEqualTo("Music/Song.mp3")
    }

    @Test
    fun `assembleTrackDetails converts blank mimeType to null`() {
        val result = assembleTrackDetails(
            trackId = 42L,
            mimeType = "",
            sizeBytes = 5_000_000L,
            dateAddedSeconds = 1_700_000_000L,
            path = "Music/Song.mp3",
            bitrateBps = 320_000,
            sampleRateHz = 44_100,
        )

        assertThat(result.mimeType).isNull()
    }

    @Test
    fun `assembleTrackDetails converts size zero or negative to null`() {
        val result1 = assembleTrackDetails(
            trackId = 42L,
            mimeType = "audio/mpeg",
            sizeBytes = 0L,
            dateAddedSeconds = 1_700_000_000L,
            path = "Music/Song.mp3",
            bitrateBps = 320_000,
            sampleRateHz = 44_100,
        )
        assertThat(result1.sizeBytes).isNull()

        val result2 = assembleTrackDetails(
            trackId = 42L,
            mimeType = "audio/mpeg",
            sizeBytes = -100L,
            dateAddedSeconds = 1_700_000_000L,
            path = "Music/Song.mp3",
            bitrateBps = 320_000,
            sampleRateHz = 44_100,
        )
        assertThat(result2.sizeBytes).isNull()
    }

    @Test
    fun `assembleTrackDetails normalizes bitrate and sample rate`() {
        val result = assembleTrackDetails(
            trackId = 42L,
            mimeType = "audio/mpeg",
            sizeBytes = 5_000_000L,
            dateAddedSeconds = 1_700_000_000L,
            path = "Music/Song.mp3",
            bitrateBps = 0,
            sampleRateHz = -1,
        )

        assertThat(result.bitrateBps).isNull()
        assertThat(result.sampleRateHz).isNull()
    }

    @Test
    fun `read returns TrackDetails with device-only data`() = runTest {
        val context = mockk<Context>()
        val reader = TrackDetailsReader(context)
        val track = Track(
            id = 42L,
            title = "Test Track",
            artist = "Test Artist",
            artistId = 1L,
            album = "Test Album",
            albumId = 1L,
            durationMs = 180_000L,
            trackNumber = 1,
            dateAddedSeconds = 1_700_000_000L,
            contentUri = Uri.parse("content://media/external/audio/media/42"),
            albumArtUri = Uri.parse("content://media/external/audio/albumart/1"),
        )

        val details = reader.read(track)

        // These assertions will fail until read() is implemented.
        // The stub should return default values or throw NotImplementedError.
        assertThat(details.trackId).isEqualTo(42L)
    }
}
