package com.rovian.forma.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.Effects
import com.rovian.forma.design.Palette
import com.rovian.forma.design.fromHls
import com.rovian.forma.design.hls
import com.rovian.forma.model.HomeWallpaper
import com.rovian.forma.model.WallpaperKind
import com.rovian.forma.platform.FormaPlatform
import com.rovian.forma.state.FormaStore
import kotlinx.coroutines.flow.flowOf
import kotlinx.datetime.Clock
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** Decoded wallpaper layers, kept in memory once and reused (never re-processed per frame). */
class WallpaperImages(private val platform: FormaPlatform) {
    var photo by mutableStateOf<ImageBitmap?>(null); private set
    var subject by mutableStateOf<ImageBitmap?>(null); private set
    var sample by mutableStateOf<ImageBitmap?>(null); private set

    fun reload() {
        photo = try { platform.loadWallpaper("home") } catch (_: Throwable) { null }
        subject = try { platform.loadWallpaper("subject") } catch (_: Throwable) { null }
        sample = photo?.let { try { platform.downscale(it, 48) } catch (_: Throwable) { null } }
    }

    fun updatePhoto(img: ImageBitmap?) {
        platform.saveWallpaper(img, "home")
        platform.saveWallpaper(null, "subject")
        reload()
    }

    fun updateSubject(img: ImageBitmap?) {
        platform.saveWallpaper(img, "subject")
        subject = img
    }

    /** Keeps a copy of the current picture (and subject, and a small thumbnail) for a saved set. */
    fun saveSet(id: String) {
        val p = photo ?: return
        platform.saveWallpaper(p, "set-$id")
        platform.saveWallpaper(subject, "set-$id-subject")
        try { platform.saveWallpaper(platform.downscale(p, 180), "set-$id-thumb") } catch (_: Throwable) {}
    }

    /** Makes a saved set's picture the current one. */
    fun loadSet(id: String, hasSubject: Boolean) {
        val p = try { platform.loadWallpaper("set-$id") } catch (_: Throwable) { null } ?: return
        val s = if (hasSubject) try { platform.loadWallpaper("set-$id-subject") } catch (_: Throwable) { null } else null
        platform.saveWallpaper(p, "home")
        platform.saveWallpaper(s, "subject")
        reload()
    }

    fun deleteSet(id: String) { listOf("set-$id", "set-$id-subject", "set-$id-thumb").forEach { platform.saveWallpaper(null, it) } }

    fun thumb(id: String): ImageBitmap? = try { platform.loadWallpaper("set-$id-thumb") } catch (_: Throwable) { null }
}

fun localHour(): Int = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).hour

/**
 * The Rovian backdrop: the theme's light, or the user's photo, or a Rovian Depth scene. [middle]
 * is drawn between the background and the separated subject, which is how the Dynamic Clock
 * sits behind a person or animal.
 */
