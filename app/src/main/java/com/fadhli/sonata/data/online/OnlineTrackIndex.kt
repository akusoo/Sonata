package com.fadhli.sonata.data.online

import com.fadhli.sonata.data.library.deriveAlbums
import com.fadhli.sonata.data.model.Track

/**
 * MediaStore track id -> the album it belongs to, as the online queue knows it (same title/artist the sweep uses, so
 * the key matches). Lets an art tile that only knows a track URI find its album without changing 25 call sites.
 * Tracks of albums with no usable key (blank/Unknown title or artist) are left out. Built off the main thread, only
 * while Online sources is on.
 */
fun buildOnlineTrackIndex(tracks: List<Track>): Map<Long, OnlineQueueAlbum> {
    val byAlbumId = HashMap<Long, OnlineQueueAlbum?>()
    for (album in deriveAlbums(tracks)) {
        val key = onlineAlbumKey(album.title, album.artist)
        byAlbumId[album.id] = key?.let { OnlineQueueAlbum(it, LocalAlbumForMatch(album.title, album.artist, album.trackCount)) }
    }
    val index = HashMap<Long, OnlineQueueAlbum>(tracks.size * 2)
    for (track in tracks) byAlbumId[track.albumId]?.let { index[track.id] = it }
    return index
}
