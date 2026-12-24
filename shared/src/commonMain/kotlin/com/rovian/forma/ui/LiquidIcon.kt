package com.rovian.forma.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import com.rovian.forma.design.BackdropSample
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as GCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.LiquidGlassTokens as G
import com.rovian.forma.design.LocalBackdropSample
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Motion
import com.rovian.forma.design.drawBackdropSlice
import com.rovian.forma.model.LiquidLook
import com.rovian.forma.platform.IconLayers
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Liquid Glass icons. The logo is the whole tile, never a picture in a box: adaptive icons draw their own background
 * edge to edge, flat icons are rebuilt edge to edge ([makeFullBleed]). Then the tile is lit like a piece of glass:
 * a curved sheen across the top, a bright bevel along the upper rim, a soft shade towards the bottom, and the
 * symbol lifted off the surface with its own gloss and a soft shadow, so it reads as a shape, not a print.
 *
 * Default keeps the app's colours. Dark puts the symbol, in its colours, on black glass. Clear is frosted glass with
 * a white glass symbol; Tinted is the same in one colour. Clear and Tinted come light or dark.
 */
@Composable
fun LiquidIcon(
    layers: IconLayers?,
    label: String,
    look: LiquidLook,
    darkTone: Boolean,
    size: Dp,
    index: Int = 0,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    val style = LocalIconStyle.current
    val sample = LocalBackdropSample.current
    val tint = style.tint ?: p.accent
    var origin by remember { mutableStateOf(Offset.Zero) }
    // Changing look dips each icon a little, one after another, as the other appearances do.
    val morph = remember { Animatable(1f) }
    LaunchedEffect(look, darkTone) {
        if (!Motion.reduced) { morph.snapTo(0f); kotlinx.coroutines.delay(Motion.stagger(index).toLong()); morph.animateTo(1f, tween(520, easing = Motion.Ease)) }
    }
    val needsBackdrop = look == LiquidLook.CLEAR || look == LiquidLook.TINTED
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        // The icon is drawn once into a recorded layer and replayed: the gloss has several layers of its own, and
        // replaying keeps scrolling smooth on older phones (Android 8). It redraws only when the look, size or the
        // backdrop under a Clear or Tinted icon changes.
        Spacer(
            Modifier.size(size)
                .then(if (needsBackdrop && sample != null) Modifier.onGloballyPositioned { origin = it.positionInRoot() } else Modifier)
                .graphicsLayer { val dip = 1f - 0.07f * sin(PI.toFloat() * morph.value); scaleX = dip; scaleY = dip }
                .drawWithCache {
                    val rec = obtainGraphicsLayer()
                    rec.record { drawTile(layers, look, darkTone, p.accent, tint, style, sample, origin) }
                    onDrawBehind { drawLayer(rec) }
                }
        )
    }
}

/** One Liquid Glass tile: contact shadow, the look, then the glass finish. */
private fun DrawScope.drawTile(
    layers: IconLayers?, look: LiquidLook, darkTone: Boolean, accent: Color, tint: Color, style: IconStyle,
    sample: BackdropSample?, origin: Offset,
) {
        run {
            val r = this.size.minDimension * 0.27f
            val tile = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, CornerRadius(r, r))) }
            // A soft contact shadow under the tile, so it sits on the wallpaper like an object.
            drawRoundRect(Color.Black.copy(alpha = 0.10f), topLeft = Offset(0f, this.size.height * 0.035f), cornerRadius = CornerRadius(r, r))
            clipPath(tile) {
                val l = layers
                if (l == null) {
                    drawRect(Brush.linearGradient(listOf(accent, lerp(accent, Color.Black, 0.25f)), Offset.Zero, Offset(this.size.width, this.size.height)))
                } else when (look) {
                    LiquidLook.DEFAULT -> drawDefault(l, style.depth)
                    LiquidLook.DARK -> drawDarkGlass(l, style.depth)
                    LiquidLook.CLEAR -> drawClear(l, darkTone, sample?.let { s -> { drawBackdropSlice(s.softer, s.rootSize, origin, frost) } }, style.depth)
                    LiquidLook.TINTED -> drawTintedGlass(l, darkTone, tint, sample?.let { s -> { drawBackdropSlice(s.softer, s.rootSize, origin, frost) } }, style.depth)
                }
                glassFinish(r, style.reflection, darkTone || look == LiquidLook.DARK)
            }
        }
}

private val frost = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.6f) })

// ---- the looks ------------------------------------------------------------------------------

