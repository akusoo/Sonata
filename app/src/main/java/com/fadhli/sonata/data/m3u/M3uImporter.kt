package com.fadhli.sonata.data.m3u

import com.fadhli.sonata.data.library.MediaLibraryRepository
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.data.playlist.PlaylistRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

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
 * filter still matches), then save as a new playlist or replace an existing one.
 */
class M3uImporter(
    private val playlistRepository: PlaylistRepository,
    private val mediaLibraryRepository: MediaLibraryRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) {

    /**
     * Decodes and parses [bytes], matches the entries against the unfiltered library, and checks whether a
     * playlist already has the name. Nothing is written. [suggestedName] is the picked file's name; the
     * `.m3u` / `.m3u8` extension is dropped to make [ImportPreview.name].
     */
    suspend fun preview(bytes: ByteArray, suggestedName: String): ImportPreview {
        val name = playlistNameFromFileName(suggestedName)
        val library = mediaLibraryRepository.allTracks().first()
        val result = withContext(ioDispatcher) { M3uMatcher.match(M3uParser.parse(decodeM3uBytes(bytes)), library) }
        return ImportPreview(
            name = name,
            matched = result.matched,
            notFound = result.notFound,
            duplicates = result.duplicates,
            existingPlaylistId = playlistRepository.playlistByName(name)?.id,
        )
    }

    /**
     * Writes [preview]. [ImportMode.NEW] always creates a new playlist (even when [ImportPreview.existingPlaylistId]
     * is set: that is "keep both"). [ImportMode.REPLACE] swaps the tracks of [ImportPreview.existingPlaylistId];
     * when the preview has no existing playlist there is nothing to replace, so it creates a new one instead.
     * Returns the id of the playlist written (new or replaced).
     */
    suspend fun save(preview: ImportPreview, mode: ImportMode = ImportMode.NEW): Long {
        val trackIds = preview.matched.map { it.id }
        val existingId = preview.existingPlaylistId
        if (mode == ImportMode.REPLACE && existingId != null) {
            playlistRepository.replacePlaylistTracks(existingId, trackIds)
            return existingId
        }
        return playlistRepository.importPlaylist(preview.name, trackIds)
    }
}

/** Shown when a file name is nothing but an extension (".m3u"), so a playlist never gets a blank name. */
private const val FALLBACK_PLAYLIST_NAME = "Playlist"

/** The file name without its `.m3u` / `.m3u8` extension (any case), trimmed. */
internal fun playlistNameFromFileName(fileName: String): String {
    val base = fileName.substringAfterLast('/').substringAfterLast('\\').trim()
    val stem = if (base.endsWith(".m3u8", ignoreCase = true)) base.dropLast(5)
    else if (base.endsWith(".m3u", ignoreCase = true)) base.dropLast(4)
    else base
    return stem.trim().ifEmpty { FALLBACK_PLAYLIST_NAME }
}
