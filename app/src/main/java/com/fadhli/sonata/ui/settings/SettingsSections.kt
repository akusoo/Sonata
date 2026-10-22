package com.fadhli.sonata.ui.settings

/**
 * The Settings screen's content as an ordered list of sections (i15-a). Adding a section (Audio, Backup,
 * Crash log) is one more entry in [buildSettingsSections]; the screen composable does not change.
 */

/** Section titles; the composable maps each to a string resource. */
enum class SettingsSectionTitle { ABOUT, LIBRARY, LICENSES }

/** Labels of the read-only About rows; the composable maps each to a string resource. */
enum class SettingsLabel { APP_NAME, VERSION_NAME, VERSION_CODE }

/** One row of a settings section. */
sealed interface SettingsRow {
    /** A read-only label/value row (About). */
    data class Info(val label: SettingsLabel, val value: String) : SettingsRow

    /** Number of tracks found. [count] is null while the library is still loading (a neutral placeholder, not 0). */
    data class TrackCount(val count: Int?) : SettingsRow

    /** Action row: rescan the library (same action as the Library screen's rescan, i14). */
    data object Rescan : SettingsRow

    /** Navigation row: opens the offline Licenses screen (i15-b). */
    data object Licenses : SettingsRow
}

/** An ordered section of the Settings screen. */
data class SettingsSection(val title: SettingsSectionTitle, val rows: List<SettingsRow>)

/** What the Settings screen draws. */
data class SettingsUiState(val sections: List<SettingsSection>)

/**
 * Builds the ordered Settings sections from the inputs. Pure. [trackCount] null means the library has not
 * answered yet (the screen shows a placeholder, not 0).
 */
fun buildSettingsSections(version: AppVersion, trackCount: Int?): List<SettingsSection> = listOf(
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
            SettingsRow.Rescan,
        ),
    ),
    SettingsSection(
        title = SettingsSectionTitle.LICENSES,
        rows = listOf(SettingsRow.Licenses),
    ),
)
