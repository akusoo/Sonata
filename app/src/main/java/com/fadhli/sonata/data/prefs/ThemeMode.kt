package com.fadhli.sonata.data.prefs

/**
 * The Theme choice in Settings > Appearance (i125-b). Stored in DataStore by enum name; [LIGHT] is the default and
 * the value for any unknown stored name. [SYSTEM] follows the phone's dark theme.
 *
 * CONTRACT (test-writer stub, i125-b): the shape only. The implementer owns the storage and may adjust it as long
 * as the tests in `PreferencesRepositoryTest`, `BackupThemeModeTest` and `SettingsViewModelThemeModeTest` still hold.
 */
enum class ThemeMode { LIGHT, DARK, SYSTEM }
