package com.fadhli.sonata.ui.settings

/**
 * CONTRACT STUB (i15-a): types and signatures only, so the tests compile. The implementer owns the real
 * bodies and may adjust these shapes as long as the tests in SettingsSectionsTest still hold.
 */

/** Section titles; the composable maps each to a string resource. */
enum class SettingsSectionTitle { ABOUT, LIBRARY }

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
}

/** An ordered section of the Settings screen. */
data class SettingsSection(val title: SettingsSectionTitle, val rows: List<SettingsRow>)

/** What the Settings screen draws. */
data class SettingsUiState(val sections: List<SettingsSection>)

/** Builds the ordered Settings sections from the inputs. Pure. */
fun buildSettingsSections(version: AppVersion, trackCount: Int?): List<SettingsSection> = emptyList()