@Composable
fun Wallpaper(
    store: FormaStore,
    images: WallpaperImages,
    palette: Palette,
    fx: Effects,
    modifier: Modifier = Modifier,
    home: () -> Float = { 0f },
    middle: @Composable BoxScope.() -> Unit = {},
) {
    val spec = store.prefs.wallpaper
    val tiltFlow = remember(fx.parallax, spec.parallax) {
        if (fx.parallax && spec.parallax > 0f) store.platform.tilt() else flowOf(Offset.Zero)
    }
    val tilt: State<Offset> = tiltFlow.collectAsState(Offset.Zero)
    val photo = images.photo
    val filter = remember(spec.photoStyle, palette.accent) { photoStyleFilter(spec.photoStyle, palette) }
    // Wearing another wallpaper set melts across instead of cutting: each side keeps its own picture and subject.
    val layers = WallLayers(photo, images.subject, images.sample, spec.kind == WallpaperKind.THEME || photo == null, spec.kind == WallpaperKind.DEPTH)
    Box(modifier.fillMaxSize()) {
        Crossfade(layers, Modifier.fillMaxSize(), animationSpec = tween(if (fx.reduceMotion) 0 else 320), label = "wallpaper") { l ->
            Box(Modifier.fillMaxSize()) {
                if (l.theme) {
                    ThemeBackdrop(palette, fx, store.wake, tilt, spec.parallax)
                    Box(Modifier.fillMaxSize()) { middle() }
                } else {
                    val pic = l.photo!!
                    ParallaxImage(pic, tilt, spec.parallax * 14f, spec.blur, 1.06f, filter)
                    Box(Modifier.fillMaxSize()) { middle() }
                    if (l.depth && l.subject != null) ParallaxImage(l.subject, tilt, spec.parallax * 26f, 0f, 1.06f, filter)
                    if (spec.homeMode == HomeWallpaper.BLUR) {
                        // Home pages: a soft copy fades in as you swipe away from the clock screen.
                        Box(Modifier.fillMaxSize().graphicsLayer { alpha = home().coerceIn(0f, 1f) }) {
                            // The small sample, stretched, is already soft on phones without blur; blur smooths it where there is.
                            ParallaxImage(l.sample ?: pic, tilt, spec.parallax * 14f, 1f, 1.12f, filter)
                        }
                    }
                }
            }
        }
        if (spec.homeMode == HomeWallpaper.COLOR || spec.homeMode == HomeWallpaper.GRADIENT) {
            val col = remember(spec.homeColor, spec.kind, images.sample, palette.accent, palette.dark) { homeColorOf(spec, images.sample, palette) }
            val gradient = spec.homeMode == HomeWallpaper.GRADIENT
            Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = home().coerceIn(0f, 1f) }) {
                if (gradient) {
                    val q = hls(col)
                    val top = fromHls(q[0], (q[1] + 0.18f).coerceAtMost(0.92f), q[2])
                    val bottom = fromHls((q[0] + 0.03f) % 1f, (q[1] - 0.16f).coerceAtLeast(0.06f), (q[2] * 1.1f).coerceAtMost(1f))
                    drawRect(Brush.verticalGradient(listOf(top, col, bottom)))
                } else drawRect(col)
            }
        }
        // Ambient scene: warmer at golden hour, deeper at night. Gradual, computed on draw.
        if (spec.ambient) {
            val hour = remember(store.wake) { localHour() }
            val warm = when (hour) { in 17..19 -> 0.10f; in 5..7 -> 0.06f; else -> 0f }
            val night = when (hour) { in 21..23, in 0..4 -> 0.12f; else -> 0f }
            if (warm > 0f || night > 0f) Canvas(Modifier.fillMaxSize()) {
                if (warm > 0f) drawRect(Brush.verticalGradient(listOf(Color(0xFFFF9A4D).copy(alpha = warm), Color.Transparent)))
                if (night > 0f) drawRect(Color(0xFF020414).copy(alpha = night))
            }
        }
        // Dim is for photos; the theme's own light is already tuned, so it never greys it.
        if (spec.dim > 0f && spec.kind != WallpaperKind.THEME && photo != null) Canvas(Modifier.fillMaxSize()) { drawRect(Color.Black.copy(alpha = spec.dim * 0.6f)) }
        // Dark Look deepens photos a little, as iOS does, so glass and type keep their contrast.
        if (spec.dimInDark && palette.dark && spec.kind != WallpaperKind.THEME && photo != null) Canvas(Modifier.fillMaxSize()) { drawRect(Color.Black.copy(alpha = 0.14f)) }
    }
}

/** What one side of the wallpaper crossfade draws. Images compare by identity, so a new picture starts a fade. */
private data class WallLayers(val photo: ImageBitmap?, val subject: ImageBitmap?, val sample: ImageBitmap?, val theme: Boolean, val depth: Boolean)

@Composable
private fun ParallaxImage(img: ImageBitmap, tilt: State<Offset>, amount: Float, blur: Float, scale: Float, filter: ColorFilter? = null) {
    Image(
        img, null, contentScale = ContentScale.Crop, colorFilter = filter,
        modifier = Modifier.fillMaxSize()
            .graphicsLayer {
                scaleX = scale; scaleY = scale
                translationX = tilt.value.x * amount * density
                translationY = tilt.value.y * amount * density
            }
            .then(if (blur > 0.01f) Modifier.blur((blur * 24).dp) else Modifier)
    )
}

