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
import com.fadhli.sonata.ui.common.PrimaryButton
import com.fadhli.sonata.ui.common.UnderlineButton
import com.fadhli.sonata.ui.icons.SonataIcons
import com.fadhli.sonata.ui.common.UnderlineButtonStyle
import com.fadhli.sonata.ui.theme.Archivo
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

/** The line under a detail title (the album's artist): Archivo SemiBold, a name, not data. */
internal val DetailSubtitleStyle = TextStyle(
    fontFamily = Archivo,
    fontWeight = FontWeight.SemiBold,
    fontSize = 17.sp,
)

/** The `N tracks · Mm Ss` style meta line. */
internal val DetailMetaStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 10.5.sp,
)

/**
 * `play all` (solid underline) and `shuffle` (dashed, the design's "Dashed" =
 * this codebase's Muted style). No favorite heart. [onMoreClick], when given,
 * adds a `more` link after them (the album's cover actions, i116-c); the
 * artist and genre screens pass nothing and get no overflow.
 */
@Composable
internal fun DetailActions(
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
    onMoreClick: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            // The filled Play all button's edge sits on the 22dp margin; Shuffle's link text follows it.
            .padding(start = SCREEN_SIDE_PADDING),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PrimaryButton(
            text = stringResource(R.string.detail_play_all),
            onClick = onPlayAll,
            leadingIcon = SonataIcons.Play,
        )
        UnderlineButton(
            text = stringResource(R.string.detail_shuffle),
            onClick = onShuffle,
            style = UnderlineButtonStyle.Muted,
        )
        if (onMoreClick != null) {
            UnderlineButton(
                text = stringResource(R.string.album_detail_more_link),
                onClick = onMoreClick,
                style = UnderlineButtonStyle.Muted,
                contentDescription = stringResource(R.string.album_detail_more_content_description),
            )
        }
    }
}
