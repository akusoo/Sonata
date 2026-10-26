package com.fadhli.sonata.ui.sheets

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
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
import com.fadhli.sonata.ui.theme.SonataShock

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
)

/**
 * SHEET / SORT & FILTER, replacing the Library's sort icon dropdown. Works on a local draft (see
 * [SortFilterDraft]): tapping options only changes the draft. `reset` puts the draft back to the defaults and
 * leaves the sheet open; `apply` hands the draft to [onApply] and closes. Dismissing any other way changes
 * nothing. The ORDER options read `a→z` / `z→a` for the text sorts and `newest first` / `oldest first` /
 * `shortest first` / `longest first` for date and duration (the same words as the indicator line under the
 * sub-tabs).
 */
@Composable
fun SortFilterSheet(
    sortOrder: SortOrder,
    direction: SortDirection,
    favoritesOnly: Boolean,
    onApply: (sortOrder: SortOrder, direction: SortDirection, favoritesOnly: Boolean) -> Unit,
    onDismiss: () -> Unit,
    /** True while a rescan (i14) is running: the rescan row is muted and ignores taps. */
    isRescanning: Boolean = false,
    /** Starts a library rescan. The sheet closes first, so the scan's feedback shows on the screen underneath. */
    onRescan: () -> Unit = {},
) {
    var draft by remember { mutableStateOf(SortFilterDraft(sortOrder, direction, favoritesOnly)) }
    BottomSheetFrame(onDismiss = onDismiss) {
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
                    onApply(draft.sortOrder, draft.direction, draft.favoritesOnly)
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
            modifier = Modifier
                .then(
                    if (selected) {
                        Modifier
                            .drawBehind {
                                val stroke = 2.dp.toPx()
                                drawLine(
                                    color = SonataShock,
                                    start = Offset(0f, size.height - stroke / 2),
                                    end = Offset(size.width, size.height - stroke / 2),
                                    strokeWidth = stroke,
                                )
                            }
                            .padding(bottom = 3.dp)
                    } else {
                        Modifier
                    },
                ),
        )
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