private fun DrawScope.drawDefault(l: IconLayers, depth: Float) {
    val bg = l.background; val fg = l.foreground
    when {
        bg != null && fg != null -> {
            art(bg, inset = true)
            // The background curves: lighter at the top, deeper at the bottom.
            drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.10f), Color.Transparent, Color.Black.copy(alpha = 0.10f))))
            raisedSymbol(fg, inset = true, scale = 1f, filter = null, depth = depth)
        }
        l.fullBleed != null -> art(l.fullBleed!!, inset = false)
        else -> {
            // A free symbol with no plate of its own: a soft plate in its colour, the symbol raised on it.
            val c = Color(l.dominant.toInt())
            drawRect(Brush.verticalGradient(listOf(lerp(c, Color.White, 0.88f), lerp(c, Color.White, 0.74f))))
            raisedSymbol(l.full, inset = false, scale = 0.78f, filter = null, depth = depth)
        }
    }
}

private fun DrawScope.drawDarkGlass(l: IconLayers, depth: Float) {
    drawRect(Brush.verticalGradient(listOf(G.darkTop, G.darkMid, G.darkBottom)))
    val light = ColorFilter.tint(G.lightSymbol)
    val fg = l.foreground
    when {
        // The logo lives in the background layer (the foreground is empty): its symbol, drawn light on black glass.
        fg != null && l.background != null && l.foregroundEmpty ->
            if (l.monochrome != null) raisedSymbol(l.monochrome, true, 1f, light, depth) else art(l.background, inset = true, filter = dim(0.62f))
        // As on iOS, the logo keeps its colours on black glass; only a symbol that is itself dark is drawn light.
        fg != null && l.background != null ->
            if (l.foregroundLuma < 0.3f) raisedSymbol(l.foregroundGlyph ?: l.monochrome ?: fg, true, 1f, light, depth)
            else raisedSymbol(fg, true, 1f, null, depth)
        l.monochrome != null -> raisedSymbol(l.monochrome, true, 1f, light, depth)
        l.fullBleed != null -> art(l.fullBleed!!, inset = false, filter = dim(0.62f))
        l.glyph != null -> raisedSymbol(l.glyph, false, 0.92f, light, depth)
        else -> raisedSymbol(l.full, false, 0.78f, dim(0.8f), depth)
    }
}

private fun DrawScope.drawClear(l: IconLayers, darkTone: Boolean, backdrop: (() -> Unit)?, depth: Float) {
    backdrop?.invoke()
    if (darkTone) drawRect(Brush.verticalGradient(listOf(G.clearDarkTop.copy(alpha = 0.78f), G.clearDarkBottom.copy(alpha = 0.86f))))
    else drawRect(Brush.verticalGradient(listOf(G.clearLightTop.copy(alpha = 0.70f), G.clearLightBottom.copy(alpha = 0.80f))))
    glassSymbol(l, if (darkTone) G.clearDarkSymbol else Color.White, depth)
}

private fun DrawScope.drawTintedGlass(l: IconLayers, darkTone: Boolean, tint: Color, backdrop: (() -> Unit)?, depth: Float) {
    backdrop?.invoke()
    if (darkTone) drawRect(Brush.verticalGradient(listOf(lerp(tint, Color.Black, 0.45f).copy(alpha = 0.86f), lerp(tint, Color.Black, 0.72f).copy(alpha = 0.92f))))
    else drawRect(Brush.verticalGradient(listOf(lerp(tint, Color.White, 0.30f).copy(alpha = 0.82f), lerp(tint, Color.Black, 0.08f).copy(alpha = 0.86f))))
    glassSymbol(l, if (darkTone) lerp(tint, Color.White, 0.55f) else lerp(tint, Color.White, 0.82f), depth)
}

/** The app's symbol as a piece of glass in [color]; flat icons with no symbol keep their picture, frosted. */
private fun DrawScope.glassSymbol(l: IconLayers, color: Color, depth: Float) {
    val tinted = ColorFilter.tint(color)
    when {
        l.monochrome != null -> raisedSymbol(l.monochrome, true, 1f, tinted, depth, glassy = true)
        l.glyph != null -> raisedSymbol(l.glyph, false, 0.92f, tinted, depth, glassy = true)
        l.foregroundGlyph != null && !l.foregroundEmpty -> raisedSymbol(l.foregroundGlyph, true, 1f, tinted, depth, glassy = true)
        // No symbol to cut: the icon's own outline, desaturated, as a piece of glass.
        else -> raisedSymbol(l.full, false, 0.80f, ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }), depth, glassy = true)
    }
}

// ---- glass ---------------------------------------------------------------------------------

/**
 * The app's symbol as a glossy object lifted off the tile, lit from the top left like iOS 26's Liquid Glass icons.
 *
 * Under it: a soft two-step shadow. In it, kept inside its own shape by a layer:
 * - a body gradient, brighter over the top and deeper towards the bottom, so it reads as rounded;
 * - a specular highlight, a soft hot spot near the top left, which is most of what makes it look glossy;
 * - a bevel: a bright rim just inside its top and left edges, and a darker one inside the bottom, so its edges
 *   look thick and polished rather than printed.
 * [glassy] symbols (Clear, Tinted) are a little translucent and lit harder, like clear glass.
 */
