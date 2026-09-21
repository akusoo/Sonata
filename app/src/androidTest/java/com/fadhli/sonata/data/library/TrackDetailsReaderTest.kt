package com.fadhli.sonata.data.library

import android.net.Uri
import androidx.test.platform.app.InstrumentationRegistry
import com.fadhli.sonata.data.model.Track
import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

/**
 * On-device check of [TrackDetailsReader.read] (3c-D): the MediaStore query
 * and MediaExtractor calls need a real content resolver. A track whose file
 * is missing must not crash: the fields that cannot be read come back null and
 * the track's own date added is kept.
 */
class TrackDetailsReaderTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun read_ofMissingTrack_returnsNullsInsteadOfCrashing() = runTest {
        val reader = TrackDetailsReader(context, StandardTestDispatcher(testScheduler))
        val track = Track(
            id = 999_999_999L,
            title = "Missing",
            artist = "Nobody",
            artistId = 1L,
            album = "Nothing",
            albumId = 1L,
            durationMs = 1_000L,
            trackNumber = null,
            dateAddedSeconds = 1_700_000_000L,
            contentUri = Uri.parse("content://media/external/audio/media/999999999"),
            albumArtUri = Uri.EMPTY,
        )

        val details = reader.read(track)

        assertThat(details.trackId).isEqualTo(999_999_999L)
        assertThat(details.dateAddedSeconds).isEqualTo(1_700_000_000L)
        assertThat(details.bitrateBps).isNull()
        assertThat(details.sampleRateHz).isNull()
        assertThat(details.path).isNull()
    }
}
