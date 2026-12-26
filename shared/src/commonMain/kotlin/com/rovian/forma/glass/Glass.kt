package com.rovian.forma.glass

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.rovian.forma.perf.HyperOH
import com.rovian.forma.perf.HyperTier
import com.rovian.forma.platform.FormaPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.time.TimeSource

/**
 * How Rovian glass is drawn on this phone right now.
 *
 * The glass engine never blurs while you're moving. It blurs the wallpaper once (when it changes) and Home once
 * (when something opens over it), small and on a background thread, and every glass panel then draws its own part
 * of that one small picture: one texture draw per panel per frame, which every Android 8 phone does easily.
 */
enum class GlassTier {
    /** Frosted: the blurred wallpaper (or, under an overlay, the blurred Home) shows through the glass. */
    FROSTED,
    /** Android won't let Forma read the wallpaper (a live wallpaper, or no permission): glass is tinted with the wallpaper's own colour instead. */
    TINT,
    /** The person asked for less transparency: glass is solid. */
    SOLID,
}

/** How small the backdrop is kept and how far it's blurred, by HyperOH tier. */
data class GlassQuality(
    /** The backdrop is 1/[scale] of the screen on each side. */
    val scale: Int,
    /** Blur radius in backdrop pixels (so about [scale] × this on screen). */
    val radius: Int,
    /** Colour lift baked in, as in Liquid Glass (1 = none). */
    val saturation: Float = 1.8f,
)

/**
 * One frosted picture covering the whole window, ready to draw: [image] is small and already blurred.
 * [virtualWidth] is the width it covers on screen in pixels: wider than [screen] when the wallpaper scrolls with
 * the pages.
 */
@Immutable
class Backdrop internal constructor(
    val image: ImageBitmap,
    val virtualWidth: Float,
    val screen: IntSize,
    /** How long the blur took, in milliseconds (logged and shown by the glass lab). */
    val buildMs: Long,
) {
    /**
     * The part of [image] behind a box at ([x], [y]) of [w] × [h] window pixels, with the pages scrolled to
     * [scroll] (0 = first page, 1 = last).
     */
    fun sourceRect(x: Float, y: Float, w: Float, h: Float, scroll: Float): Rect =
        sourceRectOf(image.width, image.height, virtualWidth, screen, x, y, w, h, scroll)
}

internal fun sourceRectOf(
    imageW: Int, imageH: Int, virtualWidth: Float, screen: IntSize,
    x: Float, y: Float, w: Float, h: Float, scroll: Float,
): Rect {
    val shift = scroll.coerceIn(0f, 1f) * (virtualWidth - screen.width).coerceAtLeast(0f)
    val kx = imageW / virtualWidth.coerceAtLeast(1f)
    val ky = imageH / screen.height.toFloat().coerceAtLeast(1f)
    return Rect((x + shift) * kx, y * ky, (x + shift + w) * kx, (y + h) * ky)
}

/**
 * What part of a [srcW] × [srcH] picture a [screenW] × [screenH] window shows, the way Android shows a wallpaper:
 * scaled to the screen's height, a wider picture scrolling with the pages ([scroll]). A narrower picture, or one
 * that doesn't scroll, fills the screen and is cropped around its centre.
 */
internal data class Cover(val x: Float, val y: Float, val w: Float, val h: Float, val virtualWidth: Float)

internal fun cover(srcW: Int, srcH: Int, screenW: Int, screenH: Int, scroll: Boolean): Cover {
    val toHeight = screenH.toFloat() / srcH
    if (scroll && srcW * toHeight >= screenW) return Cover(0f, 0f, srcW.toFloat(), srcH.toFloat(), srcW * toHeight)
    val k = max(screenW.toFloat() / srcW, screenH.toFloat() / srcH)
    val w = screenW / k
    val h = screenH / k
    return Cover((srcW - w) / 2f, (srcH - h) / 2f, w, h, screenW.toFloat())
}

/** The glass engine's state, shared by every glass panel. */
object Glass {
    /** Set by the platform from what it can read (see [tierFor]). */
    var tier by mutableStateOf(GlassTier.TINT)
    /** The frosted wallpaper, for glass on Home. */
    var wallpaper by mutableStateOf<Backdrop?>(null)
    /** The frosted Home, captured once when something opened over it, for that overlay's glass. Null when closed. */
    var overlay by mutableStateOf<Backdrop?>(null)
    /** Where Home's pages are scrolled to (0..1), so glass lines up with a scrolling wallpaper. */
    var scroll by mutableFloatStateOf(0.5f)
    /** The wallpaper's main colour, for [GlassTier.TINT] (Unspecified: a neutral tint). */
    var wallpaperColor by mutableStateOf(Color.Unspecified)

    fun tierFor(canReadWallpaper: Boolean, reduceTransparency: Boolean): GlassTier = when {
        reduceTransparency -> GlassTier.SOLID
        canReadWallpaper -> GlassTier.FROSTED
        else -> GlassTier.TINT
    }

    /** Legacy phones keep a smaller backdrop: less memory, and the blur is a few milliseconds less. */
    fun qualityFor(tier: HyperTier): GlassQuality = when (tier) {
        HyperTier.LEGACY -> GlassQuality(scale = 10, radius = 3)
        HyperTier.BALANCED -> GlassQuality(scale = 8, radius = 4)
        HyperTier.PERFORMANCE -> GlassQuality(scale = 6, radius = 5)
    }

