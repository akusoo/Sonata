package com.fadhli.sonata.ui.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.fadhli.sonata.R
import com.fadhli.sonata.data.library.DEFAULT_MIN_DURATION_SECONDS
import com.fadhli.sonata.data.prefs.ThemeMode
import com.fadhli.sonata.playback.ReplayGainMode
import com.fadhli.sonata.playback.SmartShuffleSimilarity
import com.fadhli.sonata.ui.common.LedgerRow
import com.fadhli.sonata.ui.common.SectionHeader
import com.fadhli.sonata.ui.common.rememberOpenSystemEqualizer
import com.fadhli.sonata.ui.common.showsDividerAfter
import com.fadhli.sonata.ui.sheets.BracketToggle
import com.fadhli.sonata.ui.sheets.MinimumLengthSheet
import com.fadhli.sonata.ui.sheets.SmartShuffleSheet
import com.fadhli.sonata.ui.sheets.ThemeSheet
import com.fadhli.sonata.ui.sheets.VolumeNormalizationSheet
import com.fadhli.sonata.ui.sheets.minimumLengthLabel
import com.fadhli.sonata.ui.sheets.smartShuffleLabel
import com.fadhli.sonata.ui.sheets.themeValueLabel
import com.fadhli.sonata.ui.sheets.volumeNormalizationValueLabel
import com.fadhli.sonata.ui.theme.SonataData
import com.fadhli.sonata.ui.theme.SonataTheme

