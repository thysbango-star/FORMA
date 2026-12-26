package com.rovian.forma.color

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.PI

/**
 * Every colour a Rovian screen needs, for one accent in one mode. Built by [ColorEngine.theme]: every text role
 * passes WCAG AA (4.5:1) on the backgrounds it sits on, in light and dark mode, for any accent the person picks.
 */
@Immutable
data class RovianTheme(
    val dark: Boolean,
    val seed: Color,
    /** The page. */
    val background: Color,
    /** Tiles and cards on the page. */
    val surface: Color,
    val ink: Color,
    /** Quieter text: still 4.5:1 on [background] and [surface]. */
    val ink2: Color,
    /** The accent as text, links and icons: 4.5:1 on [background] and [surface]. */
    val accent: Color,
    /** The accent as a fill (buttons, the tab lens, rings). */
    val accentVivid: Color,
    /** Text and icons on [accentVivid]: white or ink, whichever passes. */
    val onAccent: Color,
    /** A soft tint of the accent, for tinted buttons and selected rows. */
    val accentContainer: Color,
    val onAccentContainer: Color,
    /** Liquid Glass tint, top to bottom, picking the accent up faintly. */
    val glassTop: Color,
    val glassBottom: Color,
    /** Hairlines and the edge of outline buttons. */
    val hairline: Color,
) {
    /** Steps through the theme's colours, for checks and for animating between themes. */
    internal val all: List<Color> get() = listOf(
        seed, background, surface, ink, ink2, accent, accentVivid, onAccent, accentContainer, onAccentContainer,
        glassTop, glassBottom, hairline,
    )
}

/**
 * Rovian's colour engine: one seed colour in (electric blue by default, or whatever accent the person picks), a
 * whole theme out. It works in OKLab, so tints keep their hue and contrast is measured, not guessed.
 *
 * Rovian's warm greys stay the base in every theme; the accent colours what you touch and, faintly, the glass.
 * [neutralTint] (0..1) lets the accent tint the greys too, for themes with more pop.
 */
object ColorEngine {
    /** Rovian's signature electric blue. */
    val ElectricBlue = Color(0xFF1F6BFF)

    /** The accents Forma offers; the person can also pick any colour. */
    val Accents = listOf(ElectricBlue, Color(0xFFE06E1F), Color(0xFF2E9E57), Color(0xFF7A5AF5))

    private val White = Color(0xFFFFFFFF)

    /** Rovian's warm neutrals, measured from the design tokens (OKLCH). */
    private val LightNeutrals = listOf(Oklch(0.9584, 0.0029, 84.56), Oklch(1.0, 0.0, 89.9), Oklch(0.1875, 0.0026, 67.67), Oklch(0.5107, 0.0109, 62.43))
    private val DarkNeutrals = listOf(Oklch(0.1551, 0.0027, 67.63), Oklch(0.2365, 0.0049, 67.59), Oklch(0.9626, 0.0051, 67.76), Oklch(0.6993, 0.0111, 67.64))

    private const val AA = 4.5

    fun theme(seed: Color = ElectricBlue, dark: Boolean = false, neutralTint: Float = 0f): RovianTheme {
        val s = Ok.lch(seed)
        val neutrals = (if (dark) DarkNeutrals else LightNeutrals).map { neutral(it, s.h, neutralTint.toDouble()) }
        val (background, surface, ink, ink2) = neutrals
        val passesOnPage = { c: Color -> Ok.contrast(c, background) >= AA && Ok.contrast(c, surface) >= AA }

        // The accent as text: in light mode the lightest tone that passes; in dark mode a lighter, softer tone.
        val accent = if (!dark) search(s.l, s.c, s.h, -0.005, passesOnPage)
        else search((s.l + 0.10).coerceIn(0.62, 0.86), s.c * 0.75, s.h, 0.005, passesOnPage)

        // The accent as a fill, and what goes on it.
        val inkOnFill = neutral(LightNeutrals[2], s.h, 0.0)
        val seedColor = Ok.color(s)
        val onWhite = Ok.contrast(White, seedColor)
        val onInk = Ok.contrast(inkOnFill, seedColor)
        val (vivid, onAccent) = when {
            maxOf(onWhite, onInk) >= AA -> seedColor to (if (onWhite >= onInk) White else inkOnFill)
            else -> {
                val darker = searchWithL(s.l, s.c, s.h, -0.005) { Ok.contrast(White, it) >= AA }
                val lighter = searchWithL(s.l, s.c, s.h, 0.005) { Ok.contrast(inkOnFill, it) >= AA }
                if (kotlin.math.abs(darker.second - s.l) <= kotlin.math.abs(lighter.second - s.l)) darker.first to White
                else lighter.first to inkOnFill
            }
        }

        val container = if (!dark) Ok.color(0.93, s.c * 0.18, s.h) else Ok.color(0.27, s.c * 0.30, s.h)
        val a = Ok.lch(accent)
        val onContainer = search(a.l, a.c, a.h, if (dark) 0.005 else -0.005) { Ok.contrast(it, container) >= AA }

        val glassBase = if (!dark) Ok.lerp(White, container, 0.06f) else Ok.lerp(White, accent, 0.10f)
        val glassTop = glassBase.copy(alpha = if (dark) 0.15f else 0.72f)
        val glassBottom = glassBase.copy(alpha = if (dark) 0.06f else 0.40f)
        val hairline = ink.copy(alpha = if (dark) 0.14f else 0.10f)

        return RovianTheme(
            dark = dark, seed = seed, background = background, surface = surface, ink = ink, ink2 = ink2,
            accent = accent, accentVivid = vivid, onAccent = onAccent, accentContainer = container,
            onAccentContainer = onContainer, glassTop = glassTop, glassBottom = glassBottom, hairline = hairline,
        )
    }

