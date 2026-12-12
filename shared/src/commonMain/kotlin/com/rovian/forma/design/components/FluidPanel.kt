package com.rovian.forma.design.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.BuiltInThemes
import com.rovian.forma.design.ContinuousRoundedShape
import com.rovian.forma.design.LocalRovianReducedMotion
import com.rovian.forma.design.LocalRovianType
import com.rovian.forma.design.RovianMotion
import com.rovian.forma.design.palette
import kotlinx.coroutines.launch

/**
 * The Control Centre gesture from the UI 27 spec, on its own: the panel follows the finger 1:1,
 * the screen behind steps back (scale to 0.985) and blurs progressively, pulling past the end
 * stretches like rubber, and letting go keeps the finger's speed. A flick decides open or closed
 * from where the motion would come to rest, not just where the finger stopped.
 *
 * [scripted] drives it from a timeline instead of a finger (used by the film).
 */
@Composable
fun FluidPullPanel(
    modifier: Modifier = Modifier,
    scripted: Float? = null,
    openRequest: Boolean? = null,
    background: @Composable () -> Unit,
    panel: @Composable () -> Unit,
) {
    val reduced = LocalRovianReducedMotion.current
    val progress = remember { Animatable(0f) }
    val raw = remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val tracker = remember { VelocityTracker() }
    val density = LocalDensity.current
    BoxWithConstraints(modifier.clip(ContinuousRoundedShape(28.dp))) {
        val heightPx = constraints.maxHeight.toFloat().coerceAtLeast(1f)
        val panelPx = heightPx * 0.74f
        val panelDp = with(density) { panelPx.toDp() }
        androidx.compose.runtime.LaunchedEffect(openRequest) {
            if (openRequest != null && scripted == null) progress.animateTo(if (openRequest) 1f else 0f,
                if (reduced) tween(RovianMotion.Duration.Quick) else RovianMotion.Soft.spec())
        }
        val p = scripted ?: progress.value
        val shown = p.coerceIn(0f, 1f)
        Box(Modifier.fillMaxSize().graphicsLayer {
            val s = 1f - (1f - RovianMotion.CentreBackgroundScale) * shown
            scaleX = s; scaleY = s
        }.then(if (!reduced && shown > 0.01f) Modifier.blur((20f * shown).dp) else Modifier)) { background() }
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.22f * shown)))
        Box(Modifier.fillMaxWidth().height(panelDp).graphicsLayer { translationY = -panelPx * (1f - p) }) { panel() }
        Box(Modifier.fillMaxSize()
            .pointerInput(scripted == null) {
                if (scripted != null) return@pointerInput
                detectTapGestures { if (progress.value > 0.5f) scope.launch { progress.animateTo(0f, RovianMotion.Soft.spec()) } }
            }
            .pointerInput(scripted == null) {
                if (scripted != null) return@pointerInput
                detectVerticalDragGestures(
                    onDragStart = { scope.launch { progress.stop() }; raw.floatValue = progress.value; tracker.resetTracking() },
                    onVerticalDrag = { change, dy ->
                        tracker.addPosition(change.uptimeMillis, change.position)
                        raw.floatValue += dy / panelPx
                        val r = raw.floatValue
                        val shownValue = when {
                            r > 1f -> 1f + RovianMotion.rubberBand((r - 1f) * panelPx, heightPx) / panelPx
                            r < 0f -> 0f
                            else -> r
                        }
                        scope.launch { progress.snapTo(shownValue) }
                    },
                    onDragEnd = {
                        val v = tracker.calculateVelocity().y / panelPx
                        val rest = progress.value + RovianMotion.project(v * panelPx) / panelPx
                        val target = if (rest > 0.5f) 1f else 0f
                        scope.launch {
                            progress.animateTo(target, if (reduced) tween(RovianMotion.Duration.Quick) else RovianMotion.Soft.spec(), initialVelocity = v)
                        }
                    },
                    onDragCancel = { scope.launch { progress.animateTo(if (progress.value > 0.5f) 1f else 0f, RovianMotion.Soft.spec()) } },
                )
            })
    }
}

