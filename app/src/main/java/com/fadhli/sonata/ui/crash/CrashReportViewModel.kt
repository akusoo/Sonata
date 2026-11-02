package com.fadhli.sonata.ui.crash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.fadhli.sonata.data.crash.CrashReportStore
import java.io.IOException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Drives the "Sonata stopped unexpectedly" dialog (i97-b).
 *
 * [load] reads the one stored report on [ioDispatcher] and deletes its file at once, so the dialog never comes back
 * even if the app dies while it is open. The text lives only in [report] (this ViewModel survives rotation; it is not
 * written to saved instance state, since it can be 32 KB). [onDismiss] clears it. The constructor does not load by
 * itself: the screen calls [load] once when it starts.
 */
class CrashReportViewModel(
    private val store: CrashReportStore,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    private val _report = MutableStateFlow<String?>(null)

    /** The report to show, or null when there is nothing to show. */
    val report: StateFlow<String?> = _report.asStateFlow()

    private var requested = false

    /**
     * Calls [load] the first time only. The flag lives here, not in saved state: this ViewModel survives rotation
     * (so the second composition must not read again) but not process death (a fresh start must read).
     */
    fun loadOnce() {
        if (requested) return
        requested = true
        load()
    }

    /**
     * Reads the stored report (if any), deletes its file, and exposes its text. A read that fails (an unreadable file)
     * exposes nothing rather than crashing the app that is trying to report a crash.
     */
    fun load() {
        viewModelScope.launch {
            val text = withContext(ioDispatcher) {
                try {
                    store.read()?.also { store.delete() }
                } catch (e: IOException) {
                    null
                }
            }
            _report.value = text
        }
    }

    /** The user closed the dialog: forget the text. The file was already deleted by [load]. */
    fun onDismiss() {
        _report.value = null
    }

    class Factory(
        private val store: CrashReportStore,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return CrashReportViewModel(store) as T
        }
    }
}
