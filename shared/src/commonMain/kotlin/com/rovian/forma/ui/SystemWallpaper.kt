package com.rovian.forma.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.rovian.forma.design.Palette
import com.rovian.forma.design.palette
import com.rovian.forma.model.WallpaperKind
import com.rovian.forma.model.WallpaperSpec
import com.rovian.forma.state.FormaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Keeps the phone's own wallpaper the same as the one Rovian draws.
 *
 * Android shows the system wallpaper before any launcher has started (after a restart), on
 * Samsung's lock screen, and while apps open and close. Rovian draws its wallpaper itself, so
 * without this the phone shows whatever wallpaper One UI had. Whenever the Rovian wallpaper
 * changes, it is rendered once at screen size and handed to Android. Waits until changes settle,
 * and skips the work when nothing changed since the last time.
 */
@Composable
fun SystemWallpaperSync(store: FormaStore, images: WallpaperImages, screen: IntSize) {
    val platform = store.platform
    if (!platform.canSetSystemWallpaper || !store.prefs.syncSystemWallpaper || !store.prefs.onboarded) return
    val spec = store.prefs.wallpaper
    val active = store.activeTheme
    val themeId = active.id + if (active.dark) ":dark" else ":light"
    val photo = images.photo
    val key = wallpaperKey(themeId, spec, images.sample, screen)
    LaunchedEffect(key) {
        if (screen.width <= 0 || screen.height <= 0 || key == store.prefs.systemWallpaperKey) return@LaunchedEffect
        delay(1500) // let sliders and quick theme browsing settle first
        val target = active.palette()
        val ok = withContext(Dispatchers.Default) {
            try {
                val usePhoto = spec.kind != WallpaperKind.THEME && photo != null
                val dim = if (usePhoto) spec.dim else 0f
                val filter = if (usePhoto) photoStyleFilter(spec.photoStyle, target) else null
                val home = renderWallpaper(target, if (usePhoto) photo else null, dim, screen, filter)
                if (dim <= 0.01f) {
                    platform.setSystemWallpaper(home, home = true, lock = true)
                } else {
                    // Home matches Rovian exactly (dim included); the lock screen gets the clean picture.
                    val lock = renderWallpaper(target, if (usePhoto) photo else null, 0f, screen, filter)
                    platform.setSystemWallpaper(home, home = true, lock = false) &&
                        platform.setSystemWallpaper(lock, home = false, lock = true)
                }
            } catch (_: Throwable) { false }
        }
        if (ok) store.updatePrefs { it.copy(systemWallpaperKey = key) }
    }
}

/** A short fingerprint of everything that changes the rendered wallpaper. */
internal fun wallpaperKey(themeId: String, spec: WallpaperSpec, sample: ImageBitmap?, screen: IntSize): String {
    var h = 17L
    if (spec.kind != WallpaperKind.THEME && sample != null) {
        val px = IntArray(sample.width * sample.height)
        try { sample.readPixels(px) } catch (_: Throwable) {}
        for (v in px) h = h * 31 + v
    }
    val dim = if (spec.kind == WallpaperKind.THEME) 0 else (spec.dim * 100).roundToInt()
    val style = if (spec.kind == WallpaperKind.THEME) "" else spec.photoStyle.name
    return "$themeId|${spec.kind}|$dim|$style|${screen.width}x${screen.height}|$h"
}

/** Draws the Rovian wallpaper (theme light or photo, centre-cropped) into one bitmap. */
internal fun renderWallpaper(p: Palette, photo: ImageBitmap?, dim: Float, screen: IntSize, filter: ColorFilter? = null): ImageBitmap {
    val img = ImageBitmap(screen.width, screen.height)
    val canvas = Canvas(img)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(screen.width.toFloat(), screen.height.toFloat())) {
        if (photo == null) {
            drawThemeLight(p, 0f)
        } else {
            val scale = max(screen.width.toFloat() / photo.width, screen.height.toFloat() / photo.height)
            val sw = (screen.width / scale).roundToInt().coerceIn(1, photo.width)
            val sh = (screen.height / scale).roundToInt().coerceIn(1, photo.height)
            drawImage(
                photo,
                srcOffset = IntOffset((photo.width - sw) / 2, (photo.height - sh) / 2),
                srcSize = IntSize(sw, sh),
                dstSize = screen,
                colorFilter = filter,
                filterQuality = FilterQuality.High,
            )
        }
        if (dim > 0f) drawRect(Color.Black.copy(alpha = dim * 0.6f))
    }
    return img
}

/**
 * Ink for text drawn straight on the wallpaper (the Depth clock): dark on light pictures, white
 * on dark ones, read from the small sample of the photo around where the text sits.
 */
fun wallpaperInk(p: Palette, spec: WallpaperSpec, sample: ImageBitmap?, atY: Float): Color {
    if (spec.kind == WallpaperKind.THEME || sample == null) return if (p.dark) Color.White else p.ink
    val y0 = ((atY - 0.04f).coerceIn(0f, 1f) * sample.height).toInt().coerceIn(0, sample.height - 1)
    val rows = (sample.height * 0.16f).toInt().coerceIn(1, sample.height - y0)
    val px = IntArray(sample.width * rows)
    try { sample.readPixels(px, startY = y0, height = rows) } catch (_: Throwable) { return Color.White }
    var lum = 0.0
    for (v in px) lum += Color(v).luminance()
    lum /= px.size
    lum *= (1f - spec.dim * 0.6f)
    return if (lum > 0.55) Color(0xFF111113) else Color.White
}
