package com.fadhli.sonata.data.m3u

import com.fadhli.sonata.data.library.absoluteExportPath
import com.fadhli.sonata.data.model.Track

/**
 * Writes an extended M3U document for [tracks] in order (i55-a): `#EXTM3U`, then per track
 * `#EXTINF:<seconds>,<artist> - <title>` and the absolute path. `\n` line endings; the caller encodes the text
 * as UTF-8 with no BOM.
 */
object M3uWriter {

    fun write(tracks: List<Track>): String = buildString {
        append("#EXTM3U\n")
        for (track in tracks) {
            val seconds = if (track.durationMs <= 0L) -1L else track.durationMs / 1000L
            append("#EXTINF:").append(seconds).append(',')
                .append(oneLine(track.artist)).append(" - ").append(oneLine(track.title)).append('\n')
            append(absoluteExportPath(track.dataPath, track.folder, track.fileName)).append('\n')
        }
    }

    /** A tag with a line break in it would split the `#EXTINF` line, so the break becomes a space. */
    private fun oneLine(text: String): String = text.replace('\r', ' ').replace('\n', ' ')
}
