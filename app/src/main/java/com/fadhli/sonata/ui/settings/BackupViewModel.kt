package com.fadhli.sonata.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.fadhli.sonata.data.backup.BackupPreview
import com.fadhli.sonata.data.backup.BackupPreviewResult
import com.fadhli.sonata.data.backup.BackupRestoreMode
import com.fadhli.sonata.data.backup.backupFileName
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
import java.time.LocalDate

/**
 * Owns the Settings backup flows (i99): "Create backup" (create) and "Restore backup" (restore). The system pickers are
 * driven from the UI, which passes the reads and writes in as lambdas; they run on [ioDispatcher]. The data layer
 * is behind [BackupActions], so this class holds no Android types and runs on the JVM.
 *
 * @param ioDispatcher where file reads and writes run. Tests pass the `MainDispatcherRule` dispatcher.
 * @param nowProvider today's date, for the suggested file name. Tests pin it.
 */
class BackupViewModel(
    private val actions: BackupActions,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val nowProvider: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    private val _uiState = MutableStateFlow<BackupUiState>(BackupUiState.Idle)

    /** The restore dialogs. Starts [BackupUiState.Idle]. */
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    private val _createRequests = Channel<String>(Channel.BUFFERED)

    /** One-shot requests to open the system "save as" picker, carrying the suggested file name. */
    val createRequests: Flow<String> = _createRequests.receiveAsFlow()

    private val _messages = Channel<BackupMessage>(Channel.BUFFERED)

    /** One-shot snackbar messages. Each value is delivered once. */
    val messages: Flow<BackupMessage> = _messages.receiveAsFlow()

    /** The running read or write, so a second tap while it runs does nothing. */
    private var job: Job? = null

    /** "Create backup" was pressed: asks for a place, suggesting today's file name. Builds nothing yet. */
    fun onCreateBackupClicked() {
        _createRequests.trySend(backupFileName(nowProvider()))
    }

    /**
     * The "save as" picker returned a place. The backup is built, then [write] stores the bytes (on [ioDispatcher]).
     * Success emits [BackupMessage.Exported]; a failure in building or writing emits [BackupMessage.ExportFailed].
     */
    fun onBackupDestinationPicked(write: (ByteArray) -> Unit) {
        viewModelScope.launch {
            try {
                val bytes = actions.export()
                withContext(ioDispatcher) { write(bytes) }
                _messages.send(BackupMessage.Exported)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _messages.send(BackupMessage.ExportFailed)
            }
        }
    }

    /**
     * "Restore backup" picked a file. [readBytes] runs on [ioDispatcher]; the file is then previewed and the state moves to
     * [BackupUiState.Preview]. A file that is not a readable backup emits [BackupMessage.PreviewFailed] with its
     * error; a file that cannot be read emits [BackupMessage.RestoreFailed]. Both return to Idle. Nothing is written.
     */
    fun onRestoreFilePicked(readBytes: () -> ByteArray) {
        _uiState.value = BackupUiState.Reading
        job = viewModelScope.launch {
            try {
                val bytes = withContext(ioDispatcher) { readBytes() }
                when (val result = actions.preview(bytes)) {
                    is BackupPreviewResult.Ready -> _uiState.value = BackupUiState.Preview(result.preview)
                    is BackupPreviewResult.Failed -> {
                        _uiState.value = BackupUiState.Idle
                        _messages.send(BackupMessage.PreviewFailed(result.error))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _uiState.value = BackupUiState.Idle
                _messages.send(BackupMessage.RestoreFailed)
            }
        }
    }

    /** "Merge" in the preview: applies the backup in merge mode at once. Does nothing without a preview. */
    fun onMergeClick() {
        val preview = (_uiState.value as? BackupUiState.Preview)?.preview ?: return
        apply(preview, BackupRestoreMode.MERGE)
    }

    /** "Replace" in the preview: asks for the confirmation first. Nothing is written by this press. */
    fun onReplaceClick() {
        val preview = (_uiState.value as? BackupUiState.Preview)?.preview ?: return
        _uiState.value = BackupUiState.ConfirmReplace(preview)
    }

    /** The confirmation of "Replace": applies the backup in replace mode. Only valid from [BackupUiState.ConfirmReplace]. */
    fun onReplaceConfirm() {
        val preview = (_uiState.value as? BackupUiState.ConfirmReplace)?.preview ?: return
        apply(preview, BackupRestoreMode.REPLACE)
    }

    /** "Cancel" in the preview or the replace confirmation. Writes nothing; returns to Idle. */
    fun onRestoreCancel() {
        when (_uiState.value) {
            is BackupUiState.Preview, is BackupUiState.ConfirmReplace -> _uiState.value = BackupUiState.Idle
            else -> Unit
        }
    }

    private fun apply(preview: BackupPreview, mode: BackupRestoreMode) {
        if (job?.isActive == true) return
        _uiState.value = BackupUiState.Restoring
        job = viewModelScope.launch {
            try {
                actions.apply(preview, mode)
                _uiState.value = BackupUiState.Idle
                _messages.send(BackupMessage.Restored(mode))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // The data layer rolls its transaction back, so nothing was changed.
                _uiState.value = BackupUiState.Idle
                _messages.send(BackupMessage.RestoreFailed)
            }
        }
    }
}
