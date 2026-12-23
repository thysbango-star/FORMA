package com.rovian.forma.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.LocalEffects
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Motion
import com.rovian.forma.design.TypeScale
import com.rovian.forma.model.AppInfo
import com.rovian.forma.model.IconAppearance
import com.rovian.forma.platform.IconLayers
import com.rovian.forma.platform.LocalPlatform
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** Device tilt for parallax and spatial lighting; Offset.Zero when motion is off. */
val LocalTilt = compositionLocalOf<State<Offset>?> { null }

/** Global icon controls from the Icon Studio. */
data class IconStyle(
    val depth: Float = 0.6f,
    val reflection: Float = 0.6f,
    val tint: Color? = null,
    val liquidLook: com.rovian.forma.model.LiquidLook = com.rovian.forma.model.LiquidLook.DEFAULT,
    /** Clear and Tinted Liquid Glass in their dark version. */
    val liquidDark: Boolean = false,
)
val LocalIconStyle = compositionLocalOf { IconStyle() }

private data class MaterialTargets(val glass: Float, val spatial: Float, val dark: Float, val tint: Float)

private fun targets(a: IconAppearance) = when (a) {
    IconAppearance.MONO, IconAppearance.ORIGINAL -> MaterialTargets(0f, 0f, 0f, 0f)
    IconAppearance.DARK -> MaterialTargets(0f, 0f, 1f, 0f)
    IconAppearance.TINTED -> MaterialTargets(0f, 0f, 0f, 1f)
    IconAppearance.GLASS -> MaterialTargets(1f, 0f, 0f, 0f)
    IconAppearance.SPATIAL -> MaterialTargets(1f, 1f, 0f, 0f)
    IconAppearance.LIQUID -> MaterialTargets(0f, 0f, 0f, 0f)   // drawn by LiquidIcon
}

/**
 * A Rovian icon. The app's symbol is never replaced: appearances change its material. Switching
 * appearance runs a coordinated transformation: each icon starts a little after its neighbour
 * (restrained stagger), dips slightly in scale, and its layers re-light into the new material.
 */
@Composable
fun AppIcon(
    app: AppInfo,
    appearance: IconAppearance,
    size: Dp,
    index: Int = 0,
    badge: Int = 0,
    modifier: Modifier = Modifier,
    describe: Boolean = true,
) {
    val platform = LocalPlatform.current
    // Icons are drawn, so they carry the app's name for screen readers (unless a label shows it).
    val described = if (describe) modifier.semantics { contentDescription = app.label } else modifier
    // Icons decode off the main thread; a cached icon shows on the first frame.
    val layers by androidx.compose.runtime.produceState(platform.cachedIcon(app), app.key) {
        if (value == null) value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { platform.icon(app) }
    }
    when (appearance) {
        IconAppearance.MONO -> MonoIcon(layers, size, badge, described)
        IconAppearance.LIQUID -> {
            val style = LocalIconStyle.current
            Box(described.size(size)) {
                LiquidIcon(layers, app.label, style.liquidLook, style.liquidDark, size, index)
                if (badge > 0) Badge(badge, Modifier.align(Alignment.TopEnd))
            }
        }
        else -> IconArt(layers, app.label, appearance, size, index, badge, described)
    }
}

/**
 * Rovian Mono: the app's own symbol in ink. Light themes put it on a solid squircle tile; the symbol
 * comes from the Android themed-icon layer, else a symbol cut from the icon, else the foreground when it is a
 * symbol, else a quiet greyscale of the real icon. Artwork is never painted in one colour: that is what turned
 * some icons into black blobs. One tinted draw, so it is cheap to scroll.
 */
