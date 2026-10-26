package com.fadhli.sonata.ui.playlist

/**
 * The MIME types the system "open" picker offers for an import (i55-b). `.m3u` files come labelled as any of
 * these depending on the file manager, so the list includes the generic ones. `.pls` is a different playlist
 * format and is deliberately not offered.
 */
internal val M3U_IMPORT_MIME_TYPES: Array<String> = arrayOf(
    "audio/x-mpegurl",
    "audio/mpegurl",
    "application/vnd.apple.mpegurl",
    "application/octet-stream",
    "text/plain",
)

/** The MIME type of the export's system "save as" picker (i55-b). */
internal const val M3U_EXPORT_MIME_TYPE = "audio/x-mpegurl"
