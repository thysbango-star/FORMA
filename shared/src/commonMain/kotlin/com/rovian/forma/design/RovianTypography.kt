package com.rovian.forma.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.rovian.forma.resources.Res
import com.rovian.forma.resources.inter
import org.jetbrains.compose.resources.Font

/**
 * UI 27 typography, in the Rovian design pattern. Inter (variable, bundled, OFL) is the only typeface:
 * weights 400 / 500 / 600 / 700 / 800 and an optical size that follows the text size (Inter's text cut
 * at 14, its display cut at 32). Changing numbers use tabular figures ([tabular]). Inter replaced
 * Roboto Flex on 12 December 2026 so every Rovian app shares one face.
 *
 * Letter spacing stays inside the UI 27 ranges: display -0.5 to -0.25, headline -0.25 to 0,
 * title 0, body 0 to 0.15, label 0.1 to 0.25 (sp).
 */
@Immutable
data class RovianTypography(
    val displayLarge: TextStyle,
    val displayMedium: TextStyle,
    val displaySmall: TextStyle,
    val headlineLarge: TextStyle,
    val headlineMedium: TextStyle,
    val headlineSmall: TextStyle,
    val titleLarge: TextStyle,
    val titleMedium: TextStyle,
    val titleSmall: TextStyle,
    val bodyLarge: TextStyle,
    val bodyMedium: TextStyle,
    val bodySmall: TextStyle,
    val labelLarge: TextStyle,
    val labelMedium: TextStyle,
    val labelSmall: TextStyle,
    /** The bundled Inter family for each optical-size band, for one-off sizes (clock faces). */
    val families: OpticalFamilies,
) {
    /** All 15 styles with their names, in scale order (used by the specimen). */
    val all: List<Pair<String, TextStyle>> get() = listOf(
        "displayLarge" to displayLarge, "displayMedium" to displayMedium, "displaySmall" to displaySmall,
        "headlineLarge" to headlineLarge, "headlineMedium" to headlineMedium, "headlineSmall" to headlineSmall,
        "titleLarge" to titleLarge, "titleMedium" to titleMedium, "titleSmall" to titleSmall,
        "bodyLarge" to bodyLarge, "bodyMedium" to bodyMedium, "bodySmall" to bodySmall,
        "labelLarge" to labelLarge, "labelMedium" to labelMedium, "labelSmall" to labelSmall,
    )
}

/** Inter at five optical sizes. Each family carries weights 400 to 800. */
@Immutable
data class OpticalFamilies(
    val caption: FontFamily,   // opsz 14
    val text: FontFamily,      // opsz 16
    val title: FontFamily,     // opsz 22
    val headline: FontFamily,  // opsz 28
    val display: FontFamily,   // opsz 32
) {
    fun forSize(size: TextUnit): FontFamily = when {
        size.value < 14f -> caption
        size.value < 20f -> text
        size.value < 30f -> title
        size.value < 44f -> headline
        else -> display
    }
}

val RovianWeights = listOf(400, 500, 600, 700, 800)

/** Tabular figures, for any number that changes while you look at it. */
fun TextStyle.tabular(): TextStyle = copy(fontFeatureSettings = "tnum")

@OptIn(ExperimentalTextApi::class)
@Composable
private fun inter(opsz: Float): FontFamily = FontFamily(
    RovianWeights.map { w ->
        Font(
            Res.font.inter,
            weight = FontWeight(w),
            style = FontStyle.Normal,
            variationSettings = FontVariation.Settings(
                FontVariation.weight(w),
                // The raw axis, not opticalSizing(TextUnit): that one needs a density, which the desktop loader rejects.
                // Inter's optical size runs from 14 (text) to 32 (display).
                FontVariation.Setting("opsz", opsz.coerceIn(14f, 32f)),
            ),
        )
    }
)

private fun style(family: FontFamily, size: Int, line: Int, weight: Int, tracking: Float) = TextStyle(
    fontFamily = family,
    fontSize = size.sp,
    lineHeight = line.sp,
    fontWeight = FontWeight(weight),
    letterSpacing = tracking.sp,
)

private fun build(f: OpticalFamilies) = RovianTypography(
    displayLarge = style(f.display, 57, 64, 700, -0.50f),
    displayMedium = style(f.display, 45, 52, 700, -0.40f),
    displaySmall = style(f.headline, 36, 44, 600, -0.25f),
    headlineLarge = style(f.headline, 32, 40, 600, -0.25f),
    headlineMedium = style(f.title, 28, 36, 600, -0.15f),
    headlineSmall = style(f.title, 24, 32, 600, 0f),
    titleLarge = style(f.title, 22, 28, 600, 0f),
    titleMedium = style(f.text, 17, 24, 600, 0f),
    titleSmall = style(f.text, 15, 20, 600, 0f),
    bodyLarge = style(f.text, 17, 24, 400, 0f),
    bodyMedium = style(f.text, 15, 22, 400, 0.10f),
    bodySmall = style(f.caption, 13, 18, 400, 0.15f),
    labelLarge = style(f.text, 15, 20, 500, 0.10f),
    labelMedium = style(f.caption, 13, 16, 500, 0.15f),
    labelSmall = style(f.caption, 11, 14, 500, 0.25f),
    families = f,
)

/** Builds the UI 27 type scale from the bundled font. Call once near the root and provide it. */
@Composable
fun rememberRovianTypography(): RovianTypography {
    val families = OpticalFamilies(
        caption = inter(14f),
        text = inter(16f),
        title = inter(22f),
        headline = inter(28f),
        display = inter(32f),
    )
    return build(families)
}

/** Fallback (system font) until a screen provides the bundled scale. */
val FallbackTypography: RovianTypography = FontFamily.Default.let { d ->
    build(OpticalFamilies(d, d, d, d, d))
}

val LocalRovianType = staticCompositionLocalOf { FallbackTypography }
