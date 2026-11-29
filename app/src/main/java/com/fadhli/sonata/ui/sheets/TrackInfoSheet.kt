package com.fadhli.sonata.ui.sheets

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import com.fadhli.sonata.ui.theme.SonataData
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.library.TrackDetails
import com.fadhli.sonata.ui.common.LoadingIndicator
import com.fadhli.sonata.ui.common.RatingStars
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.UnderlineButton
import com.fadhli.sonata.ui.common.UnderlineButtonStyle
import com.fadhli.sonata.ui.theme.JetBrainsMono
import androidx.compose.ui.graphics.Color
import com.fadhli.sonata.ui.theme.LocalSonataExtraColors

@StringRes
private fun TrackInfoField.labelRes(): Int = when (this) {
    TrackInfoField.FORMAT -> R.string.sheet_info_format
    TrackInfoField.BITRATE -> R.string.sheet_info_bitrate
    TrackInfoField.SAMPLE_RATE -> R.string.sheet_info_sample_rate
    TrackInfoField.SIZE -> R.string.sheet_info_size
    TrackInfoField.ADDED -> R.string.sheet_info_added
    TrackInfoField.PATH -> R.string.sheet_info_path
}

/**
 * SHEET / TRACK INFO: the title, the rating row and a small ledger from [details] (read on demand by
 * `TrackDetailsReader`; null while it is still reading). Each ledger row is the label in the UI face at the left
 * and the value in the data face at the right, with a dashed divider; the Path value is long, so it sits under
 * its label. Rows the reader could not fill are left out (see [buildTrackInfo]); the codec hero line of the
 * earlier design is not shown any more (the board has none; the Format row says the same). Key and BPM have no
 * data source in this app. Each ledger row is one merged TalkBack stop ("format, MP3").
 *
 * The rating row (i66-a) sits under the title, above the 2dp ink rule and the ledger. While the file is still being
 * read the loading caption sits under the rule instead. A star tap calls [onRate] and leaves the sheet open.
 */
@Composable
fun TrackInfoSheet(
    details: TrackDetails?,
    rating: Int?,
    onRate: (star: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val info = details?.let { buildTrackInfo(it) }
    val dividerColor = MaterialTheme.colorScheme.onBackground.copy(alpha = DIVIDER_ALPHA)
    BottomSheetFrame(onDismiss = onDismiss) {
        SheetTitle(stringResource(R.string.sheet_track_info_title))
        RatingStars(rating = rating, onRate = onRate)
        SheetRule()
        if (info == null) {
            LoadingIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                caption = stringResource(R.string.sheet_track_info_loading),
            )
        } else {
            info.rows.forEach { row ->
                LedgerLine(
                    label = stringResource(row.field.labelRes()),
                    value = row.value,
                    stacked = row.field == TrackInfoField.PATH,
                    modifier = Modifier.dashedDividerBelow(dividerColor, show = true),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // UnderlineButton pads its label by 8dp; pull back so the text sits on the 22dp margin.
                .padding(horizontal = SCREEN_SIDE_PADDING - 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.End,
        ) {
            UnderlineButton(
                text = stringResource(R.string.sheet_close),
                onClick = onDismiss,
                style = UnderlineButtonStyle.Neutral,
            )
        }
    }
}

/** One label / value line, at least 48dp tall. [stacked] puts the value under the label (a long path wraps). */
@Composable
private fun LedgerLine(label: String, value: String, stacked: Boolean, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val labelStyle = MaterialTheme.typography.bodyLarge
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(horizontal = SCREEN_SIDE_PADDING, vertical = 12.dp)
            .semantics(mergeDescendants = true) {},
        contentAlignment = Alignment.CenterStart,
    ) {
        if (stacked) {
            Column {
                Text(text = label, style = labelStyle, color = colors.onBackground)
                Text(text = value, style = SonataData, color = colors.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(text = label, style = labelStyle, color = colors.onBackground, modifier = Modifier.weight(1f))
                Text(
                    text = value,
                    style = SonataData,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(2f),
                )
            }
        }
    }
}
