package com.fadhli.sonata.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What the license text sub-screen draws (i15-b). */
sealed interface LicenseTextUiState {
    /** The raw resource is being read off the main thread. */
    data object Loading : LicenseTextUiState

    data class Loaded(val text: String) : LicenseTextUiState

    /** [licenseKey] has no bundled text (the drift guard makes this a build-time mistake, not a user state). */
    data object Missing : LicenseTextUiState
}

/**
 * Reads one license text (i15-b) lazily, when its sub-screen opens. [readRaw] is the only place that touches
 * resources: production passes the application's `openRawResource(id)` read, so no Context lives here. The read
 * runs on [ioDispatcher]; the state starts as Loading and never blocks composition.
 */
class LicenseTextViewModel(
    licenseKey: String,
    private val readRaw: (Int) -> String,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : ViewModel() {

    private val _uiState = MutableStateFlow<LicenseTextUiState>(LicenseTextUiState.Loading)
    val uiState: StateFlow<LicenseTextUiState> = _uiState.asStateFlow()

    init {
        val resId = OpenSourceLicenses.licenseTextResId(licenseKey)
        if (resId == null) {
            _uiState.value = LicenseTextUiState.Missing
        } else {
            viewModelScope.launch {
                val text = withContext(ioDispatcher) { readRaw(resId) }
                _uiState.value = LicenseTextUiState.Loaded(text)
            }
        }
    }

    class Factory(
        private val licenseKey: String,
        private val readRaw: (Int) -> String,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return LicenseTextViewModel(licenseKey, readRaw) as T
        }
    }
}
