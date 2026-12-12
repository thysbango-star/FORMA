package com.rovian.forma.design.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.coerceIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.zIndex
import com.rovian.forma.design.ContinuousRoundedShape
import com.rovian.forma.design.LocalRovianReducedMotion
import com.rovian.forma.design.LocalRovianType
import com.rovian.forma.design.RovianMotion
import com.rovian.forma.design.pressScale
import com.rovian.forma.design.rememberLivingTime
import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

/** Live values for the widget demo, derived from one clock so a film of it is exact. */
data class WidgetClock(val seconds: Float) {
    val focus: String get() {
        val left = (24 * 60 + 59 - floor(seconds).toInt()).coerceAtLeast(0)
        return "${left / 60}:${(left % 60).toString().padStart(2, '0')}"
    }
    val bpm: Int get() = 72 + (7f * RovianMotion.organic(floor(seconds / 1.3f) * 0.9f, 3f)).roundToInt()
    val stopwatch: String get() {
        val s = 36 + floor(seconds).toInt()
        return "00:${(s % 60).toString().padStart(2, '0')}"
    }
}

/**
 * The widget grid from the reference: tap a widget and it grows in place to show more, while
 * the others step back (dimmed and softly blurred). Numbers keep living while you look. The
 * expanded widget stays inside the grid, and tapping it again, or the space around it, puts it
 * back. Nothing grows until it is tapped.
 */
@Composable
fun ExpandingWidgetGrid(
    expanded: Int?,
    onExpand: (Int?) -> Unit,
    temperature: Float,
    onTemperature: (Float) -> Unit,
    playing: Boolean,
    onPlaying: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    clockOverride: Float? = null,
) {
    val time by rememberLivingTime()
    val clock = WidgetClock(clockOverride ?: time)
    val reduced = LocalRovianReducedMotion.current
    BoxWithConstraints(modifier.fillMaxWidth().aspectRatio(1f)) {
        val gap = 12.dp
        val cols = 3
        val tile: Dp = (maxWidth - gap * (cols - 1)) / cols
        val bigSize = tile * 2 + gap
        // Tap the space around an expanded widget to put it back.
        Box(Modifier.fillMaxSize().clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = expanded != null) { onExpand(null) })
        for (i in 0 until 9) {
            val col = i % cols
            val row = i / cols
            val x = (tile + gap) * col
            val y = (tile + gap) * row
            val grow by animateFloatAsState(if (expanded == i) 1f else 0f,
                if (reduced) tween(RovianMotion.Duration.Quick) else spring(RovianMotion.Standard.dampingRatio, RovianMotion.Standard.stiffness), label = "grow$i")
            val back by animateFloatAsState(if (expanded != null && expanded != i) 1f else 0f,
                tween(RovianMotion.Duration.Standard, easing = RovianMotion.Ease.Standard), label = "back$i")
            // Grow from the widget's own place, but keep the larger card inside the grid.
            val scale = 1f + (bigSize / tile - 1f) * grow
            val cx = x + tile / 2
            val cy = y + tile / 2
            val half = bigSize / 2
            val targetCx = cx.coerceIn(half, maxWidth - half)
            val targetCy = cy.coerceIn(half, maxHeight - half)
            val interaction = remember { MutableInteractionSource() }
            Box(
                Modifier
                    .offset(x, y)
                    .size(tile)
                    .zIndex(if (grow > 0.001f) 1f + grow else 0f)
                    .graphicsLayer {
                        scaleX = scale; scaleY = scale
                        translationX = ((targetCx - cx) * grow).toPx()
                        translationY = ((targetCy - cy) * grow).toPx()
                        alpha = 1f - 0.45f * back
                        shadowElevation = (2f + 22f * grow).dp.toPx()
                        shape = ContinuousRoundedShape(24.dp)
                        clip = true
                    }
                    .then(if (back > 0.01f && !reduced) Modifier.blur((8f * back).dp) else Modifier)
                    .pressScale(interaction, enabled = expanded == null)
                    .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                        onExpand(if (expanded == i) null else i)
                    },
            ) {
                SampleWidget(i, clock, grow, temperature, onTemperature, playing, onPlaying)
            }
        }
    }
}

