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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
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
 * A tiny copy of the wallpaper (the photo, or the theme's own light), softened once at three
 * strengths. Glass draws the slice of it that sits behind it, which reads as frosted glass
 * without paying for a live blur every frame ("sample once, reuse"), and runs the same on a
 * Galaxy A56 as on a flagship.
 */
@Immutable
class BackdropSample(
    val sharp: ImageBitmap,
    val soft: ImageBitmap,
    val softer: ImageBitmap,
    val rootSize: IntSize,
    /** The wallpaper's average colour; photo wallpapers nudge the glass tint 15% towards it. */
    val average: Color,
    val photo: Boolean,
) {
    fun forRole(role: GlassRole): ImageBitmap = when (role) {
        GlassRole.SECONDARY -> sharp
        GlassRole.FROSTED -> softer
        else -> soft
    }
}

/** Builds the softened copies from a small (about 48 px wide) wallpaper image. Cheap; run on change only. */
fun makeBackdropSample(src: ImageBitmap, rootSize: IntSize, photo: Boolean): BackdropSample =
    BackdropSample(src, shrink(src, 2), shrink(src, 4), rootSize, averageColor(src), photo)

private fun shrink(src: ImageBitmap, f: Int): ImageBitmap {
    val w = (src.width / f).coerceAtLeast(2); val h = (src.height / f).coerceAtLeast(2)
    val out = ImageBitmap(w, h)
    val paint = Paint().apply { filterQuality = FilterQuality.High }
    Canvas(out).drawImageRect(src, IntOffset.Zero, IntSize(src.width, src.height), IntOffset.Zero, IntSize(w, h), paint)
    return out
}

private fun averageColor(src: ImageBitmap): Color {
    val px = IntArray(src.width * src.height)
    try { src.readPixels(px) } catch (_: Throwable) { return Color(0xFF808080) }
    if (px.isEmpty()) return Color(0xFF808080)
    var r = 0L; var g = 0L; var b = 0L
    for (v in px) { r += (v shr 16) and 0xFF; g += (v shr 8) and 0xFF; b += v and 0xFF }
    val n = px.size
    return Color((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
}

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

/** How a per-widget material choice maps onto Spatial Glass roles. */
fun MaterialKind?.asRole(): GlassRole = when (this) {
    MaterialKind.SOLID -> GlassRole.SOLID
    MaterialKind.MATTE, MaterialKind.FROST -> GlassRole.FROSTED
    else -> GlassRole.SECONDARY
}

/**
 * Rovian Spatial Glass. Ask for a [role]; the theme and look decide the rest. Glass is for what
 * floats: never put glass inside glass (anything inside a glass surface is [GlassRole.SOLID]).
 * Text on glass is always palette.ink, which the tokens guarantee reaches its contrast floor.
 */
fun Modifier.glass(
    shape: Shape,
    role: GlassRole = GlassRole.SECONDARY,
    elevation: Dp = 0.dp,
    active: Boolean = false,
): Modifier = composed {
    val p = LocalPalette.current
    val fx = LocalEffects.current
    val sample = LocalBackdropSample.current
    val live = LocalLiveBackdrop.current
    val g = p.glass
    val r = if (fx.solid || fx.reduceTransparency) GlassRole.SOLID else role
    // Above Home, Warm White and Graphite surfaces become real frosted glass too: Home blurred behind, with the
    // theme's own surface laid over it thickly enough that text keeps its contrast.
    if (live != null && p.iconTiles && (r == GlassRole.SECONDARY || r == GlassRole.FROSTED)) {
        val fill = if (active) lerpColor(p.surface, p.ink, 0.07f) else p.surface
        var origin by remember { mutableStateOf(Offset.Zero) }
        val lift = if (elevation > 0.dp && fx.shadows) Modifier.shadow(elevation.coerceAtMost(12.dp), shape,
            ambientColor = Color.Black.copy(alpha = 0.08f), spotColor = Color.Black.copy(alpha = 0.08f)) else Modifier
        return@composed this.then(lift).clip(shape)
            .onGloballyPositioned { origin = it.positionInRoot() }
            .drawWithCache {
                val scratch = obtainGraphicsLayer()
                onDrawBehind {
                    drawLiveBackdrop(live, scratch, origin, blurFor(r))
                    drawRect(fill.copy(alpha = if (r == GlassRole.FROSTED) 0.86f else 0.78f))
                }
            }
            .border(1.dp, p.ink.copy(alpha = if (p.dark) 0.10f else 0.07f), shape)
    }
    // On Home, Warm White and Graphite keep their solid foundation for content; glass reaches only their floating layer.
    if (r == GlassRole.SOLID || (p.iconTiles && (r == GlassRole.SECONDARY || r == GlassRole.FROSTED))) {
        val fill = when {
            p.iconTiles -> if (active) lerpColor(p.surface, p.ink, 0.07f) else p.surface
            p.dark -> lerpColor(p.glass.tint, Color.White, if (active) 0.16f else 0.08f)
            else -> lerpColor(Color.White, p.glass.tint, if (active) 0.6f else 0.25f)
        }
        val lift = if (elevation > 0.dp && fx.shadows && (!p.iconTiles || p.tileShadow)) Modifier.shadow(elevation.coerceAtMost(12.dp), shape,
            ambientColor = Color.Black.copy(alpha = 0.08f), spotColor = Color.Black.copy(alpha = 0.08f)) else Modifier
        return@composed this.then(lift).clip(shape).drawBehind { drawRect(fill) }
            .border(1.dp, p.ink.copy(alpha = if (p.dark) 0.08f else 0.06f), shape)
    }
    val spatial = r == GlassRole.SPATIAL || r == GlassRole.SPATIAL_ICONS
    val lift = when {
        !fx.shadows -> Modifier
        spatial -> Modifier.shadow((g.shadowBlur / 3f).dp, shape, ambientColor = g.shadow, spotColor = g.shadow)
        elevation > 0.dp -> Modifier.shadow(elevation.coerceAtMost(8.dp), shape,
            ambientColor = Color.Black.copy(alpha = if (p.dark) 0.3f else 0.06f), spotColor = Color.Black.copy(alpha = if (p.dark) 0.3f else 0.06f))
        else -> Modifier
    }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val finish = p.material
    this
        .then(lift)
        .clip(shape)
        .onGloballyPositioned { if (sample != null || live != null) origin = it.positionInRoot() }
        .drawWithCache {
            val scratch = if (live != null) obtainGraphicsLayer() else null
            val outline = shape.createOutline(size, layoutDirection, this)
            val opacity = (g.opacity(r) + if (active) 0.06f else 0f).coerceAtMost(1f)
            val tint = if (sample?.photo == true) lerpColor(g.tint, sample.average, 0.15f) else g.tint
            val reflection = Brush.linearGradient(listOf(g.reflection, g.reflection.copy(alpha = 0f)),
                start = Offset.Zero, end = Offset(size.width * 0.45f, size.height * 1.1f))
            val rim = Brush.linearGradient(listOf(g.rimTop, g.rimTop.copy(alpha = g.rimTop.alpha * 0.3f), g.rimBottom),
                start = Offset.Zero, end = Offset(size.width, size.height))
            val filter = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(g.saturation) })
            onDrawBehind {
                // Real glass: what is actually behind, blurred live. Elsewhere (on Home, or below Android 12) the
                // softened wallpaper sample, which is what lies behind Home's own glass anyway.
                if (live != null && scratch != null) drawLiveBackdrop(live, scratch, origin, blurFor(r), filter)
                else if (sample != null) drawBackdropSlice(sample.forRole(r), sample.rootSize, origin, filter)
                drawRect(tint.copy(alpha = opacity))
                drawRect(reflection)
                drawFinish(finish, p)
                if (g.lens.alpha > 0.01f) {
                    drawOutline(outline, g.lens.copy(alpha = g.lens.alpha * 0.35f), style = Stroke(14.dp.toPx()))
                    drawOutline(outline, g.lens.copy(alpha = g.lens.alpha * 0.55f), style = Stroke(5.dp.toPx()))
                }
                if (active) drawRect(p.ink.copy(alpha = 0.04f))
                drawOutline(outline, rim, style = Stroke(3.dp.toPx()))
                drawOutline(outline, g.edge, style = Stroke(1.dp.toPx()))
            }
        }
}

internal fun DrawScope.drawBackdropSlice(img: ImageBitmap, rootSize: IntSize, origin: Offset, filter: ColorFilter) {
    val rw = rootSize.width.toFloat().coerceAtLeast(1f)
    val rh = rootSize.height.toFloat().coerceAtLeast(1f)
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
        colorFilter = filter, filterQuality = FilterQuality.Low,
    )
}

