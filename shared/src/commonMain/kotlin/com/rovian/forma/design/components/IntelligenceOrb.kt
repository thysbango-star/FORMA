package com.rovian.forma.design.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.LocalRovianReducedMotion
import com.rovian.forma.design.RovianMotion
import com.rovian.forma.design.rememberLivingTime
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin

enum class OrbState { RESTING, LISTENING, THINKING, ANSWERING }

/**
 * Nebula's presence, inspired by how Siri listens: a dark liquid-glass orb that drops out of the
 * Island like a bead of liquid (it stretches while it falls and squashes as it lands), pulses with
 * the voice while a multicolour waveform follows it in real time, shrinks into a turning ring
 * while it thinks, and opens into a glass card for the answer.
 *
 * [level] is the live voice level, 0..1 (from the microphone in Nebula; simulated in the lab).
 * The first waveform colour is the theme accent.
 */
@Composable
fun IntelligenceOrb(
    state: OrbState,
    level: Float,
    modifier: Modifier = Modifier,
    answerHeight: Dp = 220.dp,
    answer: @Composable () -> Unit = {},
) {
    val p = LocalPalette.current
    val reduced = LocalRovianReducedMotion.current
    val time by rememberLivingTime()
    val voice by animateFloatAsState(level.coerceIn(0f, 1f), spring(dampingRatio = 1f, stiffness = 520f), label = "voice")
    val colours = listOf(p.accent, Color(0xFFFF5FA8), Color(0xFF8E6CFF), Color(0xFF3FD0FF))

    BoxWithConstraints(modifier.fillMaxWidth().height(answerHeight + 80.dp)) {
        val full = maxWidth.value
        val w = remember { Animatable(120f) }
        val h = remember { Animatable(34f) }
        val y = remember { Animatable(0f) }
        LaunchedEffect(state, full) {
            val (tw, th, ty) = when (state) {
                OrbState.RESTING -> Triple(120f, 34f, 0f)
                OrbState.LISTENING -> Triple(min(236f, full - 48f), 76f, 58f)
                OrbState.THINKING -> Triple(64f, 64f, 64f)
                OrbState.ANSWERING -> Triple(full - 32f, answerHeight.value, 54f)
            }
            if (reduced) {
                w.snapTo(tw); h.snapTo(th); y.snapTo(ty)
            } else {
                // Size follows the Standard spring; the fall is a touch looser, so the bead overshoots and settles.
                launch { w.animateTo(tw, spring(RovianMotion.Standard.dampingRatio, RovianMotion.Standard.stiffness)) }
                launch { h.animateTo(th, spring(RovianMotion.Standard.dampingRatio, RovianMotion.Standard.stiffness)) }
                launch { y.animateTo(ty, spring(dampingRatio = 0.72f, stiffness = 320f)) }
            }
        }

        // The Island the orb comes out of.
        Box(Modifier.align(Alignment.TopCenter).size(120.dp, 34.dp).clip(RoundedCornerShape(17.dp)).background(Color.Black))

        // A liquid neck while the orb is still close to the Island.
        val gap = y.value - 34f
        if (!reduced && state != OrbState.RESTING && gap in 0f..46f && h.value < 120f) {
            val neck = (1f - gap / 46f).coerceIn(0f, 1f)
            Canvas(Modifier.align(Alignment.TopCenter).size(120.dp, (y.value + 8f).dp)) {
                val cx = size.width / 2
                val top = 30.dp.toPx()
                val bottom = size.height
                val half = 26.dp.toPx() * neck
                val pinch = 6.dp.toPx() * neck
                val path = Path().apply {
                    moveTo(cx - half, top)
                    cubicTo(cx - pinch, top + (bottom - top) * 0.45f, cx - pinch, top + (bottom - top) * 0.55f, cx - half * 0.8f, bottom)
                    lineTo(cx + half * 0.8f, bottom)
                    cubicTo(cx + pinch, top + (bottom - top) * 0.55f, cx + pinch, top + (bottom - top) * 0.45f, cx + half, top)
                    close()
                }
                drawPath(path, Color(0xFF0B0C10))
            }
        }

        // Stretch while falling, squash on landing.
        val vy = y.velocity
        val stretch = if (reduced) 0f else (vy / 2600f).coerceIn(-0.14f, 0.14f)
        val pulse = 1f + 0.03f * voice * (if (state == OrbState.LISTENING) 1f else 0f) + if (reduced) 0f else 0.006f * RovianMotion.organic(time * 1.7f)
        val corner = min(min(w.value, h.value) / 2f, 36f)
        Box(
            Modifier.align(Alignment.TopCenter)
                .offset(y = y.value.dp)
                .size(w.value.dp, h.value.dp)
                .graphicsLayer {
                    scaleY = (1f + abs(stretch)) * pulse
                    scaleX = (1f - abs(stretch) * 0.6f) * pulse
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                    shadowElevation = 18.dp.toPx()
                    shape = RoundedCornerShape(corner.dp)
                    clip = true
                },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val cw = size.width
                val ch = size.height
                drawRect(Brush.radialGradient(listOf(Color(0xFF262830), Color(0xFF0A0B0F)),
                    center = Offset(cw * 0.5f, ch * 0.15f), radius = maxOf(cw, ch) * 0.9f))
                when (state) {
                    OrbState.LISTENING, OrbState.RESTING -> if (ch < 120.dp.toPx()) {
                        drawRect(Brush.radialGradient(listOf(colours[0].copy(alpha = 0.10f + 0.25f * voice), Color.Transparent),
                            center = Offset(cw * 0.5f, ch), radius = cw * 0.55f))
                        drawWave(colours, voice, if (reduced) 0f else time, state == OrbState.LISTENING)
                    }
                    OrbState.THINKING -> {
                        val r = min(cw, ch) / 2f
                        val turn = if (reduced) 0f else (time * 2.3f + 0.6f * RovianMotion.organic(time * 0.9f)) * 57.3f
                        drawCircle(Brush.radialGradient(listOf(colours[0].copy(alpha = 0.18f + 0.12f * RovianMotion.organic(time * 2f)), Color.Transparent),
                            radius = r * 0.9f), radius = r * 0.9f)
                        rotate(turn) {
                            drawCircle(Brush.sweepGradient(colours + colours.first()), radius = r - 5.dp.toPx(),
                                style = Stroke(3.dp.toPx(), cap = StrokeCap.Round), blendMode = BlendMode.Plus)
                        }
                    }
                    OrbState.ANSWERING -> {
                        drawRect(Brush.verticalGradient(listOf(colours[0].copy(alpha = 0.10f), Color.Transparent), endY = ch * 0.5f))
                    }
                }
                // Glass rim and a soft highlight across the top.
                val rimCorner = androidx.compose.ui.geometry.CornerRadius(corner.dp.toPx())
                drawRoundRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.42f), Color.White.copy(alpha = 0.05f))),
                    cornerRadius = rimCorner, style = Stroke(1.dp.toPx()))
                drawOval(Color.White.copy(alpha = 0.07f), topLeft = Offset(cw * 0.12f, ch * 0.04f), size = Size(cw * 0.76f, ch * 0.32f))
            }
            if (state == OrbState.ANSWERING) {
                val shown by animateFloatAsState(if (h.value > answerHeight.value * 0.8f) 1f else 0f,
                    tween(RovianMotion.Duration.Expressive, easing = RovianMotion.Ease.Enter), label = "answer")
                Box(Modifier.fillMaxSize().padding(20.dp).graphicsLayer { alpha = shown; translationY = (1f - shown) * 16.dp.toPx() }) { answer() }
            }
        }
    }
}

/** Four layered waves that taper to the orb's ends; their height follows the voice. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWave(colours: List<Color>, voice: Float, t: Float, live: Boolean) {
    val w = size.width
    val mid = size.height / 2f
    val amp = size.height * 0.30f * (if (live) 0.14f + 0.86f * voice else 0.06f)
    colours.forEachIndexed { i, c ->
        val path = Path()
        val k = (1.6f + i * 0.45f) * PI.toFloat() / w * 2f
        val phase = t * (2.2f + i * 0.7f) + i * 1.3f
        val wobble = 0.7f + 0.3f * RovianMotion.organic(t * 1.1f, i * 2f)
        var x = 0f
        while (x <= w) {
            val env = sin(PI.toFloat() * x / w).coerceAtLeast(0f).pow(1.6f)
            val yy = mid + amp * wobble * env * sin(k * x + phase)
            if (x == 0f) path.moveTo(x, yy) else path.lineTo(x, yy)
            x += 2f
        }
        drawPath(path, c.copy(alpha = 0.22f), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round), blendMode = BlendMode.Plus)
        drawPath(path, c.copy(alpha = 0.9f), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round), blendMode = BlendMode.Plus)
    }
}