@Composable
fun MonoIcon(layers: IconLayers?, size: Dp, badge: Int = 0, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val r = this.size.minDimension * 0.27f
            if (p.iconTiles) {
                if (p.tileShadow) drawRoundRect(Color.Black.copy(alpha = 0.05f), topLeft = Offset(0f, 2.dp.toPx()), cornerRadius = CornerRadius(r, r))
                drawRoundRect(p.surface, cornerRadius = CornerRadius(r, r))
            }
            val l = layers ?: return@Canvas
            val glyphScale = if (p.iconTiles) 0.62f else 0.9f
            // Ink with an alpha threshold: faint layer details (long shadows, soft glows) drop out,
            // the symbol itself stays solid. Offsets are in 0..255.
            val ink = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
                0f, 0f, 0f, 0f, p.ink.red * 255f,
                0f, 0f, 0f, 0f, p.ink.green * 255f,
                0f, 0f, 0f, 0f, p.ink.blue * 255f,
                0f, 0f, 0f, 2.5f, -127.5f,
            )))
            when {
                l.glyph != null -> layer(l.glyph, 1f, false, ink, glyphScale * 1.18f)
                l.monochrome != null -> layer(l.monochrome, 1f, true, ink, glyphScale * 1.18f)
                l.foregroundGlyph != null -> layer(l.foregroundGlyph, 1f, true, ink, glyphScale * 1.18f)
                else -> {
                    // The real icon, quietly: greyscale, a touch lighter, inside its own rounded frame.
                    val k = glyphScale * 0.86f
                    val inner = this.size.minDimension * k
                    val tl = Offset((this.size.width - inner) / 2f, (this.size.height - inner) / 2f)
                    clipPath(Path().apply { addRoundRect(RoundRect(tl.x, tl.y, tl.x + inner, tl.y + inner, CornerRadius(inner * 0.27f))) }) {
                        layer(l.full, if (p.dark) 0.88f else 0.82f, false, grayscale, k)
                    }
                }
            }
        }
        if (badge > 0) {
            Box(Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-3).dp).size(10.dp).clip(CircleShape).background(p.accent))
        }
    }
}

@Composable
fun IconArt(
    layers: IconLayers?,
    label: String,
    appearance: IconAppearance,
    size: Dp,
    index: Int = 0,
    badge: Int = 0,
    modifier: Modifier = Modifier,
) {
    val p = LocalPalette.current
    val fx = LocalEffects.current
    val style = LocalIconStyle.current
    val tilt = LocalTilt.current
    val t = targets(appearance)
    val delay = Motion.stagger(index)
    val dur = if (Motion.reduced) 0 else 520
    val glass by animateFloatAsState(t.glass, tween(dur, delay, Motion.Ease))
    val spatial by animateFloatAsState(if (fx.spatialIcons) t.spatial else t.spatial * 0.4f, tween(dur + 80, delay + 60, Motion.Ease))
    val dark by animateFloatAsState(t.dark, tween(dur, delay, Motion.Ease))
    val tint by animateFloatAsState(t.tint, tween(dur, delay, Motion.Ease))
    val morph = remember { Animatable(1f) }
    LaunchedEffect(appearance) {
        if (!Motion.reduced) { morph.snapTo(0f); kotlinx.coroutines.delay(delay.toLong()); morph.animateTo(1f, tween(560, easing = Motion.Ease)) }
    }
    val tintColor = style.tint ?: p.accent

    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(
            Modifier.size(size).graphicsLayer {
                val dip = 1f - 0.07f * sin(PI.toFloat() * morph.value)
                scaleX = dip; scaleY = dip
                if (spatial > 0.01f && tilt != null) {
                    rotationY = tilt.value.x * 9f * spatial
                    rotationX = -tilt.value.y * 9f * spatial
                    cameraDistance = 12f * density
                }
            }
        ) {
            val r = this.size.minDimension * 0.27f
            val rr = RoundRect(0f, 0f, this.size.width, this.size.height, CornerRadius(r, r))
            val path = Path().apply { addRoundRect(rr) }
            val tiltOff = tilt?.value ?: Offset.Zero
            clipPath(path) {
                if (layers == null) {
                    drawPlaceholder(label, p.accent)
                } else {
                    val wOrig = (1f - glass - dark - tint).coerceIn(0f, 1f)
                    if (wOrig > 0.001f) drawOriginal(layers, wOrig)
                    if (dark > 0.001f) drawDark(layers, dark, p.glow)
                    if (tint > 0.001f) drawTinted(layers, tint, tintColor, p.dark)
                    if (glass > 0.001f) drawGlass(layers, glass, spatial, style, tiltOff, p.glassTint)
                }
            }
            // edge: thin light line, brighter for glass; molten glow for Ember
            val edgeA = 0.10f + glass * 0.35f + spatial * 0.15f
            drawRoundRect(
                Brush.verticalGradient(listOf(Color.White.copy(alpha = edgeA), Color.White.copy(alpha = edgeA * 0.25f))),
                cornerRadius = CornerRadius(r, r), style = Stroke(width = 1.dp.toPx()),
            )
            if (dark > 0.5f && p.glow != null) {
                drawRoundRect(Brush.verticalGradient(listOf(p.glow.copy(alpha = 0.0f), p.glow.copy(alpha = 0.7f * dark))),
                    cornerRadius = CornerRadius(r, r), style = Stroke(width = 1.4f.dp.toPx()))
            }
        }
        if (badge > 0) Badge(badge, Modifier.align(Alignment.TopEnd))
    }
}

