package com.fadhli.sonata.data.m3u

import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.playlist.PlaylistRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/** What [M3uImporter.save] does: a new playlist, or replace the tracks of an existing one (i55-a). */
enum class ImportMode { NEW, REPLACE }

/**
 * Everything the import dialog shows before anything is saved (i55-a). CONTRACT ONLY.
 *
 * @property name playlist name, the file name without its `.m3u` / `.m3u8` extension.
 * @property matched tracks to store, in file order, duplicates removed.
 * @property notFound path lines that matched no track; they are not stored.
 * @property duplicates entries dropped because they repeat a track already matched.
 * @property existingPlaylistId id of a playlist whose name equals [name] (case-insensitive), or null.
 */
data class ImportPreview(
    val name: String,
    val matched: List<Track>,
    val notFound: List<String>,
    val duplicates: Int,
    val existingPlaylistId: Long?,
)

/**
 * Use case behind "import .m3u" (i55-a): preview against `allTracks()` (so a track hidden by the library
 * filter still matches), then save as a new playlist or replace an existing one. STUB: contract only.
 */
class M3uImporter(
    private val playlistRepository: PlaylistRepository,
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    suspend fun preview(bytes: ByteArray, suggestedName: String): ImportPreview =
        TODO("i55-a: M3uImporter.preview not implemented yet")

    /** Returns the id of the playlist written (new or replaced). */
    suspend fun save(preview: ImportPreview, mode: ImportMode = ImportMode.NEW): Long =
        TODO("i55-a: M3uImporter.save not implemented yet")
}
