package com.janata.servicepoint.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.janata.servicepoint.R

/*
 * Typography follows the Stitch design system ("Janata Service Point - Design System",
 * Stitch project 235160797687054256): Wix Madefor Display for display/headlines,
 * Instrument Sans for titles, body and labels, Spline Sans Mono for prices and codes.
 * Those fonts have no Bangla letters, so Bangla (the default language) keeps Hind Siliguri
 * with the same size scale.
 */

val HindSiliguri = FontFamily(
    Font(R.font.hind_siliguri_regular, FontWeight.Normal),
    Font(R.font.hind_siliguri_medium, FontWeight.Medium),
    Font(R.font.hind_siliguri_semibold, FontWeight.SemiBold),
    Font(R.font.hind_siliguri_bold, FontWeight.Bold),
)

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, vararg weights: Int): List<Font> = weights.map { w ->
    Font(res, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
}

val WixMadeforDisplay = FontFamily(variable(R.font.wix_madefor_display, 400, 500, 600, 700, 800))
val InstrumentSans = FontFamily(variable(R.font.instrument_sans, 400, 500, 600, 700))

/** Condensed bold display face for headlines (minimal app style: tall, tight, confident). */
val BarlowCondensed = FontFamily(
    Font(R.font.barlow_condensed_semibold, FontWeight.SemiBold),
    Font(R.font.barlow_condensed_bold, FontWeight.Bold),
    Font(R.font.barlow_condensed_extrabold, FontWeight.ExtraBold),
)

/** Stitch "mono" token: prices, booking codes, quantities. Use via [MonoNumbers]. */
val SplineSansMono = FontFamily(variable(R.font.spline_sans_mono, 400, 500, 600, 700))

private fun style(family: FontFamily, size: Int, line: Int, weight: FontWeight, spacing: TextUnit = 0.sp) =
    TextStyle(fontFamily = family, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp, letterSpacing = spacing)

/** Stitch type scale. [display] is used for headlines, [text] for everything else. */
private fun stitchScale(display: FontFamily, text: FontFamily) = Typography(
    displaySmall = style(display, 28, 34, FontWeight.Bold, (-0.4).sp),
    headlineLarge = style(display, 24, 30, FontWeight.Bold, (-0.3).sp),
    headlineMedium = style(display, 20, 26, FontWeight.Bold, (-0.2).sp),
    headlineSmall = style(display, 19, 25, FontWeight.Bold, (-0.2).sp),
    titleLarge = style(display, 18, 24, FontWeight.SemiBold, (-0.1).sp),
    titleMedium = style(text, 16, 22, FontWeight.SemiBold),
    titleSmall = style(text, 14, 20, FontWeight.SemiBold),
    bodyLarge = style(text, 15, 22, FontWeight.Normal),
    bodyMedium = style(text, 14, 20, FontWeight.Normal),
    bodySmall = style(text, 12, 16, FontWeight.Normal, 0.1.sp),
    labelLarge = style(text, 14, 20, FontWeight.SemiBold, 0.1.sp),
    labelMedium = style(text, 12, 16, FontWeight.SemiBold, 0.2.sp),
    labelSmall = style(text, 11, 14, FontWeight.SemiBold, 0.3.sp),
)

/** English UI: condensed bold headlines (Barlow Condensed) + clean body text (Instrument Sans). */
val JanataTypography = stitchScale(BarlowCondensed, InstrumentSans).let { t ->
    // Condensed faces read best a little larger and tighter.
    fun TextStyle.condensed(size: Int, line: Int, w: FontWeight = FontWeight.Bold) =
        copy(fontSize = size.sp, lineHeight = line.sp, fontWeight = w, letterSpacing = 0.sp)
    t.copy(
        displaySmall = t.displaySmall.condensed(34, 38, FontWeight.ExtraBold),
        headlineLarge = t.headlineLarge.condensed(30, 34, FontWeight.ExtraBold),
        headlineMedium = t.headlineMedium.condensed(24, 28),
        headlineSmall = t.headlineSmall.condensed(22, 26),
        titleLarge = t.titleLarge.condensed(21, 25, FontWeight.SemiBold),
    )
}

/** Bangla UI: Stitch sizes with Hind Siliguri (slightly taller lines for Bangla script). */
val JanataTypographyBn = stitchScale(HindSiliguri, HindSiliguri).let { t ->
    fun TextStyle.bn() = copy(lineHeight = (fontSize.value * 1.45f).sp, letterSpacing = 0.sp)
    t.copy(
        displaySmall = t.displaySmall.bn(), headlineLarge = t.headlineLarge.bn(), headlineMedium = t.headlineMedium.bn(),
        headlineSmall = t.headlineSmall.bn(), titleLarge = t.titleLarge.bn(), titleMedium = t.titleMedium.bn(),
        titleSmall = t.titleSmall.bn(), bodyLarge = t.bodyLarge.bn(), bodyMedium = t.bodyMedium.bn(),
        bodySmall = t.bodySmall.bn(), labelLarge = t.labelLarge.bn(), labelMedium = t.labelMedium.bn(),
        labelSmall = t.labelSmall.bn(),
    )
}

/** Stitch mono style for money and codes (৳ falls back to the system font). */
val MonoNumbers = TextStyle(fontFamily = SplineSansMono, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp)
