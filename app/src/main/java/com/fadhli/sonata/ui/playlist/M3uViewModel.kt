package com.fadhli.sonata.ui.playlist

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.m3u.M3uExporter
import com.fadhli.sonata.data.m3u.M3uImporter
import com.fadhli.sonata.data.playlist.PlaylistRepository
import com.fadhli.sonata.data.m3u.ImportMode
import com.fadhli.sonata.data.m3u.ImportPreview
import com.fadhli.sonata.data.m3u.m3uExportFileName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Owns the M3U import and export flows of i55-b: the import preview, name-conflict and not-found state, and the
 * one-shot messages for the snackbar (see [M3uMessage]). The dialogs and the system file pickers are driven from
 * the UI; this class holds no Android types, so it runs on the JVM.
 *
 * @param ioDispatcher where file reads and writes run. Tests pass the `MainDispatcherRule` dispatcher.
 */
class M3uViewModel(
    private val importer: M3uImporter,
    private val exporter: M3uExporter,
    private val playlistRepository: PlaylistRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    private val _uiState = MutableStateFlow<M3uUiState>(M3uUiState.Idle)

    /** The import dialog state. Starts [M3uUiState.Idle]. */
    val uiState: StateFlow<M3uUiState> = _uiState.asStateFlow()

    private val _messages = Channel<M3uMessage>(Channel.BUFFERED)

    /** One-shot snackbar messages. Each value is delivered once. */
    val messages: Flow<M3uMessage> = _messages.receiveAsFlow()

    private val _exportRequests = Channel<String>(Channel.BUFFERED)

    /**
     * One-shot requests to open the system "save as" picker. The value is the suggested file name, as
     * [com.fadhli.sonata.data.m3u.m3uExportFileName] builds it.
     */
    val exportRequests: Flow<String> = _exportRequests.receiveAsFlow()

    /** The import name text field. Snapshot state: it updates synchronously with [onNameChange]. */
    var nameText by mutableStateOf("")
        private set

    /** The playlist [onExportClick] asked a destination for, until [onExportDestinationPicked] uses it. */
    private var pendingExportId: Long? = null

    /** The running read / save, so a second tap while it runs does nothing. */
    private var importJob: Job? = null

    /** The import name changed. */
    fun onNameChange(value: String) {
        nameText = value
    }

    /**
     * A file was picked for import. [readBytes] runs on [ioDispatcher]. Then the file is previewed, and the state
     * moves to [M3uUiState.Preview] (or [M3uUiState.NoSongs] when no song matched). [nameText] takes the
     * preview's name. A read or preview failure emits [M3uMessage.ImportFailed] and returns to Idle.
     */
    fun onImportFilePicked(fileName: String, readBytes: () -> ByteArray) {
        _uiState.value = M3uUiState.Reading
        importJob = viewModelScope.launch {
            try {
                val bytes = withContext(ioDispatcher) { readBytes() }
                val preview = importer.preview(bytes, fileName)
                nameText = preview.name
                _uiState.value =
                    if (preview.matched.isEmpty()) M3uUiState.NoSongs(preview) else M3uUiState.Preview(preview)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                failImport()
            }
        }
    }

    /**
     * "import" was pressed in [M3uUiState.Preview]. A blank [nameText] does nothing. If a playlist already has the
     * trimmed name, the state moves to [M3uUiState.NameConflict] and nothing is written. Otherwise the playlist is
     * saved as new, then [M3uMessage.Imported] is emitted and the state returns to Idle.
     */
    fun onImportClick() {
        val state = _uiState.value as? M3uUiState.Preview ?: return
        val name = nameText.trim()
        if (name.isEmpty() || importJob?.isActive == true) return
        importJob = viewModelScope.launch {
            try {
                val existing = playlistRepository.playlistByName(name)
                if (existing != null) {
                    _uiState.value = M3uUiState.NameConflict(
                        state.preview.copy(name = name, existingPlaylistId = existing.id),
                    )
                } else {
                    save(state.preview.copy(name = name, existingPlaylistId = null), ImportMode.NEW)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                failImport()
            }
        }
    }

    /** "cancel" in the preview, or "close" in [M3uUiState.NoSongs]. Writes nothing; returns to Idle. */
    fun onImportCancel() {
        if (importJob?.isActive == true) return
        _uiState.value = M3uUiState.Idle
    }

    /** "cancel" in the conflict dialog. Writes nothing; returns to [M3uUiState.Preview] with the same preview. */
    fun onConflictCancel() {
        val state = _uiState.value as? M3uUiState.NameConflict ?: return
        if (importJob?.isActive == true) return
        _uiState.value = M3uUiState.Preview(state.preview)
    }

    /**
     * "replace" in the conflict dialog: swaps the existing playlist's songs with `save(REPLACE)`, keeping its name and
     * pin. Emits [M3uMessage.Imported] and returns to Idle.
     */
    fun onReplaceClick() {
        val state = _uiState.value as? M3uUiState.NameConflict ?: return
        if (importJob?.isActive == true) return
        importJob = viewModelScope.launch {
            try {
                save(state.preview, ImportMode.REPLACE)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // E.g. the playlist was deleted between the preview and now (foreign-key failure, rolled back).
                failImport()
            }
        }
    }

    /**
     * "keep both" in the conflict dialog: saves as a new playlist named "<name> (2)", or "(3)", ... the first one no
     * playlist has. Emits [M3uMessage.Imported] with that name and returns to Idle.
     */
    fun onKeepBothClick() {
        val state = _uiState.value as? M3uUiState.NameConflict ?: return
        if (importJob?.isActive == true) return
        importJob = viewModelScope.launch {
            try {
                val base = state.preview.name
                var suffix = 2
                while (playlistRepository.playlistByName("$base ($suffix)") != null) suffix++
                save(state.preview.copy(name = "$base ($suffix)", existingPlaylistId = null), ImportMode.NEW)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                failImport()
            }
        }
    }

    /**
     * Export of playlist [playlistId] from its overflow sheet. An empty playlist emits [M3uMessage.PlaylistEmpty] and
     * requests no file. Otherwise [exportRequests] emits the suggested file name, and the id is remembered for
     * [onExportDestinationPicked].
     */
    fun onExportClick(playlistId: Long, playlistName: String) {
        viewModelScope.launch {
            try {
                if (playlistRepository.exportTracks(playlistId).isEmpty()) {
                    _messages.send(M3uMessage.PlaylistEmpty)
                } else {
                    pendingExportId = playlistId
                    _exportRequests.send(m3uExportFileName(playlistName))
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _messages.send(M3uMessage.ExportFailed)
            }
        }
    }

    /**
     * The system "save as" picker returned a destination. The playlist remembered by [onExportClick] is exported, and
     * the bytes go to [writeBytes] on [ioDispatcher]. Success emits [M3uMessage.Exported]. A failure in building or
     * writing emits [M3uMessage.ExportFailed].
     */
    fun onExportDestinationPicked(writeBytes: (ByteArray) -> Unit) {
        val playlistId = pendingExportId ?: return
        pendingExportId = null
        viewModelScope.launch {
            try {
                val count = playlistRepository.exportTracks(playlistId).size
                val bytes = exporter.export(playlistId)
                withContext(ioDispatcher) { writeBytes(bytes) }
                _messages.send(M3uMessage.Exported(songCount = count))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _messages.send(M3uMessage.ExportFailed)
            }
        }
    }

    /** Saves [preview] in [mode], then reports it and closes the dialogs. */
    private suspend fun save(preview: ImportPreview, mode: ImportMode) {
        importer.save(preview, mode)
        _messages.send(M3uMessage.Imported(songCount = preview.matched.size, playlistName = preview.name))
        _uiState.value = M3uUiState.Idle
    }

    private suspend fun failImport() {
        _messages.send(M3uMessage.ImportFailed)
        _uiState.value = M3uUiState.Idle
    }
}
