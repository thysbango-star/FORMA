package com.rovian.forma.glass

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.rovian.forma.perf.HyperOH
import com.rovian.forma.perf.HyperTier
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.roundToInt

/** The look of a glass panel: the frost's tint, the light on its rim, its lift. Light and dark come built in. */
@Immutable
data class GlassStyle(
    /** Tint over the frost, top to bottom. */
    val top: Color,
    val bottom: Color,
    /** [GlassTier.TINT]: how far the wallpaper's colour moves toward white (light) or black (dark), and how opaque. */
    val tintMix: Float,
    val tintAlpha: Float,
    /** [GlassTier.SOLID]. */
    val solid: Color,
    /** The rim: brightest at the top left, where the light comes from. */
    val rimLight: Color,
    val rimShade: Color,
    /** Light just inside the top edge. */
    val sheen: Color,
    val elevation: Dp,
    val dark: Boolean,
) {
    companion object {
        val Light = GlassStyle(
            top = Color.White.copy(alpha = 0.50f), bottom = Color.White.copy(alpha = 0.26f),
            tintMix = 0.6f, tintAlpha = 0.78f, solid = Color(0xFFF2F1EF),
            rimLight = Color.White.copy(alpha = 0.95f), rimShade = Color.White.copy(alpha = 0.35f),
            sheen = Color.White.copy(alpha = 0.22f), elevation = 10.dp, dark = false,
        )
        val Dark = GlassStyle(
            top = Color(0xFF1A1918).copy(alpha = 0.55f), bottom = Color(0xFF0D0C0B).copy(alpha = 0.42f),
            tintMix = 0.7f, tintAlpha = 0.80f, solid = Color(0xFF201E1C),
            rimLight = Color.White.copy(alpha = 0.30f), rimShade = Color.White.copy(alpha = 0.08f),
            sheen = Color.White.copy(alpha = 0.08f), elevation = 10.dp, dark = true,
        )
    }
}

/**
 * The frost the nearest glass panel around this one already shows. Glass on glass never frosts twice: a panel
 * inside one with the same backdrop draws only its tint and rim, which reads as a raised module on the glass
 * beneath (and saves the most expensive layer).
 */
private val LocalGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** Where a panel sits in the window, written on layout and read only while drawing. */
@Stable
private class GlassSpot {
    var x by mutableFloatStateOf(0f)
    var y by mutableFloatStateOf(0f)
}

/**
 * A glass panel. It draws its own part of the frosted [backdrop] (the wallpaper on Home, the captured Home under an
 * overlay), the tint, a sheen and a rim, then [content] on top. Nothing is blurred here: drawing it is one small
 * texture draw, so it costs the same on Android 8 as anywhere.
 *
 * [frost] (0..1) brings the glass in: at 0 it's clear and shows what's really behind it, at 1 it's fully frosted.
 * Animate it to make glass appear, the way Apple's materials do.
 *
 * A panel that moves should move by layout (offset, padding) so its position updates and the frost moves with it.
 * On weak phones, and while HyperOH sees frames running late, the glass drops its shadow; the frost stays.
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    style: GlassStyle = GlassStyle.Light,
    backdrop: Backdrop? = Glass.wallpaper,
    frost: Float = 1f,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val spot = remember { GlassSpot() }
    val tier = Glass.tier
    val beneath = LocalGlassBackdrop.current
    val frostHere = backdrop != null && backdrop !== beneath
    val lighter = HyperOH.lightened || HyperOH.tier == HyperTier.LEGACY
    val f = frost.coerceIn(0f, 1f)
    Box(
        modifier
            .onGloballyPositioned { val p = it.positionInWindow(); spot.x = p.x; spot.y = p.y }
            .graphicsLayer {
                this.shape = shape
                clip = true
                shadowElevation = if (lighter || tier == GlassTier.SOLID) 0f else style.elevation.toPx() * f
            }
            .drawWithCache {
                val outline = shape.createOutline(size, layoutDirection, this)
                // Tint and sheen in one gradient: one layer less to fill on every frame.
                val tintBrush = Brush.verticalGradient(
                    0f to style.sheen.compositeOver(style.top),
                    0.45f to lerp(style.top, style.bottom, 0.45f),
                    1f to style.bottom,
                )
                val flat = tintColor(style)
                val flatBrush = Brush.verticalGradient(0f to style.sheen.compositeOver(flat), 0.45f to flat, 1f to flat)
                val rimBrush = Brush.linearGradient(
                    listOf(style.rimLight, style.rimShade, style.rimLight.copy(alpha = style.rimLight.alpha * 0.5f)),
                    start = Offset.Zero, end = Offset(size.width, size.height),
                )
                val rim = Stroke(width = 1.5.dp.toPx() * 2f)   // half of it is outside the clip
                onDrawWithContent {
                    if (f > 0f) {
                        when (tier) {
                            GlassTier.SOLID -> drawRect(style.solid, alpha = f)
                            GlassTier.TINT -> drawRect(flatBrush, alpha = f)
                            GlassTier.FROSTED -> {
                                val b = backdrop
                                when {
                                    b == null && beneath == null -> drawRect(flatBrush, alpha = f)
                                    frostHere && b != null -> { drawBackdrop(b, spot.x, spot.y, Glass.scroll, f); drawRect(tintBrush, alpha = f) }
                                    else -> drawRect(tintBrush, alpha = f)
                                }
                            }
                        }
                    }
                    drawContent()
                    if (f > 0f) drawOutline(outline, rimBrush, alpha = f, style = rim)
                }
            },
    ) {
        CompositionLocalProvider(LocalGlassBackdrop provides (if (frostHere) backdrop else beneath)) { content() }
    }
}

/** [GlassTier.TINT]: the wallpaper's colour lifted toward white (or black in dark mode); neutral if unknown. */
private fun tintColor(style: GlassStyle): Color {
    val toward = if (style.dark) Color.Black else Color.White
    val base = Glass.wallpaperColor
    val c = if (base == Color.Unspecified) toward else lerp(base, toward, style.tintMix)
    return c.copy(alpha = style.tintAlpha)
}

/**
 * Draws the part of [b] behind this panel. The backdrop is small, so the part rarely starts on a whole pixel:
 * whole pixels are drawn, shifted by the fraction, and the panel's clip trims the rest. That keeps the frost
 * still under a panel that moves, instead of stepping a few pixels at a time.
 */
private fun DrawScope.drawBackdrop(b: Backdrop, x: Float, y: Float, scroll: Float, alpha: Float) {
    if (size.width <= 0f || size.height <= 0f) return
    val r = b.sourceRect(x, y, size.width, size.height, scroll)
    if (r.width <= 0f || r.height <= 0f) return
    val l = floor(r.left).toInt().coerceAtLeast(0)
    val t = floor(r.top).toInt().coerceAtLeast(0)
    val rr = ceil(r.right).toInt().coerceAtMost(b.image.width)
    val bb = ceil(r.bottom).toInt().coerceAtMost(b.image.height)
    if (rr <= l || bb <= t) return
    val sx = size.width / r.width
    val sy = size.height / r.height
    drawImage(
        image = b.image,
        srcOffset = IntOffset(l, t),
        srcSize = IntSize(rr - l, bb - t),
        dstOffset = IntOffset(((l - r.left) * sx).roundToInt(), ((t - r.top) * sy).roundToInt()),
        dstSize = IntSize(((rr - l) * sx).roundToInt(), ((bb - t) * sy).roundToInt()),
        alpha = alpha,
        filterQuality = FilterQuality.Low,
    )
}
