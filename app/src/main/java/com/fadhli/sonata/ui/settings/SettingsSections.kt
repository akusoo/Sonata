package com.fadhli.sonata.ui.settings

import com.fadhli.sonata.data.library.DEFAULT_MIN_DURATION_SECONDS
import com.fadhli.sonata.data.prefs.ThemeMode
import com.fadhli.sonata.playback.ReplayGainMode
import com.fadhli.sonata.playback.SmartShuffleSimilarity

/**
 * The Settings screen's content as an ordered list of sections (i15-a). Adding a section (Backup, Crash log) is
 * one more entry in [buildSettingsSections]; the screen composable does not change.
 */

/** Section titles; the composable maps each to a string resource. */
enum class SettingsSectionTitle { APPEARANCE, ABOUT, LIBRARY, DATA, ONLINE, AUDIO, LICENSES }

/** Labels of the read-only About rows; the composable maps each to a string resource. */
enum class SettingsLabel { APP_NAME, VERSION_NAME, VERSION_CODE }

/** One row of a settings section. */
sealed interface SettingsRow {
    /** A read-only label/value row (About). */
    data class Info(val label: SettingsLabel, val value: String) : SettingsRow

    /** Number of tracks found. [count] is null while the library is still loading (a neutral placeholder, not 0). */
    data class TrackCount(val count: Int?) : SettingsRow

    /** Listened plays (i52, read-only). [count] is null while the history is still loading (a placeholder, not 0). */
    data class ListenedPlays(val count: Int?) : SettingsRow

    /** Action row (i98): copies the device-info text (version, phone, Android, a few settings) to the clipboard. */
    data object CopyDeviceInfo : SettingsRow

    /**
     * Value row (i125-b): the Theme choice ([mode] = LIGHT, DARK or SYSTEM). Opens the Theme sheet. The first row of
     * the Appearance section; its help line is drawn under it by the screen.
     */
    data class Theme(val mode: ThemeMode) : SettingsRow

    /** Action row: rescan the library (same action as the Library screen's rescan, i14). */
    data object Rescan : SettingsRow

    /** Action row (i99): saves a backup file (favorites, playlists, ratings, play counts, history, settings). */
    data object CreateBackup : SettingsRow

    /** Action row (i99): picks a backup file and previews it before anything is written. */
    data object RestoreBackup : SettingsRow

    /** Navigation row: opens the offline Licenses screen (i15-b). */
    data object Licenses : SettingsRow

    /** Action row: hands off to the phone's system equalizer panel (i16). Only present when the panel exists. */
    data object Equalizer : SettingsRow

    /**
     * Value row (i49-b): the ReplayGain mode ([mode] = OFF, TRACK or ALBUM), opens the volume normalization sheet to
     * change it. Always present in the Audio section, first in that section.
     */
    data class VolumeNormalization(val mode: ReplayGainMode) : SettingsRow

    /**
     * Toggle row (i51-b): "play on headphones", on or off ([enabled]), flips the saved preference. In the Audio
     * section after [VolumeNormalization] and before [Equalizer].
     */
    data class HeadsetAutoPlay(val enabled: Boolean) : SettingsRow

    /**
     * Value row (i67-b): smart shuffle's "how similar" level ([similarity] = STRICT, BALANCED or FREE), opens its
     * option sheet. In the Audio section after [HeadsetAutoPlay] and before [Equalizer].
     */
    data class SmartShuffle(val similarity: SmartShuffleSimilarity) : SettingsRow

    /** Value row (i50-b): the minimum track length, opens the minimum-length sheet. [seconds] 0 = off. */
    data class MinimumLength(val seconds: Int) : SettingsRow

    /** Navigation row (i50-b): opens Excluded folders. [count] = saved excluded folders (0 = none). */
    data class ExcludedFolders(val count: Int) : SettingsRow

    /**
     * Toggle row (i116-b): "Online sources", on or off ([enabled]). Turning it on the first time opens the explainer
     * first (see SettingsViewModel).
     */
    data class OnlineSources(val enabled: Boolean) : SettingsRow

    /** Toggle row (i116-b): "Wi-Fi only", [wifiOnly]. [rowEnabled] is false (greyed out) while Online sources is off. */
    data class OnlineWifiOnly(val wifiOnly: Boolean, val rowEnabled: Boolean) : SettingsRow

    /** Action row (i116-b): "Clear online data", always enabled (confirmation dialog first). */
    data object ClearOnlineData : SettingsRow
}

/** An ordered section of the Settings screen. */
data class SettingsSection(val title: SettingsSectionTitle, val rows: List<SettingsRow>)

/**
 * What the Settings screen draws. [onlineExplainerShowing] (i116-b) is true while the one-time Online sources
 * explainer is open; the switch stays off until its "Turn on".
 */
