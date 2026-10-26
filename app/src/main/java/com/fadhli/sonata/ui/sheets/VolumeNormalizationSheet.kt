package com.fadhli.sonata.ui.sheets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fadhli.sonata.R
import com.fadhli.sonata.playback.ReplayGainMode

/** The three ReplayGain modes the sheet offers, in the order they are listed (i49-b). */
internal val VOLUME_NORMALIZATION_CHOICES = listOf(ReplayGainMode.OFF, ReplayGainMode.TRACK, ReplayGainMode.ALBUM)

/** The short value a Settings row shows at its trailing edge: "off", "track" or "album". */
@Composable
internal fun volumeNormalizationValueLabel(mode: ReplayGainMode): String = when (mode) {
    ReplayGainMode.OFF -> stringResource(R.string.settings_value_volume_normalization_off)
    ReplayGainMode.TRACK -> stringResource(R.string.settings_value_volume_normalization_track)
    ReplayGainMode.ALBUM -> stringResource(R.string.settings_value_volume_normalization_album)
}

/** The sheet's choice label: the short value plus what it does ("track (each song)"; the hint is the explanation). */
@Composable
internal fun volumeNormalizationChoiceLabel(mode: ReplayGainMode): String = when (mode) {
    ReplayGainMode.OFF -> stringResource(R.string.sheet_volume_normalization_off)
    ReplayGainMode.TRACK -> stringResource(R.string.sheet_volume_normalization_track)
    ReplayGainMode.ALBUM -> stringResource(R.string.sheet_volume_normalization_album)
}

/**
 * The volume normalization sheet (i49-b), built from the shared sheet parts like [MinimumLengthSheet]: the three
 * modes as single-select rows, the one in effect marked by [OptionRow]'s selected style. Choosing one hands it to
 * [onSelect] and closes the sheet; dismissing any other way ([onDismiss]) changes nothing.
 */
@Composable
fun VolumeNormalizationSheet(
    selectedMode: ReplayGainMode,
    onSelect: (ReplayGainMode) -> Unit,
    onDismiss: () -> Unit,
) {
    BottomSheetFrame(onDismiss = onDismiss) {
        SheetTitle(stringResource(R.string.sheet_volume_normalization_title))
        SheetRule()
        // selectableGroup: TalkBack announces the modes as one group, not three loose radio buttons.
        Column(modifier = Modifier.selectableGroup()) {
            VOLUME_NORMALIZATION_CHOICES.forEach { mode ->
                OptionRow(
                    label = volumeNormalizationChoiceLabel(mode),
                    selected = mode == selectedMode,
                    onSelect = {
                        onSelect(mode)
                        onDismiss()
                    },
                )
            }
        }
    }
}
