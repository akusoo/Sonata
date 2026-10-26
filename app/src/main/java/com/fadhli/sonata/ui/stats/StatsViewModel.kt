package com.fadhli.sonata.ui.stats

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import com.fadhli.sonata.data.stats.StatsRange
import com.fadhli.sonata.data.stats.StatsRepository
import com.fadhli.sonata.data.stats.StatsResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** Drives [StatsUiState] for the stats ("edition") screen (i59-b). */
class StatsViewModel(
    private val statsRepository: StatsRepository,
) : ViewModel() {

    // The range choice lives for the life of the screen only (not saved). MutableStateFlow ignores a set to an
    // equal value, so selecting the range that is already chosen changes nothing and queries nothing new.
    private val selectedRange = MutableStateFlow(StatsRange.MONTH)

    /**
     * The selected range is flatMapLatest'ed into the repository's numbers: switching shows `Loading(range)` first
     * and cancels the range that was left, so a late answer from it can never replace the new one. StateFlow
     * conflation drops an identical re-emission (the listen tracker's progress writes re-trigger the query).
     */
    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<StatsUiState> = selectedRange
        .flatMapLatest { range ->
            flow {
                emit(StatsUiState.Loading(range))
                emitAll(
                    statsRepository.stats(range).map { result ->
                        when (result) {
                            is StatsResult.Loaded -> StatsUiState.Loaded(range, result)
                            StatsResult.Empty -> StatsUiState.Empty(range)
                        }
                    },
                )
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = StatsUiState.Loading(StatsRange.MONTH),
        )

    fun onRangeSelected(range: StatsRange) {
        selectedRange.value = range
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
