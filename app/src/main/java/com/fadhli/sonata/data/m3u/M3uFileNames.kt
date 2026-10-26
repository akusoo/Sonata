package com.fadhli.sonata.data.m3u

private const val EXPORT_FALLBACK_NAME = "Playlist"

private val RESERVED_FILE_NAME_CHARS = Regex("""[/\\:*?"<>|]""")

/**
 * The suggested file name for the system "save as" picker when exporting a playlist (i55-b): the trimmed
 * playlist name with each of `/ \ : * ? " < > |` replaced by `_`, "Playlist" when nothing is left, plus `.m3u`.
 */
internal fun m3uExportFileName(playlistName: String): String {
    val base = playlistName.trim().replace(RESERVED_FILE_NAME_CHARS, "_").ifEmpty { EXPORT_FALLBACK_NAME }
    return "$base.m3u"
}
