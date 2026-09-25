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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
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
 * The Tracks tab's sort / filter entry point (interim: it opens the existing
 * dropdown; the Sort & Filter sheet is 3c-3). Two pieces, shown one at a time
 * (see [showEntryLine]):
 *
 * - Nothing active: [SortIconButton], placed by the caller on the SAME row as the
 *   sub-tabs (right aligned), so there is no separate row for it.
 * - Something active: [LibraryFilterLine] on its own row under the sub-tabs.
 *
 * Both open the same menu: the five sort fields and a checkable "Favorites only"
 * item, so filtering stays reachable now that the always-visible chip is gone.
 */

/**
 * The 48dp sort icon for the sub-tab row. The IconButton is a 48dp target with a
 * 24dp icon centred in it; it is nudged into the row's end padding so the icon's
 * right edge lines up with the 22dp margin, and down so the icon centres on the
 * tab labels (which sit at the bottom of their 48dp boxes) rather than on the box.
 */
@Composable
internal fun SortIconButton(
    sortOrder: SortOrder,
    favoritesOnly: Boolean,
    onSortOrderChange: (SortOrder) -> Unit,
    onFavoritesOnlyChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Box(modifier = modifier.offset(x = 12.dp, y = 6.dp)) {
        IconButton(onClick = { menuOpen = true }) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Sort,
                contentDescription = stringResource(R.string.library_sort_content_description),
            )
        }
        SortMenu(
            expanded = menuOpen,
            onDismiss = { menuOpen = false },
            sortOrder = sortOrder,
            onSortOrderChange = onSortOrderChange,
            favoritesOnly = favoritesOnly,
            onFavoritesOnlyChange = onFavoritesOnlyChange,
        )
    }
}

/**
 * The active state: the line `sort: <field> <direction>` on the left (it opens the
 * menu), and with the favorites filter on also `FAVORITES ONLY` (accentStrong
 * underline: it is an active-filter indicator, like the menu's selected check) and a
 * `clear` link at the right that turns only the favorites filter off, never the sort.
 */
@Composable
internal fun LibraryFilterLine(
    sortOrder: SortOrder,
    sortDirection: SortDirection,
    favoritesOnly: Boolean,
    onSortOrderChange: (SortOrder) -> Unit,
    onFavoritesOnlyChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    var menuOpen by remember { mutableStateOf(false) }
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
                    ) { menuOpen = true }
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
            SortMenu(
                expanded = menuOpen,
                onDismiss = { menuOpen = false },
                sortOrder = sortOrder,
                onSortOrderChange = onSortOrderChange,
                favoritesOnly = favoritesOnly,
                onFavoritesOnlyChange = onFavoritesOnlyChange,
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
                    .drawBehind {
                        val stroke = 2.dp.toPx()
                        drawLine(
                            color = underlineColor,
                            start = Offset(0f, size.height - stroke / 2),
                            end = Offset(size.width, size.height - stroke / 2),
                            strokeWidth = stroke,
                        )
                    }
                    .padding(bottom = 2.dp),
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

/** The sort dropdown: the five sort fields (check on the current one), a divider, then "Favorites only". */
@Composable
private fun SortMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    sortOrder: SortOrder,
    onSortOrderChange: (SortOrder) -> Unit,
    favoritesOnly: Boolean,
    onFavoritesOnlyChange: (Boolean) -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        val sortOptions = listOf(
            SortOrder.TITLE to R.string.library_sort_title,
            SortOrder.ARTIST to R.string.library_sort_artist,
            SortOrder.ALBUM to R.string.library_sort_album,
            SortOrder.DATE_ADDED to R.string.library_sort_date_added,
            SortOrder.DURATION to R.string.library_sort_duration,
        )
        sortOptions.forEach { (order, labelRes) ->
            val isSelected = order == sortOrder
            DropdownMenuItem(
                text = { Text(stringResource(labelRes)) },
                onClick = {
                    onDismiss()
                    onSortOrderChange(order)
                },
                trailingIcon = if (isSelected) ({ CheckMark() }) else null,
                modifier = Modifier.semantics { selected = isSelected },
            )
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(stringResource(R.string.library_favorites_only_filter_label)) },
            onClick = {
                onDismiss()
                onFavoritesOnlyChange(!favoritesOnly)
            },
            trailingIcon = if (favoritesOnly) ({ CheckMark() }) else null,
            modifier = Modifier.semantics { selected = favoritesOnly },
        )
    }
}

@Composable
private fun CheckMark() {
    Icon(
        imageVector = Icons.Filled.Check,
        contentDescription = null,
        // accentStrong: a selected-state icon, so the contrast-safe accent, not the decorative one.
        tint = MaterialTheme.colorScheme.primary,
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun SortIconButtonPreview() {
    SonataTheme {
        SortIconButton(SortOrder.TITLE, false, {}, {})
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
