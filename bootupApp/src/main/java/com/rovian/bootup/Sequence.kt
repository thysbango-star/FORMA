package com.rovian.bootup

import android.provider.Settings
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

private val Out = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)      // ease-out, quick start and a long settle
private val InOut = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

private const val WORD = "Rovian Intelligence"

/**
 * The Rovian startup, start to finish, on black:
 * 1. The Rovian Intelligence mark fades up and plays its loop (closes to a dot, splits into five, grows back, the
 *    arcs sweep out).
 * 2. The mark slides left and "Rovian Intelligence" slides out from behind it, the last letter first, spaced wide,
 *    then tightening into the word.
 * 3. "Getting things ready": the real checks run (apps, storage, battery, Rovian updates), each line saying what it
 *    found, with a thin line filling as they finish.
 * 4. It fades away. Tap anywhere to skip.
 *
 * [scale] shrinks it for the preview card. [onDone] gets a one-line summary of the checks and how long it took.
 */
@Composable
fun StartupSequence(modifier: Modifier = Modifier, scale: Float = 1f, play: Int = 0, onDone: (String, Long) -> Unit = { _, _ -> }) {
    val ctx = LocalContext.current
    val reduced = remember { runCatching { Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }.getOrDefault(false) }
    val appear = remember(play) { Animatable(0f) }
    val markT = remember(play) { Animatable(0f) }
    val reveal = remember(play) { Animatable(0f) }
    val status = remember(play) { Animatable(0f) }
    val exit = remember(play) { Animatable(0f) }
    val checks = remember(play) { mutableStateListOf<Check>() }
    var shown by remember(play) { mutableIntStateOf(0) }
    var skip by remember(play) { mutableStateOf(false) }
    val total = 4

    LaunchedEffect(play, skip) {
        val start = android.os.SystemClock.elapsedRealtime()
        if (!skip) {
            // The checks run while the logo plays, so most are done by the time their lines show.
            val work = launch(Dispatchers.IO) {
                val steps: List<() -> Check?> = listOf({ Checks.apps(ctx) }, { Checks.storage() }, { Checks.battery(ctx) }, { Checks.updates(ctx) })
                for (s in steps) { val c = runCatching { s() }.getOrNull() ?: Check("", ""); withContext(Dispatchers.Main) { checks += c } }
            }
            if (reduced) {
                appear.snapTo(1f); markT.snapTo(RovianMark.LOOP); reveal.snapTo(1f)
            } else {
                // Start from the single dot, so the mark builds itself (dot, five dots, squircle, arcs) instead of
                // appearing whole and collapsing first.
                markT.snapTo(RovianMark.DOT)
                appear.animateTo(1f, tween(650, easing = Out))
                markT.animateTo(RovianMark.LOOP, tween(((RovianMark.LOOP - RovianMark.DOT) * 1000).toInt(), easing = LinearEasing))
                reveal.animateTo(1f, tween(1500, easing = LinearEasing))
            }
            status.animateTo(1f, tween(420, easing = Out))
            for (i in 0 until total) {
                val waited = android.os.SystemClock.elapsedRealtime()
                while (checks.size <= i && android.os.SystemClock.elapsedRealtime() - waited < 4500) delay(60)
                shown = i + 1
                delay(if (reduced) 250 else 720)
            }
            work.cancel()
            shown = total + 1   // "Welcome back"
            delay(if (reduced) 300 else 900)
        }
        exit.animateTo(1f, tween(if (skip) 260 else 640, easing = InOut))
        val summary = checks.filter { it.title.isNotEmpty() }.joinToString("; ") { "${it.title}: ${it.result}" }
        onDone(summary, android.os.SystemClock.elapsedRealtime() - start)
    }

    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val wordStyle = TextStyle(color = Color.White, fontSize = (30 * scale).sp, fontWeight = FontWeight.SemiBold, fontFamily = Inter, letterSpacing = (-0.4f * scale).sp)
    val word = remember(scale) { measurer.measure(WORD, wordStyle) }
    val glyphs = remember(scale) { WORD.map { measurer.measure(it.toString(), wordStyle) } }
    val lefts = remember(scale) { WORD.indices.map { word.getBoundingBox(it).left } }

    BoxWithConstraints(modifier.background(Color.Black).clickable(remember { MutableInteractionSource() }, null) { skip = true }
        .graphicsLayer { alpha = 1f - exit.value }) {
        val w = constraints.maxWidth.toFloat(); val h = constraints.maxHeight.toFloat()
        Canvas(Modifier.fillMaxSize()) {
            val m = 96.dp.toPx() * scale
            val gap = 18.dp.toPx() * scale
            val wordW = word.size.width.toFloat()
            val cx = size.width / 2f; val cy = size.height / 2f - 20.dp.toPx() * scale
            val r = reveal.value
            // The mark moves left first; the letters follow it out.
            val slide = InOut.transform((r / 0.55f).coerceIn(0f, 1f))
            val markCx = cx + (-(m + gap + wordW) / 2f + m / 2f) * slide
            val markRight = markCx + m / 2f
            val textStart = markRight + gap
            val settle = InOut.transform(((r - 0.62f) / 0.38f).coerceIn(0f, 1f))
            val n = WORD.length
            if (r > 0f) clipRect(left = markRight - 2f) {
                for (i in 0 until n) {
                    if (WORD[i] == ' ') continue
                    val k = n - 1 - i   // the last letter comes out first
                    val q = Out.transform(((r - 0.20f - k * 0.026f) / 0.42f).coerceIn(0f, 1f))
                    if (q <= 0f) continue
                    val g = glyphs[i]
                    val target = textStart + lefts[i] * (1f + 0.34f * (1f - settle))
                    val hidden = markRight - g.size.width
                    val x = hidden + (target - hidden) * q
                    drawText(g, topLeft = Offset(x, cy - word.size.height / 2f), alpha = (q * 1.5f).coerceAtMost(1f))
                }
            }
            val a = appear.value
            if (a > 0f) translate(markCx - m / 2f, cy - m / 2f) {
                val sc = 0.86f + 0.14f * a
                scale(sc, sc, Offset(m / 2f, m / 2f)) { drawIntoLayerAlpha(a, m) { with(RovianMark) { drawMark(markT.value, m) } } }
            }
            // Getting things ready: a thin line that fills as the checks finish.
            val st = status.value
            if (st > 0f) {
                val bw = 150.dp.toPx() * scale; val bh = 2.dp.toPx().coerceAtLeast(1.5f)
                val by = cy + m / 2f + 64.dp.toPx() * scale
                val fill = (shown.coerceAtMost(total).toFloat() / total)
                drawRoundRect(Color.White.copy(alpha = 0.14f * st), Offset(cx - bw / 2f, by), Size(bw, bh), CornerRadius(bh))
                drawRoundRect(Color.White.copy(alpha = 0.85f * st), Offset(cx - bw / 2f, by), Size(bw * fill, bh), CornerRadius(bh))
            }
        }
        // The line of text above the bar: what's happening, then what each check found.
        val line = when {
            status.value <= 0f -> ""
            shown == 0 -> "Getting things ready"
            shown <= total -> checks.getOrNull(shown - 1)?.let { if (it.title.isEmpty()) "Getting things ready" else "${it.title} · ${it.result}" } ?: "Getting things ready"
            else -> "Welcome back"
        }
        // Text top sits 30 dp (scaled) above the bar: bar at centre - 20 + 48 (half the mark) + 64.
        val lineY = with(density) { (h / 2f + (-20f + 48f + 64f - 30f).dp.toPx() * scale).roundToInt() }
        AnimatedContent(line, label = "line", transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(180)) },
            modifier = Modifier.fillMaxWidth().offset { IntOffset(0, lineY) }.graphicsLayer { alpha = status.value }) { t ->
            Text(t, color = Color.White.copy(alpha = 0.72f), fontSize = (13 * scale).sp, fontFamily = Inter, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        }
    }
}

/** Draws [block] at [alpha] in its own layer (the mark is several shapes; fading them together avoids overlaps showing). */
private inline fun androidx.compose.ui.graphics.drawscope.DrawScope.drawIntoLayerAlpha(alpha: Float, box: Float, block: androidx.compose.ui.graphics.drawscope.DrawScope.() -> Unit) {
    if (alpha >= 0.999f) { block(); return }
    drawContext.canvas.saveLayer(androidx.compose.ui.geometry.Rect(0f, 0f, box, box), androidx.compose.ui.graphics.Paint().apply { this.alpha = alpha })
    block()
    drawContext.canvas.restore()
}