@Composable
fun ThemeBackdrop(p: Palette, fx: Effects, wake: Int = 0, tilt: State<Offset>? = null, parallax: Float = 0f, modifier: Modifier = Modifier) {
    // Light breathes for a few seconds after waking, then holds still (no idle animation).
    val phase = remember { Animatable(0f) }
    LaunchedEffect(wake, fx.ambientLight) {
        if (fx.ambientLight && !fx.reduceMotion) {
            phase.animateTo(phase.value + 0.25f, tween(9000, easing = LinearEasing))
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val t = tilt?.value ?: Offset.Zero
        drawThemeLight(p, phase.value, Offset(t.x * parallax * 18f * density, t.y * parallax * 18f * density))
    }
}

fun DrawScope.drawThemeLight(p: Palette, phase: Float, shift: Offset = Offset.Zero) {
    val w = size.width; val h = size.height; val m = max(w, h)
    drawRect(Brush.linearGradient(p.bg, start = Offset(0f, 0f), end = Offset(w, h)))
    val a = (phase * 2 * PI).toFloat()
    if (p.horizon) {
        // Warm White: a quiet horizon with one small figure for scale; the upper two thirds stay empty.
        val hy = h * 0.72f
        drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = if (p.dark) 0.03f else 0.7f), Color.Transparent), startY = hy - h * 0.06f, endY = hy + h * 0.02f))
        drawRect(Brush.verticalGradient(listOf(p.bg[2], p.bg[3]), startY = hy, endY = h), topLeft = Offset(0f, hy))
        val fx0 = w * 0.505f; val u = h / 844f
        val ink = if (p.dark) Color(0xFF8C8E94) else Color(0xFF1B1B1D)
        drawRoundRect(ink, Offset(fx0, hy - 15 * u), androidx.compose.ui.geometry.Size(6 * u, 17 * u), androidx.compose.ui.geometry.CornerRadius(3 * u))
        drawCircle(ink, 2.6f * u, Offset(fx0 + 3 * u, hy - 19 * u))
        drawLine(ink, Offset(fx0 + 2 * u, hy + 1 * u), Offset(fx0 + 0.5f * u, hy + 9 * u), 2.4f * u)
        drawLine(ink, Offset(fx0 + 4 * u, hy + 1 * u), Offset(fx0 + 6 * u, hy + 9 * u), 2.4f * u)
        return
    }
    if (p.wave) {
        // Palette-card light: one soft S-shaped wave of light across the diagonal.
        val c1 = Offset(w * (0.30f + 0.04f * sin(a)), h * 0.42f) + shift
        val c2 = Offset(w * (0.62f + 0.03f * cos(a)), h * 0.30f) + shift
        drawCircle(Brush.radialGradient(listOf(p.lights[0].copy(alpha = 0.85f), p.lights[0].copy(alpha = 0f)), c1, m * 0.55f), m * 0.55f, c1)
        drawCircle(Brush.radialGradient(listOf(p.lights[1].copy(alpha = 0.55f), p.lights[1].copy(alpha = 0f)), c2, m * 0.45f), m * 0.45f, c2)
        val c3 = Offset(w * 1.0f, h * 0.95f) + shift
        drawCircle(Brush.radialGradient(listOf(p.lights[3].copy(alpha = 0.9f), p.lights[3].copy(alpha = 0f)), c3, m * 0.7f), m * 0.7f, c3)
    } else {
        // Aurora: coloured light pooling in the deep background.
        val spots = listOf(
            Offset(w * (0.15f + 0.05f * sin(a)), h * (0.12f + 0.03f * cos(a))) to 0.55f,
            Offset(w * (0.92f + 0.04f * cos(a)), h * (0.35f + 0.04f * sin(a))) to 0.45f,
            Offset(w * (0.25f + 0.05f * cos(a)), h * (0.92f + 0.02f * sin(a))) to 0.5f,
            Offset(w * (0.78f + 0.03f * sin(a)), h * (0.78f + 0.03f * cos(a))) to 0.4f,
        )
        spots.forEachIndexed { i, (c, r) ->
            val col = p.lights.getOrElse(i) { p.accent }
            val center = c + shift * (0.5f + i * 0.25f)
            val radius = m * r
            drawCircle(Brush.radialGradient(listOf(col.copy(alpha = if (p.dark) 0.42f else 0.55f), col.copy(alpha = 0f)), center, radius), radius, center)
        }
    }
    p.glow?.let { g ->
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, g.copy(alpha = 0.10f)), startY = h * 0.6f))
    }
}
