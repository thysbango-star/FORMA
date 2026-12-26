package com.rovian.forma

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.key
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.LinearGradient
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.SystemClock
import android.util.Log
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.core.view.WindowCompat
import com.rovian.forma.glass.Backdrop
import com.rovian.forma.glass.Glass
import com.rovian.forma.glass.GlassStyle
import com.rovian.forma.glass.GlassSurface
import com.rovian.forma.glass.GlassTier
import com.rovian.forma.perf.HyperOH
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

private const val TAG = "GlassLab"

/**
 * The glass lab: a test screen for the glass engine, only in benchmark builds (a separate app, "Glass lab", never
 * published). It puts glass over the wallpaper the way Home will (a widget, a sliding sheet, a floating tab bar
 * with a sliding lens, and something opening over it every few seconds), measures every rendered frame, and logs
 * one RESULT line per mode.
 *
 * Opened from the app list, it runs all three modes and shows the results. CI opens one mode at a time:
 *   adb shell am start -n com.rovian.forma.lab/com.rovian.forma.GlassLabActivity --es mode frosted --ei seconds 12
 *
 * Modes: frosted (the engine), tint (as when Android won't share the wallpaper), plain (the same screen with flat
 * see-through panels and no glass, to compare with).
 */
class GlassLabActivity : ComponentActivity() {
    private val frameNs = LongArray(8192)
    @Volatile private var frameCount = 0
    @Volatile private var measuring = false
    private var thread: HandlerThread? = null
    private var listener: Window.OnFrameMetricsAvailableListener? = null
    private var result = JSONObject()
    private var overlayMs = JSONArray()
    private val results = mutableListOf<JSONObject>()
    private var modes = listOf("frosted")
    private var index = 0
    private var seconds = 12
    private var suite = false
    private val mode = mutableStateOf("")
    private val report = mutableStateOf<List<String>?>(null)
    private val askWallpaper = registerForActivityResult(ActivityResultContracts.RequestPermission()) { runNext() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val single = intent.getStringExtra("mode")
        suite = single == null
        modes = if (single != null) listOf(single) else listOf("plain", "tint", "frosted")
        seconds = intent.getIntExtra("seconds", if (suite) 10 else 12).coerceIn(3, 120)
        val dark = intent.getBooleanExtra("dark", false)
        setContent {
            val m = mode.value
            if (m.isNotEmpty()) key(m) {
                GlassLab(
                    mode = m, dark = dark, window = window,
                    note = { k, v -> synchronized(this) { result.put(k, v) } },
                    overlayDone = { ms -> synchronized(this) { overlayMs.put(ms) } },
                )
            }
            report.value?.let { lines -> Report(lines, dark) }
        }
        // Opened by hand on Android 8.1 to 12, ask once to read the wallpaper (that's all the permission is for).
        val needsAsk = suite && Build.VERSION.SDK_INT in 27..32 &&
            checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        if (needsAsk) askWallpaper.launch(Manifest.permission.READ_EXTERNAL_STORAGE) else runNext()
    }

    private fun runNext() {
        if (isFinishing) return
        Glass.wallpaper = null
        Glass.closeOverlay()
        frameCount = 0
        @Suppress("DEPRECATION")
        val hz = windowManager.defaultDisplay.refreshRate.toDouble()
        synchronized(this) {
            result = JSONObject().put("mode", modes[index]).put("seconds", seconds).put("sdk", Build.VERSION.SDK_INT)
                .put("device", Build.MODEL).put("hyperTier", HyperOH.tier.name).put("refreshHz", hz)
            overlayMs = JSONArray()
        }
        mode.value = modes[index]
        val warmUp = 2500L
        window.decorView.postDelayed({ startMeasuring() }, warmUp)
        window.decorView.postDelayed({ stopAndReport() }, warmUp + seconds * 1000L)
    }

