package com.fadhli.sonata.data.prefs

/**
 * The Theme choice in Settings > Appearance (i125-b). Stored in DataStore by enum name; [LIGHT] is the default and
 * the value for any unknown stored name. [SYSTEM] follows the phone's dark theme.
 */
enum class ThemeMode { LIGHT, DARK, SYSTEM }
