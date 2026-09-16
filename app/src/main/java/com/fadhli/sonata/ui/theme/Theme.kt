package com.fadhli.sonata.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = SonataPrimaryLight,
    onPrimary = SonataOnPrimaryLight,
    background = SonataBackgroundLight,
    onBackground = SonataOnBackgroundLight,
)

private val DarkColors = darkColorScheme(
    primary = SonataPrimaryDark,
    onPrimary = SonataOnPrimaryDark,
    background = SonataBackgroundDark,
    onBackground = SonataOnBackgroundDark,
)

/**
 * App-wide theme. Uses Material You dynamic color on Android 12+ (matches the
 * user's wallpaper/system palette) and falls back to the static Sonata palette
 * on older devices. See docs/PRD.md for the "fast and aesthetic" design intent.
 */
@Composable
fun SonataTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = SonataTypography,
        content = content,
    )
}