@Composable
private fun SampleWidget(
    index: Int, clock: WidgetClock, grow: Float,
    temperature: Float, onTemperature: (Float) -> Unit,
    playing: Boolean, onPlaying: (Boolean) -> Unit,
) {
    val type = LocalRovianType.current
    val small = type.labelSmall.copy(fontSize = 9.sp, lineHeight = 11.sp)
    val extra = ((grow - 0.55f) / 0.45f).coerceIn(0f, 1f)
    when (index) {
        0 -> Column(Modifier.fillMaxSize().background(Color(0xFFD7F25B)).padding(10.dp)) {
            Text("Focus", style = small, color = Color(0xFF20240A))
            Spacer(Modifier.weight(1f))
            RollingNumber(clock.focus, type.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight(800), fontSize = 22.sp, lineHeight = 26.sp), Color(0xFF14170A))
            Text("Session 2 of 4", style = small, color = Color(0xFF20240A).copy(alpha = 0.7f))
        }
        1 -> Column(Modifier.fillMaxSize().background(Color(0xFFD80032)).padding(10.dp)) {
            Text("Heart rate", style = small, color = Color.White)
            Row(verticalAlignment = Alignment.Bottom) {
                RollingNumber(clock.bpm.toString(), type.titleLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight(700), fontSize = 22.sp, lineHeight = 26.sp), Color.White)
                Text(" bpm", style = small, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.padding(bottom = 4.dp))
            }
            Sparkline(clock.seconds, Modifier.fillMaxWidth().weight(1f))
            Text("Sample data", style = small, color = Color.White.copy(alpha = 0.75f))
        }
        2 -> Box(Modifier.fillMaxSize().background(Color(0xFFF4F3F0)), contentAlignment = Alignment.Center) {
            Dial(temperature)
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Living room", style = small, color = Color(0xFF6B6B6B))
                RollingNumber("${(temperature * 10).roundToInt() / 10}.${(temperature * 10).roundToInt() % 10}°",
                    type.titleMedium.copy(fontWeight = androidx.compose.ui.text.font.FontWeight(800)), Color(0xFF141414))
                Text("Heating", style = small, color = Color(0xFF3D8B37))
                if (extra > 0.01f) {
                    Row(Modifier.graphicsLayer { alpha = extra }, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        RoundKey(Icons.Rounded.Remove, "Cooler", Color(0xFF141414)) { onTemperature(temperature - 0.5f) }
                        RoundKey(Icons.Rounded.Add, "Warmer", Color(0xFF141414)) { onTemperature(temperature + 0.5f) }
                    }
                }
            }
        }
        3 -> Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFFF6B3D), Color(0xFF6A2BD9), Color(0xFF14102A))))) {
            Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                Text("Now playing", style = small, color = Color.White.copy(alpha = 0.8f))
                Text(if (playing) "Afterglow" else "Paused", style = type.labelLarge.copy(fontSize = 12.sp), color = Color.White)
                if (extra > 0.01f) {
                    Row(Modifier.graphicsLayer { alpha = extra }.padding(top = 4.dp)) {
                        RoundKey(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play", Color.White) { onPlaying(!playing) }
                    }
                }
            }
        }
        4 -> Column(Modifier.fillMaxSize().background(Color.White).padding(10.dp)) {
            Text("Rain starts", style = small, color = Color(0xFF5A5A5A))
            Text("in 12 min", style = type.labelLarge.copy(fontSize = 12.sp), color = Color(0xFF141414))
            Bars(clock.seconds, Modifier.fillMaxWidth().weight(1f))
        }
        5 -> Box(Modifier.fillMaxSize().background(Color(0xFF111214)), contentAlignment = Alignment.Center) {
            Ring(clock.seconds)
            RollingNumber(clock.stopwatch, type.labelLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight(700)), Color.White)
        }
        6 -> Column(Modifier.fillMaxSize().background(Color(0xFF16181C)).padding(10.dp)) {
            Text("Your 6:40 to Porto", style = small, color = Color.White.copy(alpha = 0.7f))
            Text("Platform 4", style = type.labelLarge.copy(fontSize = 12.sp), color = Color.White)
            Spacer(Modifier.weight(1f))
            Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.2f))) {
                Box(Modifier.fillMaxWidth(0.62f).height(3.dp).clip(CircleShape).background(Color(0xFFD7F25B)))
            }
        }
        7 -> Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF6FA8DC), Color(0xFFB9D4E8))))) {
            Text("18°", style = type.headlineSmall.copy(fontWeight = androidx.compose.ui.text.font.FontWeight(700)), color = Color.White,
                modifier = Modifier.padding(10.dp))
        }
        else -> Box(Modifier.fillMaxSize().background(Color(0xFF1F2A44)), contentAlignment = Alignment.Center) {
            Text("78%", style = type.titleMedium, color = Color.White)
        }
    }
}

