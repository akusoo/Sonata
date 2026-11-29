package com.fadhli.sonata.ui.sheets

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import com.fadhli.sonata.ui.common.PrimaryButton
import com.fadhli.sonata.ui.common.SegmentedControl
import com.fadhli.sonata.ui.common.SegmentedOption
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING
import com.fadhli.sonata.ui.common.SectionHeader
import com.fadhli.sonata.ui.common.UnderlineButton
import com.fadhli.sonata.ui.common.UnderlineButtonStyle
import com.fadhli.sonata.ui.common.rememberPressStamp
import com.fadhli.sonata.ui.icons.SonataIcons
import com.fadhli.sonata.ui.library.SortDirection
import com.fadhli.sonata.ui.library.SortFilterDraft
import com.fadhli.sonata.ui.library.SortOrder
import com.fadhli.sonata.ui.library.sortIndicatorSpec
import com.fadhli.sonata.ui.theme.JetBrainsMono
import androidx.compose.ui.graphics.Color
import com.fadhli.sonata.ui.theme.LocalSonataExtraColors

private val SORT_FIELDS = listOf(
    SortOrder.TITLE to R.string.library_sort_title,
    SortOrder.ARTIST to R.string.library_sort_artist,
    SortOrder.ALBUM to R.string.library_sort_album,
    SortOrder.DATE_ADDED to R.string.library_sort_date_added,
    SortOrder.DURATION to R.string.library_sort_duration,
    SortOrder.RATING to R.string.library_sort_rating,
)

/** The minimum-rating choices in order: off (null), then 1 to 5 stars (i66-b). */
private val MIN_RATING_CHOICES: List<Int?> = listOf(null, 1, 2, 3, 4, 5)

/**
 * SHEET / SORT & FILTER, replacing the Library's sort icon dropdown. Works on a local draft (see
 * [SortFilterDraft]): tapping options only changes the draft. `reset` puts the draft back to the defaults and
 * leaves the sheet open; `apply` hands the draft to [onApply] and closes. Dismissing any other way changes
 * nothing. The ORDER options read `a→z` / `z→a` for the text sorts and `newest first` / `oldest first` /
 * `shortest first` / `longest first` for date and duration, and `highest first` / `lowest first` for rating (the
 * same words as the indicator line under the sub-tabs). The Filter section holds the favorites toggle and the
 * minimum-rating row (off, or 1 to 5 stars, i66-b); both are in the draft and in what [onApply] receives.
 */
