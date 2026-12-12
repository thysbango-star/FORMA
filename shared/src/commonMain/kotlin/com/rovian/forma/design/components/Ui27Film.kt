package com.rovian.forma.design.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.BuiltInThemes
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.LocalRovianType
import com.rovian.forma.design.RovianMotion
import com.rovian.forma.design.RovianWeights
import com.rovian.forma.design.animatedPalette
import com.rovian.forma.design.palette
import com.rovian.forma.design.rememberRovianTypography
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** Length of the UI 27 film, in milliseconds. */
const val UI27_FILM_MS = 56_000L

private data class Segment(val start: Long, val end: Long, val title: String)

private val segments = listOf(
    Segment(0, 3_000, ""),
    Segment(3_000, 9_000, "Type: Roboto Flex, 15 styles"),
    Segment(9_000, 17_000, "Fluid: the Control Centre gesture"),
    Segment(17_000, 28_000, "Widgets grow in place"),
    Segment(28_000, 38_000, "Nebula: listen, think, answer"),
    Segment(38_000, 46_000, "Generation box"),
    Segment(46_000, 52_500, "Theme change in 450 ms"),
    Segment(52_500, UI27_FILM_MS, ""),
)

/**
 * The UI 27 film: the real lab components, driven by a timeline instead of a finger, so CI can
 * render it frame by frame. A white dot shows where a finger would be.
 */
@Composable
fun Ui27Film(ms: Long, build: String = "") {
    val type = rememberRovianTypography()
    CompositionLocalProvider(LocalRovianType provides type) {
        val p = LocalPalette.current
        val seg = segments.last { ms >= it.start }
        val index = segments.indexOf(seg)
        val local = (ms - seg.start) / 1000f
        Box(Modifier.fillMaxSize().background(p.surface)) {
            Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                if (seg.title.isNotEmpty()) {
                    Spacer(Modifier.height(28.dp))
                    Text("UI 27 foundation, part $index of ${segments.size - 2}", style = type.labelMedium, color = p.inkMuted)
                    Text(seg.title, style = type.headlineSmall, color = p.ink)
                    Spacer(Modifier.height(16.dp))
                }
                Box(Modifier.fillMaxWidth().weight(1f)) {
                    when (index) {
                        0 -> TitleCard(local)
                        1 -> FilmType(local)
                        2 -> FilmPull(local)
                        3 -> FilmWidgets(local)
                        4 -> FilmOrb(local)
                        5 -> FilmGeneration(local)
                        6 -> FilmTheme(local)
                        else -> EndCard(build)
                    }
                }
            }
        }
    }
}

/** A damped spring's position at time [t] (s), from [from] to [to] with starting speed [v0]. */
fun springAt(t: Float, from: Float, to: Float, v0: Float, token: RovianMotion.SpringToken): Float {
    val w0 = sqrt(token.stiffness)
    val z = token.dampingRatio
    val x0 = from - to
    return if (z < 1f) {
        val wd = w0 * sqrt(1f - z * z)
        val b = (v0 + z * w0 * x0) / wd
        to + exp(-z * w0 * t) * (x0 * cos(wd * t) + b * sin(wd * t))
    } else {
        to + (x0 + (v0 + w0 * x0) * t) * exp(-w0 * t)
    }
}

private fun ease(u: Float): Float { val x = u.coerceIn(0f, 1f); return x * x * (3f - 2f * x) }

@Composable
private fun Finger(x: Float, y: Float, alpha: Float) {
    if (alpha <= 0.01f) return
    Canvas(Modifier.fillMaxSize()) {
        val c = Offset(x.dp.toPx(), y.dp.toPx())
        drawCircle(Color.White.copy(alpha = 0.55f * alpha), 18.dp.toPx(), c)
        drawCircle(Color.Black.copy(alpha = 0.35f * alpha), 18.dp.toPx(), c, style = Stroke(1.5.dp.toPx()))
    }
}

