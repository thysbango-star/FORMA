package com.rovian.forma.design

import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.rovian.forma.model.MaterialKind
import com.rovian.forma.model.RenderProfile
import kotlin.math.max
import kotlin.math.roundToInt

/** What the current rendering profile allows. Materials degrade without changing layout. */
@Immutable
data class Effects(
    val profile: RenderProfile = RenderProfile.BALANCED,
    val ambientLight: Boolean = true,
    val parallax: Boolean = false,
    val spatialIcons: Boolean = true,
    val solid: Boolean = false,
    val shadows: Boolean = true,
    val reduceMotion: Boolean = false,
    val reduceTransparency: Boolean = false,
)

val LocalEffects = compositionLocalOf { Effects() }

/**
 * A tiny, pre-softened copy of the photo wallpaper. Glass panels draw the slice of it that sits
 * behind them, which reads as frosted glass without paying for a live backdrop blur every frame
 * ("blur once, reuse"). Null for theme backdrops, which are already smooth light.
 */
@Immutable
data class BackdropSample(val image: ImageBitmap, val rootSize: IntSize)

val LocalBackdropSample = compositionLocalOf<BackdropSample?> { null }

fun rovianShape(radius: Float, corner: Float = 1f): Shape = RoundedCornerShape((radius * corner).dp)

@Composable
fun shapeLg(): Shape = rovianShape(Radii.lg, LocalPalette.current.corner)
@Composable
fun shapeXl(): Shape = rovianShape(Radii.xl, LocalPalette.current.corner)
@Composable
fun shapeMd(): Shape = rovianShape(Radii.md, LocalPalette.current.corner)
@Composable
fun shapeSm(): Shape = rovianShape(Radii.sm, LocalPalette.current.corner)

/**
 * Rovian Spatial Glass. Use for things that float: bars, sheets, popovers, widgets, tiles.
 * Do not stack glass on glass. Text on glass is always palette.ink.
 */
fun Modifier.glass(
    shape: Shape,
    material: MaterialKind? = null,
    strength: Float = 1f,
    elevation: Dp = 0.dp,
    active: Boolean = false,
): Modifier = composed {
    val p = LocalPalette.current
    val fx = LocalEffects.current
    val sample = LocalBackdropSample.current
    val kind = when {
        fx.solid || fx.reduceTransparency -> MaterialKind.SOLID
        else -> material ?: p.material
    }
    if (p.iconTiles) {
        // Rovian Spatial: content surfaces are solid; the floating layer is a nearly opaque satin.
        val fill = if (active) lerpColor(p.surface, p.ink, 0.07f) else p.surface
        val lift = if (elevation > 0.dp && fx.shadows) Modifier.shadow(if (p.tileShadow) elevation.coerceAtMost(12.dp) else 0.dp, shape,
            ambientColor = Color.Black.copy(alpha = 0.10f), spotColor = Color.Black.copy(alpha = 0.10f)) else Modifier
        return@composed this.then(lift).clip(shape).drawBehind { drawRect(fill) }
            .border(1.dp, p.ink.copy(alpha = if (p.dark) 0.06f else 0.05f), shape)
    }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val base = if (elevation > 0.dp && fx.shadows && kind != MaterialKind.CRYSTAL) {
        Modifier.shadow(elevation, shape, ambientColor = Color.Black.copy(alpha = 0.25f), spotColor = Color.Black.copy(alpha = 0.3f))
    } else Modifier
    this
        .then(base)
        .clip(shape)
        .onGloballyPositioned { if (sample != null) origin = it.positionInRoot() }
        .drawBehind {
            if (sample != null && kind != MaterialKind.SOLID) drawBackdropSlice(sample, origin)
            drawMaterial(kind, p, strength, active)
        }
        .border(1.dp, borderBrush(kind, p, active), shape)
}

private fun DrawScope.drawBackdropSlice(sample: BackdropSample, origin: Offset) {
    val img = sample.image
    val rw = sample.rootSize.width.toFloat().coerceAtLeast(1f)
    val rh = sample.rootSize.height.toFloat().coerceAtLeast(1f)
    val s = max(rw / img.width, rh / img.height)
    val offX = (rw - img.width * s) / 2f
    val offY = (rh - img.height * s) / 2f
    val sx = ((origin.x - offX) / s).roundToInt().coerceIn(0, img.width - 1)
    val sy = ((origin.y - offY) / s).roundToInt().coerceIn(0, img.height - 1)
    val sw = (size.width / s).roundToInt().coerceIn(1, img.width - sx)
    val sh = (size.height / s).roundToInt().coerceIn(1, img.height - sy)
    drawImage(
        image = img,
        srcOffset = IntOffset(sx, sy), srcSize = IntSize(sw, sh),
        dstOffset = IntOffset.Zero, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        alpha = 0.9f, filterQuality = FilterQuality.Low,
    )
}

