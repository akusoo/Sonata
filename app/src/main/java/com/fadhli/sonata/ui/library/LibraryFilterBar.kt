package com.fadhli.sonata.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.rememberPressStamp
import com.fadhli.sonata.ui.common.UnderlineButton
import com.fadhli.sonata.ui.common.UnderlineButtonStyle
import com.fadhli.sonata.ui.icons.SonataIcons
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.SonataTheme

private val SortLineStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 10.5.sp,
)

private val FavoritesOnlyStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 10.5.sp,
)

/**
 * The Tracks tab's sort / filter entry point; both pieces open the Sort & Filter sheet
 * (`ui/sheets/SortFilterSheet`, hosted by [LibraryScreen]). Two pieces, shown one at a time
 * (see [showEntryLine]):
 *
 * - Nothing active: [SortIconButton], placed by the caller on the SAME row as the
 *   sub-tabs (right aligned), so there is no separate row for it.
 * - Something active: [LibraryFilterLine] on its own row under the sub-tabs.
 *
 * Both open the same sheet: the five sort fields, the direction and a "favorites only"
 * toggle, so filtering stays reachable now that the always-visible chip is gone.
 */

/**
 * The 48dp sort icon for the sub-tab row. The IconButton is a 48dp target with a
 * [SORT_ICON_SIZE] (18dp, to sit with the 12sp tab labels) icon centred in it; it is
 * nudged into the row's end padding so the icon's right edge lines up with the 22dp
 * margin (the inset is `(48 - glyph) / 2`, so it follows the glyph size), and down so
 * the icon centres on the
 * tab labels (which sit at the bottom of their 48dp boxes) rather than on the box.
 */
/** The sort glyph, shrunk from the 24dp default to read at the scale of the 12sp sub-tab labels. The touch target stays 48dp. */
internal val SORT_ICON_SIZE = 18.dp

@Composable
internal fun SortIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.offset(x = (48.dp - SORT_ICON_SIZE) / 2, y = 6.dp)) {
        IconButton(onClick = onClick) {
            Icon(
                imageVector = SonataIcons.Sort,
                contentDescription = stringResource(R.string.library_sort_content_description),
                modifier = Modifier.size(SORT_ICON_SIZE),
            )
        }
    }
}

/**
 * The active state: the line `sort: <field> <direction>` on the left (it opens the
 * sheet), and with the favorites filter on also `FAVORITES ONLY`, and with a minimum
 * rating set (i66-b) `MIN RATING 3+` (both accentStrong underlined: they are active-filter
 * indicators, like the sheet's selected option). A `clear` link at the right turns only the
 * favorites filter off, never the sort; the minimum rating is changed from the sheet.
 */
@Composable
internal fun LibraryFilterLine(
    sortOrder: SortOrder,
    sortDirection: SortDirection,
    favoritesOnly: Boolean,
    onOpenSort: () -> Unit,
    onFavoritesOnlyChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    /** The minimum-rating filter (i66-b): null when off, otherwise 1 to 5 stars. */
    minRating: Int? = null,
) {
    val indicator = sortIndicatorSpec(sortOrder, sortDirection)
    val field = stringResource(indicator.fieldRes)
    val direction = stringResource(indicator.directionRes)
    val lineDescription = stringResource(R.string.library_sort_line_content_description, field, direction)
    val stamp = rememberPressStamp()
    val underlineColor = MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = SCREEN_SIDE_PADDING),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // weight(fill = false): the line shrinks (and ellipsizes) before `clear` can be squeezed
        // below its 48dp target; "sort: date added newest first" plus FAVORITES ONLY and
        // `clear` does not fit on a 360dp screen otherwise.
        Box(modifier = Modifier.weight(1f, fill = false)) {
            Box(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .widthIn(min = 48.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = stamp,
                        role = Role.Button,
                        onClick = onOpenSort,
                    )
                    .semantics { contentDescription = lineDescription },
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    text = stringResource(R.string.library_sort_line, field, direction),
                    style = SortLineStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clearAndSetSemantics {},
                )
            }
        }
        if (minRating != null) {
            val label = stringResource(R.string.library_min_rating_line, minRating)
            val description = stringResource(R.string.library_min_rating_line_content_description, minRating)
            Text(
                text = label.uppercase(),
                style = FavoritesOnlyStyle,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    // TalkBack reads "minimum rating 3 of 5", not the all-caps short form.
                    .clearAndSetSemantics { contentDescription = description }
                    .activeFilterUnderline(underlineColor),
            )
        }
        if (favoritesOnly) {
            val label = stringResource(R.string.library_favorites_only_line)
            Text(
                text = label.uppercase(),
                style = FavoritesOnlyStyle,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier
                    // TalkBack reads the natural-case label, not an all-caps one.
                    .clearAndSetSemantics { contentDescription = label }
                    .activeFilterUnderline(underlineColor),
            )
            Spacer(Modifier.weight(1f))
            UnderlineButton(
                text = stringResource(R.string.library_clear_favorites_filter),
                onClick = { onFavoritesOnlyChange(false) },
                style = UnderlineButtonStyle.Muted,
                contentDescription = stringResource(R.string.library_clear_favorites_filter_content_description),
                // The button pads its label by 8dp; pull back so the text's right edge sits at 22dp.
                modifier = Modifier.offset(x = 8.dp),
            )
        }
    }
}

/** The 2dp accent underline under an active-filter token, with the token's text sitting 2dp above it. */
private fun Modifier.activeFilterUnderline(color: Color): Modifier = this
    .drawBehind {
        val stroke = 2.dp.toPx()
        drawLine(
            color = color,
            start = Offset(0f, size.height - stroke / 2),
            end = Offset(size.width, size.height - stroke / 2),
            strokeWidth = stroke,
        )
    }
    .padding(bottom = 2.dp)

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun SortIconButtonPreview() {
    SonataTheme {
        SortIconButton(onClick = {})
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryFilterLineSortedPreview() {
    SonataTheme {
        LibraryFilterLine(SortOrder.DATE_ADDED, SortDirection.DEFAULT, false, {}, {})
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryFilterLineFavoritesPreview() {
    SonataTheme {
        LibraryFilterLine(SortOrder.ARTIST, SortDirection.REVERSED, true, {}, {})
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun LibraryFilterLineMinRatingPreview() {
    SonataTheme {
        LibraryFilterLine(SortOrder.RATING, SortDirection.DEFAULT, false, {}, {}, minRating = 3)
    }
}
