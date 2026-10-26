package com.fadhli.sonata.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.CreationExtras
import com.fadhli.sonata.data.stats.StatsRange
import com.fadhli.sonata.data.stats.StatsRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

// CONTRACT STUB (i59-b, tests first). The body is a placeholder: the state never leaves Loading(MONTH) and selecting a
// range does nothing, so the tests fail on assertions. Intended shape (see StatsViewModelTest): the selected range is
// a MutableStateFlow (default MONTH, held in the ViewModel only, not saved); uiState is that range flatMapLatest'ed
// into statsRepository.stats(range), mapped to Empty / Loaded (both carrying the range), starting at Loading(range)
// and exposed as a StateFlow on viewModelScope. onRangeSelected(range) sets the range; selecting the current range
// changes nothing.

/** Drives [StatsUiState] for the stats ("edition") screen (i59-b). */
class StatsViewModel(
    private val statsRepository: StatsRepository,
) : ViewModel() {

    /** Stub: never changes. */
    val uiState: StateFlow<StatsUiState> =
        MutableStateFlow<StatsUiState>(StatsUiState.Loading(StatsRange.MONTH)).asStateFlow()

    /** Stub: ignores the choice. */
    fun onRangeSelected(range: StatsRange) {
        // Intentionally empty until the implementation lands.
    }

    class Factory(
        private val statsRepository: StatsRepository,
    ) : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: Class<T>, extras: CreationExtras): T {
            @Suppress("UNCHECKED_CAST")
            return StatsViewModel(statsRepository) as T
        }
    }
}
