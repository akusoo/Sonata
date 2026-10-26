package com.fadhli.sonata.data.m3u

import com.fadhli.sonata.data.model.Track
import java.util.Locale

/**
 * Result of matching M3U entries against the library (i55-a).
 *
 * @property matched resolved tracks in file order, duplicates removed (first occurrence kept).
 * @property notFound the original path line of each entry that resolved to no track.
 * @property duplicates number of entries that resolved to a track already matched earlier in the file.
 */
data class M3uMatchResult(
    val matched: List<Track>,
    val notFound: List<String>,
    val duplicates: Int,
)

/**
 * Matches parsed entries against a library list (i55-a).
 *
 * Per entry, first hit wins: (1) the library track whose `folder + fileName` shares the longest run of trailing
 * path segments with the entry (at least the file name), after normalizing case, slashes, `.`/`..` and the
 * storage-volume prefix; (2) when that ties, or nothing has the file name, `#EXTINF` artist + title equal to
 * exactly one candidate (among the tied tracks, or among the whole library when no track has the file name);
 * otherwise not found. http(s) lines are never matched. The lookups are built once, so the cost is
 * O(library + entries), not a scan per entry.
 */
object M3uMatcher {

    fun match(entries: List<M3uEntry>, library: List<Track>): M3uMatchResult {
        if (entries.isEmpty()) return M3uMatchResult(emptyList(), emptyList(), 0)
        val byFileName = indexByFileName(library)
        val byArtistTitle by lazy { indexByArtistTitle(library) }

        val matched = LinkedHashMap<Long, Track>()
        val notFound = ArrayList<String>()
        var duplicates = 0
        for (entry in entries) {
            val track = resolve(entry, byFileName) { byArtistTitle }
            when {
                track == null -> notFound += entry.path
                matched.putIfAbsent(track.id, track) != null -> duplicates++
            }
        }
        return M3uMatchResult(matched.values.toList(), notFound, duplicates)
    }

    private class Candidate(val track: Track, val segments: List<String>)

    private fun resolve(
        entry: M3uEntry,
        byFileName: Map<String, List<Candidate>>,
        byArtistTitle: () -> Map<String, List<Track>>,
    ): Track? {
        if (isRemote(entry.path)) return null
        val segments = normalizedSegments(entry.path, stripVolume = entry.path.startsWith('/'))
        val candidates = segments.lastOrNull()?.let { byFileName[it] }.orEmpty()
        val extKey = artistTitleKey(entry.extArtist, entry.extTitle)
        return when {
            candidates.isEmpty() ->
                extKey?.let { byArtistTitle()[it] }?.singleOrNull()
            candidates.size == 1 -> candidates[0].track
            else -> {
                val runs = candidates.map { trailingRun(segments, it.segments) }
                val best = runs.max()
                val top = candidates.filterIndexed { i, _ -> runs[i] == best }
                when {
                    top.size == 1 -> top[0].track
                    extKey == null -> null
                    else -> top.filter { artistTitleKey(it.track.artist, it.track.title) == extKey }
                        .singleOrNull()?.track
                }
            }
        }
    }

    private fun isRemote(path: String): Boolean =
        path.startsWith("http://", ignoreCase = true) || path.startsWith("https://", ignoreCase = true)

    /** How many segments, counted from the end, [entry] and [track] have in common. */
    private fun trailingRun(entry: List<String>, track: List<String>): Int {
        var run = 0
        while (run < entry.size && run < track.size &&
            entry[entry.size - 1 - run] == track[track.size - 1 - run]
        ) run++
        return run
    }

    private fun indexByFileName(library: List<Track>): Map<String, List<Candidate>> {
        val index = HashMap<String, MutableList<Candidate>>()
        for (track in library) {
            // MediaStore always gives DISPLAY_NAME; the DATA path covers a track built without one.
            val fileName = track.fileName.ifBlank { track.dataPath.substringAfterLast('/').substringAfterLast('\\') }
            if (fileName.isBlank()) continue
            val segments = normalizedSegments(track.folder + fileName, stripVolume = false)
            val key = segments.lastOrNull() ?: continue
            index.getOrPut(key) { ArrayList(1) }.add(Candidate(track, segments))
        }
        return index
    }

    private fun indexByArtistTitle(library: List<Track>): Map<String, List<Track>> {
        val index = HashMap<String, MutableList<Track>>()
        for (track in library) {
            val key = artistTitleKey(track.artist, track.title) ?: continue
            index.getOrPut(key) { ArrayList(1) }.add(track)
        }
        return index
    }

    private fun artistTitleKey(artist: String?, title: String?): String? {
        val a = artist?.trim()?.lowercase(Locale.ROOT).orEmpty()
        val t = title?.trim()?.lowercase(Locale.ROOT).orEmpty()
        return if (a.isEmpty() || t.isEmpty()) null else "$a\u0000$t"
    }

    /**
     * Lowercase path segments with `/` separators, without empty, `.` and `..` segments. With [stripVolume]
     * (an absolute entry path) the storage-volume prefix goes too: `/sdcard`, `/storage/emulated/N`,
     * `/storage/self/primary`, `/storage/<card id>`. A library path is already relative, so it is not stripped
     * (a folder that happens to be called `storage` must stay).
     */
    private fun normalizedSegments(path: String, stripVolume: Boolean): List<String> {
        val segments = path.lowercase(Locale.ROOT).replace('\\', '/').split('/')
            .filter { it.isNotEmpty() && it != "." && it != ".." }
        val drop = if (!stripVolume) 0 else when {
            segments.firstOrNull() == "sdcard" -> 1
            segments.firstOrNull() == "storage" && segments.size > 1 -> when {
                segments[1] == "emulated" -> 3
                segments[1] == "self" -> 3
                else -> 2
            }
            else -> 0
        }
        // Keep at least the file name if the prefix would swallow the whole path.
        return if (drop >= segments.size) segments.takeLast(1) else segments.drop(drop)
    }
}
