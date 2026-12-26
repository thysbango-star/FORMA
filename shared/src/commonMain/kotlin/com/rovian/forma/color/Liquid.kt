package com.rovian.forma.color

import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.sin

/** How bold a liquid gradient is. */
enum class LiquidMood {
    /** Full colour: Nebula Live, the Space, a glowing ring. */
    VIVID,
    /** Pale and calm: behind text, wallpapers, glass tints. */
    SOFT,
    /** Deep and glowing, for dark screens. */
    DEEP,
}

/** One stop of a liquid gradient: a colour and where it sits along the gradient (0..1). */
@Immutable
data class LiquidStop(val color: Color, val position: Float)

/**
 * Liquid gradients, after Nebula's Liquid Engine: colours that belong together, drifting slowly over time.
 *
 * From one seed, the stops walk along neighbouring hues in one direction, keeping the seed's lightness and
 * colourfulness, so the gradient never goes muddy in the middle the way an sRGB blend does. Blues and cyans walk
 * toward teal and every other hue walks the other way round the wheel, so electric blue never slides into the
 * usual purple; a violet seed still can, because it asked for it.
 */
object Liquid {
    /** Seconds for one full drift; slow enough to feel alive without pulling the eye. */
    const val PERIOD_SECONDS = 12f

    /**
     * [count] stops (2–4) for [seed] at time [seconds]. Pass the same time every frame from an animation clock to
     * make it drift; pass 0 for a still gradient (and always 0 when the person has asked for reduced motion).
     */
    fun stops(seed: Color, seconds: Float = 0f, count: Int = 3, mood: LiquidMood = LiquidMood.VIVID): List<LiquidStop> {
        val n = count.coerceIn(2, 4)
        val s = Ok.lch(seed)
        val direction = if (s.h >= 180.0 && s.h < 300.0) -1.0 else 1.0
        val stepDegrees = if (n == 4) 26.0 else 35.0
        return List(n) { i ->
            val phase = 2.0 * PI * (seconds / PERIOD_SECONDS + i.toDouble() / n)
            val hue = ((s.h + direction * stepDegrees * i + 8.0 * sin(phase)) % 360.0 + 360.0) % 360.0
            val lightness = when (mood) {
                LiquidMood.VIVID -> s.l.coerceIn(0.55, 0.75) + 0.03 * sin(phase + 1.3)
                LiquidMood.SOFT -> 0.86 + 0.02 * sin(phase + 1.3)
                LiquidMood.DEEP -> 0.34 + 0.03 * sin(phase + 1.3)
            }
            val chroma = when (mood) {
                LiquidMood.VIVID -> s.c * (0.95 + 0.08 * sin(phase + 2.1))
                LiquidMood.SOFT -> s.c * 0.35
                LiquidMood.DEEP -> s.c * 0.75
            }
            val drift = (0.06 * sin(phase + 0.7)).toFloat()
            val position = if (i == 0) 0f else if (i == n - 1) 1f else (i.toFloat() / (n - 1) + drift).coerceIn(0.1f, 0.9f)
            LiquidStop(Ok.color(lightness, chroma, hue), position)
        }
    }

    /** The stops as a straight gradient from [start] to [end]. */
    fun linear(seed: Color, start: Offset, end: Offset, seconds: Float = 0f, count: Int = 3, mood: LiquidMood = LiquidMood.VIVID): Brush =
        Brush.linearGradient(colorStops = *stops(seed, seconds, count, mood).map { it.position to it.color }.toTypedArray(), start = start, end = end)

    /** The stops round a centre, for glowing rings (Nebula Live, the island's glow). */
    fun sweep(seed: Color, center: Offset, seconds: Float = 0f, count: Int = 3, mood: LiquidMood = LiquidMood.VIVID): Brush {
        val s = stops(seed, seconds, count, mood)
        val loop = s.map { it.position * 0.9f to it.color } + (1f to s.first().color)
        return Brush.sweepGradient(colorStops = *loop.toTypedArray(), center = center)
    }
}
