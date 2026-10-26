package com.fadhli.sonata.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R
import com.fadhli.sonata.ui.common.LedgerRow
import com.fadhli.sonata.ui.common.SectionHeader
import com.fadhli.sonata.ui.common.rememberOpenSystemEqualizer
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.theme.JetBrainsMono
import com.fadhli.sonata.ui.theme.SonataTheme

/**
 * The Settings screen (i15-a): a header slot, then each [SettingsSection] as a [SectionHeader] followed by its
 * rows as [LedgerRow]s. Built only from the shared components; no cards, no toggles.
 *
 * The composable knows nothing about which sections exist: it draws whatever [SettingsUiState] holds, so a new
 * section is one more entry in [buildSettingsSections]. [onRescan] is the shared rescan action; the row is muted
 * and inert while [isRescanning] is true.
 */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    isRescanning: Boolean,
    onRescan: () -> Unit,
    onLicensesClick: () -> Unit,
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // Hoisted out of the rows: one activity-result launcher for the screen, not one per row.
    val openEqualizer = rememberOpenSystemEqualizer()
    Column(modifier = modifier.fillMaxSize()) {
        header()
        LazyColumn(modifier = Modifier.fillMaxSize()) {
            state.sections.forEach { section ->
                item(key = "section-${section.title.name}") {
                    SectionHeader(text = stringResource(section.title.stringRes()))
                }
                itemsIndexed(
                    items = section.rows,
                    key = { _, row -> row.stableKey() },
                ) { index, row ->
                    SettingsRowItem(
                        row = row,
                        showDivider = showsDividerAfter(index, section.rows.size),
                        isRescanning = isRescanning,
                        onRescan = onRescan,
                        onLicenses = onLicensesClick,
                        onEqualizer = openEqualizer,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsRowItem(
    row: SettingsRow,
    showDivider: Boolean,
    isRescanning: Boolean,
    onRescan: () -> Unit,
    onLicenses: () -> Unit,
    onEqualizer: () -> Unit,
) {
    val valueStyle = TextStyle(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    when (row) {
        is SettingsRow.Info -> LedgerRow(
            title = stringResource(row.label.stringRes()),
            onClick = null,
            showDivider = showDivider,
            trailing = {
                Text(
                    text = row.value,
                    style = valueStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
        is SettingsRow.TrackCount -> LedgerRow(
            title = stringResource(R.string.settings_label_track_count),
            onClick = null,
            showDivider = showDivider,
            trailing = {
                Text(
                    // Null is the loading placeholder, deliberately not "0".
                    text = row.count?.toString() ?: stringResource(R.string.settings_value_loading),
                    style = valueStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
        is SettingsRow.ListenedPlays -> LedgerRow(
            title = stringResource(R.string.settings_label_listened_plays),
            onClick = null,
            showDivider = showDivider,
            trailing = {
                Text(
                    // Null is the loading placeholder, deliberately not "0 plays".
                    text = row.count?.let { pluralStringResource(R.plurals.settings_value_listened_plays, it, it) }
                        ?: stringResource(R.string.settings_value_loading),
                    style = valueStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
        SettingsRow.Licenses -> LedgerRow(
            title = stringResource(R.string.settings_label_licenses),
            onClick = onLicenses,
            showDivider = showDivider,
        )
        SettingsRow.Equalizer -> LedgerRow(
            title = stringResource(R.string.settings_label_equalizer),
            onClick = onEqualizer,
            showDivider = showDivider,
        )
        // i50-b CONTRACT STUB: not emitted by buildSettingsSections yet, so unreachable until the implementer adds the rows.
        is SettingsRow.MinimumLength -> TODO("i50-b: minimum length row not implemented yet")
        is SettingsRow.ExcludedFolders -> TODO("i50-b: excluded folders row not implemented yet")
        SettingsRow.Rescan -> {
            // Same label column as the other rows (no leading icon). Inert while a scan runs; the secondary line says why.
            LedgerRow(
                title = stringResource(R.string.settings_label_rescan),
                onClick = if (isRescanning) null else onRescan,
                showDivider = showDivider,
                secondary = if (isRescanning) stringResource(R.string.library_rescan_scanning) else null,
            )
        }
    }
}

/** A key that is stable across loads and unique within the list: the row's identity, never its position. */
private fun SettingsRow.stableKey(): String = when (this) {
    is SettingsRow.Info -> "info-${label.name}"
    is SettingsRow.TrackCount -> "track-count"
    is SettingsRow.ListenedPlays -> "listened-plays"
    SettingsRow.Rescan -> "rescan"
    SettingsRow.Licenses -> "licenses"
    SettingsRow.Equalizer -> "equalizer"
    is SettingsRow.MinimumLength -> "minimum-length"
    is SettingsRow.ExcludedFolders -> "excluded-folders"
}

private fun SettingsSectionTitle.stringRes(): Int = when (this) {
    SettingsSectionTitle.ABOUT -> R.string.settings_section_about
    SettingsSectionTitle.LIBRARY -> R.string.settings_section_library
    SettingsSectionTitle.AUDIO -> R.string.settings_section_audio
    SettingsSectionTitle.LICENSES -> R.string.settings_section_licenses
}

private fun SettingsLabel.stringRes(): Int = when (this) {
    SettingsLabel.APP_NAME -> R.string.settings_label_app_name
    SettingsLabel.VERSION_NAME -> R.string.settings_label_version_name
    SettingsLabel.VERSION_CODE -> R.string.settings_label_version_code
}

@Preview(showBackground = true, backgroundColor = 0xFFE9E6DF)
@Composable
private fun SettingsScreenPreview() {
    SonataTheme {
        SettingsScreen(
            state = SettingsUiState(
                sections = buildSettingsSections(
                    version = AppVersion(appName = "Sonata", versionName = "0.2.31", versionCode = 131L),
                    trackCount = 128,
                    listenedCount = 42,
                ),
            ),
            isRescanning = false,
            onRescan = {},
            onLicensesClick = {},
        )
    }
}
