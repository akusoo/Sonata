package com.fadhli.sonata.ui.sheets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fadhli.sonata.R

/** The five minimum track lengths the sheet offers, in seconds (0 = off). The default is 30 (i50-a). */
internal val MINIMUM_LENGTH_CHOICES = listOf(0, 15, 30, 60, 120)

/** The label of a minimum length: "off", "15 s", "30 s", "1 min", "2 min". Any other value reads as seconds. */
@Composable
internal fun minimumLengthLabel(seconds: Int): String = when (seconds) {
    0 -> stringResource(R.string.settings_length_off)
    15 -> stringResource(R.string.settings_length_15s)
    30 -> stringResource(R.string.settings_length_30s)
    60 -> stringResource(R.string.settings_length_1min)
    120 -> stringResource(R.string.settings_length_2min)
    else -> stringResource(R.string.settings_length_seconds, seconds)
}

/**
 * The minimum-length sheet (i50-b), built from the shared sheet parts: the five choices as single-select rows, the
 * one in effect marked the same way as the sort order. Choosing one hands it to [onSelect] and closes the sheet;
 * dismissing any other way ([onDismiss]) changes nothing.
 */
@Composable
fun MinimumLengthSheet(
    selectedSeconds: Int,
    onSelect: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    BottomSheetFrame(onDismiss = onDismiss) {
        SheetTitle(stringResource(R.string.sheet_minimum_length_title))
        SheetRule()
        // selectableGroup: TalkBack announces the choices as one group, not five loose radio buttons.
        Column(modifier = Modifier.selectableGroup()) {
            MINIMUM_LENGTH_CHOICES.forEach { seconds ->
                OptionRow(
                    label = minimumLengthLabel(seconds),
                    selected = seconds == selectedSeconds,
                    onSelect = {
                        onSelect(seconds)
                        onDismiss()
                    },
                )
            }
        }
    }
}