/**
 * The Settings screen (i15-a): a header slot, then each [SettingsSection] as a [SectionHeader] followed by its
 * rows as [LedgerRow]s. Built only from the shared components; no cards, no toggles.
 *
 * The composable knows nothing about which sections exist: it draws whatever [SettingsUiState] holds, so a new
 * section is one more entry in [buildSettingsSections]. [onRescan] is the shared rescan action; the row is muted
 * and inert while [isRescanning] is true.
 *
 * The minimum-length row opens [MinimumLengthSheet] (its open flag is screen-local UI state, not app state); the
 * choice goes out through [onMinDurationSelected]. The excluded-folders row calls [onExcludedFoldersClick]. The
 * volume normalization row (i49-b) opens [VolumeNormalizationSheet] the same way; its choice goes out through
 * [onVolumeNormalizationSelected]. The listening-history row (i59-b) keeps its plays value and calls
 * [onListeningHistoryClick], which opens the stats page. The "play on headphones" row (i51-b) is a tap-to-flip
 * value row: each tap calls [onHeadsetAutoPlayToggled], which saves the opposite value. The smart shuffle row (i67-b)
 * opens [SmartShuffleSheet] the same way as the normalization row; its choice goes out through
 * [onSmartShuffleSimilarityChosen]. The "copy device info" row (i98) calls [onCopyDeviceInfo]; the caller owns the
 * clipboard and the snackbar. The Data section's two rows (i99) call [onCreateBackupClick] and [onRestoreBackupClick];
 * the caller owns the file pickers and the restore dialogs.
 *
 * The Online section (i116-b): the Online sources row calls [onOnlineSourcesToggled]; while [SettingsUiState.onlineExplainerShowing]
 * is true the explainer is drawn over the screen, with "Turn on" -> [onOnlineExplainerConfirmed] and "Cancel" ->
 * [onOnlineExplainerDismissed]. The Wi-Fi only row calls [onOnlineWifiOnlyToggled] and is inert (greyed out) while
 * Online sources is off. "Clear online data" opens a destructive confirmation (screen-local, like the sheets); its
 * confirm calls [onClearOnlineDataConfirmed]. The caller shows the snackbar once the clear has finished.
 */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    isRescanning: Boolean,
    onRescan: () -> Unit,
    onLicensesClick: () -> Unit,
    onMinDurationSelected: (Int) -> Unit = {},
    onExcludedFoldersClick: () -> Unit = {},
    onVolumeNormalizationSelected: (ReplayGainMode) -> Unit = {},
    onThemeModeSelected: (ThemeMode) -> Unit = {},
    onListeningHistoryClick: () -> Unit = {},
    onHeadsetAutoPlayToggled: () -> Unit = {},
    onSmartShuffleSimilarityChosen: (SmartShuffleSimilarity) -> Unit = {},
    onCopyDeviceInfo: () -> Unit = {},
    onCreateBackupClick: () -> Unit = {},
    onRestoreBackupClick: () -> Unit = {},
    onOnlineSourcesToggled: () -> Unit = {},
    onOnlineExplainerConfirmed: () -> Unit = {},
    onOnlineExplainerDismissed: () -> Unit = {},
    onOnlineWifiOnlyToggled: () -> Unit = {},
    onClearOnlineDataConfirmed: () -> Unit = {},
    header: @Composable () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // Hoisted out of the rows: one activity-result launcher for the screen, not one per row.
    val openEqualizer = rememberOpenSystemEqualizer()
    var minimumLengthSheetOpen by rememberSaveable { mutableStateOf(false) }
    var volumeNormalizationSheetOpen by rememberSaveable { mutableStateOf(false) }
    var smartShuffleSheetOpen by rememberSaveable { mutableStateOf(false) }
    var themeSheetOpen by rememberSaveable { mutableStateOf(false) }
    var clearOnlineDataDialogOpen by rememberSaveable { mutableStateOf(false) }
    val minimumLengthSeconds = state.sections.asSequence()
        .flatMap { it.rows.asSequence() }
        .filterIsInstance<SettingsRow.MinimumLength>()
        .firstOrNull()?.seconds ?: DEFAULT_MIN_DURATION_SECONDS
    // TRACK until the preference answers, the same default the ViewModel starts from.
    val replayGainMode = state.sections.asSequence()
        .flatMap { it.rows.asSequence() }
        .filterIsInstance<SettingsRow.VolumeNormalization>()
        .firstOrNull()?.mode ?: ReplayGainMode.TRACK
    // LIGHT until the preference answers, the same default the ViewModel starts from.
    val themeMode = state.sections.asSequence()
        .flatMap { it.rows.asSequence() }
        .filterIsInstance<SettingsRow.Theme>()
        .firstOrNull()?.mode ?: ThemeMode.LIGHT
    // BALANCED until the preference answers, the same default the ViewModel starts from.
    val smartShuffleSimilarity = state.sections.asSequence()
        .flatMap { it.rows.asSequence() }
        .filterIsInstance<SettingsRow.SmartShuffle>()
        .firstOrNull()?.similarity ?: SmartShuffleSimilarity.BALANCED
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
                        onMinimumLength = { minimumLengthSheetOpen = true },
                        onExcludedFolders = onExcludedFoldersClick,
                        onVolumeNormalization = { volumeNormalizationSheetOpen = true },
                        onTheme = { themeSheetOpen = true },
                        onListeningHistory = onListeningHistoryClick,
                        onHeadsetAutoPlay = onHeadsetAutoPlayToggled,
                        onSmartShuffle = { smartShuffleSheetOpen = true },
                        onCopyDeviceInfo = onCopyDeviceInfo,
                        onCreateBackup = onCreateBackupClick,
                        onRestoreBackup = onRestoreBackupClick,
                        onOnlineSources = onOnlineSourcesToggled,
                        onOnlineWifiOnly = onOnlineWifiOnlyToggled,
                        onClearOnlineData = { clearOnlineDataDialogOpen = true },
                    )
                }
            }
        }
    }
    if (state.onlineExplainerShowing) {
        OnlineExplainerDialog(onTurnOn = onOnlineExplainerConfirmed, onCancel = onOnlineExplainerDismissed)
    }
    if (clearOnlineDataDialogOpen) {
        ClearOnlineDataDialog(
            onConfirm = {
                clearOnlineDataDialogOpen = false
                onClearOnlineDataConfirmed()
            },
            onCancel = { clearOnlineDataDialogOpen = false },
        )
    }
    if (minimumLengthSheetOpen) {
        MinimumLengthSheet(
            selectedSeconds = minimumLengthSeconds,
            onSelect = onMinDurationSelected,
            onDismiss = { minimumLengthSheetOpen = false },
        )
    }
    if (volumeNormalizationSheetOpen) {
        VolumeNormalizationSheet(
            selectedMode = replayGainMode,
            onSelect = onVolumeNormalizationSelected,
            onDismiss = { volumeNormalizationSheetOpen = false },
        )
    }
    if (themeSheetOpen) {
        ThemeSheet(
            selectedMode = themeMode,
            onSelect = onThemeModeSelected,
            onDismiss = { themeSheetOpen = false },
        )
    }
    if (smartShuffleSheetOpen) {
        SmartShuffleSheet(
            selected = smartShuffleSimilarity,
            onSelect = onSmartShuffleSimilarityChosen,
            onDismiss = { smartShuffleSheetOpen = false },
        )
    }
}

