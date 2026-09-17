package com.fadhli.sonata.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import com.fadhli.sonata.R

// Concept C type system: Archivo Black for display/headings, JetBrains Mono
// for everything else (body, UI labels/chrome, data/timestamps). Both
// bundled as static resources — no downloadable-fonts network fetch, in
// keeping with the app's local-only design (see docs/PRD.md non-goals).

// Archivo Black ships as a single 900-weight cut; one entry is enough since
// FontFamily falls back to it for any requested weight.
val ArchivoBlack = FontFamily(
    Font(R.font.archivo_black, weight = FontWeight.Black),
)

// JetBrains Mono ships as a variable font; register the weights the type
// scale actually asks for (Normal/Medium/SemiBold/Bold).
@OptIn(ExperimentalTextApi::class)
val JetBrainsMono = FontFamily(
    Font(
        R.font.jetbrains_mono,
        weight = FontWeight.Normal,
        variationSettings = FontVariation.Settings(FontVariation.weight(400)),
    ),
    Font(
        R.font.jetbrains_mono,
        weight = FontWeight.Medium,
        variationSettings = FontVariation.Settings(FontVariation.weight(500)),
    ),
    Font(
        R.font.jetbrains_mono,
        weight = FontWeight.SemiBold,
        variationSettings = FontVariation.Settings(FontVariation.weight(600)),
    ),
    Font(
        R.font.jetbrains_mono,
        weight = FontWeight.Bold,
        variationSettings = FontVariation.Settings(FontVariation.weight(700)),
    ),
)

private val defaultTypography = Typography()

val SonataTypography = defaultTypography.copy(
    displayLarge = defaultTypography.displayLarge.copy(fontFamily = ArchivoBlack),
    displayMedium = defaultTypography.displayMedium.copy(fontFamily = ArchivoBlack),
    displaySmall = defaultTypography.displaySmall.copy(fontFamily = ArchivoBlack),
    headlineLarge = defaultTypography.headlineLarge.copy(fontFamily = ArchivoBlack),
    headlineMedium = defaultTypography.headlineMedium.copy(fontFamily = ArchivoBlack),
    headlineSmall = defaultTypography.headlineSmall.copy(fontFamily = ArchivoBlack),
    titleLarge = defaultTypography.titleLarge.copy(fontFamily = ArchivoBlack),
    titleMedium = defaultTypography.titleMedium.copy(fontFamily = ArchivoBlack),
    titleSmall = defaultTypography.titleSmall.copy(fontFamily = ArchivoBlack),
    bodyLarge = defaultTypography.bodyLarge.copy(fontFamily = JetBrainsMono),
    bodyMedium = defaultTypography.bodyMedium.copy(fontFamily = JetBrainsMono),
    bodySmall = defaultTypography.bodySmall.copy(fontFamily = JetBrainsMono),
    labelLarge = defaultTypography.labelLarge.copy(fontFamily = JetBrainsMono),
    labelMedium = defaultTypography.labelMedium.copy(fontFamily = JetBrainsMono),
    labelSmall = defaultTypography.labelSmall.copy(fontFamily = JetBrainsMono),
)
