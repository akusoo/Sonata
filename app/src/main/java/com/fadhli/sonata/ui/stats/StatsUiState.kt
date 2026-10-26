package com.fadhli.sonata.ui.stats

import com.fadhli.sonata.data.stats.StatsRange
import com.fadhli.sonata.data.stats.StatsResult

// CONTRACT (i59-b). Each state carries its range so the range picker can show the choice while a query runs.

/** What the stats screen draws. */
sealed interface StatsUiState {

    /** The selected range is queried and has not answered yet (the existing loading treatment, with the picker). */
    data class Loading(val range: StatsRange) : StatsUiState

    /** The range has no counted listens: the picker stays and the empty state is shown ("no listens yet"). */
    data class Empty(val range: StatsRange) : StatsUiState

    /** The range has at least one counted listen; [stats] is the repository's numbers for it, unchanged. */
    data class Loaded(val range: StatsRange, val stats: StatsResult.Loaded) : StatsUiState
}