/** Each theme keeps its finish on top of the role: Crystal's specular corner, Polished's sheen, Ember's glow. */
private fun DrawScope.drawFinish(kind: MaterialKind, p: Palette) {
    when (kind) {
        MaterialKind.CRYSTAL -> {
            val r = max(size.width, size.height) * 0.55f
            val c = Offset(size.width * 0.16f, size.height * 0.08f)
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = if (p.dark) 0.10f else 0.20f), Color.Transparent), c, r), r, c)
        }
        MaterialKind.POLISHED -> drawRect(Brush.verticalGradient(
            0f to Color.White.copy(alpha = if (p.dark) 0.07f else 0.14f), 0.45f to Color.White.copy(alpha = 0.02f), 0.46f to Color.Transparent))
        else -> Unit
    }
    p.glow?.let { glow ->
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, glow.copy(alpha = 0.12f)), startY = size.height * 0.7f))
    }
}

fun lerpColor(a: Color, b: Color, t: Float): Color = Color(
    red = a.red + (b.red - a.red) * t,
    green = a.green + (b.green - a.green) * t,
    blue = a.blue + (b.blue - a.blue) * t,
    alpha = a.alpha + (b.alpha - a.alpha) * t,
)

/**
 * How far each glass role blurs what is behind it, when it can see it live. Live glass sits above Home, mostly on
 * a panel that is itself Home blurred by 44 dp, so it blurs about as deeply: a tile reads as a lighter platter on
 * the frosted panel, never as a clearer window through it.
 */
