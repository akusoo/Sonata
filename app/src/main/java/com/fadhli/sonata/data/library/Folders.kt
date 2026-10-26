package com.fadhli.sonata.data.library

import com.fadhli.sonata.data.model.Folder
import com.fadhli.sonata.data.model.Track

import java.util.Locale

/**
 * One [Folder] per folder path that DIRECTLY holds songs in [tracks] (a subfolder's songs do not count for
 * its parent), sorted by [Folder.path] case-insensitively. The caller passes the filtered list, so folders
 * hidden by the library filter never appear.
 */
internal fun deriveFolders(tracks: List<Track>): List<Folder> {
    // Grouped by id, not by raw path: the id normalises case, so case-variant paths are one folder (first seen wins).
    val groups = LinkedHashMap<Long, MutableList<Track>>()
    for (track in tracks) groups.getOrPut(syntheticFolderId(track.folder)) { ArrayList() }.add(track)
    return groups.map { (id, members) ->
        val path = members.first().folder
        val trimmed = path.trimEnd('/')
        val representative = members.minWith(REPRESENTATIVE_TRACK_ORDER)
        Folder(
            id = id,
            path = path,
            name = trimmed.substringAfterLast('/'),
            parentPath = if ('/' in trimmed) trimmed.substringBeforeLast('/') + "/" else "",
            trackCount = members.size,
            durationMs = members.sumOf { it.durationMs },
            representativeTrackId = representative.id,
            representativeTrackUri = representative.contentUri,
        )
    }.sortedBy { it.path.lowercase(Locale.ROOT) }
}

/** Stable id of a folder path: the artist FNV hash, shared with the route. */
internal fun syntheticFolderId(path: String): Long = syntheticArtistId(path)

/**
 * Songs directly in the folder [folderId] (a [deriveFolders] id), sorted by `ARTIST_TRACK_ORDER`. A subfolder's
 * songs are not included; an unknown id gives an empty list.
 */
internal fun tracksOfFolder(tracks: List<Track>, folderId: Long): List<Track> =
    tracks.filter { syntheticFolderId(it.folder) == folderId }.sortedWith(ARTIST_TRACK_ORDER)