private fun DrawScope.drawMaterial(kind: MaterialKind, p: Palette, strength: Float, active: Boolean) {
    val t = p.glassTint
    val a = (p.glassAlpha * strength * (if (active) 1.8f else 1f)).coerceIn(0f, 1f)
    val darkSheen = if (p.dark) Color.White else Color.White
    when (kind) {
        MaterialKind.GLASS -> {
            drawRect(Brush.verticalGradient(listOf(t.copy(alpha = (a * 1.35f).coerceAtMost(1f)), t.copy(alpha = a * 0.7f))))
            topLine(darkSheen.copy(alpha = 0.35f))
        }
        MaterialKind.CRYSTAL -> {
            drawRect(Brush.linearGradient(listOf(t.copy(alpha = a * 1.1f), t.copy(alpha = a * 0.35f), t.copy(alpha = a * 0.9f)),
                start = Offset.Zero, end = Offset(size.width, size.height)))
            // specular bloom in the upper-left, like light caught in thick glass
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.28f * strength), Color.Transparent),
                center = Offset(size.width * 0.18f, size.height * 0.1f), radius = max(size.width, size.height) * 0.55f),
                radius = max(size.width, size.height) * 0.55f, center = Offset(size.width * 0.18f, size.height * 0.1f))
            // refraction edge at the bottom
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.12f)), startY = size.height * 0.75f))
            topLine(Color.White.copy(alpha = 0.6f))
        }
        MaterialKind.MATTE -> drawRect(t.copy(alpha = (a * 2.4f).coerceIn(0.35f, 0.92f)))
        MaterialKind.FROST -> {
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = (a * 1.6f).coerceIn(0.25f, 0.85f)),
                t.copy(alpha = (a * 1.2f).coerceIn(0.2f, 0.75f)))))
            topLine(Color.White.copy(alpha = 0.7f))
        }
        MaterialKind.POLISHED -> {
            drawRect(t.copy(alpha = a))
            drawRect(Brush.verticalGradient(
                0f to Color.White.copy(alpha = 0.22f * strength), 0.45f to Color.White.copy(alpha = 0.04f),
                0.46f to Color.Transparent, 1f to Color.White.copy(alpha = 0.05f)))
            topLine(Color.White.copy(alpha = 0.55f))
            p.glow?.let { g ->
                drawRect(Brush.verticalGradient(listOf(Color.Transparent, g.copy(alpha = 0.18f)), startY = size.height * 0.7f))
            }
        }
        MaterialKind.DEEP -> {
            drawRect(Color.Black.copy(alpha = 0.38f))
            drawRect(t.copy(alpha = a * 0.5f))
            topLine(Color.White.copy(alpha = 0.18f))
        }
        MaterialKind.SOLID -> {
            val solid = if (p.dark) lerpColor(p.surface, Color.White, if (active) 0.16f else 0.08f)
            else lerpColor(p.surface, Color.Black, if (active) 0.08f else 0.03f)
            drawRect(solid)
        }
    }
}

private fun DrawScope.topLine(color: Color) {
    drawRect(Brush.verticalGradient(listOf(color, Color.Transparent), endY = 2.5f * density), size = Size(size.width, 2.5f * density))
}

private fun borderBrush(kind: MaterialKind, p: Palette, active: Boolean): Brush {
    val base = if (p.dark) Color.White else Color.White
    val a = p.borderAlpha * (if (active) 1.4f else 1f)
    return when (kind) {
        MaterialKind.SOLID -> Brush.linearGradient(listOf(p.ink.copy(alpha = 0.08f), p.ink.copy(alpha = 0.08f)))
        MaterialKind.MATTE -> Brush.linearGradient(listOf(p.ink.copy(alpha = 0.10f), p.ink.copy(alpha = 0.06f)))
        MaterialKind.CRYSTAL -> Brush.linearGradient(listOf(base.copy(alpha = (a * 2f).coerceAtMost(1f)), base.copy(alpha = a * 0.3f), base.copy(alpha = a)))
        MaterialKind.POLISHED -> {
            val g = p.glow
            if (g != null) Brush.verticalGradient(listOf(base.copy(alpha = a), g.copy(alpha = 0.55f)))
            else Brush.verticalGradient(listOf(base.copy(alpha = a * 1.5f), base.copy(alpha = a * 0.3f)))
        }
        else -> Brush.verticalGradient(listOf(base.copy(alpha = (a * 1.4f).coerceAtMost(1f)), base.copy(alpha = a * 0.4f)))
    }
}

fun lerpColor(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = a.alpha + (b.alpha - a.alpha) * t,
)


/**
 * Background for full-screen overlays. The Home layer behind is already blurred and dimmed by
 * the root (a real frosted backdrop), so this adds a calm tinted scrim that keeps text readable.
 */
fun Modifier.overlaySurface(): Modifier = composed {
    val p = LocalPalette.current
    val fx = LocalEffects.current
    val solid = fx.solid || fx.reduceTransparency || p.iconTiles
    val base = if (p.iconTiles) p.bg.getOrElse(1) { p.surface } else if (p.dark) Color.Black else Color.White
    val a = when { p.iconTiles -> 1f; solid -> 0.92f; p.dark -> 0.5f; else -> 0.6f }
    this.drawBehind {
        drawRect(base.copy(alpha = a))
        drawRect(p.glassTint.copy(alpha = if (solid) 0f else p.glassAlpha * 0.35f))
        drawRect(Brush.verticalGradient(listOf(p.accent.copy(alpha = if (solid) 0f else 0.06f), Color.Transparent), endY = size.height * 0.4f))
    }
}
