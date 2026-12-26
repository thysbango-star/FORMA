package com.rovian.forma.color

import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.PI

/**
 * OKLab: a colour space where equal steps look equal, so the colour engine can lighten, darken, blend and animate
 * colours without them going grey or shifting hue. [l] is lightness (0 black to 1 white), [a] green–red, [b] blue–yellow.
 */
data class Oklab(val l: Double, val a: Double, val b: Double) {
    val chroma: Double get() = hypot(a, b)
    /** Hue in degrees, 0–360. */
    val hue: Double get() = (atan2(b, a) * 180.0 / PI).let { if (it < 0) it + 360.0 else it }
    fun toLch() = Oklch(l, chroma, hue)
}

/** OKLab as lightness, chroma (colourfulness) and hue in degrees: the easy form for building ramps. */
data class Oklch(val l: Double, val c: Double, val h: Double) {
    fun toLab(): Oklab {
        val r = h * PI / 180.0
        return Oklab(l, c * cos(r), c * sin(r))
    }
}

/** Conversions, gamut mapping and contrast, all in plain Kotlin. */
object Ok {
    private fun cbrt(x: Double): Double = if (x < 0) -(-x).pow(1.0 / 3.0) else x.pow(1.0 / 3.0)
    private fun toLinear(c: Double) = if (c <= 0.04045) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
    private fun toGamma(c: Double) = if (c <= 0.0031308) 12.92 * c else 1.055 * c.pow(1.0 / 2.4) - 0.055

    fun lab(color: Color): Oklab = labOfRgb(color.red.toDouble(), color.green.toDouble(), color.blue.toDouble())

    fun lch(color: Color): Oklch = lab(color).toLch()

    internal fun labOfRgb(red: Double, green: Double, blue: Double): Oklab {
        val r = toLinear(red); val g = toLinear(green); val b = toLinear(blue)
        val l = cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b)
        val m = cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b)
        val s = cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b)
        return Oklab(
            0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
            1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
            0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s,
        )
    }

    /** Linear sRGB for an OKLab colour; may fall outside 0..1 when the colour is out of gamut. */
    private fun linearOf(lab: Oklab): DoubleArray {
        val l = (lab.l + 0.3963377774 * lab.a + 0.2158037573 * lab.b).pow(3)
        val m = (lab.l - 0.1055613458 * lab.a - 0.0638541728 * lab.b).pow(3)
        val s = (lab.l - 0.0894841775 * lab.a - 1.2914855480 * lab.b).pow(3)
        return doubleArrayOf(
            4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
            -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
            -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s,
        )
    }

    private fun inGamut(lch: Oklch): Boolean = linearOf(lch.toLab()).all { it >= -1e-4 && it <= 1.0 + 1e-4 }

    /**
     * The sRGB colour for [lch], keeping its lightness and hue and lowering only its chroma until a screen can show
     * it. The result is rounded to whole 8-bit steps, so contrast checks see exactly what a screen shows.
     */
    fun color(lch: Oklch, alpha: Float = 1f): Color {
        val l = lch.l.coerceIn(0.0, 1.0)
        var c = lch.c.coerceAtLeast(0.0)
        if (!inGamut(Oklch(l, c, lch.h))) {
            var lo = 0.0; var hi = c
            repeat(24) { val mid = (lo + hi) / 2; if (inGamut(Oklch(l, mid, lch.h))) lo = mid else hi = mid }
            c = lo
        }
        return colorOfLab(Oklch(l, c, lch.h).toLab(), alpha)
    }

    fun color(l: Double, c: Double, h: Double, alpha: Float = 1f): Color = color(Oklch(l, c, h), alpha)

    /** An OKLab colour as sRGB (clipped to the screen's range), rounded to 8-bit steps. */
    fun colorOfLab(lab: Oklab, alpha: Float = 1f): Color {
        val rgb = linearOf(lab)
        fun ch(v: Double) = (toGamma(v.coerceIn(0.0, 1.0)) * 255.0).roundToInt().coerceIn(0, 255) / 255f
        return Color(ch(rgb[0]), ch(rgb[1]), ch(rgb[2]), alpha)
    }

    /** Blends two colours in OKLab ([t] 0 = [from], 1 = [to]); alpha blends straight. */
    fun lerp(from: Color, to: Color, t: Float): Color {
        val a = lab(from); val b = lab(to); val k = t.toDouble().coerceIn(0.0, 1.0)
        return colorOfLab(
            Oklab(a.l + (b.l - a.l) * k, a.a + (b.a - a.a) * k, a.b + (b.b - a.b) * k),
            from.alpha + (to.alpha - from.alpha) * k.toFloat(),
        )
    }

    /** How far apart two colours look (Euclidean distance in OKLab; about 0.02 is just noticeable). */
    fun distance(x: Color, y: Color): Double {
        val a = lab(x); val b = lab(y)
        return hypot(hypot(a.l - b.l, a.a - b.a), a.b - b.b)
    }

    /** WCAG relative luminance of an opaque colour. */
    fun luminance(color: Color): Double =
        0.2126 * toLinear(color.red.toDouble()) + 0.7152 * toLinear(color.green.toDouble()) + 0.0722 * toLinear(color.blue.toDouble())

    /** WCAG contrast ratio, 1 to 21. Text needs 4.5 (3 for large text and for the edges of controls). */
    fun contrast(x: Color, y: Color): Double {
        val a = luminance(x); val b = luminance(y)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    /** A see-through [top] laid over an opaque [bottom], as the eye sees it. */
    fun over(top: Color, bottom: Color): Color {
        val a = top.alpha
        return Color(
            top.red * a + bottom.red * (1 - a),
            top.green * a + bottom.green * (1 - a),
            top.blue * a + bottom.blue * (1 - a),
            1f,
        )
    }

    /** Shortest-way difference between two hues, in degrees (−180..180). */
    fun hueDelta(from: Double, to: Double): Double {
        var d = (to - from) % 360.0
        if (d > 180) d -= 360.0
        if (d < -180) d += 360.0
        return d
    }

    internal fun near(x: Double, y: Double, eps: Double) = abs(x - y) <= eps
}
