package com.fadhli.sonata.data.m3u

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

private val UTF8_BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

/**
 * Decodes M3U file bytes to text (i55-a). Valid UTF-8 is decoded as UTF-8 (a BOM is not part of the text);
 * otherwise the bytes are read as ISO-8859-1, because playlists written on Windows are often Latin-1.
 * ISO-8859-1 maps every byte to a character, so the fallback never fails.
 */
internal fun decodeM3uBytes(bytes: ByteArray): String {
    val hasBom = bytes.size >= UTF8_BOM.size && UTF8_BOM.indices.all { bytes[it] == UTF8_BOM[it] }
    val offset = if (hasBom) UTF8_BOM.size else 0
    val content = ByteBuffer.wrap(bytes, offset, bytes.size - offset)
    return try {
        Charsets.UTF_8.newDecoder()
            .onMalformedInput(CodingErrorAction.REPORT)
            .onUnmappableCharacter(CodingErrorAction.REPORT)
            .decode(content)
            .toString()
    } catch (_: CharacterCodingException) {
        String(bytes, offset, bytes.size - offset, Charsets.ISO_8859_1)
    }
}
