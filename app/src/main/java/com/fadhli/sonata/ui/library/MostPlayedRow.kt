package com.fadhli.sonata.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Track

/**
 * The quick-access strip is hidden when there is nothing to show (no play data yet, or every
 * counted track has left the library) and while the favorites-only filter or a minimum rating
 * (i66-b) is on: the strip is not filtered, so showing it would contradict the filter.
 */
internal fun showsMostPlayedRow(mostPlayed: List<Track>, favoritesOnly: Boolean, minRating: Int?): Boolean =
    mostPlayed.isNotEmpty() && !favoritesOnly && minRating == null

/**
 * A horizontal strip at the top of the Tracks tab: a "most played" [SectionHeader], then up to 10
 * square torn art tiles, each with a one-line title. [onTrackClick] gets the tile's index in
 * [tracks]; the caller plays [tracks] as the queue from there.
 */
@Composable
internal fun MostPlayedRow(
    tracks: List<Track>,
    onTrackClick: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    TrackStrip(
        title = stringResource(R.string.library_most_played_label),
        tracks = tracks,
        onTrackClick = onTrackClick,
        modifier = modifier,
    )
}