    private fun startMeasuring() {
        if (isFinishing) return
        val t = HandlerThread("GlassLab-frames").also { it.start(); thread = it }
        val l = Window.OnFrameMetricsAvailableListener { _, m, _ ->
            if (!measuring || m.getMetric(FrameMetrics.FIRST_DRAW_FRAME) == 1L) return@OnFrameMetricsAvailableListener
            val i = frameCount
            if (i < frameNs.size) { frameNs[i] = m.getMetric(FrameMetrics.TOTAL_DURATION); frameCount = i + 1 }
        }
        measuring = true
        runCatching { window.addOnFrameMetricsAvailableListener(l, Handler(t.looper)); listener = l }
    }

    private fun stopAndReport() {
        if (isFinishing) return
        measuring = false
        listener?.let { l -> runCatching { window.removeOnFrameMetricsAvailableListener(l) } }
        listener = null
        thread?.quitSafely()
        thread = null
        val n = frameCount
        val ms = DoubleArray(n) { frameNs[it] / 1_000_000.0 }
        ms.sort()
        fun pct(p: Double) = if (n == 0) 0.0 else ms[((n - 1) * p).roundToInt()]
        fun r1(v: Double) = (v * 10).roundToInt() / 10.0
        val done = synchronized(this) {
            val hz = result.optDouble("refreshHz", 60.0).takeIf { it in 20.0..240.0 } ?: 60.0
            val budget = 1000.0 / hz
            result.put("frames", n)
                .put("fps", r1(n / seconds.toDouble()))
                .put("p50Ms", r1(pct(0.50))).put("p90Ms", r1(pct(0.90))).put("p95Ms", r1(pct(0.95))).put("p99Ms", r1(pct(0.99)))
                .put("maxMs", r1(if (n > 0) ms[n - 1] else 0.0))
                .put("overBudgetShare", r1(if (n == 0) 0.0 else 100.0 * ms.count { it > budget } / n))
                .put("slowShare", r1(if (n == 0) 0.0 else 100.0 * ms.count { it > budget * 1.5 } / n))
                .put("overlayFrostMs", overlayMs)
                .put("glassTier", Glass.tier.name)
            result
        }
        val line = done.toString()
        Log.i(TAG, "RESULT $line")
        runCatching { File(filesDir, "glasslab-${done.optString("mode")}.json").writeText(line) }
        results += done
        index++
        when {
            index < modes.size -> runNext()
            suite -> report.value = reportLines(results)   // the frosted screen keeps moving behind it
            else -> window.decorView.postDelayed({ finish() }, 600)
        }
    }

    private fun reportLines(all: List<JSONObject>): List<String> {
        val names = mapOf("plain" to "Flat panels", "tint" to "Tinted glass", "frosted" to "Frosted glass")
        val out = mutableListOf("Android ${Build.VERSION.RELEASE} · ${Build.MODEL} · HyperOH ${HyperOH.tier.label}")
        for (r in all) {
            out += "${names[r.optString("mode")] ?: r.optString("mode")}: ${r.optDouble("fps")} frames a second, " +
                "half under ${r.optDouble("p50Ms")} ms, 9 in 10 under ${r.optDouble("p90Ms")} ms"
        }
        all.firstOrNull { it.has("wallpaperFrostMs") }?.let { out += "Frosting the wallpaper (once): ${it.optLong("wallpaperFrostMs")} ms, from the ${it.optString("source")}" }
        all.firstOrNull { (it.optJSONArray("overlayFrostMs")?.length() ?: 0) > 0 }?.let {
            val a = it.getJSONArray("overlayFrostMs")
            out += "Frosting Home under an overlay: " + (0 until a.length()).joinToString(", ") { i -> "${a.getLong(i)} ms" }
        }
        return out
    }
}

/** The lab's results, on glass over the wallpaper, when it was opened by hand. */
@Composable
private fun Report(lines: List<String>, dark: Boolean) {
    val ink = if (dark) Color(0xFFF5F2EF) else Color(0xFF141312)
    Box(Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
        GlassSurface(Modifier.fillMaxWidth(), RoundedCornerShape(32.dp), if (dark) GlassStyle.Dark else GlassStyle.Light) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Glass lab", color = ink, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                lines.forEach { Text(it, color = ink, fontSize = 15.sp) }
            }
        }
    }
}

