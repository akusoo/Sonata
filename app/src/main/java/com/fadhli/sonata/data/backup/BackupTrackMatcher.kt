package com.fadhli.sonata.data.backup

import com.fadhli.sonata.data.model.Track
import java.util.Locale
import kotlin.math.abs

private const val DURATION_TOLERANCE_MS = 2_000L

private val WHITESPACE = Regex("\\s+")

private fun normalized(text: String): String = text.trim().lowercase(Locale.ROOT).replace(WHITESPACE, " ")

/**
 * Matches a backup's track references to the current library (i99). Pure.
 *
 * Per reference, first hit wins: (1) same MediaStore id AND (normalized title or file name equal), so an id
 * that points at a different song on this phone is never accepted; (2) normalized title and artist equal,
 * duration within 2 s, exactly one candidate; (3) file name equal, duration within 2 s, exactly one
 * candidate; otherwise not found. Lookups are built once: O(library + refs).
 */
object BackupTrackMatcher {

    /** Returns `ref.ref -> library track` for every reference that was found; unfound refs are absent. */
    fun match(refs: List<BackupTrackRef>, library: List<Track>): Map<String, Track> {
        if (refs.isEmpty() || library.isEmpty()) return emptyMap()
        val byId = HashMap<Long, Track>()
        val byTitleArtist = HashMap<String, MutableList<Track>>()
        val byFileName = HashMap<String, MutableList<Track>>()
        for (track in library) {
            byId.putIfAbsent(track.id, track)
            titleArtistKey(track.title, track.artist)?.let { byTitleArtist.getOrPut(it) { ArrayList(1) } += track }
            fileNameKey(track.fileName)?.let { byFileName.getOrPut(it) { ArrayList(1) } += track }
        }

        val result = HashMap<String, Track>()
        for (ref in refs) {
            val found = byId[ref.mediaStoreId]?.takeIf { sameSong(ref, it) }
                ?: uniqueWithinDuration(titleArtistKey(ref.title, ref.artist)?.let { byTitleArtist[it] }, ref)
                ?: uniqueWithinDuration(fileNameKey(ref.fileName)?.let { byFileName[it] }, ref)
            if (found != null) result[ref.ref] = found
        }
        return result
    }

    private fun sameSong(ref: BackupTrackRef, track: Track): Boolean {
        val title = normalized(ref.title)
        val fileName = fileNameKey(ref.fileName)
        return (title.isNotEmpty() && title == normalized(track.title)) ||
            (fileName != null && fileName == fileNameKey(track.fileName))
    }

    private fun uniqueWithinDuration(candidates: List<Track>?, ref: BackupTrackRef): Track? =
        candidates?.filter { abs(it.durationMs - ref.durationMs) <= DURATION_TOLERANCE_MS }?.singleOrNull()

    private fun titleArtistKey(title: String, artist: String): String? {
        val t = normalized(title)
        return if (t.isEmpty()) null else t + '\u0000' + normalized(artist)
    }

    private fun fileNameKey(fileName: String): String? = normalized(fileName).ifEmpty { null }
}
