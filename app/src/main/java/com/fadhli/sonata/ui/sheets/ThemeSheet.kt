package com.fadhli.sonata.ui.sheets

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fadhli.sonata.R
import com.fadhli.sonata.data.prefs.ThemeMode

/** The three Theme choices the sheet offers, in the order they are listed (i125-b). */
internal val THEME_CHOICES = listOf(ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM)

/** The short value a Settings row shows at its trailing edge: "Light", "Dark" or "System". */
@Composable
internal fun themeValueLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.LIGHT -> stringResource(R.string.settings_value_theme_light)
    ThemeMode.DARK -> stringResource(R.string.settings_value_theme_dark)
    ThemeMode.SYSTEM -> stringResource(R.string.settings_value_theme_system)
}

/**
 * The Theme sheet (i125-b), built from the shared sheet parts like [VolumeNormalizationSheet]: Light, Dark and
 * System as single-select rows. Choosing one hands it to [onSelect] and closes the sheet; any other dismissal
 * ([onDismiss]) changes nothing.
 */
@Composable
fun ThemeSheet(
    selectedMode: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
) {
    BottomSheetFrame(onDismiss = onDismiss) {
        SheetTitle(stringResource(R.string.sheet_theme_title))
        SheetRule()
        // selectableGroup: TalkBack announces the choices as one group.
        Column(modifier = Modifier.selectableGroup()) {
            THEME_CHOICES.forEach { mode ->
                OptionRow(
                    label = themeValueLabel(mode),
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
