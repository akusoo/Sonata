package com.fadhli.sonata.data.model

import android.net.Uri

/**
 * A folder that directly holds songs (i54-b). CONTRACT ONLY: the shape is fixed by the i54-b handoff; the
 * derivation lives in `data/library/Folders.kt` (`deriveFolders`).
 *
 * [path] is the key: [Track.folder] form, relative, forward slashes, trailing slash, "" for the storage root.
 * [name] is the last path segment, "" for the root. [parentPath] is the enclosing folder's path in the same form
 * ("" for a top-level folder and for the root). [id] is a stable synthetic id from [path], used by the route.
 */
data class Folder(
    val id: Long,
    val path: String,
    val name: String,
    val parentPath: String,
    val trackCount: Int,
    val durationMs: Long,
    val representativeTrackId: Long,
    val representativeTrackUri: Uri,
)