/** The notification count on an icon's corner. */
@Composable
private fun Badge(badge: Int, modifier: Modifier) {
    val p = LocalPalette.current
    Box(
        modifier.offset(x = 4.dp, y = (-4).dp).size(if (badge > 9) 22.dp else 18.dp).clip(CircleShape).background(p.accent),
        contentAlignment = Alignment.Center,
    ) { T(if (badge > 99) "99" else badge.toString(), TypeScale.label, p.accentInk) }
}

@Composable
fun LabeledIcon(
    app: AppInfo,
    appearance: IconAppearance,
    size: Dp,
    showLabel: Boolean,
    index: Int = 0,
    badge: Int = 0,
    modifier: Modifier = Modifier,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        AppIcon(app, appearance, size, index, badge, describe = !showLabel)
        if (showLabel) {
            androidx.compose.material3.Text(
                app.label, style = TypeScale.label, color = LocalPalette.current.ink, maxLines = 1,
                textAlign = TextAlign.Center, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 5.dp).width(size + 18.dp),
            )
        }
    }
}

// ---- layer drawing ---------------------------------------------------------------------------

/** Draws an image filling the icon. Adaptive layers are 108dp with a 72dp safe zone; [inset] crops to it. */
private fun DrawScope.layer(
    img: ImageBitmap, alpha: Float, inset: Boolean, filter: ColorFilter? = null,
    scale: Float = 1f, offset: Offset = Offset.Zero, blend: BlendMode = BlendMode.SrcOver,
) {
    val iw = img.width; val ih = img.height
    val cut = if (inset) 1f / 6f else 0f
    val sx = (iw * cut).roundToInt(); val sy = (ih * cut).roundToInt()
    val sw = (iw - 2 * sx).coerceAtLeast(1); val sh = (ih - 2 * sy).coerceAtLeast(1)
    val dw = size.width * scale; val dh = size.height * scale
    val dx = (size.width - dw) / 2f + offset.x; val dy = (size.height - dh) / 2f + offset.y
    drawImage(img, IntOffset(sx, sy), IntSize(sw, sh), IntOffset(dx.roundToInt(), dy.roundToInt()),
        IntSize(dw.roundToInt().coerceAtLeast(1), dh.roundToInt().coerceAtLeast(1)), alpha.coerceIn(0f, 1f),
        colorFilter = filter, blendMode = blend, filterQuality = FilterQuality.Medium)
}

private fun DrawScope.drawOriginal(l: IconLayers, a: Float) {
    if (l.background != null && l.foreground != null) {
        layer(l.background, a, true); layer(l.foreground, a, true)
    } else {
        layer(l.full, a, false)
    }
}

private val grayscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
private fun dimMatrix(k: Float) = ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
    k, 0f, 0f, 0f, 0f, 0f, k, 0f, 0f, 0f, 0f, 0f, k, 0f, 0f, 0f, 0f, 0f, 1f, 0f)))

private fun DrawScope.drawDark(l: IconLayers, a: Float, glow: Color?) {
    drawRect(Brush.verticalGradient(listOf(Color(0xFF1C1F26), Color(0xFF07080B))), alpha = a)
    val light = ColorFilter.tint(Color(0xFFF2F4F8))
    when {
        l.monochrome != null -> layer(l.monochrome, a, true, light)
        // A symbol (often black, made for a white tile) is drawn light, or it disappears into the dark tile.
        l.foregroundGlyph != null -> layer(l.foregroundGlyph, a, true, light)
        l.glyph != null -> layer(l.glyph, a, false, light, 0.92f)
        l.foreground != null -> layer(l.foreground, a, true, dimMatrix(1.05f))
        else -> layer(l.full, a * 0.95f, false, dimMatrix(0.72f), scale = 0.78f)
    }
    if (glow != null) drawRect(Brush.verticalGradient(listOf(Color.Transparent, glow.copy(alpha = 0.22f)), startY = size.height * 0.6f), alpha = a)
}

