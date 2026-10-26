package com.fadhli.sonata.data.m3u

import java.io.ByteArrayOutputStream

/**
 * Parses M3U / extended M3U text into [M3uEntry] rows (i55-a). Pure Kotlin, no Android types.
 *
 * Forgiving by design, since playlists come from other apps: a UTF-8 BOM, any of `\r\n` / `\n` / `\r`, blank
 * lines, unknown `#` comment lines and a missing `#EXTM3U` header are all fine. A `#EXTINF` applies only to the
 * path line that follows it. The parser does no matching: relative `.`/`..` segments stay as written and an
 * http(s) line stays an entry holding its URL (the matcher counts it not found, and nothing is ever fetched).
 */
object M3uParser {

    private val LINE_BREAK = Regex("\r\n|\r|\n")
    private const val EXTINF = "#EXTINF:"
    private const val ARTIST_TITLE_SEPARATOR = " - "

    fun parse(text: String): List<M3uEntry> {
        val entries = ArrayList<M3uEntry>()
        var pending: PendingInfo? = null
        for (rawLine in text.removePrefix("\uFEFF").split(LINE_BREAK)) {
            val line = rawLine.trim()
            when {
                line.isEmpty() -> Unit
                line.startsWith(EXTINF, ignoreCase = true) -> pending = parseExtInf(line.substring(EXTINF.length))
                line.startsWith("#") -> Unit
                else -> {
                    entries += M3uEntry(
                        path = pathOf(line),
                        extTitle = pending?.title,
                        extArtist = pending?.artist,
                        durationSeconds = pending?.durationSeconds,
                    )
                    pending = null
                }
            }
        }
        return entries
    }

    private class PendingInfo(val durationSeconds: Int?, val artist: String?, val title: String?)

    /** [body] is what follows `#EXTINF:`, e.g. `215,Warp - Sunspot` (attributes before the comma are ignored). */
    private fun parseExtInf(body: String): PendingInfo {
        val comma = body.indexOf(',')
        val head = if (comma >= 0) body.substring(0, comma) else body
        val info = if (comma >= 0) body.substring(comma + 1).trim() else ""
        val duration = head.trim().substringBefore(' ').toIntOrNull()?.takeIf { it >= 0 }
        val separator = info.indexOf(ARTIST_TITLE_SEPARATOR)
        val artist: String?
        val title: String?
        if (separator >= 0) {
            artist = info.substring(0, separator).trim().ifEmpty { null }
            title = info.substring(separator + ARTIST_TITLE_SEPARATOR.length).trim().ifEmpty { null }
        } else {
            artist = null
            title = info.ifEmpty { null }
        }
        return PendingInfo(duration, artist, title)
    }

    /** `file://` URIs are percent-decoded to a plain path, backslashes become `/`; an http(s) line is left alone. */
    private fun pathOf(line: String): String {
        if (line.startsWith("http://", ignoreCase = true) || line.startsWith("https://", ignoreCase = true)) return line
        val path = if (line.startsWith("file://", ignoreCase = true)) {
            percentDecode(line.substring("file://".length).removePrefix("localhost"))
        } else {
            line
        }
        return path.replace('\\', '/')
    }

    /** Percent-decodes [s] as UTF-8 bytes (not URLDecoder: a `+` in a file name must stay a `+`). */
    private fun percentDecode(s: String): String {
        if ('%' !in s) return s
        val out = ByteArrayOutputStream(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            val hi = if (c == '%' && i + 2 < s.length) hexValue(s[i + 1]) else -1
            val lo = if (hi >= 0) hexValue(s[i + 2]) else -1
            if (hi >= 0 && lo >= 0) {
                out.write(hi * 16 + lo)
                i += 3
            } else {
                // Not an escape: keep the whole code point (a surrogate pair must not be split).
                val codePoint = s.codePointAt(i)
                out.write(String(Character.toChars(codePoint)).toByteArray(Charsets.UTF_8))
                i += Character.charCount(codePoint)
            }
        }
        return String(out.toByteArray(), Charsets.UTF_8)
    }

    private fun hexValue(c: Char): Int = Character.digit(c, 16)
}