    /**
     * Frosts [source] once for a [screen]-sized window, on a background thread. [scroll]: the picture scrolls with
     * Home's pages, as a wallpaper does (a capture of the screen doesn't). A [source] that is already small (a
     * capture taken at 1/scale) is used as it is.
     */
    suspend fun frost(
        source: ImageBitmap,
        screen: IntSize,
        scroll: Boolean = true,
        quality: GlassQuality = qualityFor(HyperOH.tier),
    ): Backdrop = withContext(Dispatchers.Default) { frostNow(source, screen, scroll, quality) }

    /**
     * Reads the phone's wallpaper and colour through [platform] and frosts it for a [screen]-sized window. Call it
     * at start and whenever the wallpaper changes; it costs one blur.
     */
    suspend fun refresh(platform: FormaPlatform, screen: IntSize, reduceTransparency: Boolean = false) {
        val picture = platform.systemWallpaper()
        wallpaperColor = platform.systemWallpaperColor()?.let { Color(it.toInt()) } ?: Color.Unspecified
        tier = tierFor(picture != null, reduceTransparency)
        wallpaper = picture?.let { frost(it, screen) }
    }

    /**
     * Something is opening over Home: copies the screen once through [capture] (at 1/scale), lays it over the
     * frosted wallpaper where the window is clear, frosts it, and keeps it as [overlay] until [closeOverlay].
     * Home doesn't move while it's covered, so one capture serves the whole time it's open.
     */
    suspend fun openOverlay(screen: IntSize, capture: suspend (scale: Int) -> ImageBitmap?): Backdrop? {
        val quality = qualityFor(HyperOH.tier)
        val shot = capture(quality.scale) ?: return null
        val under = wallpaper
        val scrollNow = scroll
        val backdrop = withContext(Dispatchers.Default) {
            val started = TimeSource.Monotonic.markNow()
            val base = if (under == null) shot else ImageBitmap(shot.width, shot.height, ImageBitmapConfig.Argb8888).also { out ->
                val canvas = Canvas(out)
                val paint = Paint().apply { filterQuality = FilterQuality.Low }
                val r = under.sourceRect(0f, 0f, screen.width.toFloat(), screen.height.toFloat(), scrollNow)
                canvas.drawImageRect(
                    under.image, IntOffset(r.left.roundToInt(), r.top.roundToInt()),
                    IntSize(r.width.roundToInt().coerceAtLeast(1), r.height.roundToInt().coerceAtLeast(1)),
                    IntOffset.Zero, IntSize(out.width, out.height), paint,
                )
                canvas.drawImage(shot, Offset.Zero, Paint())
            }
            val b = frostNow(base, screen, scroll = false, quality = quality)
            Backdrop(b.image, b.virtualWidth, b.screen, started.elapsedNow().inWholeMilliseconds)
        }
        overlay = backdrop
        return backdrop
    }

    fun closeOverlay() { overlay = null }

    internal fun frostNow(source: ImageBitmap, screen: IntSize, scroll: Boolean, quality: GlassQuality): Backdrop {
        val started = TimeSource.Monotonic.markNow()
        val sw = screen.width.coerceAtLeast(1)
        val sh = screen.height.coerceAtLeast(1)
        val c = cover(source.width, source.height, sw, sh, scroll)
        val bw = ceil(c.virtualWidth / quality.scale).toInt().coerceAtLeast(1)
        val bh = ceil(sh.toFloat() / quality.scale).toInt().coerceAtLeast(1)
        val small = shrink(source, c, bw, bh)
        val px = IntArray(bw * bh)
        small.readPixels(px, 0, 0, bw, bh)
        BoxBlur.blur(px, bw, bh, quality.radius)
        BoxBlur.saturate(px, px.size, quality.saturation)
        val image = imageBitmapOf(px, bw, bh)
        return Backdrop(image, c.virtualWidth, IntSize(sw, sh), started.elapsedNow().inWholeMilliseconds)
    }

    /**
     * Shrinks the [c] part of [source] to [w] × [h] in halves, so every pixel is averaged (one big bilinear step
     * would skip most of the picture, and the glass would shimmer as it moves). The last step is under 2×.
     */
    private fun shrink(source: ImageBitmap, c: Cover, w: Int, h: Int): ImageBitmap {
        val paint = Paint().apply { filterQuality = FilterQuality.Low; isAntiAlias = false }
        var img = source
        var x = c.x; var y = c.y; var cw = c.w; var ch = c.h
        while (cw / 2f >= w && ch / 2f >= h) {
            val nw = (cw / 2f).roundToInt().coerceAtLeast(1)
            val nh = (ch / 2f).roundToInt().coerceAtLeast(1)
            val next = ImageBitmap(nw, nh, ImageBitmapConfig.Argb8888)
            Canvas(next).drawImageRect(
                img, IntOffset(x.toInt(), y.toInt()), IntSize(cw.toInt().coerceAtLeast(1), ch.toInt().coerceAtLeast(1)),
                IntOffset.Zero, IntSize(nw, nh), paint,
            )
            img = next; x = 0f; y = 0f; cw = nw.toFloat(); ch = nh.toFloat()
        }
        val out = ImageBitmap(w, h, ImageBitmapConfig.Argb8888)
        Canvas(out).drawImageRect(
            img, IntOffset(x.toInt(), y.toInt()), IntSize(cw.toInt().coerceAtLeast(1), ch.toInt().coerceAtLeast(1)),
            IntOffset.Zero, IntSize(w, h), paint,
        )
        return out
    }
}

/** A picture from raw ARGB pixels (Android: a software Bitmap; desktop: a Skia bitmap). */
internal expect fun imageBitmapOf(pixels: IntArray, width: Int, height: Int): ImageBitmap