private fun blurFor(role: GlassRole): Dp = when (role) {
    GlassRole.FROSTED -> 46.dp
    GlassRole.SPATIAL, GlassRole.SPATIAL_ICONS -> 32.dp
    else -> 40.dp
}

/**
 * Background for full-screen overlays (Settings, studios, the drawer, Control Centre). Where Forma can blur live
 * (Android 12 and later), it is Home itself, blurred deeply, under the theme's glass tint: you see your Home
 * behind the panel, softly, as on iOS. Elsewhere it is frosted glass over the softest wallpaper sample, so Home's
 * tiles never show through sharply behind controls. Warm White and Graphite lay their own canvas over the blur,
 * thickly, so their calm solid look stays.
 */
fun Modifier.overlaySurface(): Modifier = composed {
    val p = LocalPalette.current
    val fx = LocalEffects.current
    val sample = LocalBackdropSample.current
    val live = LocalLiveBackdrop.current
    val solid = fx.solid || fx.reduceTransparency
    val g = p.glass
    if (live != null && !solid) {
        var origin by remember { mutableStateOf(Offset.Zero) }
        return@composed this
            .onGloballyPositioned { origin = it.positionInRoot() }
            .drawWithCache {
                val scratch = obtainGraphicsLayer()
                val canvas = if (p.iconTiles) p.bg.getOrElse(1) { p.surface } else null
                val sheen = Brush.verticalGradient(listOf(g.reflection.copy(alpha = g.reflection.alpha * 0.5f), Color.Transparent), endY = size.height * 0.3f)
                onDrawBehind {
                    drawRect(if (p.dark) Color.Black else Color.White)
                    drawLiveBackdrop(live, scratch, origin, 44.dp)
                    if (canvas != null) drawRect(canvas.copy(alpha = 0.84f))
                    else {
                        drawRect(g.tint.copy(alpha = (g.frosted - 0.06f).coerceIn(0.78f, 0.92f)))
                        drawRect(sheen)
                    }
                }
            }
    }
    val flat = solid || p.iconTiles
    this.drawBehind {
        if (flat) {
            drawRect(if (p.iconTiles) p.bg.getOrElse(1) { p.surface } else lerpColor(g.tint, if (p.dark) Color.Black else Color.White, 0.2f))
            return@drawBehind
        }
        if (sample != null) {
            drawImage(sample.softer, srcOffset = IntOffset.Zero, srcSize = IntSize(sample.softer.width, sample.softer.height),
                dstOffset = IntOffset.Zero, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), filterQuality = FilterQuality.Low)
        } else {
            drawRect(Brush.linearGradient(p.bg, start = Offset.Zero, end = Offset(size.width, size.height)))
        }
        drawRect(g.tint.copy(alpha = g.frosted))
        drawRect(Brush.verticalGradient(listOf(g.reflection.copy(alpha = g.reflection.alpha * 0.5f), Color.Transparent), endY = size.height * 0.3f))
    }
}