@Composable
private fun TitleCard(t: Float) {
    val type = LocalRovianType.current
    val p = LocalPalette.current
    val a = ease(t / 0.8f)
    Column(Modifier.fillMaxSize().padding(top = 160.dp).offset(y = (16f * (1f - a)).dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Rovian Forma", style = type.labelLarge, color = p.inkMuted.copy(alpha = a))
        Text("UI 27 foundation", style = type.displayMedium, color = p.ink.copy(alpha = a))
        Text("Type, motion, and the first fluid components, rendered from the app's own code.", style = type.bodyLarge, color = p.inkMuted.copy(alpha = a))
    }
}

@Composable
private fun EndCard(build: String) {
    val type = LocalRovianType.current
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().padding(top = 160.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("In Forma now", style = type.labelLarge, color = p.inkMuted)
        Text("Settings, Motion and effects, UI 27 lab", style = type.headlineSmall, color = p.ink)
        Text("Everything here is in the lab, off the main screens until it's approved.", style = type.bodyLarge, color = p.inkMuted)
        if (build.isNotEmpty()) Text(build, style = type.labelSmall, color = p.inkMuted)
    }
}

@Composable
private fun FilmType(t: Float) {
    val type = LocalRovianType.current
    val p = LocalPalette.current
    val scroll = rememberScrollState()
    LaunchedEffect(t) { scroll.scrollTo((ease((t - 0.8f) / 4.6f) * scroll.maxValue).roundToInt()) }
    Column(Modifier.fillMaxSize().verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        type.all.forEach { (name, style) ->
            Column {
                Text("$name  ${style.fontSize.value.roundToInt()}/${style.lineHeight.value.roundToInt()}", style = type.labelSmall, color = p.inkMuted)
                Text("Rovian Forma", style = style, color = p.ink, maxLines = 1)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            RovianWeights.forEach { w ->
                Text("Aa", style = type.headlineMedium.copy(fontWeight = FontWeight(w)), color = p.ink)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Tabular", style = type.labelMedium, color = p.inkMuted, modifier = Modifier.width(96.dp))
            RollingNumber(((t * 37f).roundToInt() + 1200).toString(), type.headlineLarge, p.ink)
        }
    }
}

@Composable
private fun FilmPull(t: Float) {
    val panelShare = 0.74f
    val fraction = when {
        t < 0.6f -> 0f
        t < 1.4f -> 0.62f * ease((t - 0.6f) / 0.8f)
        t < 3.0f -> springAt(t - 1.4f, 0.62f, 1f, 1.2f, RovianMotion.Soft)
        t < 3.8f -> { val raw = 1f + 0.35f * ease((t - 3.0f) / 0.8f); 1f + RovianMotion.rubberBand((raw - 1f) * panelShare, 1f) / panelShare }
        t < 5.0f -> springAt(t - 3.8f, 1f + RovianMotion.rubberBand(0.35f * panelShare, 1f) / panelShare, 1f, 0f, RovianMotion.Soft)
        t < 5.3f -> 1f - 0.18f * ease((t - 5.0f) / 0.3f)
        else -> springAt(t - 5.3f, 0.82f, 0f, -3.2f, RovianMotion.Soft)
    }
    Box(Modifier.fillMaxWidth().aspectRatio(0.62f)) {
        FluidPullPanel(Modifier.fillMaxSize(), scripted = fraction, background = { MiniHome() }, panel = { MiniControls() })
        val fingerY = when {
            t < 1.4f -> 40f + 300f * ease((t - 0.6f) / 0.8f)
            t < 3.0f -> 340f
            t < 3.8f -> 360f + 120f * ease((t - 3.0f) / 0.8f)
            t < 5.0f -> 480f
            else -> 420f - 200f * ease((t - 5.0f) / 0.3f)
        }
        val fingerAlpha = when {
            t < 0.4f -> 0f
            t < 1.5f -> 1f
            t < 2.9f -> 0f
            t < 3.9f -> 1f
            t < 4.9f -> 0f
            t < 5.4f -> 1f
            else -> 0f
        }
        Finger(180f, fingerY, fingerAlpha)
    }
}

@Composable
private fun FilmWidgets(t: Float) {
    val expanded = when {
        t >= 1.0f && t < 4.6f -> 2
        t >= 6.0f && t < 8.8f -> 3
        else -> null
    }
    val temperature = 21.5f + (if (t >= 2.4f) 0.5f else 0f) + (if (t >= 3.2f) 0.5f else 0f)
    val playing = !(t >= 7.4f && t < 10.2f)
    // Finger taps: on the dial, on +, outside, on the music card, on pause, outside.
    val taps = listOf(1.0f to Offset(302f, 56f), 2.4f to Offset(279f, 180f), 3.2f to Offset(279f, 180f),
        4.6f to Offset(60f, 330f), 6.0f to Offset(56f, 179f), 7.4f to Offset(70f, 300f), 8.8f to Offset(300f, 330f))
    val active = taps.lastOrNull { t >= it.first - 0.25f && t < it.first + 0.35f }
    Box(Modifier.fillMaxWidth()) {
        ExpandingWidgetGrid(expanded, {}, temperature, {}, playing, {}, clockOverride = t)
        if (active != null) Finger(active.second.x, active.second.y, 1f)
    }
}

@Composable
private fun FilmOrb(t: Float) {
    val type = LocalRovianType.current
    val state = when {
        t < 0.8f -> OrbState.RESTING
        t < 5.0f -> OrbState.LISTENING
        t < 6.6f -> OrbState.THINKING
        else -> OrbState.ANSWERING
    }
    val level = if (state == OrbState.LISTENING) (0.45f + 0.55f * RovianMotion.organic(t * 3.1f, 1f)).coerceIn(0f, 1f) else 0f
    Column {
        Box(Modifier.fillMaxWidth().background(Color(0xFF0E0F13), androidx.compose.foundation.shape.RoundedCornerShape(36.dp)).padding(top = 10.dp)) {
            IntelligenceOrb(state, level) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Tomorrow", style = type.labelMedium, color = Color.White.copy(alpha = 0.7f))
                    Text("Sunny, 27° at noon", style = type.headlineSmall, color = Color.White)
                    Text("A light wind from the south-east in the afternoon.", style = type.bodyMedium, color = Color.White.copy(alpha = 0.8f))
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(when (state) {
            OrbState.RESTING -> "Resting in the Island"
            OrbState.LISTENING -> "Listening (simulated voice level)"
            OrbState.THINKING -> "Thinking"
            OrbState.ANSWERING -> "Answering"
        }, style = type.labelLarge, color = LocalPalette.current.inkMuted)
    }
}

@Composable
private fun FilmGeneration(t: Float) {
    val type = LocalRovianType.current
    val theme = if (t < 3.0f) BuiltInThemes.all[0] else BuiltInThemes.all.first { it.id == "rovian" }
    val palette = animatedPalette(remember(theme) { theme.palette() })
    val state = if (t < 5.5f) GenerationState.RUNNING else GenerationState.DONE
    CompositionLocalProvider(LocalPalette provides palette) {
        Column(Modifier.fillMaxSize().background(palette.surface), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GenerationBox(GenerationRequest("Square image", 1f), state, Modifier.weight(1f)) { FilmResult() }
                GenerationBox(GenerationRequest("Wallpaper", 9f / 16f), state, Modifier.weight(0.6f)) { FilmResult() }
            }
            GenerationBox(GenerationRequest("Wide widget", 2f), state, Modifier.fillMaxWidth(), corner = 24.dp) { FilmResult() }
            Text(if (t < 3.0f) "Theme: ${theme.name}" else "Theme: ${theme.name}. The light follows the new accent.",
                style = type.labelLarge, color = palette.inkMuted)
        }
    }
}

@Composable
private fun FilmResult() {
    Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFFFFB38A), Color(0xFF9C6BFF), Color(0xFF2A1E5C)))))
}

@Composable
private fun FilmTheme(t: Float) {
    val order = listOf(0, 1, 4, 6, 7, 2)
    val step = ((t - 0.6f) / 1.0f).toInt().coerceIn(0, order.size - 1)
    val index = if (t < 0.6f) order[0] else order[step]
    ThemeMorph(index, Modifier.fillMaxWidth())
}