/** A settings row is at least 56dp tall (PSettings board). The LedgerRow draws its divider at its own bottom. */
private val SettingsRowModifier = Modifier.heightIn(min = 56.dp)

@Composable
private fun SettingsRowItem(
    row: SettingsRow,
    showDivider: Boolean,
    isRescanning: Boolean,
    onRescan: () -> Unit,
    onLicenses: () -> Unit,
    onEqualizer: () -> Unit,
    onMinimumLength: () -> Unit,
    onExcludedFolders: () -> Unit,
    onVolumeNormalization: () -> Unit,
    onTheme: () -> Unit,
    onListeningHistory: () -> Unit,
    onHeadsetAutoPlay: () -> Unit,
    onSmartShuffle: () -> Unit,
    onCopyDeviceInfo: () -> Unit,
    onCreateBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    onOnlineSources: () -> Unit,
    onOnlineWifiOnly: () -> Unit,
    onClearOnlineData: () -> Unit,
) {
    val valueStyle = SonataData
    when (row) {
        is SettingsRow.OnlineSources -> {
            val value = stringResource(if (row.enabled) R.string.settings_value_on else R.string.settings_value_off)
            LedgerRow(
                titleStyle = MaterialTheme.typography.bodyLarge,
                modifier = SettingsRowModifier,
                title = stringResource(R.string.settings_label_online_sources),
                onClick = onOnlineSources,
                showDivider = showDivider,
                secondaryContent = {
                    Text(
                        text = stringResource(R.string.settings_online_sources_secondary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                // TalkBack reads "Online sources, off, double tap to turn on". The bracket glyph is hidden from it.
                description = stringResource(R.string.settings_online_sources_description, value),
                onClickLabel = stringResource(
                    if (row.enabled) {
                        R.string.settings_online_sources_action_off
                    } else {
                        R.string.settings_online_sources_action_on
                    },
                ),
                trailing = { BracketToggle(checked = row.enabled) },
            )
        }
        is SettingsRow.OnlineWifiOnly -> {
            val value = stringResource(if (row.wifiOnly) R.string.settings_value_on else R.string.settings_value_off)
            LedgerRow(
                titleStyle = MaterialTheme.typography.bodyLarge,
                title = stringResource(R.string.settings_label_online_wifi_only),
                // Inert (no click, no press stamp) and greyed out while Online sources is off.
                onClick = if (row.rowEnabled) onOnlineWifiOnly else null,
                showDivider = showDivider,
                modifier = SettingsRowModifier.then(
                    if (row.rowEnabled) Modifier else Modifier.alpha(DISABLED_ROW_ALPHA),
                ),
                secondaryContent = {
                    Text(
                        text = stringResource(R.string.settings_online_wifi_only_secondary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                description = if (row.rowEnabled) {
                    stringResource(R.string.settings_online_wifi_only_description, value)
                } else {
                    stringResource(R.string.settings_online_wifi_only_description_disabled, value)
                },
                onClickLabel = stringResource(
                    if (row.wifiOnly) R.string.settings_online_sources_action_off else R.string.settings_online_sources_action_on,
                ),
                trailing = { BracketToggle(checked = row.wifiOnly) },
            )
        }
        SettingsRow.ClearOnlineData -> LedgerRow(
            titleStyle = MaterialTheme.typography.bodyLarge,
            modifier = SettingsRowModifier,
            title = stringResource(R.string.settings_label_clear_online_data),
            onClick = onClearOnlineData,
            showDivider = showDivider,
        )
        is SettingsRow.Info -> LedgerRow(
            titleStyle = MaterialTheme.typography.bodyLarge,
            modifier = SettingsRowModifier,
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
            titleStyle = MaterialTheme.typography.bodyLarge,
            modifier = SettingsRowModifier,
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
            titleStyle = MaterialTheme.typography.bodyLarge,
            modifier = SettingsRowModifier,
            title = stringResource(R.string.settings_label_listened_plays),
            // Opens the stats page (i59-b); the value on the right is unchanged.
            onClick = onListeningHistory,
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
            titleStyle = MaterialTheme.typography.bodyLarge,
            modifier = SettingsRowModifier,
            title = stringResource(R.string.settings_label_licenses),
            onClick = onLicenses,
            showDivider = showDivider,
        )
        is SettingsRow.SmartShuffle -> {
            val value = smartShuffleLabel(row.similarity)
            LedgerRow(
                titleStyle = MaterialTheme.typography.bodyLarge,
                modifier = SettingsRowModifier,
                title = stringResource(R.string.settings_label_smart_shuffle),
                onClick = onSmartShuffle,
                showDivider = showDivider,
                // TalkBack reads "smart shuffle, balanced", then the hint that it opens a choice.
                description = stringResource(R.string.settings_smart_shuffle_description, value),
                onClickLabel = stringResource(R.string.settings_smart_shuffle_action),
                trailing = {
                    Text(
                        text = value,
                        style = valueStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
        SettingsRow.Equalizer -> LedgerRow(
            titleStyle = MaterialTheme.typography.bodyLarge,
            modifier = SettingsRowModifier,
            title = stringResource(R.string.settings_label_equalizer),
            onClick = onEqualizer,
            showDivider = showDivider,
        )
        is SettingsRow.Theme -> {
            val value = themeValueLabel(row.mode)
            LedgerRow(
                titleStyle = MaterialTheme.typography.bodyLarge,
                modifier = SettingsRowModifier,
                title = stringResource(R.string.settings_label_theme),
                onClick = onTheme,
                showDivider = showDivider,
                // The help line is the second line of the row; it is not part of TalkBack's label.
                secondaryContent = {
                    Text(
                        text = stringResource(R.string.settings_theme_help),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                description = stringResource(R.string.settings_theme_description, value),
                onClickLabel = stringResource(R.string.settings_theme_action),
                trailing = {
                    Text(
                        text = value,
                        style = valueStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
        is SettingsRow.VolumeNormalization -> {
            val value = volumeNormalizationValueLabel(row.mode)
            LedgerRow(
                titleStyle = MaterialTheme.typography.bodyLarge,
                modifier = SettingsRowModifier,
                title = stringResource(R.string.settings_label_volume_normalization),
                onClick = onVolumeNormalization,
                showDivider = showDivider,
                // TalkBack reads "Volume normalization, track", then the hint that it opens a choice.
                description = stringResource(R.string.settings_volume_normalization_description, value),
                onClickLabel = stringResource(R.string.settings_volume_normalization_action),
                trailing = {
                    Text(
                        text = value,
                        style = valueStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
        is SettingsRow.HeadsetAutoPlay -> {
            val value = stringResource(
                if (row.enabled) R.string.settings_value_on else R.string.settings_value_off,
            )
            LedgerRow(
                titleStyle = MaterialTheme.typography.bodyLarge,
                modifier = SettingsRowModifier,
                title = stringResource(R.string.settings_label_headset_auto_play),
                onClick = onHeadsetAutoPlay,
                showDivider = showDivider,
                // The limit stays visible as the second line; it is not part of TalkBack's label. A custom slot, not
                // [LedgerRow.secondary], so the line wraps instead of ending in an ellipsis: the limit must read in full.
                secondaryContent = {
                    Text(
                        text = stringResource(R.string.settings_headset_auto_play_secondary),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
                // TalkBack reads "play on headphones, off, double tap to turn on".
                description = stringResource(R.string.settings_headset_auto_play_description, value),
                onClickLabel = stringResource(
                    if (row.enabled) {
                        R.string.settings_headset_auto_play_action_off
                    } else {
                        R.string.settings_headset_auto_play_action_on
                    },
                ),
                trailing = {
                    Text(
                        text = value,
                        style = valueStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
        }
        is SettingsRow.MinimumLength -> LedgerRow(
            titleStyle = MaterialTheme.typography.bodyLarge,
            modifier = SettingsRowModifier,
            title = stringResource(R.string.settings_label_minimum_length),
            onClick = onMinimumLength,
            showDivider = showDivider,
            trailing = {
                Text(
                    text = minimumLengthLabel(row.seconds),
                    style = valueStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
        is SettingsRow.ExcludedFolders -> LedgerRow(
            titleStyle = MaterialTheme.typography.bodyLarge,
            modifier = SettingsRowModifier,
            title = stringResource(R.string.settings_label_excluded_folders),
            onClick = onExcludedFolders,
            showDivider = showDivider,
            trailing = {
                Text(
                    text = if (row.count == 0) {
                        stringResource(R.string.settings_value_no_excluded_folders)
                    } else {
                        pluralStringResource(R.plurals.settings_value_excluded_folders, row.count, row.count)
                    },
                    style = valueStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
        )
        SettingsRow.CopyDeviceInfo -> LedgerRow(
            titleStyle = MaterialTheme.typography.bodyLarge,
            modifier = SettingsRowModifier,
            title = stringResource(R.string.settings_label_copy_device_info),
            onClick = onCopyDeviceInfo,
            showDivider = showDivider,
        )
        SettingsRow.CreateBackup -> LedgerRow(
            titleStyle = MaterialTheme.typography.bodyLarge,
            modifier = SettingsRowModifier,
            title = stringResource(R.string.settings_label_create_backup),
            onClick = onCreateBackup,
            showDivider = showDivider,
        )
        SettingsRow.RestoreBackup -> LedgerRow(
            titleStyle = MaterialTheme.typography.bodyLarge,
            modifier = SettingsRowModifier,
            title = stringResource(R.string.settings_label_restore_backup),
            onClick = onRestoreBackup,
            showDivider = showDivider,
        )
        SettingsRow.Rescan -> {
            // Same label column as the other rows (no leading icon). Inert while a scan runs; the secondary line says why.
            LedgerRow(
                titleStyle = MaterialTheme.typography.bodyLarge,
                modifier = SettingsRowModifier,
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
    SettingsRow.CopyDeviceInfo -> "copy-device-info"
    SettingsRow.CreateBackup -> "create-backup"
    SettingsRow.RestoreBackup -> "restore-backup"
    SettingsRow.Licenses -> "licenses"
    SettingsRow.Equalizer -> "equalizer"
    is SettingsRow.Theme -> "theme"
    is SettingsRow.VolumeNormalization -> "volume-normalization"
    is SettingsRow.HeadsetAutoPlay -> "headset-auto-play"
    is SettingsRow.SmartShuffle -> "smart-shuffle"
    is SettingsRow.MinimumLength -> "minimum-length"
    is SettingsRow.ExcludedFolders -> "excluded-folders"
    is SettingsRow.OnlineSources -> "online-sources"
    is SettingsRow.OnlineWifiOnly -> "online-wifi-only"
    SettingsRow.ClearOnlineData -> "clear-online-data"
}

private fun SettingsSectionTitle.stringRes(): Int = when (this) {
    SettingsSectionTitle.APPEARANCE -> R.string.settings_section_appearance
    SettingsSectionTitle.ABOUT -> R.string.settings_section_about
    SettingsSectionTitle.LIBRARY -> R.string.settings_section_library
    SettingsSectionTitle.DATA -> R.string.settings_section_data
    SettingsSectionTitle.ONLINE -> R.string.settings_section_online
    SettingsSectionTitle.AUDIO -> R.string.settings_section_audio
    SettingsSectionTitle.LICENSES -> R.string.settings_section_licenses
}

/** The alpha of a greyed-out row: the same dimming as the unexcludable folder rows. */
private const val DISABLED_ROW_ALPHA = 0.5f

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
