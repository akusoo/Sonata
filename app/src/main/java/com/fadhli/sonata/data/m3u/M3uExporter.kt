package com.fadhli.sonata.data.m3u

import com.fadhli.sonata.data.playlist.PlaylistRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** Export side of the M3U feature (i55-a): playlist to UTF-8 `.m3u` bytes. STUB: contract only. */
class M3uExporter(
    private val playlistRepository: PlaylistRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    suspend fun export(playlistId: Long): ByteArray = TODO("i55-a: M3uExporter.export not implemented yet")
}
