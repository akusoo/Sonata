package com.fadhli.sonata.data.m3u

/**
 * One track line of a parsed M3U file (i55-a). CONTRACT ONLY: the shape is fixed by the i55-a handoff.
 *
 * @property path the path line as written after decoding: `file://` decoded, backslashes turned into `/`,
 *   relative `.`/`..` segments kept (the matcher normalizes them). An http(s) line keeps its URL here.
 * @property extTitle title from the preceding `#EXTINF`, or null.
 * @property extArtist artist from `#EXTINF` (text before the first " - "), or null.
 * @property durationSeconds duration from `#EXTINF`, or null when absent or -1.
 */
data class M3uEntry(
    val path: String,
    val extTitle: String?,
    val extArtist: String?,
    val durationSeconds: Int?,
)
