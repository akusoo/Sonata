package com.fadhli.sonata.data.library

import com.fadhli.sonata.data.model.Track

/**
 * The user's library filter: hide tracks shorter than [minDurationSeconds] (0 = off) and
 * tracks inside any of [excludedFolders] (folder keys, see [Track.folder]).
 */
data class LibraryFilter(
    val minDurationSeconds: Int = 0,
    val excludedFolders: Set<String> = emptySet(),
) {
    companion object {
        val NONE = LibraryFilter()
    }
}

/** Default minimum track length in seconds (the prefs default). */
const val DEFAULT_MIN_DURATION_SECONDS = 30

/**
 * Returns [tracks] minus the ones [filter] hides, order preserved.
 *
 * A track is hidden when its length is known (`durationMs > 0`) and under the minimum, or when its
 * [Track.folder] is an excluded folder or inside one (whole path segments: excluding `Music/Rec/` hides
 * `Music/Rec/2024/` but not `Music/Records/`). A blank excluded entry is ignored, so excluding the storage
 * root can never hide the whole library. Pure: nothing is stored or deleted, a cleared filter brings the
 * tracks straight back.
 */
fun applyLibraryFilter(tracks: List<Track>, filter: LibraryFilter): List<Track> {
    val minDurationMs = filter.minDurationSeconds.coerceAtLeast(0) * 1_000L
    val excluded = filter.excludedFolders.map(::folderFromRelativePath).filter { it.isNotEmpty() }
    if (minDurationMs == 0L && excluded.isEmpty()) return tracks
    return tracks.filterNot { track ->
        val tooShort = minDurationMs > 0 && track.durationMs > 0 && track.durationMs < minDurationMs
        tooShort || excluded.any { track.folder.startsWith(it) }
    }
}

/**
 * Folder key for a MediaStore DATA absolute path (API 26-28): the file name and the storage-volume prefix
 * (`/storage/emulated/<n>/`, `/storage/<VOLUME-ID>/`, `/sdcard/`) are dropped so the same folder gives the
 * same key as [folderFromRelativePath] does on API 29+. Null, blank and paths with no known prefix give ""
 * (the root). Never throws.
 */
internal fun folderFromDataPath(path: String?): String {
    val normalized = path?.trim()?.replace('\\', '/').orEmpty()
    val underVolume = when {
        normalized.startsWith("/sdcard/") -> normalized.removePrefix("/sdcard/")
        normalized.startsWith("/storage/emulated/") ->
            normalized.removePrefix("/storage/emulated/").substringAfter('/', "")
        normalized.startsWith("/storage/self/primary/") -> normalized.removePrefix("/storage/self/primary/")
        normalized.startsWith("/storage/") -> normalized.removePrefix("/storage/").substringAfter('/', "")
        else -> return ""
    }
    return folderFromRelativePath(underVolume.substringBeforeLast('/', ""))
}

/**
 * Folder key for a MediaStore RELATIVE_PATH (API 29+): forward slashes, no leading slash, one trailing
 * slash. Null, blank and slash-only values give "" (the root).
 */
internal fun folderFromRelativePath(relativePath: String?): String {
    val segments = relativePath.orEmpty().replace('\\', '/').split('/').filter { it.isNotBlank() }
    return if (segments.isEmpty()) "" else segments.joinToString("/", postfix = "/")
}
