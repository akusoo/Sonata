package com.fadhli.sonata.ui.theme

import com.fadhli.sonata.data.prefs.ThemeMode

/**
 * Whether the dark theme is on for [mode]: LIGHT is never dark, DARK always is, and SYSTEM follows [systemDark]
 * (the phone's `isSystemInDarkTheme()`). Pure, so `MainActivity` and the tests can call it without a Compose context.
 *
 * CONTRACT (test-writer stub, i125-b): body not implemented yet; the implementer fills it in.
 */
fun resolveDarkTheme(mode: ThemeMode, systemDark: Boolean): Boolean =
    TODO("i125-b: resolveDarkTheme is not implemented yet")
