package com.rovian.forma.glass

import kotlin.math.roundToInt

/**
 * The frost in Rovian glass, on raw ARGB pixels: three box passes each way, which comes out close to a Gaussian.
 * Each pass keeps a running sum, so the cost depends only on the number of pixels, never on the radius.
 *
 * Pure Kotlin, so it runs (and is tested) the same everywhere. It works on pictures that are already small: the
 * glass engine shrinks the wallpaper to an eighth or so first, where a 4-pixel radius is a soft 32-pixel blur.
 */
object BoxBlur {

    /** Blurs [px] ([w] × [h], ARGB) in place by [radius] pixels, [passes] times each way. */
    fun blur(px: IntArray, w: Int, h: Int, radius: Int, passes: Int = 3) {
        require(w >= 0 && h >= 0 && px.size >= w * h) { "need $w×$h pixels, got ${px.size}" }
        if (radius <= 0 || w == 0 || h == 0 || passes <= 0) return
        val tmp = IntArray(w * h)
        repeat(passes) {
            pass(px, tmp, count = h, length = w, along = 1, across = w, r = radius)
            pass(tmp, px, count = w, length = h, along = w, across = 1, r = radius)
        }
    }

    /**
     * One box pass over [count] lines of [length] pixels. Within a line, pixels are [along] apart; lines start
     * [across] apart. Edges repeat the last pixel, so a picture's border doesn't darken.
     */
    private fun pass(src: IntArray, dst: IntArray, count: Int, length: Int, along: Int, across: Int, r: Int) {
        val div = 2 * r + 1
        val half = div / 2
        val last = length - 1
        for (line in 0 until count) {
            val start = line * across
            var sa = 0; var sr = 0; var sg = 0; var sb = 0
            for (i in -r..r) {
                val c = src[start + i.coerceIn(0, last) * along]
                sa += c ushr 24; sr += (c shr 16) and 0xFF; sg += (c shr 8) and 0xFF; sb += c and 0xFF
            }
            for (i in 0 until length) {
                dst[start + i * along] = (((sa + half) / div) shl 24) or (((sr + half) / div) shl 16) or
                    (((sg + half) / div) shl 8) or ((sb + half) / div)
                val out = src[start + (i - r).coerceAtLeast(0) * along]
                val inn = src[start + (i + r + 1).coerceAtMost(last) * along]
                sa += (inn ushr 24) - (out ushr 24)
                sr += ((inn shr 16) and 0xFF) - ((out shr 16) and 0xFF)
                sg += ((inn shr 8) and 0xFF) - ((out shr 8) and 0xFF)
                sb += (inn and 0xFF) - (out and 0xFF)
            }
        }
    }

    /**
     * Bakes the glass's colour into the pixels once, so drawing costs nothing extra: saturation [saturation]
     * (1 = unchanged, Liquid Glass uses about 1.8) around each pixel's own brightness.
     */
    fun saturate(px: IntArray, n: Int, saturation: Float) {
        if (saturation == 1f) return
        for (i in 0 until n) {
            val c = px[i]
            val r = (c shr 16) and 0xFF; val g = (c shr 8) and 0xFF; val b = c and 0xFF
            val l = 0.2126f * r + 0.7152f * g + 0.0722f * b
            val nr = (l + (r - l) * saturation).roundToInt().coerceIn(0, 255)
            val ng = (l + (g - l) * saturation).roundToInt().coerceIn(0, 255)
            val nb = (l + (b - l) * saturation).roundToInt().coerceIn(0, 255)
            px[i] = (c and 0xFF000000.toInt()) or (nr shl 16) or (ng shl 8) or nb
        }
    }
}
