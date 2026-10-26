package com.fadhli.sonata.ui.settings

/**
 * The Settings screen's content as an ordered list of sections (i15-a). Adding a section (Audio, Backup,
 * Crash log) is one more entry in [buildSettingsSections]; the screen composable does not change.
 */

/** Section titles; the composable maps each to a string resource. */
enum class SettingsSectionTitle { ABOUT, LIBRARY, AUDIO, LICENSES }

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

    /** Action row: rescan the library (same action as the Library screen's rescan, i14). */
    data object Rescan : SettingsRow

    /** Navigation row: opens the offline Licenses screen (i15-b). */
    data object Licenses : SettingsRow

    /** Action row: hands off to the phone's system equalizer panel (i16). Only present when the panel exists. */
    data object Equalizer : SettingsRow

    /** i50-b CONTRACT STUB: value row, opens the minimum-length sheet. [seconds] 0 = off. Not emitted yet. */
    data class MinimumLength(val seconds: Int) : SettingsRow

    /** i50-b CONTRACT STUB: navigation row, opens Excluded folders. [count] = saved excluded folders. Not emitted yet. */
    data class ExcludedFolders(val count: Int) : SettingsRow
}

/** An ordered section of the Settings screen. */
data class SettingsSection(val title: SettingsSectionTitle, val rows: List<SettingsRow>)

/** What the Settings screen draws. */
data class SettingsUiState(val sections: List<SettingsSection>)

/**
 * Builds the ordered Settings sections from the inputs. Pure. [trackCount] null means the library has not
 * answered yet (the screen shows a placeholder, not 0). [equalizerAvailable] adds the Audio section (i16) with
 * the system equalizer row; without a panel on the device there is no Audio section at all. [listenedCount] null
 * means the listening history has not answered yet (same placeholder rule as [trackCount]).
 */
fun buildSettingsSections(
    version: AppVersion,
    trackCount: Int?,
    listenedCount: Int? = null,
    equalizerAvailable: Boolean = false,
    // i50-b CONTRACT STUB: the two library filter rows are not emitted yet (see the tests); the implementer adds them.
    minDurationSeconds: Int = 30,
    excludedFolderCount: Int = 0,
): List<SettingsSection> = listOfNotNull(
    SettingsSection(
        title = SettingsSectionTitle.ABOUT,
        rows = listOf(
            SettingsRow.Info(SettingsLabel.APP_NAME, version.appName),
            SettingsRow.Info(SettingsLabel.VERSION_NAME, version.versionName),
            SettingsRow.Info(SettingsLabel.VERSION_CODE, version.versionCode.toString()),
        ),
    ),
    SettingsSection(
        title = SettingsSectionTitle.LIBRARY,
        rows = listOf(
            SettingsRow.TrackCount(trackCount),
            SettingsRow.ListenedPlays(listenedCount),
            SettingsRow.Rescan,
        ),
    ),
    if (equalizerAvailable) {
        SettingsSection(
            title = SettingsSectionTitle.AUDIO,
            rows = listOf(SettingsRow.Equalizer),
        )
    } else {
        null
    },
    SettingsSection(
        title = SettingsSectionTitle.LICENSES,
        rows = listOf(SettingsRow.Licenses),
    ),
)
