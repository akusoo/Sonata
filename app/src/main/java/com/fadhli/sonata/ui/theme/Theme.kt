package com.fadhli.sonata.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Concept C ("Deconstructed") identity, in two palettes (identity 2026-11, issue #125): the light ink-on-newsprint
// set and the dark set with the same roles. The theme is chosen by SonataTheme's darkTheme (see DarkTheme.kt and
// the Theme setting). No Material You dynamic color: see docs/PRD.md's Aesthetic principle.
//
// `primary` maps to the accent-strong tone (the contrast-safe accent for icon tint/text), never to the shock accent:
// shock is a decorative line/underline/"tape" accent and stays out of every Material3 role. Decorative colors that
// have no Material role go through [SonataExtraColors] instead.
private val SonataColorScheme = lightColorScheme(
    primary = SonataAccentStrong,
    onPrimary = SonataPaper,
    primaryContainer = SonataPaper2,
    onPrimaryContainer = SonataInk,
    inversePrimary = SonataAccentStrong,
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

// Same role mapping as the light scheme, with the dark tones (README "Colors", dark column).
private val SonataDarkColorScheme = darkColorScheme(
    primary = SonataAccentStrongDark,
    onPrimary = SonataPaperDark,
    primaryContainer = SonataPaper2Dark,
    onPrimaryContainer = SonataInkDark,
    inversePrimary = SonataAccentStrongDark,
    secondary = SonataInkSoftDark,
    onSecondary = SonataPaperDark,
    background = SonataPaperDark,
    onBackground = SonataInkDark,
    surface = SonataPaperDark,
    onSurface = SonataInkDark,
    surfaceVariant = SonataPaper2Dark,
    onSurfaceVariant = SonataInkSoftDark,
    surfaceContainerLowest = SonataPaperDark,
    surfaceContainerLow = SonataPaperDark,
    surfaceContainer = SonataPaper2Dark,
    surfaceContainerHigh = SonataPaper2Dark,
    surfaceContainerHighest = SonataPaper2Dark,
    outline = SonataInkSoftDark,
    outlineVariant = SonataPaper2Dark,
    inverseSurface = SonataInkDark,
    inverseOnSurface = SonataPaperDark,
)

/**
 * The decorative colors of the active theme that Material has no role for (i125-b). Read them with
 * `LocalSonataExtraColors.current` from a composable; never pick the light constants directly, or the dark theme
 * keeps the light tone on that element.
 *
 * - [shock]: the accent, decoration only (underlines, rules, tape, progress fill, equalizer bar). Never text or icon.
 * - [paper2]: the halftone background and the pressed/selected tone. Same value as `colorScheme.surfaceVariant`.
 * - [raised]: sheets and dialogs (one step up from the ground in dark; the ground in light).
 * - [rule] / [ruleSoft]: dashed hairlines and the scrubber track.
 * - [scrim]: behind sheets and dialogs.
 * - [playDisc] / [playGlyph] / [onAccent]: the Now Playing disc and the glyphs on the pink mini-player disc.
 */
@Immutable
data class SonataExtraColors(
    val shock: Color,
    val paper2: Color,
    val raised: Color,
    val rule: Color,
    val ruleSoft: Color,
    val scrim: Color,
    val playDisc: Color,
    val playGlyph: Color,
    val onAccent: Color,
)

private val LightExtraColors = SonataExtraColors(
    shock = SonataShock,
    paper2 = SonataPaper2,
    raised = SonataPaper,
    rule = SonataRule,
    ruleSoft = SonataRuleSoft,
    scrim = SonataScrim,
    playDisc = SonataPlayDisc,
    playGlyph = SonataPlayGlyph,
    onAccent = SonataOnAccent,
)

private val DarkExtraColors = SonataExtraColors(
    shock = SonataShock,
    paper2 = SonataPaper2Dark,
    raised = SonataPaper2Dark,
    rule = SonataRuleDark,
    ruleSoft = SonataRuleSoftDark,
    scrim = SonataScrimDark,
    playDisc = SonataPlayDiscDark,
    playGlyph = SonataPlayGlyphDark,
    onAccent = SonataOnAccentDark,
)

/** Provided by [SonataTheme]. The default is the light set, so a preview or test without a theme still draws. */
val LocalSonataExtraColors = staticCompositionLocalOf { LightExtraColors }

/**
 * The app theme. [darkTheme] picks the light or dark palette (default light, so existing callers and previews are
 * unchanged). Album art is never themed. The switch is a plain recomposition: no activity recreate.
 */
@Composable
fun SonataTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    val colorScheme = if (darkTheme) SonataDarkColorScheme else SonataColorScheme
    val extraColors = if (darkTheme) DarkExtraColors else LightExtraColors
    CompositionLocalProvider(LocalSonataExtraColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = SonataTypography,
            content = content,
        )
    }
}