private fun DrawScope.raisedSymbol(img: ImageBitmap, inset: Boolean, scale: Float, filter: ColorFilter?, depth: Float, glassy: Boolean = false) {
    val d = size.minDimension
    val k = 0.4f + depth   // depth 0..1 from the Icon Studio
    val shadow = ColorFilter.tint(Color.Black)
    art(img, inset, shadow, scale, Offset(0f, d * 0.022f * k), 0.18f * k)
    art(img, inset, shadow, scale, Offset(0f, d * 0.048f * k), 0.08f * k)
    val bounds = Rect(Offset.Zero, size)
    val white = ColorFilter.tint(Color.White)
    drawIntoCanvas { c ->
        c.saveLayer(bounds, Paint())
        art(img, inset, filter, scale, alpha = if (glassy) 0.90f else 1f)
        // Body: rounded, brighter on top, deeper at the bottom.
        drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (glassy) 0.42f else 0.24f), Color.White.copy(alpha = 0f)),
            startY = size.height * 0.10f, endY = size.height * 0.58f), blendMode = BlendMode.SrcAtop)
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = if (glassy) 0.12f else 0.20f)),
            startY = size.height * 0.52f, endY = size.height * 0.98f), blendMode = BlendMode.SrcAtop)
        // Specular hot spot, top left.
        drawRect(Brush.radialGradient(listOf(Color.White.copy(alpha = if (glassy) 0.62f else 0.46f), Color.White.copy(alpha = 0f)),
            center = Offset(size.width * 0.34f, size.height * 0.24f), radius = d * 0.40f), blendMode = BlendMode.SrcAtop)
        // Bevel light: the symbol in white, minus itself moved down and right, leaves a rim inside the top-left edges.
        bevel(c, img, inset, scale, white, Offset(d * 0.010f, d * 0.020f), if (glassy) 0.95f else 0.80f)
        bevel(c, img, inset, scale, white, Offset(d * 0.022f, d * 0.044f), if (glassy) 0.30f else 0.22f)
        // Bevel shade: the same moved up, in black, inside the bottom edge.
        bevel(c, img, inset, scale, shadow, Offset(-d * 0.006f, -d * 0.024f), if (glassy) 0.18f else 0.26f)
        c.restore()
    }
}

/** A rim inside the symbol's edge on the side opposite [shift]: the symbol in [tint], minus itself moved by [shift]. */
private fun DrawScope.bevel(c: androidx.compose.ui.graphics.Canvas, img: ImageBitmap, inset: Boolean, scale: Float, tint: ColorFilter, shift: Offset, alpha: Float) {
    // Composited SrcAtop, so the rim lands only on the symbol already drawn in the layer below.
    c.saveLayer(Rect(Offset.Zero, size), Paint().apply { blendMode = BlendMode.SrcAtop; this.alpha = alpha })
    art(img, inset, tint, scale)
    art(img, inset, tint, scale, shift, blend = BlendMode.DstOut)
    c.restore()
}

/** The tile as glass: a curved sheen over the top, a bevel brighter at the top-left, and depth at the bottom. */
private fun DrawScope.glassFinish(r: Float, reflection: Float, dark: Boolean) {
    val w = size.width; val h = size.height
    val k = 0.5f + reflection
    // Curved specular sheen, like light on a domed surface.
    drawOval(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.36f * k), Color.White.copy(alpha = 0f)), startY = -h * 0.32f, endY = h * 0.40f),
        topLeft = Offset(-w * 0.18f, -h * 0.55f), size = Size(w * 1.36f, h * 0.98f))
    // Depth towards the bottom edge.
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = if (dark) 0.22f else 0.13f)), startY = h * 0.62f, endY = h))
    // Bevel: a bright rim along the top and left, fading round to the bottom right.
    val sw = max(1.2f, size.minDimension * 0.022f)
    drawRoundRect(
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.85f * k.coerceAtMost(1f)), Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.32f)),
            start = Offset.Zero, end = Offset(w, h)),
        topLeft = Offset(sw / 2f, sw / 2f), size = Size(w - sw, h - sw), cornerRadius = CornerRadius(r - sw / 2f, r - sw / 2f), style = Stroke(sw),
    )
    // A fine dark line just inside the bottom of the rim, the glass's thickness.
    drawRoundRect(
        Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = if (dark) 0.35f else 0.16f)), startY = h * 0.55f, endY = h),
        topLeft = Offset(sw * 1.2f, sw * 1.2f), size = Size(w - sw * 2.4f, h - sw * 2.4f), cornerRadius = CornerRadius(r - sw, r - sw), style = Stroke(sw * 0.6f),
    )
}

