package com.rovian.bootup

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * The Rovian Intelligence mark (26.4), drawn exactly as Nebula draws it (Nebula's ui/app/RovianLogo.kt): four arcs on
 * an electric-blue squircle, each sweeping clockwise from a bright white tip that points to the centre.
 *
 * Its loop: the arcs draw back into their tips, the squircle closes into a single dot, the dot splits into five, the
 * centre one grows back into the squircle and the arcs sweep out again. [LOOP] seconds; any later time is the still logo.
 */
object RovianMark {
    val Blue = Color(0xFF2621F2)
    private const val R = 18.4f
    private const val T = 12.4f
    private const val SWEEP = 300f
    private val centres = listOf(Offset(24.7f, 24.5f), Offset(75.1f, 24.5f), Offset(75.1f, 75f), Offset(24.7f, 75f))
    private val tipAngle = floatArrayOf(0f, 90f, 180f, 270f)
    private fun tip(i: Int) = centres[i] + Offset(R * cos(Math.toRadians(tipAngle[i].toDouble())).toFloat(), R * sin(Math.toRadians(tipAngle[i].toDouble())).toFloat())

    const val LOOP = 4.6f
    /** The moment in the loop when the mark is a single dot (closed at 1.2 s, splits at 1.6 s). */
    const val DOT = 1.25f

    /** Draws the mark in a [box]-pixel square at the current origin, at [t] seconds into its loop. */
    fun DrawScope.drawMark(t: Float, box: Float = size.minDimension) {
        val s = box / 100f
        fun p(o: Offset) = Offset(o.x * s, o.y * s)
        val c = Offset(50f, 50f)
        val tt = if (t >= LOOP) LOOP else t
        fun span(a: Float, b: Float) = ((tt - a) / (b - a)).coerceIn(0f, 1f)
        fun ease(x: Float) = x * x * (3f - 2f * x)
        fun springy(x: Float) = if (x <= 0f) 0f else if (x >= 1f) 1f else 1f - exp(-6f * x) * cos(9f * x)

        val retract = ease(span(0f, 0.6f))
        val close = ease(span(0.6f, 1.2f))
        val split = springy(span(1.6f, 2.25f))
        val grow = springy(span(2.2f, 2.85f))
        val sweep = ease(span(2.8f, 3.6f))

        val sq = if (tt < 2.2f) 1f - close else grow
        val dotR = 8f
        val side = if (tt < 2.2f) 100f * sq else (dotR * 2f) + (100f - dotR * 2f) * sq
        if (side > 0.5f) {
            val rad = if (tt < 2.2f) 27f * sq + (side / 2f) * (1f - sq) else lerpF(side / 2f, 27f, sq.coerceIn(0f, 1f))
            drawRoundRect(Blue, p(c - Offset(side / 2f, side / 2f)), Size(side * s, side * s), CornerRadius(rad.coerceAtMost(side / 2f) * s))
        }
        if (tt in 1.15f..2.3f) {
            val pulse = 1f + 0.08f * sin((tt - 1.2f) * 9f) * (1f - split)
            drawCircle(Blue, dotR * pulse * s, p(c))
        }
        for (i in 0..3) {
            val tp = tip(i)
            val pos = when {
                tt < 1.2f -> lerpO(tp, c, close)
                tt < 1.6f -> c
                else -> lerpO(c, tp, split)
            }
            val onBlue = if (tt < 1.2f) 1f - close else if (tt < 2.2f) 0f else (grow * 1.4f).coerceIn(0f, 1f)
            val colour = lerp(Blue, Color.White, onBlue)
            val r = T / 2f * (if (tt in 1.2f..1.6f) 0f else 1f)
            val arc = if (tt < 0.6f) SWEEP * (1f - retract) else if (tt >= 2.8f) SWEEP * sweep else 0f
            if (arc > 1f && tt !in 0.6f..2.8f) {
                val ctr = p(centres[i]); val rr = R * s
                val a0 = tipAngle[i]
                val brush = object : ShaderBrush() {
                    override fun createShader(size: Size): Shader = android.graphics.SweepGradient(ctr.x, ctr.y,
                        intArrayOf(Color.White.toArgb(), Color.White.copy(alpha = 0.55f).toArgb(), Color.White.copy(alpha = 0.10f).toArgb(), Color.White.copy(alpha = 0.10f).toArgb()),
                        floatArrayOf(0f, 0.35f, SWEEP / 360f, 1f)).apply { setLocalMatrix(android.graphics.Matrix().apply { setRotate(a0, ctr.x, ctr.y) }) }
                }
                drawArc(brush, a0, arc, false, Offset(ctr.x - rr, ctr.y - rr), Size(rr * 2, rr * 2), style = Stroke(T * s, cap = StrokeCap.Butt))
            }
            if (r > 0f) drawCircle(colour, r * s, p(pos))
        }
    }

    private fun lerpF(a: Float, b: Float, t: Float) = a + (b - a) * t
    private fun lerpO(a: Offset, b: Offset, t: Float) = Offset(lerpF(a.x, b.x, t), lerpF(a.y, b.y, t))
}
