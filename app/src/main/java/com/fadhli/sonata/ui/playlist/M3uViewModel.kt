package com.fadhli.sonata.ui.playlist

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.fadhli.sonata.data.m3u.M3uExporter
import com.fadhli.sonata.data.m3u.M3uImporter
import com.fadhli.sonata.data.playlist.PlaylistRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Owns the M3U import and export flows of i55-b: the import preview, name-conflict and not-found state, and the
 * one-shot messages for the snackbar (see [M3uMessage]). The dialogs and the system file pickers are driven from
 * the UI; this class holds no Android types, so it runs on the JVM.
 *
 * CONTRACT STUB (i55-b tests first). The implementer fills in every member; signatures are the contract.
 *
 * @param ioDispatcher where file reads and writes run. Tests pass the `MainDispatcherRule` dispatcher.
 */
class M3uViewModel(
    private val importer: M3uImporter,
    private val exporter: M3uExporter,
    private val playlistRepository: PlaylistRepository,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    /** The import dialog state. Starts [M3uUiState.Idle]. */
    val uiState: StateFlow<M3uUiState>
        get() = TODO("i55-b")

    /** One-shot snackbar messages. Each value is delivered once. */
    val messages: Flow<M3uMessage>
        get() = TODO("i55-b")

    /**
     * One-shot requests to open the system "save as" picker. The value is the suggested file name, as
     * [com.fadhli.sonata.data.m3u.m3uExportFileName] builds it.
     */
    val exportRequests: Flow<String>
        get() = TODO("i55-b")

    /** The import name text field. Snapshot state: it updates synchronously with [onNameChange]. */
    val nameText: String
        get() = TODO("i55-b")

    /** The import name changed. */
    fun onNameChange(value: String): Unit = TODO("i55-b")

    /**
     * A file was picked for import. [readBytes] runs on [ioDispatcher]. Then the file is previewed, and the state
     * moves to [M3uUiState.Preview] (or [M3uUiState.NoSongs] when no song matched). [nameText] takes the
     * preview's name. A read or preview failure emits [M3uMessage.ImportFailed] and returns to Idle.
     */
    fun onImportFilePicked(fileName: String, readBytes: () -> ByteArray): Unit = TODO("i55-b")

    /**
     * "import" was pressed in [M3uUiState.Preview]. A blank [nameText] does nothing. If a playlist already has the
     * trimmed name, the state moves to [M3uUiState.NameConflict] and nothing is written. Otherwise the playlist is
     * saved as new, then [M3uMessage.Imported] is emitted and the state returns to Idle.
     */
    fun onImportClick(): Unit = TODO("i55-b")

    /** "cancel" in the preview, or "close" in [M3uUiState.NoSongs]. Writes nothing; returns to Idle. */
    fun onImportCancel(): Unit = TODO("i55-b")

    /** "cancel" in the conflict dialog. Writes nothing; returns to [M3uUiState.Preview] with the same preview. */
    fun onConflictCancel(): Unit = TODO("i55-b")

    /**
     * "replace" in the conflict dialog: swaps the existing playlist's songs with `save(REPLACE)`, keeping its name and
     * pin. Emits [M3uMessage.Imported] and returns to Idle.
     */
    fun onReplaceClick(): Unit = TODO("i55-b")

    /**
     * "keep both" in the conflict dialog: saves as a new playlist named "<name> (2)", or "(3)", ... the first one no
     * playlist has. Emits [M3uMessage.Imported] with that name and returns to Idle.
     */
    fun onKeepBothClick(): Unit = TODO("i55-b")

    /**
     * Export of playlist [playlistId] from its overflow sheet. An empty playlist emits [M3uMessage.PlaylistEmpty] and
     * requests no file. Otherwise [exportRequests] emits the suggested file name, and the id is remembered for
     * [onExportDestinationPicked].
     */
    fun onExportClick(playlistId: Long, playlistName: String): Unit = TODO("i55-b")

    /**
     * The system "save as" picker returned a destination. The playlist remembered by [onExportClick] is exported, and
     * the bytes go to [writeBytes] on [ioDispatcher]. Success emits [M3uMessage.Exported]. A failure in building or
     * writing emits [M3uMessage.ExportFailed].
     */
    fun onExportDestinationPicked(writeBytes: (ByteArray) -> Unit): Unit = TODO("i55-b")
}