// ---- drawing helpers -------------------------------------------------------------------------

private fun dim(k: Float) = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    k, 0f, 0f, 0f, 0f, 0f, k, 0f, 0f, 0f, 0f, 0f, k, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))

/** An image filling the tile; adaptive layers ([inset]) show their 72 of 108 dp visible area. */
private fun DrawScope.art(
    img: ImageBitmap, inset: Boolean, filter: ColorFilter? = null, scale: Float = 1f, offset: Offset = Offset.Zero, alpha: Float = 1f,
    blend: BlendMode = BlendMode.SrcOver,
) {
    val cut = if (inset) 1f / 6f else 0f
    val sx = (img.width * cut).roundToInt(); val sy = (img.height * cut).roundToInt()
    val dw = size.width * scale; val dh = size.height * scale
    drawImage(img, IntOffset(sx, sy), IntSize((img.width - 2 * sx).coerceAtLeast(1), (img.height - 2 * sy).coerceAtLeast(1)),
        IntOffset(((size.width - dw) / 2f + offset.x).roundToInt(), ((size.height - dh) / 2f + offset.y).roundToInt()),
        IntSize(dw.roundToInt().coerceAtLeast(1), dh.roundToInt().coerceAtLeast(1)), alpha, colorFilter = filter, blendMode = blend, filterQuality = FilterQuality.Medium)
}

/**
 * Rebuilds a flat icon edge to edge. Finds its plate (the opaque shape: a circle, a rounded square, a squircle),
 * crops to it, and draws it scaled to fill a square, over the plate's own edge colour so the corners a circle leaves
 * behind are filled seamlessly. Returns null when the icon has no plate (a free-standing symbol), which Default then
 * puts on a soft plate of its own. Runs once per icon.
 */
fun makeFullBleed(src: ImageBitmap): ImageBitmap? = try {
    val w = src.width; val h = src.height
    val px = IntArray(w * h); src.readPixels(px)
    var x0 = w; var y0 = h; var x1 = -1; var y1 = -1
    for (y in 0 until h) for (x in 0 until w) if ((px[y * w + x] ushr 24) > 40) {
        if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y
    }
    val bw = x1 - x0 + 1; val bh = y1 - y0 + 1
    if (x1 < 0 || bw < w / 3 || bh < h / 3) null else {
        var opaque = 0
        for (y in y0..y1) for (x in x0..x1) if ((px[y * w + x] ushr 24) > 200) opaque++
        // A plate covers most of its own box (a circle covers 78%); a symbol on transparency far less.
        if (opaque < bw * bh * 0.70f) null else {
            // The plate's edge colour: opaque pixels in a ring just inside its outline.
            val ring = (minOf(bw, bh) * 0.09f).toInt().coerceAtLeast(2)
            var r = 0L; var g = 0L; var b = 0L; var n = 0
            for (y in y0..y1) for (x in x0..x1) {
                val c = px[y * w + x]
                if ((c ushr 24) < 230) continue
                val inner = x - x0 >= ring * 2 && x1 - x >= ring * 2 && y - y0 >= ring * 2 && y1 - y >= ring * 2
                if (inner) {
                    // Only the band just inside the outline: skip pixels whose ring-distant neighbours are all opaque.
                    val edge = (px[y * w + (x - ring)] ushr 24) < 200 || (px[y * w + (x + ring)] ushr 24) < 200 ||
                        (px[(y - ring) * w + x] ushr 24) < 200 || (px[(y + ring) * w + x] ushr 24) < 200
                    if (!edge) continue
                }
                r += (c shr 16) and 0xFF; g += (c shr 8) and 0xFF; b += c and 0xFF; n++
            }
            if (n == 0) null else {
                val edgeColour = Color((r / n).toInt(), (g / n).toInt(), (b / n).toInt())
                val s = 192
                val out = ImageBitmap(s, s)
                val canvas = GCanvas(out)
                canvas.drawRect(Rect(0f, 0f, s.toFloat(), s.toFloat()), Paint().apply { color = edgeColour })
                // Crop slightly inside the plate's box, so its own rounded corners and rim fall outside the tile.
                val trim = (minOf(bw, bh) * 0.04f).toInt()
                canvas.drawImageRect(src, IntOffset(x0 + trim, y0 + trim), IntSize(bw - 2 * trim, bh - 2 * trim), IntOffset.Zero, IntSize(s, s),
                    Paint().apply { filterQuality = FilterQuality.High })
                out
            }
        }
    }
} catch (_: Throwable) { null }
