package com.rovian.forma.design.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PointMode
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.ContinuousRoundedShape
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.LocalRovianReducedMotion
import com.rovian.forma.design.LocalRovianType
import com.rovian.forma.design.RovianMotion
import com.rovian.forma.design.fromHls
import com.rovian.forma.design.hls
import com.rovian.forma.design.rememberLivingTime
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

enum class GenerationState { RUNNING, DONE, FAILED }

/**
 * What the person asked for, so the box can take exactly that size and shape before the result
 * exists: an image, a wallpaper, a widget or a layout, with its aspect ratio (width / height).
 */
data class GenerationRequest(val label: String, val aspect: Float)

/**
 * The generation box (reference: the dark square with moving light). While AI is making
 * something, this stands in its place at the size and shape that was asked for, so the result
 * lands without a jump. Its light takes the theme's accent and two neighbouring hues, drifts on
 * layered, non-repeating waves, and passes through a fine halftone screen. When the result
 * arrives the light fades and the result comes into focus in the same frame.
 *
 * There is no progress number unless the generator really reports one ([progress]).
 */
@Composable
fun GenerationBox(
    request: GenerationRequest,
    state: GenerationState,
    modifier: Modifier = Modifier,
    corner: Dp = 28.dp,
    progress: Float? = null,
    failure: String = "Couldn't finish this one.",
    onRetry: (() -> Unit)? = null,
    result: @Composable BoxScope.() -> Unit = {},
) {
    val p = LocalPalette.current
    val type = LocalRovianType.current
    val reduced = LocalRovianReducedMotion.current
    val time by rememberLivingTime(running = state == GenerationState.RUNNING)
    val light by animateFloatAsState(if (state == GenerationState.RUNNING) 1f else if (state == GenerationState.FAILED) 0.35f else 0f,
        tween(RovianMotion.Duration.Spatial, easing = RovianMotion.Ease.Standard), label = "light")
    val reveal by animateFloatAsState(if (state == GenerationState.DONE) 1f else 0f,
        tween(RovianMotion.Duration.Expressive, easing = RovianMotion.Ease.Enter), label = "reveal")

    val accent = p.accent
    val h = hls(accent)
    val warm = fromHls(h[0] + 0.09f, (h[1] + 0.1f).coerceAtMost(0.8f), h[2])
    val cool = fromHls(h[0] - 0.11f, (h[1] + 0.05f).coerceAtMost(0.8f), h[2])
    val base = if (p.dark) lerp(Color(0xFF06070A), accent, 0.07f) else lerp(Color(0xFF0D0F14), accent, 0.12f)
    val shape = ContinuousRoundedShape(corner)

    Box(modifier.aspectRatio(request.aspect).clip(shape)) {
        Canvas(Modifier.fillMaxSize().drawWithCache {
            // Fine halftone screen, laid once per size.
            val step = 3.dp.toPx()
            val dots = ArrayList<Offset>()
            var y = step / 2
            var row = 0
            while (y < size.height) {
                var x = step / 2 + if (row % 2 == 0) 0f else step / 2
                while (x < size.width) { dots.add(Offset(x, y)); x += step }
                y += step; row++
            }
            onDrawWithContent {
                drawContent()
                drawPoints(dots, PointMode.Points, Color.Black.copy(alpha = 0.22f), strokeWidth = step * 0.42f, cap = StrokeCap.Round)
            }
        }) {
            drawRect(base)
            val w = size.width
            val ht = size.height
            val d = hypot(w, ht)
            val t = if (reduced) 1.3f else time
            if (light > 0.001f) {
                val bands = listOf(
                    Triple(lerp(Color.White, accent, 0.18f), 0.62f, 0f),
                    Triple(warm, 0.42f, 1.9f),
                    Triple(cool, 0.38f, 3.7f),
                )
                bands.forEachIndexed { i, (colour, strength, seed) ->
                    val angle = -0.8f + 0.55f * RovianMotion.organic(t * 0.33f, seed) + i * 0.35f
                    val dir = Offset(cos(angle), sin(angle))
                    val travel = RovianMotion.organic(t * 0.41f, seed + 4f)
                    val centre = Offset(w / 2 + dir.x * travel * d * 0.36f, ht / 2 + dir.y * travel * d * 0.36f)
                    val half = d * (0.17f + 0.06f * RovianMotion.organic(t * 0.6f, seed + 2f))
                    val a = (strength * light * (0.75f + 0.25f * RovianMotion.organic(t * 0.8f, seed + 7f))).coerceIn(0f, 1f)
                    drawRect(
                        Brush.linearGradient(
                            0f to Color.Transparent, 0.5f to colour.copy(alpha = a), 1f to Color.Transparent,
                            start = centre - dir * half, end = centre + dir * half,
                        ),
                        blendMode = BlendMode.Screen,
                    )
                }
                // Feathered edges, like light inside a lens.
                drawRect(Brush.radialGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.5f)),
                    center = Offset(w / 2, ht / 2), radius = d * 0.62f))
            }
        }
        if (reveal > 0.001f) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = reveal; scaleX = 0.98f + 0.02f * reveal; scaleY = scaleX }, content = result)
        }
        if (reduced && state == GenerationState.RUNNING) {
            Text("Generating", style = type.labelMedium, color = Color.White.copy(alpha = 0.8f),
                modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp))
        }
        if (progress != null && state == GenerationState.RUNNING) {
            Text("${(progress * 100).toInt()}%", style = type.labelMedium, color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp))
        }
        if (state == GenerationState.FAILED) {
            Column(Modifier.align(Alignment.Center).padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(failure, style = type.bodyMedium, color = Color.White)
                if (onRetry != null) {
                    androidx.compose.material3.TextButton(onClick = onRetry) {
                        Text("Try again", style = type.labelLarge, color = Color.White)
                    }
                }
            }
        }
    }
}
