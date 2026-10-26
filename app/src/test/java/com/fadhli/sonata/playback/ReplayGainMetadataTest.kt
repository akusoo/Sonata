package com.fadhli.sonata.playback

import androidx.media3.common.Metadata
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import com.google.common.collect.ImmutableList
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * i49-a PART 2: [replayGainInfoFrom] walks the Media3 metadata Media3 already extracted while preparing
 * an item. Plain JVM objects, no player, no file I/O.
 *
 * ID3v2 user text frames (TXXX) carry the key in `description` and the value in `values`; FLAC/Ogg/Opus
 * carry `VorbisComment(key, value)`.
 */
class ReplayGainMetadataTest {

    @Test
    fun `no metadata gives no ReplayGain info`() {
        assertThat(replayGainInfoFrom(emptyList())).isEqualTo(ReplayGainInfo(null, null, null, null))
    }

    @Test
    fun `reads the four ID3 TXXX replaygain frames`() {
        val metadata = metadata(
            txxx("REPLAYGAIN_TRACK_GAIN", "-7.53 dB"),
            txxx("REPLAYGAIN_TRACK_PEAK", "0.988525"),
            txxx("REPLAYGAIN_ALBUM_GAIN", "-8.10 dB"),
            txxx("REPLAYGAIN_ALBUM_PEAK", "1.0"),
        )

        assertThat(replayGainInfoFrom(listOf(metadata)))
            .isEqualTo(ReplayGainInfo(-7.53f, 0.988525f, -8.10f, 1.0f))
    }

    @Test
    fun `reads the four Vorbis comments from FLAC, Ogg or Opus`() {
        val metadata = metadata(
            vorbis("REPLAYGAIN_TRACK_GAIN", "-7.53 dB"),
            vorbis("REPLAYGAIN_TRACK_PEAK", "0.988525"),
            vorbis("REPLAYGAIN_ALBUM_GAIN", "-8.10 dB"),
            vorbis("REPLAYGAIN_ALBUM_PEAK", "1.0"),
        )

        assertThat(replayGainInfoFrom(listOf(metadata)))
            .isEqualTo(ReplayGainInfo(-7.53f, 0.988525f, -8.10f, 1.0f))
    }

    @Test
    fun `keys match case-insensitively in both TXXX and Vorbis comments`() {
        val id3 = metadata(
            txxx("replaygain_track_gain", "-7.53 dB"),
            txxx("ReplayGain_Track_Peak", "0.988525"),
        )
        val vorbis = metadata(
            vorbis("Replaygain_Album_Gain", "-8.10 dB"),
            vorbis("replaygain_album_peak", "1.0"),
        )

        assertThat(replayGainInfoFrom(listOf(id3, vorbis)))
            .isEqualTo(ReplayGainInfo(-7.53f, 0.988525f, -8.10f, 1.0f))
    }

    @Test
    fun `values go through the same rules as the tag parser`() {
        val metadata = metadata(
            txxx("REPLAYGAIN_TRACK_GAIN", "-7,53 dB"),
            txxx("REPLAYGAIN_TRACK_PEAK", " 0.988525 "),
        )

        assertThat(replayGainInfoFrom(listOf(metadata)))
            .isEqualTo(ReplayGainInfo(-7.53f, 0.988525f, null, null))
    }

    @Test
    fun `garbage and out-of-range values leave their field null`() {
        val metadata = metadata(
            txxx("REPLAYGAIN_TRACK_GAIN", "loud"),
            txxx("REPLAYGAIN_TRACK_PEAK", "1.5 dB ish"),
            txxx("REPLAYGAIN_ALBUM_GAIN", "-200 dB"),
            vorbis("REPLAYGAIN_ALBUM_PEAK", "0"),
        )

        assertThat(replayGainInfoFrom(listOf(metadata)))
            .isEqualTo(ReplayGainInfo(null, null, null, null))
    }

    @Test
    fun `a TXXX frame with a null description is ignored`() {
        val metadata = metadata(TextInformationFrame("TXXX", null, ImmutableList.of("-7.53 dB")))

        assertThat(replayGainInfoFrom(listOf(metadata)))
            .isEqualTo(ReplayGainInfo(null, null, null, null))
    }

    @Test
    fun `only the first value of a TXXX frame is read`() {
        val metadata = metadata(
            TextInformationFrame("TXXX", "REPLAYGAIN_TRACK_GAIN", ImmutableList.of("-7.53 dB", "-1 dB")),
        )

        assertThat(replayGainInfoFrom(listOf(metadata)))
            .isEqualTo(ReplayGainInfo(-7.53f, null, null, null))
    }

    @Test
    fun `a replaygain key on a non-TXXX text frame is ignored`() {
        val metadata = metadata(
            TextInformationFrame("TIT2", "REPLAYGAIN_TRACK_GAIN", ImmutableList.of("-7.53 dB")),
        )

        assertThat(replayGainInfoFrom(listOf(metadata)))
            .isEqualTo(ReplayGainInfo(null, null, null, null))
    }

    @Test
    fun `unrelated TXXX frames and Vorbis comments are ignored`() {
        val metadata = metadata(
            txxx("COMMENT", "-7.53 dB"),
            TextInformationFrame("TXXX", null, ImmutableList.of("REPLAYGAIN_TRACK_GAIN")),
            vorbis("TITLE", "-7.53 dB"),
            vorbis("REPLAYGAIN_TRACK_GAIN_NOTE", "-7.53 dB"),
        )

        assertThat(replayGainInfoFrom(listOf(metadata)))
            .isEqualTo(ReplayGainInfo(null, null, null, null))
    }

    @Test
    fun `tags spread across several metadata objects are all read`() {
        val track = metadata(txxx("REPLAYGAIN_TRACK_GAIN", "-7.53 dB"), txxx("REPLAYGAIN_TRACK_PEAK", "0.988525"))
        val album = metadata(vorbis("REPLAYGAIN_ALBUM_GAIN", "-8.10 dB"), vorbis("REPLAYGAIN_ALBUM_PEAK", "1.0"))

        assertThat(replayGainInfoFrom(listOf(track, album)))
            .isEqualTo(ReplayGainInfo(-7.53f, 0.988525f, -8.10f, 1.0f))
    }

    @Test
    fun `a file with only album tags gives null track fields`() {
        val metadata = metadata(
            vorbis("REPLAYGAIN_ALBUM_GAIN", "-8.10 dB"),
            vorbis("REPLAYGAIN_ALBUM_PEAK", "1.0"),
        )

        assertThat(replayGainInfoFrom(listOf(metadata)))
            .isEqualTo(ReplayGainInfo(null, null, -8.10f, 1.0f))
    }

    // ---- helpers ---------------------------------------------------------------------------------

    private fun metadata(vararg entries: Metadata.Entry): Metadata = Metadata(entries.toList())

    private fun txxx(description: String, value: String): TextInformationFrame =
        TextInformationFrame("TXXX", description, ImmutableList.of(value))

    private fun vorbis(key: String, value: String): VorbisComment = VorbisComment(key, value)
}
