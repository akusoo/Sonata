package com.fadhli.sonata.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.UnderlineButton
import com.fadhli.sonata.ui.common.UnderlineButtonStyle
import com.fadhli.sonata.ui.theme.ArchivoBlack
import com.fadhli.sonata.ui.theme.JetBrainsMono

/** The big Archivo title of a detail header (album title, artist name), drawn uppercase. */
internal val DetailTitleStyle = TextStyle(
    fontFamily = ArchivoBlack,
    fontWeight = FontWeight.Black,
    fontSize = 24.sp,
    lineHeight = 24.sp,
    textAlign = TextAlign.Start,
)

/** The line under a detail title (the album's artist). */
internal val DetailSubtitleStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 12.5.sp,
)

/** The `N tracks · Mm Ss` style meta line. */
internal val DetailMetaStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 10.5.sp,
)

/**
 * `play all` (solid underline) and `shuffle` (dashed, the design's "Dashed" =
 * this codebase's Muted style). No favorite heart and no overflow: favoriting
 * is per track in the data model, and album/artist overflow sheets are not in
 * the screen plan.
 */
@Composable
internal fun DetailActions(
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            // UnderlineButton pads its label by 8dp; pull back so the text starts at the 22dp margin.
            .padding(start = SCREEN_SIDE_PADDING - 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UnderlineButton(
            text = stringResource(R.string.detail_play_all),
            onClick = onPlayAll,
            style = UnderlineButtonStyle.Neutral,
        )
        UnderlineButton(
            text = stringResource(R.string.detail_shuffle),
            onClick = onShuffle,
            style = UnderlineButtonStyle.Muted,
        )
    }
}
