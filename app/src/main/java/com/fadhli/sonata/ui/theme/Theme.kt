package com.fadhli.sonata.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// Concept C ("Deconstructed") — one fixed light ink-on-newsprint identity.
// No light/dark toggle, no Material You dynamic color: see docs/PRD.md's
// Aesthetic principle. `shock` is mapped to `primary` but is only ever
// spent as a line/underline/"tape" accent at call sites — never a shape
// fill/background.
private val SonataColorScheme = lightColorScheme(
    primary = SonataShock,
    onPrimary = SonataPaper,
    primaryContainer = SonataPaper2,
    onPrimaryContainer = SonataInk,
    inversePrimary = SonataShock,
    secondary = SonataInkSoft,
    onSecondary = SonataPaper,
    background = SonataPaper,
    onBackground = SonataInk,
    surface = SonataPaper,
    onSurface = SonataInk,
    surfaceVariant = SonataPaper2,
    onSurfaceVariant = SonataInkSoft,
    surfaceContainerLowest = SonataPaper,
    surfaceContainerLow = SonataPaper,
    surfaceContainer = SonataPaper2,
    surfaceContainerHigh = SonataPaper2,
    surfaceContainerHighest = SonataPaper2,
    outline = SonataInkSoft,
    outlineVariant = SonataPaper2,
    inverseSurface = SonataInk,
    inverseOnSurface = SonataPaper,
)

@Composable
fun SonataTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SonataColorScheme,
        typography = SonataTypography,
        content = content,
    )
}