@Composable
private fun GlassLab(mode: String, dark: Boolean, window: Window, note: (String, Any) -> Unit, overlayDone: (Long) -> Unit) {
    val ctx = LocalContext.current
    val style = if (dark) GlassStyle.Dark else GlassStyle.Light
    val ink = if (dark) Color(0xFFF5F2EF) else Color(0xFF141312)
    var screen by remember { mutableStateOf(IntSize.Zero) }
    var wallpaper by remember { mutableStateOf<ImageBitmap?>(null) }
    var icons by remember { mutableStateOf<List<Pair<String, ImageBitmap>>>(emptyList()) }
    var overlayOpen by remember { mutableStateOf(false) }
    val overlayFrost = remember { Animatable(0f) }
    var now by remember { mutableStateOf(LocalDateTime.now()) }

    LaunchedEffect(Unit) {
        val picked = withContext(Dispatchers.IO) {
            val system = GlassAndroid.readWallpaper(ctx)
            if (system != null) system to "system wallpaper" else labPicture(1080, 2400) to "lab picture (Android didn't share the wallpaper)"
        }
        note("source", picked.second)
        wallpaper = picked.first.asImageBitmap()
        icons = withContext(Dispatchers.IO) { launcherIcons(ctx, 8) }
    }
    LaunchedEffect(Unit) { while (true) { now = LocalDateTime.now(); delay(1000) } }
    LaunchedEffect(wallpaper, screen) {
        val w = wallpaper ?: return@LaunchedEffect
        if (screen.width == 0 || screen.height == 0) return@LaunchedEffect
        Glass.wallpaperColor = GlassAndroid.wallpaperColor(ctx)?.let { Color(it.toInt()) } ?: Color.Unspecified
        Glass.tier = if (mode == "tint") GlassTier.TINT else GlassTier.FROSTED
        if (mode == "frosted") {
            val b = Glass.frost(w, screen, scroll = false)
            Glass.wallpaper = b
            note("wallpaperFrostMs", b.buildMs)
            note("backdrop", "${b.image.width}x${b.image.height}")
        }
    }
    // Something opens over Home every few seconds: the screen is copied and frosted once, the glass comes in, goes.
    LaunchedEffect(screen) {
        if (screen.width == 0) return@LaunchedEffect
        delay(3000)
        while (true) {
            if (mode == "frosted") {
                val t0 = SystemClock.elapsedRealtime()
                val b = Glass.openOverlay(screen) { s -> GlassAndroid.capture(window, s)?.asImageBitmap() }
                if (b != null) overlayDone(SystemClock.elapsedRealtime() - t0) else note("overlayCapture", "failed")
            }
            overlayOpen = true
            overlayFrost.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
            delay(1600)
            overlayFrost.animateTo(0f, tween(240, easing = FastOutSlowInEasing))
            overlayOpen = false
            Glass.closeOverlay()
            delay(1800)
        }
    }

    val motion = rememberInfiniteTransition(label = "lab")
    val sheet by motion.animateFloat(0f, 1f, infiniteRepeatable(tween(1600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "sheet")
    var tab by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(700); tab = (tab + 1) % 4 } }
    val lens by animateFloatAsState(tab.toFloat(), spring(dampingRatio = 0.75f, stiffness = 380f), label = "lens")

    Box(Modifier.fillMaxSize().background(Color.Black).onSizeChanged { screen = it }) {
        wallpaper?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        Column(Modifier.fillMaxSize().padding(top = 56.dp, start = 20.dp, end = 20.dp)) {
            Panel(mode, Modifier.fillMaxWidth().height(132.dp), RoundedCornerShape(30.dp), style) {
                Column(Modifier.padding(20.dp)) {
                    Text(now.format(DateTimeFormatter.ofPattern("EEEE d MMMM")), color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Text(now.format(DateTimeFormatter.ofPattern("HH:mm")), color = ink, fontSize = 44.sp, fontWeight = FontWeight.Light)
                }
            }
            Spacer(Modifier.height(20.dp))
            // The phone's own apps, as on Home (not under glass).
            icons.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    row.forEach { (label, icon) ->
                        Column(Modifier.width(72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Image(icon, label, Modifier.size(56.dp))
                            Text(label, color = Color.White, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
            }
        }
        // A sheet that keeps sliding: the frost under it has to move with it, every frame.
        Panel(
            mode,
            Modifier.offset { IntOffset(0, (380 + 160 * sheet).dp.roundToPx()) }.padding(horizontal = 20.dp).fillMaxWidth().height(170.dp),
            RoundedCornerShape(32.dp), style,
        ) {
            Text("Glass sheet", Modifier.padding(20.dp), color = ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        }
        // The floating tab bar, its lens sliding from tab to tab.
        Panel(mode, Modifier.align(Alignment.BottomCenter).padding(bottom = 28.dp).width(300.dp).height(60.dp), RoundedCornerShape(30.dp), style) {
            Box(
                Modifier.offset { IntOffset((4 + lens * 73).dp.roundToPx(), 4.dp.roundToPx()) }
                    .size(width = 72.dp, height = 52.dp).clip(RoundedCornerShape(26.dp))
                    .background(Color.White.copy(alpha = if (dark) 0.16f else 0.55f)),
            )
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                listOf("Home", "Apps", "Space", "You").forEach { Text(it, color = ink, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
            }
        }
        if (overlayOpen) {
            val f = overlayFrost.value
            val under = Glass.overlay ?: Glass.wallpaper
            Panel(mode, Modifier.fillMaxSize(), RectangleShape, style, backdrop = under, frost = f) {
                Column(Modifier.fillMaxSize().padding(top = 96.dp, start = 20.dp, end = 20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    repeat(3) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            repeat(2) { Panel(mode, Modifier.weight(1f).height(96.dp), RoundedCornerShape(26.dp), style, backdrop = under, frost = f) {} }
                        }
                    }
                }
            }
        }
    }
}

/** Glass in the engine's modes; "plain" is a flat see-through panel, for comparison. */
@Composable
private fun Panel(
    mode: String,
    modifier: Modifier,
    shape: Shape,
    style: GlassStyle,
    backdrop: Backdrop? = Glass.wallpaper,
    frost: Float = 1f,
    content: @Composable BoxScope.() -> Unit,
) {
    if (mode == "plain") {
        Box(modifier.graphicsLayer { alpha = frost }.clip(shape).background(if (style.dark) Color(0x99141312) else Color(0x99FFFFFF)), content = content)
    } else {
        GlassSurface(modifier, shape, style, backdrop, frost, content)
    }
}

private fun launcherIcons(ctx: Context, n: Int): List<Pair<String, ImageBitmap>> = try {
    val pm = ctx.packageManager
    val px = (56 * ctx.resources.displayMetrics.density).roundToInt()
    pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        .map { it.loadLabel(pm).toString() to it }
        .sortedBy { it.first.lowercase() }
        .take(n)
        .map { (label, info) -> label to info.loadIcon(pm).toBitmap(px, px).asImageBitmap() }
} catch (_: Throwable) { emptyList() }

/** Only when Android won't share the system wallpaper: a plain test picture, so the lab still has something to frost. */
private fun labPicture(w: Int, h: Int): Bitmap {
    val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val canvas = android.graphics.Canvas(bmp)
    val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
    paint.shader = LinearGradient(0f, 0f, 0f, h.toFloat(), intArrayOf(0xFF0B1E4D.toInt(), 0xFF1F6BFF.toInt(), 0xFF7A5AF5.toInt()), null, Shader.TileMode.CLAMP)
    canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
    fun blob(x: Float, y: Float, r: Float, color: Int) {
        paint.shader = RadialGradient(x, y, r, color, color and 0x00FFFFFF, Shader.TileMode.CLAMP)
        canvas.drawCircle(x, y, r, paint)
    }
    blob(w * 0.2f, h * 0.25f, w * 0.6f, 0xCCFF8A6B.toInt())
    blob(w * 0.85f, h * 0.55f, w * 0.5f, 0xAA5CE1E6.toInt())
    blob(w * 0.4f, h * 0.85f, w * 0.7f, 0xCCFFC47A.toInt())
    return bmp
}
