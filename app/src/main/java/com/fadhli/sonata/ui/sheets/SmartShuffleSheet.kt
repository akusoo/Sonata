package com.fadhli.sonata.ui.sheets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fadhli.sonata.R
import com.fadhli.sonata.playback.SmartShuffleSimilarity
import com.fadhli.sonata.ui.common.SCREEN_SIDE_PADDING

/** The three smart shuffle levels the sheet offers, in the order they are listed (i67-b). */
internal val SMART_SHUFFLE_CHOICES = listOf(
    SmartShuffleSimilarity.STRICT,
    SmartShuffleSimilarity.BALANCED,
    SmartShuffleSimilarity.FREE,
)

/**
 * The word for a level: "strict", "balanced" or "free". Used as the Settings row's trailing value and as the sheet's
 * choice label, so the two always read the same.
 */
@Composable
internal fun smartShuffleLabel(level: SmartShuffleSimilarity): String = when (level) {
    SmartShuffleSimilarity.STRICT -> stringResource(R.string.settings_value_smart_shuffle_strict)
    SmartShuffleSimilarity.BALANCED -> stringResource(R.string.settings_value_smart_shuffle_balanced)
    SmartShuffleSimilarity.FREE -> stringResource(R.string.settings_value_smart_shuffle_free)
}

/**
 * The smart shuffle "how similar" sheet (i67-b), built the same way as [VolumeNormalizationSheet]: the title and rule,
 * one helper line saying how many songs come from other genres at each level, then the three levels as single-select
 * rows with the one in effect marked by [OptionRow]'s selected style. Choosing one hands it to [onSelect] and closes
 * the sheet; dismissing any other way ([onDismiss]) changes nothing.
 */
@Composable
fun SmartShuffleSheet(
    selected: SmartShuffleSimilarity,
    onSelect: (SmartShuffleSimilarity) -> Unit,
    onDismiss: () -> Unit,
) {
    BottomSheetFrame(onDismiss = onDismiss) {
        SheetTitle(stringResource(R.string.sheet_smart_shuffle_title))
        SheetRule()
        Text(
            text = stringResource(R.string.sheet_smart_shuffle_helper),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = SCREEN_SIDE_PADDING, vertical = 12.dp),
        )
        // selectableGroup: TalkBack announces the levels as one group, not three loose radio buttons.
        Column(modifier = Modifier.selectableGroup()) {
            SMART_SHUFFLE_CHOICES.forEach { level ->
                OptionRow(
                    label = smartShuffleLabel(level),
                    selected = level == selected,
                    onSelect = {
                        onSelect(level)
                        onDismiss()
                    },
                )
            }
        }
    }
}
