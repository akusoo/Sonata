package com.fadhli.sonata.ui.sheets

import androidx.compose.foundation.interaction.MutableInteractionSource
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

private val OptionStyle = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Bold,
    fontSize = 13.sp,
)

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
            SORT_FIELDS.forEach { (order, labelRes) ->
                OptionRow(
                    label = stringResource(labelRes),
                    selected = draft.sortOrder == order,
                    onSelect = { draft = draft.copy(sortOrder = order) },
                )
            }
        }

        SectionHeader(stringResource(R.string.sheet_order))
        Column(modifier = Modifier.selectableGroup()) {
            listOf(SortDirection.DEFAULT, SortDirection.REVERSED).forEach { candidate ->
                val label = stringResource(sortIndicatorSpec(draft.sortOrder, candidate).directionRes)
                OptionRow(
                    label = label,
                    selected = draft.direction == candidate,
                    onSelect = { draft = draft.copy(direction = candidate) },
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

        Row(
            modifier = Modifier
                .fillMaxWidth()
                // UnderlineButton pads its label by 8dp; pull back so the text sits on the 22dp margin.
                .padding(horizontal = SCREEN_SIDE_PADDING - 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UnderlineButton(
                text = stringResource(R.string.sheet_reset),
                onClick = { draft = draft.reset() },
                style = UnderlineButtonStyle.Muted,
            )
            UnderlineButton(
                text = stringResource(R.string.sheet_apply),
                onClick = {
                    onApply(draft.sortOrder, draft.direction, draft.favoritesOnly, draft.minRating)
                    onDismiss()
                },
                style = UnderlineButtonStyle.Neutral,
            )
        }

        // Last row of the sheet: a rescan is an action on the library, not a sort/filter choice, so it does not touch the draft.
        SheetActionRow(
            label = stringResource(R.string.library_rescan_action),
            icon = SonataIcons.Refresh,
            onClick = {
                onDismiss()
                onRescan()
            },
            showDivider = false,
            enabled = !isRescanning,
        )
    }
}

/** A single-select option: the active one is ink with a 2dp accent underline under its text, the rest muted. */
@Composable
internal fun OptionRow(label: String, selected: Boolean, onSelect: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SHEET_ROW_HEIGHT)
            .selectable(
                selected = selected,
                interactionSource = remember { MutableInteractionSource() },
                indication = rememberPressStamp(),
                role = Role.RadioButton,
                onClick = onSelect,
            )
            .padding(horizontal = SCREEN_SIDE_PADDING),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = OptionStyle,
            color = if (selected) colors.onBackground else colors.onSurfaceVariant,
            modifier = Modifier.selectedOptionUnderline(selected, LocalSonataExtraColors.current.shock),
        )
    }
}

/** The accent underline under the active option's text (the selected state of [OptionRow] and [MinRatingRow]). */
private fun Modifier.selectedOptionUnderline(selected: Boolean, shock: Color): Modifier = if (selected) {
    this
        .drawBehind {
            val stroke = 2.dp.toPx()
            drawLine(
                color = shock,
                start = Offset(0f, size.height - stroke / 2),
                end = Offset(size.width, size.height - stroke / 2),
                strokeWidth = stroke,
            )
        }
        .padding(bottom = 3.dp)
} else {
    this
}

/**
 * `minimum rating`: one row of choices, off then 1 to 5 stars (i66-b). Each choice is a 48dp radio target
 * drawn in the [OptionRow] style (the selected one ink with the accent underline, the rest muted), so the row
 * reads as part of the same sheet. TalkBack gets "minimum rating 3 of 5" or "minimum rating off" for each
 * choice, not the bare digit.
 */
@Composable
private fun MinRatingRow(minRating: Int?, onSelect: (Int?) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = SCREEN_SIDE_PADDING),
    ) {
        Text(
            text = stringResource(R.string.sheet_min_rating_label),
            style = OptionStyle,
            color = colors.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // selectableGroup: TalkBack announces the six choices as one group, like the other option lists.
                .selectableGroup(),
        ) {
            MIN_RATING_CHOICES.forEach { choice ->
                val selected = choice == minRating
                val description = if (choice == null) {
                    stringResource(R.string.sheet_min_rating_off_description)
                } else {
                    stringResource(R.string.sheet_min_rating_option_description, choice)
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = SHEET_ROW_HEIGHT)
                        .selectable(
                            selected = selected,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = rememberPressStamp(),
                            role = Role.RadioButton,
                            onClick = { onSelect(choice) },
                        )
                        .semantics { contentDescription = description },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = choice?.toString() ?: stringResource(R.string.sheet_min_rating_off),
                        style = OptionStyle,
                        color = if (selected) colors.onBackground else colors.onSurfaceVariant,
                        modifier = Modifier.selectedOptionUnderline(selected, LocalSonataExtraColors.current.shock),
                    )
                }
            }
        }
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
            style = OptionStyle,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}
