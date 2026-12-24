package com.rovian.forma

import android.app.Activity
import android.app.ActivityManager
import android.app.ActivityOptions
import android.content.ComponentCallbacks2
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.FrameMetrics
import android.view.MotionEvent
import android.view.Window
import com.rovian.forma.perf.HyperOH

/**
 * HyperOH's Android side: picks the tier, feeds real rendered-frame times to the guard (FrameMetrics, API 24+, so
 * idle vsyncs never count), opens apps from the tapped icon on Android 8, and keeps a crash count for safe mode.
 */
object HyperOhAndroid {
    private const val TAG = "HyperOH"
    private var thread: HandlerThread? = null
    private var listener: Window.OnFrameMetricsAvailableListener? = null
    private var settleRunnable: Runnable? = null

    // Where the last tap landed (screen pixels), written on every touch-up without allocating.
    @Volatile private var tapX = -1f
    @Volatile private var tapY = -1f
    @Volatile private var tapAt = 0L

    /** Called first thing in Application.onCreate. */
    fun start(ctx: Context) {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mem = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        HyperOH.tier = HyperOH.tierFor(mem.totalMem, am.isLowRamDevice, Build.VERSION.SDK_INT)
        HyperOH.safeMode = safeModeFor(ctx)
        Log.i(TAG, "tier=${HyperOH.tier} mem=${mem.totalMem / (1024 * 1024)}MB lowRam=${am.isLowRamDevice} sdk=${Build.VERSION.SDK_INT} safeMode=${HyperOH.safeMode}")
    }

    // ---- frame guard -------------------------------------------------------------------------------------------

    fun attach(activity: Activity) {
        if (listener != null) return
        @Suppress("DEPRECATION")
        val hz = activity.windowManager.defaultDisplay.refreshRate
        HyperOH.setRefreshRate(hz)
        val t = thread ?: HandlerThread("HyperOH-frames").also { it.start(); thread = it }
        val handler = Handler(t.looper)
        // The guard's decision is applied only after frames have stopped for 300 ms (a swipe or animation is over),
        // because changing effects redraws the whole screen.
        val settle = settleRunnable ?: Runnable {
            val before = HyperOH.lightened
            HyperOH.settle()
            if (HyperOH.lightened != before) Log.i(TAG, if (HyperOH.lightened) "frames behind: lighter effects" else "frames recovered: full effects")
        }.also { settleRunnable = it }
        val l = Window.OnFrameMetricsAvailableListener { _, metrics, _ ->
            if (metrics.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return@OnFrameMetricsAvailableListener
            HyperOH.onFrame(metrics.getMetric(FrameMetrics.TOTAL_DURATION) / 1_000_000f)
            handler.removeCallbacks(settle)
            handler.postDelayed(settle, 300)
        }
        runCatching { activity.window.addOnFrameMetricsAvailableListener(l, handler); listener = l }
    }

    fun detach(activity: Activity) {
        val l = listener ?: return
        runCatching { activity.window.removeOnFrameMetricsAvailableListener(l) }
        listener = null
    }

    // ---- launch fast path --------------------------------------------------------------------------------------

    fun noteTouch(e: MotionEvent) {
        if (e.actionMasked == MotionEvent.ACTION_UP) { tapX = e.rawX; tapY = e.rawY; tapAt = SystemClock.uptimeMillis() }
    }

    /**
     * On Android 8 the app grows out of the icon you just tapped (a clip reveal from that spot) instead of the
     * system's generic zoom. Newer Android runs its own launch animations, so there this returns null.
     */
    fun launchOptions(activity: Activity?, iconPx: Int): ActivityOptions? {
        if (!HyperOH.active || Build.VERSION.SDK_INT > 27 || activity == null) return null
        if (SystemClock.uptimeMillis() - tapAt > 800 || tapX < 0f) return null
        val decor = activity.window?.decorView ?: return null
        val loc = IntArray(2).also { decor.getLocationOnScreen(it) }
        val x = (tapX - loc[0]).toInt() - iconPx / 2
        val y = (tapY - loc[1]).toInt() - iconPx / 2
        return runCatching { ActivityOptions.makeClipRevealAnimation(decor, x, y, iconPx, iconPx) }.getOrNull()
    }

    fun sourceBounds(iconPx: Int): android.graphics.Rect? {
        if (SystemClock.uptimeMillis() - tapAt > 800 || tapX < 0f) return null
        val x = tapX.toInt(); val y = tapY.toInt()
        return android.graphics.Rect(x - iconPx / 2, y - iconPx / 2, x + iconPx / 2, y + iconPx / 2)
    }

    // ---- memory ------------------------------------------------------------------------------------------------

    /**
     * Share of the icon cache to keep for a trim level. A launcher comes back to the front constantly, so it keeps
     * its icons when it's merely hidden; it gives memory back only when Android is genuinely short.
     */
    fun keepShare(level: Int): Float = when {
        level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE -> 0.25f
        level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE -> 0.5f
        level >= ComponentCallbacks2.TRIM_MEMORY_BACKGROUND -> 1f
        level >= ComponentCallbacks2.TRIM_MEMORY_UI_HIDDEN -> 1f
        level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL -> 0.25f
        level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW -> 0.5f
        else -> 1f
    }

    // ---- safe mode ---------------------------------------------------------------------------------------------

    /** Records a crash (from the uncaught-exception handler; must not throw). */
    fun noteCrash(ctx: Context) {
        try {
            val p = ctx.getSharedPreferences("forma-crash", Context.MODE_PRIVATE)
            val times = (p.getString("hyperCrashes", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() } + System.currentTimeMillis()).takeLast(3)
            p.edit().putString("hyperCrashes", times.joinToString(",")).commit()
        } catch (_: Throwable) {}
    }

    /** Two crashes within 30 minutes: HyperOH stands down for this version of Forma (an update re-enables it). */
    private fun safeModeFor(ctx: Context): Boolean {
        val p = ctx.getSharedPreferences("forma-crash", Context.MODE_PRIVATE)
        val version = runCatching {
            val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
            if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()
        }.getOrDefault(0L)
        if (p.getLong("hyperSafeFor", -1L) == version) return true
        val times = p.getString("hyperCrashes", "").orEmpty().split(',').mapNotNull { it.toLongOrNull() }
        val recent = times.size >= 2 && times[times.size - 1] - times[times.size - 2] < 30 * 60_000L &&
            System.currentTimeMillis() - times.last() < 60 * 60_000L
        if (recent) {
            p.edit().putLong("hyperSafeFor", version).putString("hyperCrashes", "").apply()
            Log.w(TAG, "two crashes close together: HyperOH stands down until the next update")
        }
        return recent
    }
}
