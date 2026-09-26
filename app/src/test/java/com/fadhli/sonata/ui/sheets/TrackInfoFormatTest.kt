package com.fadhli.sonata.ui.sheets

import com.fadhli.sonata.data.library.TrackDetails
import com.google.common.truth.Truth.assertThat
import java.time.ZoneId
import org.junit.Test

class TrackInfoFormatTest {

    private val utc = ZoneId.of("UTC")

    private fun details(
        mimeType: String? = "audio/mpeg",
        bitrateBps: Int? = 320_000,
        sampleRateHz: Int? = 44_100,
        sizeBytes: Long? = 8_808_038L,
        dateAddedSeconds: Long = 1_757_635_200L, // 2025-09-12T00:00:00Z
        path: String? = "Music/Album/song.mp3",
    ) = TrackDetails(
        trackId = 1L,
        mimeType = mimeType,
        bitrateBps = bitrateBps,
        sampleRateHz = sampleRateHz,
        sizeBytes = sizeBytes,
        dateAddedSeconds = dateAddedSeconds,
        path = path,
    )

    // ---- formatCodec

    @Test
    fun `common mime types get short codec names`() {
        assertThat(formatCodec("audio/mpeg")).isEqualTo("MP3")
        assertThat(formatCodec("audio/flac")).isEqualTo("FLAC")
        assertThat(formatCodec("audio/x-flac")).isEqualTo("FLAC")
        assertThat(formatCodec("audio/mp4")).isEqualTo("AAC")
        assertThat(formatCodec("audio/mp4a-latm")).isEqualTo("AAC")
        assertThat(formatCodec("audio/aac")).isEqualTo("AAC")
        assertThat(formatCodec("audio/ogg")).isEqualTo("OGG")
        assertThat(formatCodec("audio/opus")).isEqualTo("OPUS")
        assertThat(formatCodec("audio/wav")).isEqualTo("WAV")
        assertThat(formatCodec("audio/x-wav")).isEqualTo("WAV")
    }

    @Test
    fun `an unknown audio type falls back to its upper-cased subtype`() {
        assertThat(formatCodec("audio/x-ms-wma")).isEqualTo("X-MS-WMA")
        assertThat(formatCodec("audio/amr")).isEqualTo("AMR")
    }

    @Test
    fun `a null or blank type has no codec`() {
        assertThat(formatCodec(null)).isNull()
        assertThat(formatCodec("")).isNull()
        assertThat(formatCodec("  ")).isNull()
    }

    @Test
    fun `a type with no slash is upper-cased whole`() {
        assertThat(formatCodec("mp3")).isEqualTo("MP3")
    }

    // ---- formatBitrate

    @Test
    fun `bitrate is whole kilobits`() {
        assertThat(formatBitrate(320_000)).isEqualTo("320 kbps")
        assertThat(formatBitrate(128_000)).isEqualTo("128 kbps")
    }

    @Test
    fun `bitrate rounds to the nearest kilobit`() {
        assertThat(formatBitrate(191_900)).isEqualTo("192 kbps")
        assertThat(formatBitrate(256_400)).isEqualTo("256 kbps")
    }

    // ---- formatSampleRate

    @Test
    fun `sample rate is kilohertz with one decimal when needed`() {
        assertThat(formatSampleRate(44_100)).isEqualTo("44.1 kHz")
        assertThat(formatSampleRate(22_050)).isEqualTo("22.1 kHz")
    }

    @Test
    fun `a whole kilohertz has no decimal`() {
        assertThat(formatSampleRate(48_000)).isEqualTo("48 kHz")
        assertThat(formatSampleRate(96_000)).isEqualTo("96 kHz")
    }

    // ---- formatFileSize

    @Test
    fun `sizes pick a sensible unit`() {
        assertThat(formatFileSize(512)).isEqualTo("512 B")
        assertThat(formatFileSize(2_048)).isEqualTo("2 KB")
        assertThat(formatFileSize(8_808_038)).isEqualTo("8.4 MB")
        assertThat(formatFileSize(1_610_612_736)).isEqualTo("1.50 GB")
    }

    @Test
    fun `unit boundaries land on the larger unit`() {
        assertThat(formatFileSize(1_024)).isEqualTo("1 KB")
        assertThat(formatFileSize(1_048_576)).isEqualTo("1.0 MB")
    }

    // ---- formatDateAdded

    @Test
    fun `date added is an ISO date in the given zone`() {
        assertThat(formatDateAdded(1_757_635_200L, utc)).isEqualTo("2025-09-12")
    }

    @Test
    fun `date added follows the zone`() {
        // 2025-09-12T00:00:00Z is still the 11th in New York.
        assertThat(formatDateAdded(1_757_635_200L, ZoneId.of("America/New_York"))).isEqualTo("2025-09-11")
    }

    // ---- buildTrackInfo

    @Test
    fun `a fully known track has a hero and all six rows in order`() {
        val info = buildTrackInfo(details(), utc)
        assertThat(info.hero).isEqualTo("MP3 · 320 kbps · 44.1 kHz")
        assertThat(info.rows.map { it.field }).containsExactly(
            TrackInfoField.FORMAT,
            TrackInfoField.BITRATE,
            TrackInfoField.SAMPLE_RATE,
            TrackInfoField.SIZE,
            TrackInfoField.ADDED,
            TrackInfoField.PATH,
        ).inOrder()
        assertThat(info.rows.map { it.value }).containsExactly(
            "MP3", "320 kbps", "44.1 kHz", "8.4 MB", "2025-09-12", "Music/Album/song.mp3",
        ).inOrder()
    }

    @Test
    fun `unknown fields are left out of the hero and the ledger`() {
        val info = buildTrackInfo(
            details(mimeType = "audio/flac", bitrateBps = null, sampleRateHz = 96_000, sizeBytes = null, path = null),
            utc,
        )
        assertThat(info.hero).isEqualTo("FLAC · 96 kHz")
        assertThat(info.rows.map { it.field }).containsExactly(
            TrackInfoField.FORMAT,
            TrackInfoField.SAMPLE_RATE,
            TrackInfoField.ADDED,
        ).inOrder()
    }

    @Test
    fun `nothing known gives no hero and only the added row`() {
        val info = buildTrackInfo(
            details(mimeType = null, bitrateBps = null, sampleRateHz = null, sizeBytes = null, path = null),
            utc,
        )
        assertThat(info.hero).isNull()
        assertThat(info.rows.map { it.field }).containsExactly(TrackInfoField.ADDED)
    }

    @Test
    fun `a blank path is left out`() {
        val info = buildTrackInfo(details(path = "  "), utc)
        assertThat(info.rows.map { it.field }).doesNotContain(TrackInfoField.PATH)
    }
}
