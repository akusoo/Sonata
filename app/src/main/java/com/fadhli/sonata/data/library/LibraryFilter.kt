package com.fadhli.sonata.data.library

import com.fadhli.sonata.data.model.Track

// CONTRACT STUB (i50-a test-writer). Signatures and constants only. Function bodies are TODO()
// until the implementer lands the feature. Only the declared shape is a contract; behaviour is not.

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

/** Returns [tracks] minus the ones [filter] hides, order preserved. */
fun applyLibraryFilter(tracks: List<Track>, filter: LibraryFilter): List<Track> = TODO("i50-a stub: applyLibraryFilter")

/** Folder key for a MediaStore DATA absolute path (API 26-28). Never throws. */
internal fun folderFromDataPath(path: String?): String = TODO("i50-a stub: folderFromDataPath")

/** Folder key for a MediaStore RELATIVE_PATH (API 29+). */
internal fun folderFromRelativePath(relativePath: String?): String = TODO("i50-a stub: folderFromRelativePath")
