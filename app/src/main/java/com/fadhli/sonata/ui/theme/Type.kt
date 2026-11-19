package com.fadhli.sonata.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.fadhli.sonata.R

// Identity 2026-11 type system: Archivo Black for display/headings, Archivo
// for UI text (names, labels, buttons, body), JetBrains Mono only for data
// (times, counts, dates, sizes, paths) via SonataData and labelSmall. All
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

// Archivo: one variable file, width axis left at its default.
@OptIn(ExperimentalTextApi::class)
val Archivo = FontFamily(
    Font(R.font.archivo, weight = FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.archivo, weight = FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.archivo, weight = FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.archivo, weight = FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

private val defaultTypography = Typography()

val SonataTypography = defaultTypography.copy(
    displayLarge = defaultTypography.displayLarge.copy(fontFamily = ArchivoBlack),
    displayMedium = defaultTypography.displayMedium.copy(fontFamily = ArchivoBlack),
    displaySmall = defaultTypography.displaySmall.copy(fontFamily = ArchivoBlack),
    headlineLarge = defaultTypography.headlineLarge.copy(fontFamily = ArchivoBlack),
    headlineMedium = defaultTypography.headlineMedium.copy(fontFamily = ArchivoBlack),
    headlineSmall = defaultTypography.headlineSmall.copy(fontFamily = ArchivoBlack, fontSize = 28.sp),
    titleLarge = defaultTypography.titleLarge.copy(fontFamily = ArchivoBlack, fontSize = 24.sp),
    titleMedium = defaultTypography.titleMedium.copy(fontFamily = Archivo, fontWeight = FontWeight.SemiBold, fontSize = 15.sp),
    titleSmall = defaultTypography.titleSmall.copy(fontFamily = Archivo, fontWeight = FontWeight.Bold, fontSize = 13.sp),
    bodyLarge = defaultTypography.bodyLarge.copy(fontFamily = Archivo, fontWeight = FontWeight.Normal, fontSize = 15.sp),
    bodyMedium = defaultTypography.bodyMedium.copy(fontFamily = Archivo, fontWeight = FontWeight.Normal, fontSize = 13.sp),
    bodySmall = defaultTypography.bodySmall.copy(fontFamily = Archivo, fontWeight = FontWeight.Normal, fontSize = 13.sp),
    labelLarge = defaultTypography.labelLarge.copy(fontFamily = Archivo, fontWeight = FontWeight.Bold, fontSize = 15.sp),
    labelMedium = defaultTypography.labelMedium.copy(fontFamily = Archivo, fontWeight = FontWeight.Bold, fontSize = 13.sp),
    labelSmall = defaultTypography.labelSmall.copy(fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, fontSize = 13.sp),
)

/** Data text: times, counts, dates, sizes, paths, version. Tabular figures. */
val SonataData = TextStyle(
    fontFamily = JetBrainsMono,
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
    fontFeatureSettings = "tnum",
)
