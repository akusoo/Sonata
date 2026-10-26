package com.fadhli.sonata.data.m3u

import com.fadhli.sonata.data.playlist.PlaylistRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Export side of the M3U feature (i55-a): playlist to UTF-8 `.m3u` bytes (no byte order mark). */
class M3uExporter(
    private val playlistRepository: PlaylistRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /**
     * The `.m3u` bytes for [playlistId]: its resolved tracks in playlist order (tracks no longer on the phone
     * are left out), written as extended M3U. The caller saves the bytes where the user picked.
     */
    suspend fun export(playlistId: Long): ByteArray {
        val tracks = playlistRepository.exportTracks(playlistId)
        return withContext(ioDispatcher) { M3uWriter.write(tracks).toByteArray(Charsets.UTF_8) }
    }
}
