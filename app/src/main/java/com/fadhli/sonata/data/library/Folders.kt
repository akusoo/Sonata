package com.fadhli.sonata.data.library

import com.fadhli.sonata.data.model.Folder
import com.fadhli.sonata.data.model.Track

// CONTRACT STUBS (i54-b, test-first). Bodies are TODO() until the playback-engineer / implementer lands them.

/**
 * One [Folder] per folder path that DIRECTLY holds songs in [tracks] (a subfolder's songs do not count for
 * its parent), sorted by [Folder.path] case-insensitively. The caller passes the filtered list, so folders
 * hidden by the library filter never appear.
 */
internal fun deriveFolders(tracks: List<Track>): List<Folder> = TODO("i54-b: deriveFolders contract stub")

/**
 * Songs directly in the folder [folderId] (a [deriveFolders] id), sorted by `ARTIST_TRACK_ORDER`. A subfolder's
 * songs are not included; an unknown id gives an empty list.
 */
internal fun tracksOfFolder(tracks: List<Track>, folderId: Long): List<Track> = TODO("i54-b: tracksOfFolder contract stub")
