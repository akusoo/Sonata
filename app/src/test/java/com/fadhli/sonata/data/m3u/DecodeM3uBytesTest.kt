package com.fadhli.sonata.data.m3u

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * [decodeM3uBytes] (i55-a): valid UTF-8 decodes as UTF-8 (with or without a BOM, which is not text); bytes that
 * are not valid UTF-8 fall back to ISO-8859-1, because Windows playlists are often Latin-1.
 */
class DecodeM3uBytesTest {

    private val utf8Bom = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

    @Test
    fun `decodes valid UTF-8 without a byte order mark`() {
        val text = "#EXTM3U\n#EXTINF:1,Caf\u00E9 - \u66F2\n/storage/emulated/0/Music/Caf\u00E9 \u66F2.mp3\n"

        assertThat(decodeM3uBytes(text.toByteArray(Charsets.UTF_8))).isEqualTo(text)
    }

    @Test
    fun `strips a UTF-8 byte order mark, so the text is the same with or without it`() {
        val text = "#EXTM3U\na.mp3\n"

        assertThat(decodeM3uBytes(utf8Bom + text.toByteArray(Charsets.UTF_8))).isEqualTo(text)
        assertThat(decodeM3uBytes(text.toByteArray(Charsets.UTF_8))).isEqualTo(text)
    }

    @Test
    fun `falls back to ISO-8859-1 when the bytes are not valid UTF-8`() {
        // "Caf", then 0xE9 (e-acute in Latin-1). 0xE9 opens a three-byte UTF-8 sequence that never completes here,
        // so the bytes are not valid UTF-8 and must decode as Latin-1.
        val latin1 = byteArrayOf(0x43, 0x61, 0x66, 0xE9.toByte(), 0x2E, 0x6D, 0x70, 0x33)

        assertThat(decodeM3uBytes(latin1)).isEqualTo("Caf\u00E9.mp3")
    }

    @Test
    fun `does not fall back for valid multi-byte UTF-8 text`() {
        // Valid UTF-8 with non-Latin-1 characters: decoding as Latin-1 would produce mojibake.
        val text = "\u5149 - \u5B87\u591A\u7530"

        assertThat(decodeM3uBytes(text.toByteArray(Charsets.UTF_8))).isEqualTo(text)
    }

    @Test
    fun `decodes empty bytes to an empty string`() {
        assertThat(decodeM3uBytes(ByteArray(0))).isEmpty()
    }
}
