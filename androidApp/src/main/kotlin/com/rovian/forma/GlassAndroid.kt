package com.rovian.forma

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.PixelCopy
import android.view.Window
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The glass engine's Android side: reading the wallpaper Android shows behind Forma, and copying the screen when
 * something opens over Home. Read-only: nothing here changes the wallpaper or any setting.
 */
object GlassAndroid {
    private const val TAG = "RovianGlass"

    /**
     * The system wallpaper as a software bitmap no larger than [maxEdge] on its long side (glass only needs a
     * fraction of it). Null for a live wallpaper, or when Android won't share it: from Android 8.1 that takes the
     * storage permission, and Android 13 keeps it for the system.
     */
    fun readWallpaper(ctx: Context, maxEdge: Int = 1600): Bitmap? {
        val wm = WallpaperManager.getInstance(ctx)
        if (wm.wallpaperInfo != null) return null
        val drawable = try {
            wm.drawable
        } catch (e: SecurityException) {
            Log.i(TAG, "Android didn't share the wallpaper: ${e.message}"); return null
        } catch (e: Throwable) {
            Log.w(TAG, "wallpaper unreadable: ${e.message}"); return null
        } ?: return null
        val source = (drawable as? BitmapDrawable)?.bitmap
        val w = source?.width ?: drawable.intrinsicWidth
        val h = source?.height ?: drawable.intrinsicHeight
        if (w <= 0 || h <= 0) return null
        val k = (maxEdge.toFloat() / max(w, h)).coerceAtMost(1f)
        val tw = (w * k).roundToInt().coerceAtLeast(1)
        val th = (h * k).roundToInt().coerceAtLeast(1)
        return try {
            if (source != null && source.config != Bitmap.Config.HARDWARE && k == 1f) source.copy(Bitmap.Config.ARGB_8888, false)
            else {
                val out = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
                drawable.setBounds(0, 0, tw, th)
                drawable.draw(Canvas(out))
                out
            }
        } catch (e: Throwable) {
            Log.w(TAG, "couldn't copy the wallpaper: ${e.message}"); null
        }
    }

    /** The wallpaper's main colour as ARGB (Android 8.1 and later); null before that or when Android has none. */
    fun wallpaperColor(ctx: Context): Long? {
        if (Build.VERSION.SDK_INT < 27) return null
        return try {
            WallpaperManager.getInstance(ctx).getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                ?.primaryColor?.toArgb()?.toLong()?.and(0xFFFFFFFFL)
        } catch (_: Throwable) { null }
    }

    /** Changes whenever the wallpaper does, so Forma frosts it again only then (cheap to ask, e.g. on resume). */
    fun wallpaperId(ctx: Context): Int = try {
        WallpaperManager.getInstance(ctx).getWallpaperId(WallpaperManager.FLAG_SYSTEM)
    } catch (_: Throwable) { -1 }

    /**
     * Copies [window] at 1/[scale] size (Android scales it on the GPU, so this is quick). Where the window is clear,
     * the copy is clear too: the glass engine lays it over the frosted wallpaper.
     */
    suspend fun capture(window: Window, scale: Int): Bitmap? {
        val view = window.decorView
        val w = view.width / scale.coerceAtLeast(1)
        val h = view.height / scale.coerceAtLeast(1)
        if (w <= 0 || h <= 0) return null
        val out = try { Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888) } catch (_: Throwable) { return null }
        return suspendCancellableCoroutine { cont ->
            try {
                PixelCopy.request(window, out, { result ->
                    if (cont.isActive) cont.resume(if (result == PixelCopy.SUCCESS) out else null)
                }, Handler(Looper.getMainLooper()))
            } catch (e: Throwable) {
                Log.w(TAG, "screen copy failed: ${e.message}")
                if (cont.isActive) cont.resume(null)
            }
        }
    }
}
