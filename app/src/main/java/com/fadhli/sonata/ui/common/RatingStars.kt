package com.fadhli.sonata.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.data.rating.RatingRules
import com.fadhli.sonata.ui.icons.SonataIcons
import com.fadhli.sonata.ui.theme.JetBrainsMono

private val LabelStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 13.sp,
)

/** One star's touch target: 48dp, the minimum for every control in a sheet. */
private val STAR_TARGET = 48.dp

/** The star glyph inside its target: 24dp, the same grid as the other icons. */
private val STAR_GLYPH = 24.dp

/** Where the 2dp accent line sits under the stars: 8dp above the bottom of the 48dp target, just under the glyphs. */
private val STAR_LINE_INSET = 8.dp

/**
 * The 1 to 5 star rating row (i66-a): a `rating` label, then five 48dp star targets, filled up to [rating] and
 * outlined after it, all in ink. The filled run is underlined with a 2dp `primary` (accentStrong) line, the only
 * accent here; there is no Material RatingBar and no clipping.
 *
 * Tapping star N calls [onRate] with N; the caller decides what that means (the repository clears the rating
 * when N is already the rating). [rating] null means not rated: every star is outlined and there is no line.
 *
 * TalkBack: the label reads the whole state ("rating 3 of 5" or "not rated") as one stop; each star is its own
 * button stop ("rate 3 of 5"), and the star that is already the rating adds the hint "clear rating".
 *
 * The label never wraps: it is one line at its natural width, and the stars keep their full 240dp. [labelIndent]
 * pushes the label in to line up with a sheet's action labels, but only when the label still fits beside the
 * stars with that indent. On a 360dp phone at font scale 1.3 it does not fit, so the label sits at the 22dp margin
 * instead of wrapping or running into the stars.
 */
@Composable
fun RatingStars(
    rating: Int?,
    onRate: (Int) -> Unit,
    modifier: Modifier = Modifier,
    labelIndent: Dp = 0.dp,
) {
    val stateDescription = if (rating != null) {
        stringResource(R.string.sheet_rating_state_rated, rating, RatingRules.MAX_STARS)
    } else {
        stringResource(R.string.sheet_rating_state_unrated)
    }
    val accent = MaterialTheme.colorScheme.primary
    Layout(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = STAR_TARGET),
        content = {
            Text(
                text = stringResource(R.string.sheet_rating_label),
                style = LabelStyle,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.semantics { contentDescription = stateDescription },
            )
            Row(
                modifier = Modifier.drawBehind {
                    val current = rating ?: return@drawBehind
                    val stroke = 2.dp.toPx()
                    // From the left edge of the first glyph to the right edge of the last filled glyph.
                    val left = (STAR_TARGET - STAR_GLYPH).toPx() / 2
                    val right = current * STAR_TARGET.toPx() - left
                    val y = size.height - STAR_LINE_INSET.toPx()
                    drawLine(color = accent, start = Offset(left, y), end = Offset(right, y), strokeWidth = stroke)
                },
            ) {
                for (star in RatingRules.MIN_STARS..RatingRules.MAX_STARS) {
                    StarTarget(
                        star = star,
                        filled = rating != null && star <= rating,
                        clearsOnTap = star == rating,
                        onRate = onRate,
                    )
                }
            }
        },
    ) { measurables, constraints ->
        val labelMeasurable = measurables[0]
        val starsMeasurable = measurables[1]
        val sidePx = SCREEN_SIDE_PADDING.roundToPx()
        val indentPx = labelIndent.roundToPx()

        val stars = starsMeasurable.measure(Constraints(maxWidth = constraints.maxWidth))
        // The room the label has once the side padding and the stars are taken out of the row.
        val room = constraints.maxWidth - 2 * sidePx - stars.width
        val naturalLabelWidth = labelMeasurable.maxIntrinsicWidth(constraints.maxHeight)
        val indent = if (naturalLabelWidth + indentPx <= room) indentPx else 0
        val label = labelMeasurable.measure(
            Constraints(maxWidth = (room - indent).coerceAtLeast(0), maxHeight = constraints.maxHeight),
        )

        val height = maxOf(constraints.minHeight, label.height, stars.height)
        layout(constraints.maxWidth, height) {
            // placeRelative keeps the label on the start side and the stars on the end side in right-to-left too.
            label.placeRelative(x = sidePx + indent, y = (height - label.height) / 2)
            stars.placeRelative(x = constraints.maxWidth - sidePx - stars.width, y = (height - stars.height) / 2)
        }
    }
}

@Composable
private fun StarTarget(
    star: Int,
    filled: Boolean,
    clearsOnTap: Boolean,
    onRate: (Int) -> Unit,
) {
    val description = stringResource(R.string.sheet_rating_star_content_description, star, RatingRules.MAX_STARS)
    val clearHint = if (clearsOnTap) stringResource(R.string.sheet_rating_clear_action) else null
    Box(
        modifier = Modifier
            .size(STAR_TARGET)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = rememberPressStamp(),
                role = Role.Button,
                onClickLabel = clearHint,
                onClick = { onRate(star) },
            )
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = if (filled) SonataIcons.StarFilled else SonataIcons.StarOutline,
            // The target carries the TalkBack name; the glyph is decoration.
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.size(STAR_GLYPH),
        )
    }
}
