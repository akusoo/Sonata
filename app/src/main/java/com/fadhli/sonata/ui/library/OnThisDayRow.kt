package com.fadhli.sonata.ui.library

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fadhli.sonata.R
import com.fadhli.sonata.data.model.Track
import java.time.LocalDate

private val MONTH_NAMES = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec")

/** The date at the right of the strip's label (PLibrary board): the day unpadded, then the English three-letter month, e.g. "16 Nov". */
internal fun onThisDayDateLabel(date: LocalDate): String = "${date.dayOfMonth} ${MONTH_NAMES[date.monthValue - 1]}"

/**
 * The "on this day" strip is hidden when there is nothing to show, and while the favorites-only filter or a minimum
 * rating is on, for the same reason as [showsMostPlayedRow]: the strip is not filtered, so showing it would
 * contradict the filter.
 */
internal fun showsOnThisDayRow(onThisDay: List<Track>, favoritesOnly: Boolean, minRating: Int?): Boolean =
    onThisDay.isNotEmpty() && !favoritesOnly && minRating == null

/**
 * The "on this day" strip (i57), under the "most played" strip on the Tracks tab: songs listened to around today's
 * date in earlier years. Same tiles as [MostPlayedRow]; TalkBack reads each tile as its title and artist. The
 * caller only composes it when [showsOnThisDayRow] says so, so an empty list draws nothing here.
 */
@Composable
internal fun OnThisDayRow(
    tracks: List<Track>,
    onTrackClick: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    /** The date shown at the right of the label, from [onThisDayDateLabel]; null shows none. */
    dateLabel: String? = null,
) {
    val tileFormat = stringResource(R.string.library_strip_tile_description)
    TrackStrip(
        title = stringResource(R.string.library_on_this_day_label),
        tracks = tracks,
        onTrackClick = onTrackClick,
        modifier = modifier,
        tileDescription = { track -> tileFormat.format(track.title, track.artist) },
        // The release year, under each tile in the data face (PLibrary board). Tracks without one show no year.
        tileSecondary = { track -> track.year?.toString() },
        headerTrailing = dateLabel,
    )
}
