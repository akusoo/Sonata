package com.fadhli.sonata.ui.sheets

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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

private val HeroStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 14.sp,
)

private val LabelStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 10.5.sp,
)

private val ValueStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 11.sp,
)

private val LABEL_COLUMN_WIDTH = 96.dp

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
 * SHEET / TRACK INFO: the file's format line and a small ledger, from [details] (read on demand by
 * `TrackDetailsReader`; null while it is still reading). The hero line is the codec, bitrate and sample rate
 * that are known, with a 2dp accent underline; rows the reader could not fill are left out (see
 * [buildTrackInfo]). Key and BPM from the design sample have no data source in this app and are not shown.
 * Each ledger row is one merged TalkBack stop ("format, MP3").
 *
 * The rating row (i66-a) sits under the hero line, above the ledger. While the file is still being read it sits
 * under the loading caption instead, and moves up once the details arrive. A star tap calls [onRate] and leaves
 * the sheet open.
 */
@Composable
fun TrackInfoSheet(
    details: TrackDetails?,
    rating: Int?,
    onRate: (star: Int) -> Unit,
    onDismiss: () -> Unit,
) {
    val info = details?.let { buildTrackInfo(it) }
    BottomSheetFrame(onDismiss = onDismiss) {
        SheetTitle(stringResource(R.string.sheet_track_info_title))
        SheetRule()
        if (info == null) {
            LoadingIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp),
                caption = stringResource(R.string.sheet_track_info_loading),
            )
        } else {
            info.hero?.let { hero -> HeroLine(hero) }
        }
        RatingStars(rating = rating, onRate = onRate)
        if (info != null) {
            Column(modifier = Modifier.padding(horizontal = SCREEN_SIDE_PADDING, vertical = 8.dp)) {
                info.rows.forEach { row -> LedgerLine(label = stringResource(row.field.labelRes()), value = row.value) }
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
                style = UnderlineButtonStyle.Muted,
            )
        }
    }
}

@Composable
private fun HeroLine(hero: String) {
    val shock = LocalSonataExtraColors.current.shock
    Text(
        text = hero,
        style = HeroStyle,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = Modifier
            .padding(horizontal = SCREEN_SIDE_PADDING, vertical = 16.dp)
            .drawBehind {
                val stroke = 2.dp.toPx()
                drawLine(
                    color = shock,
                    start = Offset(0f, size.height - stroke / 2),
                    end = Offset(size.width, size.height - stroke / 2),
                    strokeWidth = stroke,
                )
            }
            .padding(bottom = 4.dp),
    )
}

/** One label / value line; the value wraps (a long path takes two lines) while the label stays put. */
@Composable
private fun LedgerLine(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .semantics(mergeDescendants = true) {},
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            text = label,
            style = LabelStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(LABEL_COLUMN_WIDTH),
        )
        Text(
            text = value,
            style = ValueStyle,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
        )
    }
}
