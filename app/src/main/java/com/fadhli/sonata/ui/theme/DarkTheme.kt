package com.fadhli.sonata.ui.theme

import com.fadhli.sonata.data.prefs.ThemeMode

/**
 * Whether the dark theme is on for [mode]: LIGHT is never dark, DARK always is, and SYSTEM follows [systemDark]
 * (the phone's `isSystemInDarkTheme()`). Pure, so `MainActivity` and the tests can call it without a Compose context.
 */
fun resolveDarkTheme(mode: ThemeMode, systemDark: Boolean): Boolean =
    when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> systemDark
    }