@Composable
private fun RoundKey(icon: ImageVector, label: String, tint: Color, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier.size(26.dp).pressScale(interaction).clip(CircleShape).background(tint.copy(alpha = 0.12f))
            .clickable(interactionSource = interaction, indication = null, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(16.dp)) }
}

@Composable
private fun Sparkline(t: Float, modifier: Modifier) {
    Canvas(modifier.padding(vertical = 4.dp)) {
        val w = size.width
        val h = size.height
        val path = Path()
        var x = 0f
        while (x <= w) {
            val u = x / w * 9f + t * 1.6f
            val v = 0.5f + 0.32f * sin(u * 2.1f) * sin(u * 0.7f) + 0.12f * RovianMotion.organic(u)
            if (x == 0f) path.moveTo(x, h * v) else path.lineTo(x, h * v)
            x += 2f
        }
        drawPath(path, Color.White, style = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round))
        val endU = 9f + t * 1.6f
        val endV = 0.5f + 0.32f * sin(endU * 2.1f) * sin(endU * 0.7f) + 0.12f * RovianMotion.organic(endU)
        drawCircle(Color.White, 2.5.dp.toPx(), Offset(w, h * endV))
    }
}

@Composable
private fun Bars(t: Float, modifier: Modifier) {
    Canvas(modifier.padding(top = 6.dp)) {
        val n = 14
        val bw = size.width / (n * 1.6f)
        for (i in 0 until n) {
            val v = (0.25f + 0.75f * (0.5f + 0.5f * sin(i * 0.7f + t * 0.8f))).coerceIn(0.1f, 1f)
            val x = i * bw * 1.6f
            drawRect(Color(0xFF141414), topLeft = Offset(x, size.height * (1f - v)), size = androidx.compose.ui.geometry.Size(bw, size.height * v))
        }
    }
}

@Composable
private fun Ring(t: Float) {
    Canvas(Modifier.fillMaxSize().padding(10.dp)) {
        val sweep = (t % 60f) / 60f * 360f
        drawArc(Color.White.copy(alpha = 0.12f), 0f, 360f, false, style = Stroke(3.dp.toPx()))
        drawArc(Color(0xFFD7F25B), -90f, sweep, false, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
private fun Dial(temperature: Float) {
    Canvas(Modifier.fillMaxSize().padding(8.dp)) {
        val r = size.minDimension / 2f
        val c = center
        val ticks = 48
        val active = ((temperature - 16f) / 12f).coerceIn(0f, 1f)
        for (i in 0 until ticks) {
            val a = (135f + 270f * i / ticks) * (PI.toFloat() / 180f)
            val on = i.toFloat() / ticks <= active
            val inner = r * (if (on) 0.80f else 0.84f)
            drawLine(if (on) Color(0xFF141414) else Color(0xFFBDBDBD),
                Offset(c.x + inner * kotlin.math.cos(a), c.y + inner * kotlin.math.sin(a)),
                Offset(c.x + r * 0.92f * kotlin.math.cos(a), c.y + r * 0.92f * kotlin.math.sin(a)),
                strokeWidth = 1.2.dp.toPx(), cap = StrokeCap.Round)
        }
        val a = (135f + 270f * active) * (PI.toFloat() / 180f)
        drawCircle(Color(0xFF7BC86C), 3.5.dp.toPx(), Offset(c.x + r * 0.92f * kotlin.math.cos(a), c.y + r * 0.92f * kotlin.math.sin(a)))
    }
}
