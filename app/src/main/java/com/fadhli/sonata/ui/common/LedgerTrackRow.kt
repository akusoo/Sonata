package com.fadhli.sonata.ui.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.theme.SonataData
import com.fadhli.sonata.data.model.Track
import com.fadhli.sonata.ui.icons.SonataIcons
import java.util.Locale

/** The song row's height: 48dp art with 12dp above and below. */
private val ROW_HEIGHT = 72.dp

/**
 * The one track row of the app (Library's Tracks tab and Search's Songs): a 72dp [LedgerRow] with 48dp art, the
 * name (titleMedium) and artist (bodyMedium, ink-soft), then (for a favorite) the [FavoriteMark], the duration
 * (SonataData) and the overflow button, which opens the track overflow sheet (favoriting lives in that sheet).
 * The whole row plays; the overflow is a separate 48dp button.
 *
 * [isCurrent] marks the playing song: a live [EqualizerBars] after the name, animated while [isPlaying].
 */
@Composable
fun LedgerTrackRow(
    track: Track,
    showDivider: Boolean,
    onClick: () -> Unit,
    onOverflowClick: () -> Unit,
    isFavorite: Boolean = false,
    isCurrent: Boolean = false,
    isPlaying: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val equalizer: (@Composable () -> Unit)? = if (isCurrent) {
        { EqualizerBars(isPlaying = isPlaying, height = 14.dp) }
    } else {
        null
    }
    LedgerRow(
        title = track.title,
        secondary = track.artist,
        onClick = onClick,
        showDivider = showDivider,
        modifier = modifier.heightIn(min = ROW_HEIGHT),
        titleSuffix = equalizer,
        leading = {
            AlbumArt(
                contentUri = track.contentUri,
                shapeKey = track.id,
                cellSize = ROW_ART_CELL,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
            )
        },
        trailing = {
            // Nudged 12dp right, the same as the sort icon in the sub-tab row (SortIconButton): a 48dp
            // IconButton centres its 24dp glyph, so the glyph's right edge sits ~12dp inside the
            // target. The nudge puts the glyphs (not just the touch targets) on the 22dp margin, in
            // line with the sort icon above. The whole cluster moves together; the targets stay 48dp.
            Row(
                modifier = Modifier.offset(x = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isFavorite) FavoriteMark()
                Text(
                    text = formatDuration(track.durationMs),
                    style = SonataData,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TrackOverflowButton(title = track.title, onClick = onOverflowClick)
            }
        },
    )
}

/** The row's `⋯` button: opens the track overflow sheet (play next, queue, playlist, favorite, album, artist, info). */
@Composable
private fun TrackOverflowButton(
    title: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            imageVector = SonataIcons.Kebab,
            // Names the track, so TalkBack users can tell one row's button from the next.
            contentDescription = stringResource(R.string.track_overflow_named_content_description, title),
        )
    }
}

/** Formats duration in milliseconds as "m:ss" (e.g., "3:45"). */
private fun formatDuration(durationMs: Long): String {
    val totalSeconds = durationMs / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    // Locale.US explicitly: %d can render non-ASCII digit glyphs under some default locales, which would
    // visibly break an m:ss duration display.
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