data class SettingsUiState(
    val sections: List<SettingsSection>,
    val onlineExplainerShowing: Boolean = false,
)

/**
 * Builds the ordered Settings sections from the inputs. Pure. The Data section (i99) sits after Library and is always
 * there, whatever the library count or equalizer say. [trackCount] null means the library has not
 * answered yet (the screen shows a placeholder, not 0). The Audio section is always present (i49-b): its first
 * row is the volume normalization row carrying [replayGainMode], then the headset auto-play row (i51-b) carrying
 * [headsetAutoPlay] (always present, off until the preference answers), then the smart shuffle row (i67-b) carrying
 * [smartShuffleSimilarity] (always present, balanced until the preference answers), then the system equalizer row
 * (i16) only when [equalizerAvailable] (a device without a panel gets Audio with the normalization, headset and
 * smart shuffle rows).
 * [listenedCount] null means the listening history has not answered yet (same placeholder rule as [trackCount]).
 * [minDurationSeconds] and [excludedFolderCount] are the saved library filter (i50-b); both rows sit after Rescan
 * in the Library section.
 */
fun buildSettingsSections(
    version: AppVersion,
    trackCount: Int?,
    listenedCount: Int? = null,
    equalizerAvailable: Boolean = false,
    /** The saved minimum track length (i50-b), 0 = off. */
    minDurationSeconds: Int = DEFAULT_MIN_DURATION_SECONDS,
    excludedFolderCount: Int = 0,
    /** The saved ReplayGain mode (i49-b); TRACK until the preference answers. */
    replayGainMode: ReplayGainMode = ReplayGainMode.TRACK,
    /** The saved headset auto-play switch (i51-b); off until the preference answers. */
    headsetAutoPlay: Boolean = false,
    /** The saved smart shuffle similarity (i67-b); BALANCED until the preference answers. */
    smartShuffleSimilarity: SmartShuffleSimilarity = SmartShuffleSimilarity.BALANCED,
    /** The saved Online sources switch (i116-b); off until the preference answers. */
    onlineSourcesEnabled: Boolean = false,
    /** The saved Wi-Fi only switch (i116-b); on until the preference answers. */
    onlineWifiOnly: Boolean = true,
    /** The saved Theme choice (i125-b); LIGHT until the preference answers. */
    themeMode: ThemeMode = ThemeMode.LIGHT,
): List<SettingsSection> = listOf(
    // i125-b: Appearance is the first section, with the Theme row.
    SettingsSection(
        title = SettingsSectionTitle.APPEARANCE,
        rows = listOf(SettingsRow.Theme(themeMode)),
    ),
    SettingsSection(
        title = SettingsSectionTitle.ABOUT,
        rows = listOf(
            SettingsRow.Info(SettingsLabel.APP_NAME, version.appName),
            SettingsRow.Info(SettingsLabel.VERSION_NAME, version.versionName),
            SettingsRow.Info(SettingsLabel.VERSION_CODE, version.versionCode.toString()),
            SettingsRow.CopyDeviceInfo,
        ),
    ),
    SettingsSection(
        title = SettingsSectionTitle.LIBRARY,
        rows = listOf(
            SettingsRow.TrackCount(trackCount),
            SettingsRow.ListenedPlays(listenedCount),
            SettingsRow.Rescan,
            SettingsRow.MinimumLength(minDurationSeconds),
            SettingsRow.ExcludedFolders(excludedFolderCount),
        ),
    ),
    // i99: the Data section, directly after Library. Always present, like Audio.
    SettingsSection(
        title = SettingsSectionTitle.DATA,
        rows = listOf(SettingsRow.CreateBackup, SettingsRow.RestoreBackup),
    ),
    // i116-b: the Online section, after Data and before Audio. Always there; the switch is off until its preference
    // answers, and Wi-Fi only is greyed out while the switch is off.
    SettingsSection(
        title = SettingsSectionTitle.ONLINE,
        rows = listOf(
            SettingsRow.OnlineSources(onlineSourcesEnabled),
            SettingsRow.OnlineWifiOnly(wifiOnly = onlineWifiOnly, rowEnabled = onlineSourcesEnabled),
            SettingsRow.ClearOnlineData,
        ),
    ),
    SettingsSection(
        title = SettingsSectionTitle.AUDIO,
        rows = buildList {
            add(SettingsRow.VolumeNormalization(replayGainMode))
            add(SettingsRow.HeadsetAutoPlay(headsetAutoPlay))
            add(SettingsRow.SmartShuffle(smartShuffleSimilarity))
            if (equalizerAvailable) add(SettingsRow.Equalizer)
        },
    ),
    SettingsSection(
        title = SettingsSectionTitle.LICENSES,
        rows = listOf(SettingsRow.Licenses),
    ),
)