private fun DrawScope.drawTinted(l: IconLayers, a: Float, tint: Color, darkUi: Boolean) {
    val bg = if (darkUi) Color(0xFF101318) else Color(0xFFF7F8FB)
    drawRect(bg, alpha = a)
    drawRect(tint.copy(alpha = 0.22f), alpha = a)
    when {
        l.monochrome != null -> layer(l.monochrome, a, true, ColorFilter.tint(tint))
        // Symbols take the tint itself, so a black symbol stays visible on the dark tinted tile.
        l.foregroundGlyph != null -> layer(l.foregroundGlyph, a, true, ColorFilter.tint(tint))
        l.glyph != null && darkUi -> layer(l.glyph, a, false, ColorFilter.tint(tint), 0.92f)
        l.foreground != null -> { layer(l.foreground, a, true, grayscale); layer(l.foreground, a * 0.85f, true, ColorFilter.tint(tint, BlendMode.Modulate)) }
        else -> layer(l.full, a, false, ColorFilter.tint(tint, BlendMode.Modulate), scale = 0.8f)
    }
}

private fun DrawScope.drawGlass(l: IconLayers, a: Float, spatial: Float, style: IconStyle, tilt: Offset, glassTint: Color) {
    // 1. body: the app's own colour seen through glass
    if (l.background != null) layer(l.background, a * 0.32f, true)
    else drawRect(Color(l.dominant.toInt()).copy(alpha = 0.30f), alpha = a)
    drawRect(Brush.verticalGradient(listOf(glassTint.copy(alpha = 0.28f), glassTint.copy(alpha = 0.08f))), alpha = a)
    // 2. refraction: a soft darker band at the bottom edge
    drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.18f)), startY = size.height * 0.62f), alpha = a)
    // 3. symbol, separated into depth for Spatial
    val lift = Offset(-tilt.x * 3.dp.toPx() * spatial, -tilt.y * 3.dp.toPx() * spatial - spatial * style.depth * 1.6f.dp.toPx())
    val sc = 1f + 0.06f * spatial * style.depth
    val shadowOff = Offset(lift.x * -0.6f, 2.dp.toPx() * (0.3f + spatial))
    val fg = l.foreground; val mono = l.monochrome
    when {
        fg != null -> {
            layer(fg, a * (0.22f + spatial * 0.18f), true, ColorFilter.tint(Color.Black), sc, shadowOff)
            layer(fg, a, true, null, sc, lift)
        }
        mono != null -> {
            layer(mono, a * 0.25f, true, ColorFilter.tint(Color.Black), sc, shadowOff)
            layer(mono, a, true, ColorFilter.tint(Color.White.copy(alpha = 0.95f)), sc, lift)
        }
        else -> layer(l.full, a * 0.9f, false, null, 0.74f * sc, lift)   // flat icon: keep it whole, framed in glass
    }
    // 4. specular reflection sweeping with tilt
    val hx = size.width * (0.25f + tilt.x * 0.25f); val hy = size.height * (0.12f + tilt.y * 0.2f)
    val rad = size.minDimension * 0.75f
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.45f * style.reflection * a), Color.Transparent), Offset(hx, hy), rad), rad, Offset(hx, hy))
    drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.22f * style.reflection * a), Color.Transparent), endY = size.height * 0.45f))
}

private fun DrawScope.drawPlaceholder(label: String, accent: Color) {
    drawRect(Brush.linearGradient(listOf(accent.copy(alpha = 0.9f), accent.copy(alpha = 0.5f)), Offset.Zero, Offset(size.width, size.height)))
    drawCircle(Color.White.copy(alpha = 0.25f), size.minDimension * 0.2f, Offset(size.width / 2, size.height / 2))
}
