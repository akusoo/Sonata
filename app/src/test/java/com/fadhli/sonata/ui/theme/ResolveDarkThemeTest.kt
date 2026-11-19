package com.fadhli.sonata.ui.theme

import com.fadhli.sonata.data.prefs.ThemeMode
import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** [resolveDarkTheme] (i125-b): LIGHT is never dark, DARK always is, SYSTEM follows the phone's dark theme. */
class ResolveDarkThemeTest {

    @Test
    fun `LIGHT is light even when the system is dark`() {
        assertThat(resolveDarkTheme(ThemeMode.LIGHT, systemDark = true)).isFalse()
    }

    @Test
    fun `LIGHT is light when the system is light`() {
        assertThat(resolveDarkTheme(ThemeMode.LIGHT, systemDark = false)).isFalse()
    }

    @Test
    fun `DARK is dark even when the system is light`() {
        assertThat(resolveDarkTheme(ThemeMode.DARK, systemDark = false)).isTrue()
    }

    @Test
    fun `DARK is dark when the system is dark`() {
        assertThat(resolveDarkTheme(ThemeMode.DARK, systemDark = true)).isTrue()
    }

    @Test
    fun `SYSTEM is dark when the system is dark`() {
        assertThat(resolveDarkTheme(ThemeMode.SYSTEM, systemDark = true)).isTrue()
    }

    @Test
    fun `SYSTEM is light when the system is light`() {
        assertThat(resolveDarkTheme(ThemeMode.SYSTEM, systemDark = false)).isFalse()
    }
}