@Composable
fun SortFilterSheet(
    sortOrder: SortOrder,
    direction: SortDirection,
    favoritesOnly: Boolean,
    onApply: (sortOrder: SortOrder, direction: SortDirection, favoritesOnly: Boolean, minRating: Int?) -> Unit,
    onDismiss: () -> Unit,
    /** The minimum-rating filter (i66-b): null when off, otherwise 1 to 5 stars. */
    minRating: Int? = null,
    /** True while a rescan (i14) is running: the rescan row is muted and ignores taps. */
    isRescanning: Boolean = false,
    /** Starts a library rescan. The sheet closes first, so the scan's feedback shows on the screen underneath. */
    onRescan: () -> Unit = {},
) {
    var draft by remember { mutableStateOf(SortFilterDraft(sortOrder, direction, favoritesOnly, minRating)) }
    // The sheet is taller than a 360x740 window with the minimum-rating row (i66-b): scroll it rather than clip the
    // rescan row and apply. The whole sheet (paper, torn edge and title) scrolls as one piece.
    BottomSheetFrame(onDismiss = onDismiss, modifier = Modifier.verticalScroll(rememberScrollState())) {
        SheetTitle(stringResource(R.string.sheet_sort_filter_title))
        SheetRule()

        SectionHeader(stringResource(R.string.sheet_sort_by))
        // selectableGroup: TalkBack announces the options as one group ("1 of 5"), not five loose radio buttons.
        Column(modifier = Modifier.selectableGroup()) {
            // Two columns (PSortFilter): Title / Artist, Album / Date added, Duration / Rating.
            SORT_FIELDS.chunked(2).forEach { pair ->
                OptionPairRow {
                    pair.forEach { (order, labelRes) ->
                        OptionRow(
                            label = stringResource(labelRes),
                            selected = draft.sortOrder == order,
                            onSelect = { draft = draft.copy(sortOrder = order) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        SectionHeader(stringResource(R.string.sheet_order))
        OptionPairRow(modifier = Modifier.selectableGroup()) {
            listOf(SortDirection.DEFAULT, SortDirection.REVERSED).forEach { candidate ->
                // Sentence case here (the indicator line under the tabs keeps the lower-case phrase).
                val label = stringResource(sortIndicatorSpec(draft.sortOrder, candidate).directionRes)
                    .replaceFirstChar { it.uppercase() }
                OptionRow(
                    label = label,
                    selected = draft.direction == candidate,
                    onSelect = { draft = draft.copy(direction = candidate) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        SectionHeader(stringResource(R.string.sheet_filter))
        FavoritesOnlyRow(
            checked = draft.favoritesOnly,
            onCheckedChange = { draft = draft.copy(favoritesOnly = it) },
        )
        MinRatingRow(
            minRating = draft.minRating,
            onSelect = { draft = draft.copy(minRating = it) },
        )

        Spacer(Modifier.height(8.dp))
        SheetRule(modifier = Modifier.padding(horizontal = SCREEN_SIDE_PADDING))

        // Rescan is an action on the library, not a sort/filter choice, so it does not touch the draft.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = SCREEN_SIDE_PADDING, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = SonataIcons.Refresh,
                    contentDescription = null,
                    tint = if (isRescanning) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(24.dp),
                )
                UnderlineButton(
                    text = stringResource(R.string.library_rescan_action),
                    onClick = {
                        onDismiss()
                        onRescan()
                    },
                    style = UnderlineButtonStyle.Link,
                    enabled = !isRescanning,
                )
            }
            UnderlineButton(
                text = stringResource(R.string.sheet_reset),
                onClick = { draft = draft.reset() },
                style = UnderlineButtonStyle.Muted,
            )
            Spacer(Modifier.width(8.dp))
            PrimaryButton(
                text = stringResource(R.string.sheet_apply),
                onClick = {
                    onApply(draft.sortOrder, draft.direction, draft.favoritesOnly, draft.minRating)
                    onDismiss()
                },
            )
        }
    }
}

/** A row of single-select options laid out as equal columns (two per row in Sort & filter). */
@Composable
private fun OptionPairRow(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    Row(modifier = modifier.fillMaxWidth(), content = content)
}

/**
 * A single-select option: a 24dp radio ring (2dp ink, a filled dot inside when selected) and the label, bold when
 * selected. At least 48dp tall; the whole row is the radio button. Shared by every sheet that lists choices.
 */
@Composable
internal fun OptionRow(label: String, selected: Boolean, onSelect: () -> Unit, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onBackground
    Row(
        modifier = modifier
            .heightIn(min = SHEET_ROW_HEIGHT)
            .selectable(
                selected = selected,
                interactionSource = remember { MutableInteractionSource() },
                indication = rememberPressStamp(),
                role = Role.RadioButton,
                onClick = onSelect,
            )
            .padding(horizontal = SCREEN_SIDE_PADDING),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(24.dp).border(2.dp, ink, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(12.dp).background(ink, CircleShape))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
            color = ink,
        )
    }
}

/**
 * `Minimum rating`: the label, then a [SegmentedControl] of off and 1 to 5 stars (i66-b, segmented i125-d), each cell
 * a 48dp radio target. TalkBack gets "minimum rating 3 of 5" or "minimum rating off" for each cell, not the bare digit.
 */
@Composable
private fun MinRatingRow(minRating: Int?, onSelect: (Int?) -> Unit) {
    val options = MIN_RATING_CHOICES.map { choice ->
        SegmentedOption(
            value = choice,
            label = choice?.toString() ?: stringResource(R.string.sheet_min_rating_off),
            description = if (choice == null) {
                stringResource(R.string.sheet_min_rating_off_description)
            } else {
                stringResource(R.string.sheet_min_rating_option_description, choice)
            },
        )
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SCREEN_SIDE_PADDING),
    ) {
        Text(
            text = stringResource(R.string.sheet_min_rating_label),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.padding(top = 8.dp, bottom = 8.dp),
        )
        SegmentedControl(options = options, selected = minRating, onSelect = onSelect)
    }
}

/** `[×] favorites only`: the whole row is the checkbox, TalkBack reads "favorites only, checked / not checked". */
@Composable
private fun FavoritesOnlyRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SHEET_ROW_HEIGHT)
            .toggleable(
                value = checked,
                interactionSource = remember { MutableInteractionSource() },
                indication = rememberPressStamp(),
                role = Role.Checkbox,
                onValueChange = onCheckedChange,
            )
            .padding(horizontal = SCREEN_SIDE_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BracketToggle(checked = checked)
        Spacer(Modifier.width(12.dp))
        Text(
            text = stringResource(R.string.sheet_favorites_only),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}