    /**
     * Twelve tones of [seed] from near-white to near-black, its own hue throughout, most colourful around the
     * seed's lightness and calmer toward the ends.
     */
    fun ramp(seed: Color): List<Color> {
        val s = Ok.lch(seed)
        return RampLightness.map { l ->
            val span = if (l > s.l) 1.0 - s.l else s.l
            val d = if (span > 0) (l - s.l) / span else 0.0
            Ok.color(l, s.c * maxOf(0.05, 1.0 - 0.85 * d * d), s.h)
        }
    }

    internal val RampLightness = listOf(0.97, 0.93, 0.86, 0.78, 0.70, 0.62, 0.54, 0.46, 0.38, 0.30, 0.22, 0.15)

    /** A theme part of the way from [from] to [to], blended in OKLab: animate [t] for a smooth change of theme. */
    fun lerp(from: RovianTheme, to: RovianTheme, t: Float): RovianTheme {
        fun m(x: Color, y: Color) = Ok.lerp(x, y, t)
        return RovianTheme(
            dark = if (t < 0.5f) from.dark else to.dark,
            seed = m(from.seed, to.seed), background = m(from.background, to.background), surface = m(from.surface, to.surface),
            ink = m(from.ink, to.ink), ink2 = m(from.ink2, to.ink2), accent = m(from.accent, to.accent),
            accentVivid = m(from.accentVivid, to.accentVivid), onAccent = m(from.onAccent, to.onAccent),
            accentContainer = m(from.accentContainer, to.accentContainer), onAccentContainer = m(from.onAccentContainer, to.onAccentContainer),
            glassTop = m(from.glassTop, to.glassTop), glassBottom = m(from.glassBottom, to.glassBottom), hairline = m(from.hairline, to.hairline),
        )
    }

    /** A Rovian neutral, optionally nudged toward the accent's hue by [tint]. */
    private fun neutral(n: Oklch, seedHue: Double, tint: Double): Color {
        val base = n.toLab()
        val r = seedHue * PI / 180.0
        val a = base.a + tint * 0.02 * cos(r)
        val b = base.b + tint * 0.02 * sin(r)
        var hue = atan2(b, a) * 180.0 / PI
        if (hue < 0) hue += 360.0
        return Ok.color(n.l, hypot(a, b), hue)
    }

    /** From lightness [l], steps by [step] until [ok] holds (or lightness runs out). */
    private fun search(l: Double, c: Double, h: Double, step: Double, ok: (Color) -> Boolean): Color =
        searchWithL(l, c, h, step, ok).first

    private fun searchWithL(l: Double, c: Double, h: Double, step: Double, ok: (Color) -> Boolean): Pair<Color, Double> {
        var lightness = l.coerceIn(0.0, 1.0)
        var color = Ok.color(lightness, c, h)
        var n = 0
        while (!ok(color) && n < 400 && lightness in 0.0..1.0) {
            lightness = (lightness + step).coerceIn(0.0, 1.0)
            color = Ok.color(lightness, c, h)
            n++
            if (lightness == 0.0 || lightness == 1.0) break
        }
        return color to lightness
    }
}