/** A small Home screen to stand behind the panel. */
@Composable
fun MiniHome(modifier: Modifier = Modifier) {
    val type = LocalRovianType.current
    Box(modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF2B3A67), Color(0xFF7A5C9E), Color(0xFFE79C8E))))) {
        Column(Modifier.padding(20.dp)) {
            Text("20:36", style = type.displayLarge.copy(fontWeight = androidx.compose.ui.text.font.FontWeight(800)), color = Color.White)
            Text("Saturday 12 December", style = type.labelMedium, color = Color.White.copy(alpha = 0.85f))
            Spacer(Modifier.height(24.dp))
            repeat(3) { r ->
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(4) { c ->
                        Box(Modifier.size(52.dp).clip(ContinuousRoundedShape(14.dp))
                            .background(Color.White.copy(alpha = 0.16f + 0.05f * ((r + c) % 3))))
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }
    }
}

/** Control tiles for the pulled panel (visual only). */
@Composable
fun MiniControls(modifier: Modifier = Modifier) {
    val type = LocalRovianType.current
    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("Wi-Fi" to true, "Bluetooth" to true).forEach { (label, on) ->
                Box(Modifier.weight(1f).height(64.dp).clip(ContinuousRoundedShape(20.dp))
                    .background(if (on) Color(0xFF1769FF) else Color.White.copy(alpha = 0.22f)).padding(12.dp)) {
                    Text(label, style = type.labelLarge, color = Color.White, modifier = Modifier.align(Alignment.BottomStart))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.22f))) {
            Box(Modifier.fillMaxWidth(0.64f).height(52.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.85f)))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(4) {
                Box(Modifier.weight(1f).aspectRatio(1f).clip(ContinuousRoundedShape(18.dp)).background(Color.White.copy(alpha = 0.22f)))
            }
        }
    }
}

/**
 * The 450 ms theme change: every colour moves from where it is to the new theme together, on the
 * Standard curve, so there is never a white or black frame in between.
 */
@Composable
fun ThemeMorph(themeIndex: Int, modifier: Modifier = Modifier) {
    val type = LocalRovianType.current
    val reduced = LocalRovianReducedMotion.current
    val target = BuiltInThemes.all[themeIndex.mod(BuiltInThemes.all.size)].palette()
    val spec = tween<Color>(if (reduced) RovianMotion.Duration.Quick else RovianMotion.ThemeChangeMs, easing = RovianMotion.Ease.Standard)
    val bg0 by animateColorAsState(target.bg[0], spec, label = "bg0")
    val bg1 by animateColorAsState(target.bg.getOrElse(2) { target.bg.last() }, spec, label = "bg1")
    val ink by animateColorAsState(target.ink, spec, label = "ink")
    val muted by animateColorAsState(target.inkMuted, spec, label = "muted")
    val accent by animateColorAsState(target.accent, spec, label = "accent")
    val accentInk by animateColorAsState(target.accentInk, spec, label = "accentInk")
    val card by animateColorAsState(if (target.dark) Color.White.copy(alpha = 0.10f) else Color.White.copy(alpha = 0.72f), spec, label = "card")
    Box(modifier.clip(ContinuousRoundedShape(28.dp)).background(Brush.linearGradient(listOf(bg0, bg1))).padding(18.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(target.spec.name, style = type.labelMedium, color = muted)
            Text("Good evening", style = type.headlineMedium, color = ink)
            Box(Modifier.fillMaxWidth().clip(ContinuousRoundedShape(22.dp)).background(card).padding(16.dp)) {
                Column {
                    Text("Next up", style = type.labelMedium, color = muted)
                    Text("Studio session at 21:00", style = type.titleMedium, color = ink)
                }
            }
            Box(Modifier.clip(CircleShape).background(accent).padding(horizontal = 18.dp, vertical = 10.dp)) {
                Text("Open calendar", style = type.labelLarge, color = accentInk)
            }
        }
    }
}
