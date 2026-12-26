package com.rovian.forma

import android.Manifest
import android.app.ActivityOptions
import android.app.NotificationManager
import android.app.SearchManager
import android.app.WallpaperManager
import android.app.role.RoleManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraManager
import android.location.LocationManager
import android.media.AudioManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.nfc.NfcManager
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings
import android.util.LruCache
import android.widget.FrameLayout
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.nl.smartreply.SmartReply
import com.google.mlkit.nl.smartreply.SmartReplySuggestionResult
import com.google.mlkit.nl.smartreply.TextMessage
import com.rovian.forma.model.AppCategory
import com.rovian.forma.model.AppInfo
import com.rovian.forma.model.BatteryState
import com.rovian.forma.model.CalendarEvent
import com.rovian.forma.model.ContactHit
import com.rovian.forma.model.ControlKind
import com.rovian.forma.model.ControlTile
import com.rovian.forma.model.ExoCapability
import com.rovian.forma.model.RovianApps
import com.rovian.forma.model.RovianApp
import com.rovian.forma.model.InstallSource
import com.rovian.forma.model.InstalledRovianApp
import com.rovian.forma.model.FormaNotification
import com.rovian.forma.model.LaunchMode
import com.rovian.forma.model.MediaAction
import com.rovian.forma.model.MediaState
import com.rovian.forma.model.PermissionKind
import com.rovian.forma.model.PlatformKind
import com.rovian.forma.model.SystemTarget
import com.rovian.forma.platform.GitHubApp
import com.rovian.forma.platform.GetState
import com.rovian.forma.platform.FormaPlatform
import com.rovian.forma.platform.IconLayers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume

/** What the platform needs from the visible Activity (results, pickers, role requests). */
interface ActivityHost {
    fun pickImage(onPicked: (Uri?) -> Unit)
    fun voice(onResult: (String) -> Unit)
    fun requestRuntime(permission: String, onResult: (Boolean) -> Unit)
    fun requestRole(intent: Intent)
    fun pickWidget(appWidgetId: Int, onDone: (Boolean) -> Unit)
    fun start(intent: Intent)
}

class AndroidPlatform(private val ctx: Context) : FormaPlatform {
    var host: ActivityHost? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val pm: PackageManager = ctx.packageManager
    private val launcherApps = ctx.getSystemService(LauncherApps::class.java)
    private val userManager = ctx.getSystemService(UserManager::class.java)
    private val prefs = ctx.getSharedPreferences("forma", Context.MODE_PRIVATE)

    override val kind = PlatformKind.ANDROID
    override val deviceName: String = try { Settings.Global.getString(ctx.contentResolver, "device_name") } catch (_: Throwable) { null }
        ?: (Build.MANUFACTURER.replaceFirstChar { it.uppercase() } + " " + Build.MODEL)

    // ---- Apps ------------------------------------------------------------------------------

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    override val apps: StateFlow<List<AppInfo>> = _apps
    private val components = HashMap<String, Pair<ComponentName, UserHandle>>()
    // HyperOH: the cache is sized to the phone's tier, and icons are decoded at the size they're shown at.
    private val iconCache = object : LruCache<String, IconLayers>(com.rovian.forma.perf.HyperOH.profile.iconCacheMb * 1024 * 1024) {
        override fun sizeOf(key: String, value: IconLayers): Int =
            listOfNotNull(value.full, value.background, value.foreground, value.monochrome, value.glyph, value.foregroundGlyph).sumOf { it.width * it.height * 4 }
    }

    init {
        refreshApps()
        launcherApps.registerCallback(object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) = refreshApps()
            override fun onPackageAdded(packageName: String, user: UserHandle) = refreshApps()
            override fun onPackageChanged(packageName: String, user: UserHandle) { evict(packageName); refreshApps() }
            override fun onPackagesAvailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = refreshApps()
            override fun onPackagesUnavailable(packageNames: Array<out String>, user: UserHandle, replacing: Boolean) = refreshApps()
        })
    }

    private fun evict(pkg: String) { iconCache.snapshot().keys.filter { it.contains(pkg) }.forEach { iconCache.remove(it) } }

    override fun refreshApps() {
        scope.launch {
            val list = mutableListOf<AppInfo>()
            val map = HashMap<String, Pair<ComponentName, UserHandle>>()
            val me = Process.myUserHandle()
            for (user in userManager.userProfiles) {
                val work = user != me
                for (a in launcherApps.getActivityList(null, user)) {
                    if (a.componentName.packageName == ctx.packageName) continue
                    val serial = userManager.getSerialNumberForUser(user)
                    val key = a.componentName.flattenToString() + if (work) "|$serial" else ""
                    val ai = a.applicationInfo
                    list += AppInfo(
                        key = key, label = a.label.toString() + if (work) " (Work)" else "", packageName = a.componentName.packageName,
                        category = category(ai), isSystem = (ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0 && (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) == 0,
                        installedAt = a.firstInstallTime,
                    )
                    map[key] = a.componentName to user
                }
            }
            synchronized(components) { components.clear(); components.putAll(map) }
            _apps.value = list.sortedBy { it.label.lowercase() }
            // warm the icon cache in the background so scrolling never decodes icons
            list.take(60).forEach { icon(it) }
        }
    }

    /**
     * Sorts an app into a drawer category: the category the app declares to Android first, then
     * well-known package names (including Samsung's own apps), then a few word clues.
     */
    private fun category(ai: ApplicationInfo): AppCategory {
        val pkg = ai.packageName.lowercase()
        // A few apps declare a category people wouldn't look in (Messages as social, the Google app as audio).
        if (listOf("messaging", "mms", "dialer", "contacts", "incallui", "android.gm", ".email", "mail").any { pkg.contains(it) }) return AppCategory.COMMUNICATION
        if (pkg.contains("googlequicksearchbox")) return AppCategory.TOOLS
        when (ai.category) {
            ApplicationInfo.CATEGORY_GAME -> return AppCategory.GAMES
            ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> return AppCategory.MEDIA
            ApplicationInfo.CATEGORY_IMAGE -> return AppCategory.PHOTOS
            ApplicationInfo.CATEGORY_SOCIAL -> return AppCategory.SOCIAL
            ApplicationInfo.CATEGORY_NEWS -> return AppCategory.NEWS
            ApplicationInfo.CATEGORY_MAPS -> return AppCategory.MAPS
            ApplicationInfo.CATEGORY_PRODUCTIVITY -> return AppCategory.PRODUCTIVITY
        }
        @Suppress("DEPRECATION")
        if ((ai.flags and ApplicationInfo.FLAG_IS_GAME) != 0) return AppCategory.GAMES
        val p = ai.packageName.lowercase()
        fun has(vararg words: String) = words.any { p.contains(it) }
        return when {
            has("game", "supercell", "king.", "rovio", "mojang", "roblox", "pubg", "garena", "miniclip", "activision", "ea.gp", "gameloft", "playrix", "zynga") -> AppCategory.GAMES
            has("whatsapp", "telegram", "signal", "messag", "dialer", "contacts", "android.gm", "mail", "outlook", "skype", "viber", "incallui", "phone", "teams", "zoom", "meet") -> AppCategory.COMMUNICATION
            has("instagram", "facebook", "katana", "tiktok", "musically", "twitter", "snapchat", "threads", "reddit", "linkedin", "pinterest", "discord", "tumblr", "bereal") -> AppCategory.SOCIAL
            has("spotify", "music", "deezer", "soundcloud", "podcast", "audible", "netflix", "youtube", "showmax", "dstv", "primevideo", "avod", "disney", "hbo", "video", "radio", "shazam", "tidal", "twitch", "player") -> AppCategory.MEDIA
            has("gallery", "camera", "photo", "snapseed", "lightroom", "picsart", "vsco", "canva", "capcut", "editor") -> AppCategory.PHOTOS
            has("maps", "waze", "uber", "bolt", "lyft", "navigation", "transit", "airbnb", "booking", "flight", "travel", "gps") -> AppCategory.MAPS
            has("bank", "pay", "wallet", "fnb", "capitec", "absa", "nedbank", "standardbank", "tymebank", "discovery", "invest", "crypto", "binance", "luno", "finance", "money") -> AppCategory.FINANCE
            has("shop", "takealot", "amazon", "ebay", "aliexpress", "temu", "shein", "checkers", "woolworths", "makro", "mrd", "store.") && !has("android.vending") -> AppCategory.SHOPPING
            has("news", "news24", "bbc", "cnn", "flipboard", "feedly", "medium") -> AppCategory.NEWS
            has("docs", "sheets", "slides", "office", "word", "excel", "powerpoint", "notion", "notes", "keep", "calendar", "drive", "dropbox", "onedrive", "todo", "task", "evernote", "slack", "trello", "pdf", "reminder") -> AppCategory.PRODUCTIVITY
            has("settings", "android.vending", "packageinstaller", "sec.android.app.launcher", "samsung.android.app.galaxy", "bixby", "smartthings", "samsung.android.oneconnect", "knox", "securefolder", "devicecare", "lool", "android.systemui") -> AppCategory.SYSTEM
            has("calculator", "clock", "weather", "file", "myfiles", "recorder", "scanner", "translate", "flashlight", "compass", "browser", "chrome", "firefox", "opera", "sbrowser", "vpn", "keyboard") -> AppCategory.TOOLS
            p.startsWith("com.samsung") || p.startsWith("com.sec") || p.startsWith("com.android") || p.startsWith("com.google.android") -> AppCategory.SYSTEM
            else -> AppCategory.OTHER
        }
    }

    private fun resolve(app: AppInfo) = synchronized(components) { components[app.key] }

    override fun cachedIcon(app: AppInfo): IconLayers? = iconCache.get(app.key)

    /** Edge, in pixels, icon layers are decoded at: HyperOH's tier cap, and never more than the biggest slot (94 dp: a 72 dp tile at 130%). */
    private val iconPx: Int
        get() = com.rovian.forma.perf.HyperOH.profile.iconPx.coerceAtMost((94 * ctx.resources.displayMetrics.density).toInt().coerceAtLeast(96))

    /** Gives icon memory back when Android is short of it (not merely because Home went behind an app). */
    fun trimMemory(level: Int) {
        val keep = HyperOhAndroid.keepShare(level)
        if (keep < 1f) {
            iconCache.trimToSize((iconCache.maxSize() * keep).toInt())
            android.util.Log.i("HyperOH", "trim level $level: icon cache kept at ${(keep * 100).toInt()}%")
        }
    }

    override fun icon(app: AppInfo): IconLayers? {
        iconCache.get(app.key)?.let { return it }
        val (cn, user) = resolve(app) ?: return null
        return try {
            val info = launcherApps.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(cn).setPackage(cn.packageName), user)
            val d: Drawable = info?.getIcon(0) ?: pm.getApplicationIcon(cn.packageName)
            val badged = if (user != Process.myUserHandle()) pm.getUserBadgedIcon(d, user) else d
            val layers = if (d is AdaptiveIconDrawable && user == Process.myUserHandle()) {
                val px = iconPx
                val bg = d.background?.let { render(it, px) }
                val fg = d.foreground?.let { render(it, px) }
                val mono = if (Build.VERSION.SDK_INT >= 33) d.monochrome?.let { render(it, px) } else null
                val usableMono = mono?.takeIf { coverage(it.asAndroidBitmap(), inset = true) in 0.04f..0.5f }
                val glyph = if (usableMono == null) extractGlyph(render(d, 128).asAndroidBitmap()) else null
                // A foreground that fills most of the safe zone is artwork, not a symbol: never recolour it as one.
                val fgGlyph = fg?.takeIf { coverage(it.asAndroidBitmap(), inset = true) in 0.04f..0.62f }
                    ?.let { knockout(it.asAndroidBitmap())?.asImageBitmap() ?: it }
                val fgLuma = fg?.let { luma(it.asAndroidBitmap()) } ?: 0.5f
                android.util.Log.i("FormaIcons", "${cn.packageName}: fgLuma=$fgLuma bg=${bg != null} mono=${usableMono != null} glyph=${glyph != null} fgGlyph=${fgGlyph != null}")
                IconLayers(full = bg ?: render(d, px * 5 / 6), background = bg, foreground = fg, monochrome = usableMono, dominant = dominant(bg ?: fg),
                    glyph = glyph, foregroundGlyph = fgGlyph, foregroundLuma = fgLuma)
            } else {
                val full = render(badged, iconPx * 5 / 6)
                IconLayers(full = full, dominant = dominant(full), glyph = extractGlyph(render(d, 128).asAndroidBitmap()))
            }
            iconCache.put(app.key, layers); layers
        } catch (_: Throwable) { null }
    }

    /** Share of the icon's inner area covered by opaque pixels (0..1). */
    private fun coverage(b: Bitmap, inset: Boolean): Float {
        val w = b.width; val h = b.height
        val x0 = if (inset) w / 6 else w / 10; val y0 = if (inset) h / 6 else h / 10
        val step = ((w - 2 * x0) / 32).coerceAtLeast(1)
        var on = 0; var n = 0
        var y = y0
        while (y < h - y0) {
            var x = x0
            while (x < w - x0) { n++; if ((b.getPixel(x, y) ushr 24) > 128) on++; x += step }
            y += step
        }
        return if (n == 0) 0f else on.toFloat() / n
    }

    /**
     * Cuts the symbol out of a whole icon for Rovian Mono: finds the icon's own background colour
     * on a ring inside its shape, then keeps only pixels clearly different from it, as white with
     * alpha. Returns null when no clean symbol stands out (a photo, a busy icon).
     */
    /**
     * A symbol's two tones, kept apart for one-colour drawing. Splits the opaque pixels by brightness (Otsu); when
     * the two groups clearly differ, the smaller one is the detail (a play triangle, the lines in a chat bubble) and
     * is cut out of the larger one, with a soft edge. Returns null when the symbol is one tone: its silhouette is
     * already right.
     */
    /** Average brightness (0 to 1) of a layer's opaque pixels. */
    private fun luma(src: Bitmap): Float {
        val w = src.width; val h = src.height
        val px = IntArray(w * h)
        try { src.getPixels(px, 0, w, 0, 0, w, h) } catch (_: Throwable) { return 0.5f }
        var sum = 0L; var n = 0
        for (c in px) if ((c ushr 24) > 160) { sum += (((c shr 16) and 0xFF) * 54 + ((c shr 8) and 0xFF) * 183 + (c and 0xFF) * 19) shr 8; n++ }
        // Some apps (Chrome, for one) put the whole logo in the background layer and leave the foreground empty:
        // report that as -1, so the glass looks don't lift an empty symbol.
        return if (n < w * h / 100) -1f else sum / (n * 255f)
    }

    private fun knockout(src: Bitmap): Bitmap? {
        val b = if (src.config == Bitmap.Config.ARGB_8888) src else src.copy(Bitmap.Config.ARGB_8888, false)
        val w = b.width; val h = b.height
        val px = IntArray(w * h); b.getPixels(px, 0, w, 0, 0, w, h)
        fun lum(c: Int) = (((c shr 16) and 0xFF) * 54 + ((c shr 8) and 0xFF) * 183 + (c and 0xFF) * 19) shr 8
        val hist = IntArray(256); var n = 0
        for (c in px) if ((c ushr 24) > 160) { hist[lum(c)]++; n++ }
        if (n < 64) return null
        var sum = 0L; for (i in 0..255) sum += i.toLong() * hist[i]
        var sumB = 0L; var wB = 0; var best = -1.0; var t = 128
        for (i in 0..255) {
            wB += hist[i]; if (wB == 0) continue
            val wF = n - wB; if (wF == 0) break
            sumB += i.toLong() * hist[i]
            val mB = sumB.toDouble() / wB; val mF = (sum - sumB).toDouble() / wF
            val between = wB.toDouble() * wF * (mB - mF) * (mB - mF)
            if (between > best) { best = between; t = i }
        }
        var lo = 0; var hi = 0; var sLo = 0L; var sHi = 0L
        for (i in 0..255) if (i <= t) { lo += hist[i]; sLo += i.toLong() * hist[i] } else { hi += hist[i]; sHi += i.toLong() * hist[i] }
        if (lo == 0 || hi == 0) return null
        val minor = minOf(lo, hi).toFloat() / n
        // One tone, or a speck of the other (antialiasing, a shadow): the silhouette is right as it is.
        if (sHi / hi - sLo / lo < 70 || minor < 0.04f) return null
        val cutLight = hi < lo
        val out = IntArray(w * h)
        for (i in px.indices) {
            val c = px[i]; val a = c ushr 24
            if (a == 0) continue
            val l = lum(c)
            val keep = (if (cutLight) (t + 14 - l) else (l - (t - 14))).coerceIn(0, 28) / 28f
            out[i] = ((a * keep).toInt().coerceIn(0, 255) shl 24) or 0xFFFFFF
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun extractGlyph(src: Bitmap): ImageBitmap? = try {
        val w = src.width; val h = src.height
        val px = IntArray(w * h); src.getPixels(px, 0, w, 0, 0, w, h)
        val rs = ArrayList<Int>(); val gs = ArrayList<Int>(); val bs = ArrayList<Int>()
        val cx = w / 2.0; val cy = h / 2.0; val rad = w * 0.36
        for (i in 0 until 72) {
            val a = i * Math.PI * 2 / 72
            val x = (cx + Math.cos(a) * rad).toInt().coerceIn(0, w - 1); val y = (cy + Math.sin(a) * rad).toInt().coerceIn(0, h - 1)
            val c = px[y * w + x]
            if ((c ushr 24) > 200) { rs += (c shr 16) and 0xFF; gs += (c shr 8) and 0xFF; bs += c and 0xFF }
        }
        if (rs.size < 24) null else {
            rs.sort(); gs.sort(); bs.sort()
            val br = rs[rs.size / 2]; val bgc = gs[gs.size / 2]; val bb = bs[bs.size / 2]
            val out = IntArray(w * h)
            var on = 0; var n = 0
            for (i in px.indices) {
                val c = px[i]; val a = c ushr 24
                if (a < 16) continue
                val dr = ((c shr 16) and 0xFF) - br; val dg = ((c shr 8) and 0xFF) - bgc; val db = (c and 0xFF) - bb
                val dist = Math.sqrt((dr * dr + dg * dg + db * db).toDouble()) / 441.0
                // Long shadows and soft gradients sit close to the background colour; only the symbol stands clear of it.
                val k = ((dist - 0.20) / 0.14).coerceIn(0.0, 1.0)
                val ga = (k * a).toInt()
                if (ga > 0) out[i] = (ga shl 24) or 0xFFFFFF
                val x = i % w; val y = i / w
                if (x > w / 6 && x < w - w / 6 && y > h / 6 && y < h - h / 6) { n++; if (ga > 128) on++ }
            }
            val cov = if (n == 0) 0f else on.toFloat() / n
            if (cov < 0.03f || cov > 0.55f) null
            else Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
        }
    } catch (_: Throwable) { null }

    private fun render(d: Drawable, size: Int): ImageBitmap {
        val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(b)
        d.setBounds(0, 0, size, size); d.draw(c)
        return b.asImageBitmap()
    }

    private fun dominant(img: ImageBitmap?): Long {
        if (img == null) return 0xFF808080
        val small = Bitmap.createScaledBitmap(img.asAndroidBitmap(), 6, 6, true)
        var r = 0L; var g = 0L; var b = 0L; var n = 0
        for (x in 0 until 6) for (y in 0 until 6) {
            val px = small.getPixel(x, y)
            if ((px ushr 24) < 40) continue
            r += (px shr 16) and 0xFF; g += (px shr 8) and 0xFF; b += px and 0xFF; n++
        }
        if (n == 0) return 0xFF808080
        return (0xFF000000 or ((r / n) shl 16) or ((g / n) shl 8) or (b / n))
    }

    override fun launch(app: AppInfo, mode: LaunchMode) {
        val (cn, user) = resolve(app) ?: return
        try {
            when (mode) {
                LaunchMode.NORMAL -> {
                    // HyperOH: on Android 8 the app grows out of the icon you tapped.
                    val px = (64 * ctx.resources.displayMetrics.density).toInt()
                    launcherApps.startMainActivity(cn, user, HyperOhAndroid.sourceBounds(px), HyperOhAndroid.launchOptions(host as? android.app.Activity, px)?.toBundle())
                }
                LaunchMode.SPLIT -> {
                    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setComponent(cn)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
                    ctx.startActivity(i)
                }
                LaunchMode.POPUP -> {
                    val dm = ctx.resources.displayMetrics
                    val w = (dm.widthPixels * 0.82f).toInt(); val h = (dm.heightPixels * 0.55f).toInt()
                    val l = (dm.widthPixels - w) / 2; val t = dm.heightPixels / 6
                    val opts = ActivityOptions.makeBasic().setLaunchBounds(Rect(l, t, l + w, t + h))
                    launcherApps.startMainActivity(cn, user, null, opts.toBundle())
                }
            }
        } catch (e: Throwable) {
            try { launcherApps.startMainActivity(cn, user, null, null) } catch (_: Throwable) {}
        }
    }

    override fun launchPair(first: AppInfo, second: AppInfo) {
        launch(first)
        scope.launch { kotlinx.coroutines.delay(450); withContext(Dispatchers.Main) { launch(second, LaunchMode.SPLIT) } }
    }

    override fun openAppInfo(app: AppInfo) {
        val (cn, user) = resolve(app) ?: return
        try { launcherApps.startAppDetailsActivity(cn, user, null, null) } catch (_: Throwable) {
            start(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + app.packageName)))
        }
    }

    override fun uninstall(app: AppInfo) = start(Intent(Intent.ACTION_DELETE, Uri.parse("package:" + app.packageName)))

    override fun appShortcuts(app: AppInfo): List<Pair<String, String>> {
        if (!launcherApps.hasShortcutHostPermission()) return emptyList()
        val (cn, user) = resolve(app) ?: return emptyList()
        return try {
            val q = LauncherApps.ShortcutQuery().setPackage(cn.packageName).setActivity(cn)
                .setQueryFlags(LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED)
            launcherApps.getShortcuts(q, user)?.sortedBy { it.rank }?.map { it.id to (it.shortLabel?.toString() ?: it.id) } ?: emptyList()
        } catch (_: Throwable) { emptyList() }
    }

    override fun launchShortcut(app: AppInfo, shortcutId: String) {
        val (cn, user) = resolve(app) ?: return
        try { launcherApps.startShortcut(cn.packageName, shortcutId, null, null, user) } catch (_: Throwable) {}
    }

    // ---- Storage -------------------------------------------------------------------------

    override fun read(key: String): String? = prefs.getString(key, null)
    override fun write(key: String, value: String) { prefs.edit().putString(key, value).apply() }

    // ---- Live data -----------------------------------------------------------------------

    private val _battery = MutableStateFlow(BatteryState())
    override val battery: StateFlow<BatteryState> = _battery
    override val notifications: StateFlow<List<FormaNotification>> = NotificationListener.notifications
    override val media: StateFlow<MediaState?> = NotificationListener.media

    private fun registerBattery() {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) = updateBattery(i)
        }
        val sticky = ContextCompat.registerReceiver(ctx, receiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED).apply {
            addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
        sticky?.let { updateBattery(it) }
    }

    private fun updateBattery(i: Intent) {
        val power = ctx.getSystemService(PowerManager::class.java)
        if (i.action == Intent.ACTION_BATTERY_CHANGED) {
            val level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1); val scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100)
            val status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
            _battery.value = BatteryState(if (level >= 0) level * 100 / scale else -1,
                status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL, power.isPowerSaveMode)
        } else _battery.value = _battery.value.copy(powerSave = power.isPowerSaveMode)
        bump()
    }

    override fun mediaAction(action: MediaAction) = NotificationListener.mediaAction(ctx, action)
    override fun dismissNotification(key: String) { NotificationListener.instance?.dismiss(key) }
    override fun openNotification(key: String) {
        val s = NotificationListener.sbn(key) ?: return
        try {
            s.notification.contentIntent?.send() ?: pm.getLaunchIntentForPackage(s.packageName)?.let { start(it) }
            if (s.notification.flags and android.app.Notification.FLAG_AUTO_CANCEL != 0) NotificationListener.instance?.dismiss(key)
        } catch (_: Throwable) { pm.getLaunchIntentForPackage(s.packageName)?.let { start(it) } }
    }

    override suspend fun calendarEvents(days: Int): List<CalendarEvent> = withContext(Dispatchers.IO) {
        if (!hasPermission(PermissionKind.CALENDAR)) return@withContext emptyList()
        val now = System.currentTimeMillis()
        val start = now - 6 * 3600_000L
        val end = now + days * 86_400_000L
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also { ContentUris.appendId(it, start); ContentUris.appendId(it, end) }.build()
        val out = mutableListOf<CalendarEvent>()
        try {
            ctx.contentResolver.query(uri, arrayOf(CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
                CalendarContract.Instances.END, CalendarContract.Instances.EVENT_LOCATION, CalendarContract.Instances.ALL_DAY), null, null,
                CalendarContract.Instances.BEGIN + " ASC")?.use { c ->
                while (c.moveToNext()) out += CalendarEvent(c.getLong(0), c.getString(1) ?: "Event", c.getLong(2), c.getLong(3), c.getString(4), c.getInt(5) == 1)
            }
        } catch (_: Throwable) {}
        out
    }

    override suspend fun httpGet(url: String): String? = withContext(Dispatchers.IO) {
        try {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 8000; c.readTimeout = 10000
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android) RovianForma/1.0")
            c.instanceFollowRedirects = true
            if (c.responseCode in 200..299) c.inputStream.bufferedReader().use { it.readText() } else null
        } catch (_: Throwable) { null }
    }

    override suspend fun searchContacts(query: String): List<ContactHit> = withContext(Dispatchers.IO) {
        if (!hasPermission(PermissionKind.CONTACTS)) return@withContext emptyList()
        val out = mutableListOf<ContactHit>()
        try {
            val uri = Uri.withAppendedPath(ContactsContract.CommonDataKinds.Phone.CONTENT_FILTER_URI, Uri.encode(query))
            ctx.contentResolver.query(uri, arrayOf(ContactsContract.CommonDataKinds.Phone.CONTACT_ID, ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { c ->
                val seen = HashSet<String>()
                while (c.moveToNext() && out.size < 8) {
                    val id = c.getString(0); if (!seen.add(id)) continue
                    out += ContactHit(id, c.getString(1) ?: "", c.getString(2))
                }
            }
        } catch (_: Throwable) {}
        out
    }

    override fun openContact(hit: ContactHit) {
        start(Intent(Intent.ACTION_VIEW, Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_URI, hit.id)))
    }

    /** True while Forma is on screen; the motion sensor only runs then. Set by MainActivity. */
    private val visible = MutableStateFlow(false)
    fun setVisible(v: Boolean) { visible.value = v }

    /**
     * One shared tilt stream for the wallpaper and the icons: the gravity sensor is registered
     * only while Forma is visible and someone is listening, and released half a second after.
     */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val sharedTilt: Flow<Offset> by lazy {
        visible.flatMapLatest { on -> if (on) sensorTilt() else flowOf(Offset.Zero) }
            .shareIn(scope, SharingStarted.WhileSubscribed(500), replay = 1)
    }

    override fun tilt(): Flow<Offset> = sharedTilt

    private fun sensorTilt(): Flow<Offset> = callbackFlow {
        val sm = ctx.getSystemService(SensorManager::class.java)
        val sensor = sm.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        if (sensor == null) { trySend(Offset.Zero); awaitClose { }; return@callbackFlow }
        var fx = 0f; var fy = 0f
        val l = object : SensorEventListener {
            override fun onSensorChanged(e: SensorEvent) {
                val x = (-e.values[0] / 9.81f).coerceIn(-1f, 1f)
                val y = ((e.values[1] - 6.5f) / 4f).coerceIn(-1f, 1f)
                fx += (x - fx) * 0.12f; fy += (y - fy) * 0.12f
                trySend(Offset(fx, fy))
            }
            override fun onAccuracyChanged(s: Sensor?, a: Int) {}
        }
        sm.registerListener(l, sensor, SensorManager.SENSOR_DELAY_GAME)
        awaitClose { sm.unregisterListener(l) }
    }

    // ---- Control Centre ------------------------------------------------------------------

    private val _controlChanges = MutableStateFlow(0)
    override val controlChanges: StateFlow<Int> = _controlChanges
    private var torchOn = false
    private val camera by lazy { ctx.getSystemService(CameraManager::class.java) }
    private val torchId: String? by lazy {
        try { camera.cameraIdList.firstOrNull { camera.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true } } catch (_: Throwable) { null }
    }
    init {
        try {
            camera.registerTorchCallback(object : CameraManager.TorchCallback() {
                override fun onTorchModeChanged(cameraId: String, enabled: Boolean) { if (cameraId == torchId) { torchOn = enabled; bump() } }
            }, null)
        } catch (_: Throwable) {}
        registerBattery()
    }

    fun bump() { _controlChanges.value++ }

    override fun controlTiles(): List<ControlTile> {
        val canWrite = Settings.System.canWrite(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val dndAccess = nm.isNotificationPolicyAccessGranted
        val audio = ctx.getSystemService(AudioManager::class.java)
        val wifi = try { ctx.applicationContext.getSystemService(WifiManager::class.java).isWifiEnabled } catch (_: Throwable) { null }
        val bt = try { ctx.getSystemService(BluetoothManager::class.java).adapter?.isEnabled } catch (_: Throwable) { null }
        val airplane = Settings.Global.getInt(ctx.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) == 1
        val location = try { androidx.core.location.LocationManagerCompat.isLocationEnabled(ctx.getSystemService(LocationManager::class.java)) } catch (_: Throwable) { null }
        val saver = ctx.getSystemService(PowerManager::class.java).isPowerSaveMode
        val rotation = Settings.System.getInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1) == 1
        val night = (ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val nfc = try { ctx.getSystemService(NfcManager::class.java)?.defaultAdapter?.isEnabled } catch (_: Throwable) { null }
        val bright = try { Settings.System.getInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f } catch (_: Throwable) { 0.5f }
        val vol = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        return listOfNotNull(
            ControlTile("wifi", "Wi-Fi", "wifi", wifi, ControlKind.SYSTEM_PANEL),
            ControlTile("bluetooth", "Bluetooth", "bluetooth", bt, ControlKind.SYSTEM_PANEL),
            ControlTile("data", "Mobile data", "data", null, ControlKind.SYSTEM_PANEL),
            if (torchId != null) ControlTile("flashlight", "Flashlight", "flashlight", torchOn, ControlKind.DIRECT) else null,
            ControlTile("dnd", "Do Not Disturb", "dnd", nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL,
                if (dndAccess) ControlKind.DIRECT else ControlKind.NEEDS_PERMISSION),
            ControlTile("airplane", "Airplane", "airplane", airplane, ControlKind.SYSTEM_PANEL),
            ControlTile("rotation", "Auto rotate", "rotation", rotation, if (canWrite) ControlKind.DIRECT else ControlKind.NEEDS_PERMISSION),
            ControlTile("saver", "Battery saver", "saver", saver, ControlKind.SYSTEM_PANEL),
            ControlTile("location", "Location", "location", location, ControlKind.SYSTEM_PANEL),
            ControlTile("hotspot", "Hotspot", "hotspot", null, ControlKind.SYSTEM_PANEL),
            ControlTile("cast", "Cast", "cast", null, ControlKind.SYSTEM_PANEL),
            ControlTile("dark", "Dark mode", "dark", night, ControlKind.SYSTEM_PANEL),
            if (nfc != null) ControlTile("nfc", "NFC", "nfc", nfc, ControlKind.SYSTEM_PANEL) else null,
            ControlTile("night", "Eye comfort", "night", null, ControlKind.SYSTEM_PANEL),
            ControlTile("record", "Screen record", "record", null, ControlKind.UNAVAILABLE, "Use Samsung's quick panel"),
            ControlTile("devices", "Devices", "devices", null, ControlKind.SYSTEM_PANEL),
            ControlTile("vpn", "VPN", "vpn", null, ControlKind.SYSTEM_PANEL),
            ControlTile("brightness", "Brightness", "brightness", null, if (canWrite) ControlKind.DIRECT else ControlKind.NEEDS_PERMISSION, level = bright),
            ControlTile("volume", "Volume", "volume", null, ControlKind.DIRECT, level = vol),
        )
    }

    override fun toggleControl(id: String) {
        if (id.endsWith(":settings")) {
            when (id.removeSuffix(":settings")) {
                "wifi" -> openSystem(SystemTarget.WIFI); "bluetooth", "devices" -> openSystem(SystemTarget.BLUETOOTH)
                "data" -> openSystem(SystemTarget.DATA_USAGE); "dnd" -> openSystem(SystemTarget.DND)
                "location" -> openSystem(SystemTarget.LOCATION); "saver" -> openSystem(SystemTarget.BATTERY_SAVER)
                "hotspot" -> openSystem(SystemTarget.HOTSPOT); "cast" -> openSystem(SystemTarget.CAST)
                "dark", "rotation", "night" -> openSystem(SystemTarget.DISPLAY); "nfc" -> openSystem(SystemTarget.NFC)
                "vpn" -> openSystem(SystemTarget.VPN); else -> openSystem(SystemTarget.SETTINGS)
            }
            return
        }
        when (id) {
            "wifi" -> openPanel(Settings.Panel.ACTION_WIFI, SystemTarget.WIFI)
            "data" -> openPanel(Settings.Panel.ACTION_INTERNET_CONNECTIVITY, SystemTarget.DATA_USAGE)
            "bluetooth", "devices" -> openSystem(SystemTarget.BLUETOOTH)
            "airplane" -> openSystem(SystemTarget.AIRPLANE)
            "flashlight" -> torchId?.let { try { camera.setTorchMode(it, !torchOn) } catch (_: Throwable) {} }
            "dnd" -> {
                val nm = ctx.getSystemService(NotificationManager::class.java)
                if (nm.isNotificationPolicyAccessGranted) {
                    nm.setInterruptionFilter(if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_ALL) NotificationManager.INTERRUPTION_FILTER_PRIORITY else NotificationManager.INTERRUPTION_FILTER_ALL)
                } else requestPermission(PermissionKind.DND)
            }
            "rotation" -> if (Settings.System.canWrite(ctx)) {
                val cur = Settings.System.getInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, 1)
                Settings.System.putInt(ctx.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (cur == 1) 0 else 1)
            } else requestPermission(PermissionKind.WRITE_SETTINGS)
            "saver" -> openSystem(SystemTarget.BATTERY_SAVER)
            "location" -> openSystem(SystemTarget.LOCATION)
            "hotspot" -> openSystem(SystemTarget.HOTSPOT)
            "cast" -> openSystem(SystemTarget.CAST)
            "dark" -> openSystem(SystemTarget.DISPLAY)
            "nfc" -> openPanel(Settings.Panel.ACTION_NFC, SystemTarget.NFC)
            "night" -> openSystem(SystemTarget.NIGHT_LIGHT)
            "vpn" -> openSystem(SystemTarget.VPN)
            "brightness" -> if (!Settings.System.canWrite(ctx)) requestPermission(PermissionKind.WRITE_SETTINGS)
        }
        bump()
    }

    override fun setLevel(id: String, value: Float) {
        when (id) {
            "volume" -> {
                val a = ctx.getSystemService(AudioManager::class.java)
                a.setStreamVolume(AudioManager.STREAM_MUSIC, (value * a.getStreamMaxVolume(AudioManager.STREAM_MUSIC)).toInt(), 0)
            }
            "brightness" -> if (Settings.System.canWrite(ctx)) {
                Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS_MODE, Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL)
                Settings.System.putInt(ctx.contentResolver, Settings.System.SCREEN_BRIGHTNESS, (value * 255).toInt().coerceIn(1, 255))
            } else requestPermission(PermissionKind.WRITE_SETTINGS)
        }
    }

    private fun openPanel(action: String, fallback: SystemTarget) {
        if (Build.VERSION.SDK_INT < 29) { openSystem(fallback); return }
        try { start(Intent(action)) } catch (_: Throwable) { openSystem(fallback) }
    }

    // ---- System routes and permissions ---------------------------------------------------

    private val _permissionChanges = MutableStateFlow(0)
    override val permissionChanges: StateFlow<Int> = _permissionChanges
    fun onResume() { _permissionChanges.value++; bump() }

    override fun openSystem(target: SystemTarget) {
        val action = when (target) {
            SystemTarget.SETTINGS -> Settings.ACTION_SETTINGS
            SystemTarget.WIFI -> Settings.ACTION_WIFI_SETTINGS
            SystemTarget.BLUETOOTH -> Settings.ACTION_BLUETOOTH_SETTINGS
            SystemTarget.DISPLAY -> Settings.ACTION_DISPLAY_SETTINGS
            SystemTarget.SOUND -> Settings.ACTION_SOUND_SETTINGS
            SystemTarget.NOTIFICATIONS -> "android.settings.ALL_APPS_NOTIFICATION_SETTINGS"
            SystemTarget.APPS -> Settings.ACTION_APPLICATION_SETTINGS
            SystemTarget.BATTERY -> Intent.ACTION_POWER_USAGE_SUMMARY
            SystemTarget.STORAGE -> Settings.ACTION_INTERNAL_STORAGE_SETTINGS
            SystemTarget.PRIVACY -> Settings.ACTION_PRIVACY_SETTINGS
            SystemTarget.SECURITY -> Settings.ACTION_SECURITY_SETTINGS
            SystemTarget.LOCATION -> Settings.ACTION_LOCATION_SOURCE_SETTINGS
            SystemTarget.ACCESSIBILITY -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            SystemTarget.ACCOUNTS -> Settings.ACTION_SYNC_SETTINGS
            SystemTarget.ABOUT -> Settings.ACTION_DEVICE_INFO_SETTINGS
            SystemTarget.DEVELOPER -> Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS
            SystemTarget.DATE_TIME -> Settings.ACTION_DATE_SETTINGS
            SystemTarget.LANGUAGE -> Settings.ACTION_LOCALE_SETTINGS
            SystemTarget.HOME_APP -> Settings.ACTION_HOME_SETTINGS
            SystemTarget.DEFAULT_APPS -> Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS
            SystemTarget.NFC -> Settings.ACTION_NFC_SETTINGS
            SystemTarget.AIRPLANE -> Settings.ACTION_AIRPLANE_MODE_SETTINGS
            SystemTarget.DATA_USAGE -> Settings.ACTION_DATA_USAGE_SETTINGS
            SystemTarget.HOTSPOT -> "android.settings.TETHER_SETTINGS"
            SystemTarget.CAST -> Settings.ACTION_CAST_SETTINGS
            SystemTarget.BATTERY_SAVER -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            SystemTarget.DND -> Settings.ACTION_ZEN_MODE_PRIORITY_SETTINGS
            SystemTarget.INTERNET_PANEL -> if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_INTERNET_CONNECTIVITY else Settings.ACTION_WIRELESS_SETTINGS
            SystemTarget.VOLUME_PANEL -> if (Build.VERSION.SDK_INT >= 29) Settings.Panel.ACTION_VOLUME else Settings.ACTION_SOUND_SETTINGS
            SystemTarget.WALLPAPER -> Intent.ACTION_SET_WALLPAPER
            SystemTarget.KEYBOARD -> Settings.ACTION_INPUT_METHOD_SETTINGS
            SystemTarget.USAGE -> Settings.ACTION_USAGE_ACCESS_SETTINGS
            SystemTarget.NIGHT_LIGHT -> Settings.ACTION_NIGHT_DISPLAY_SETTINGS
            SystemTarget.MOBILE_NETWORK -> Settings.ACTION_NETWORK_OPERATOR_SETTINGS
            SystemTarget.SECURITY_UPDATE -> "android.settings.SYSTEM_UPDATE_SETTINGS"
            SystemTarget.VPN -> Settings.ACTION_VPN_SETTINGS
            SystemTarget.PRINTING -> Settings.ACTION_PRINT_SETTINGS
        }
        val intent = Intent(action)
        if (target == SystemTarget.NOTIFICATIONS && Build.VERSION.SDK_INT < 33) intent.action = Settings.ACTION_SETTINGS
        try { start(intent) } catch (_: Throwable) {
            try { start(Intent(if (target == SystemTarget.HOTSPOT) Settings.ACTION_WIRELESS_SETTINGS else Settings.ACTION_SETTINGS)) } catch (_: Throwable) {}
        }
    }

    private fun start(intent: Intent) {
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val h = host
        if (h != null) h.start(intent) else ctx.startActivity(intent)
    }

    private fun notificationAccess(): Boolean =
        android.provider.Settings.Secure.getString(ctx.contentResolver, "enabled_notification_listeners")?.contains(ctx.packageName) == true

    override fun hasPermission(kind: PermissionKind): Boolean = when (kind) {
        PermissionKind.NOTIFICATIONS -> notificationAccess()
        PermissionKind.CALENDAR -> granted(Manifest.permission.READ_CALENDAR)
        PermissionKind.CONTACTS -> granted(Manifest.permission.READ_CONTACTS)
        PermissionKind.WRITE_SETTINGS -> Settings.System.canWrite(ctx)
        PermissionKind.DND -> ctx.getSystemService(NotificationManager::class.java).isNotificationPolicyAccessGranted
        PermissionKind.HOME_ROLE -> isDefaultHome() == true
        PermissionKind.MICROPHONE -> granted(Manifest.permission.RECORD_AUDIO)
    }

    private fun granted(p: String) = ContextCompat.checkSelfPermission(ctx, p) == PackageManager.PERMISSION_GRANTED

    override fun requestPermission(kind: PermissionKind) {
        val pkg = Uri.parse("package:" + ctx.packageName)
        when (kind) {
            PermissionKind.NOTIFICATIONS -> start(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            PermissionKind.CALENDAR -> host?.requestRuntime(Manifest.permission.READ_CALENDAR) { _permissionChanges.value++ }
            PermissionKind.CONTACTS -> host?.requestRuntime(Manifest.permission.READ_CONTACTS) { _permissionChanges.value++ }
            PermissionKind.MICROPHONE -> host?.requestRuntime(Manifest.permission.RECORD_AUDIO) { _permissionChanges.value++ }
            PermissionKind.WRITE_SETTINGS -> start(Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, pkg))
            PermissionKind.DND -> start(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS))
            PermissionKind.HOME_ROLE -> requestHomeRole()
        }
    }

    // ---- Default Home --------------------------------------------------------------------

    private fun homeResolve() = pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), PackageManager.MATCH_DEFAULT_ONLY)

    override fun isDefaultHome(): Boolean? = homeResolve()?.activityInfo?.packageName == ctx.packageName

    override fun currentHomeLabel(): String {
        val r = homeResolve() ?: return "Not set"
        if (r.activityInfo.packageName == "android") return "No default chosen"
        return if (r.activityInfo.packageName == ctx.packageName) "Rovian" else r.loadLabel(pm).toString()
    }

    override fun openHomeSettings() {
        try { start(Intent(Settings.ACTION_HOME_SETTINGS)) } catch (_: Throwable) { start(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)) }
    }

    override fun requestHomeRole() {
        // The "make this your Home app" prompt exists from Android 10; on 8 and 9 the Home app settings do the job.
        if (Build.VERSION.SDK_INT < 29) { openHomeSettings(); return }
        val rm = ctx.getSystemService(RoleManager::class.java)
        if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) host?.requestRole(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
            ?: openHomeSettings()
        else openHomeSettings()
    }

    // ---- Search, voice ---------------------------------------------------------------------

    override fun webSearch(query: String) {
        try { start(Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, query)) } catch (_: Throwable) {
            start(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(query))))
        }
    }

    override fun startVoice(onResult: (String) -> Unit) { host?.voice(onResult) }

    // ---- Wallpaper and depth ---------------------------------------------------------------

    override fun pickImage(onPicked: (ImageBitmap?) -> Unit) {
        host?.pickImage { uri ->
            if (uri == null) { onPicked(null); return@pickImage }
            scope.launch(Dispatchers.IO) {
                val bmp = decode(uri, 2400)
                withContext(Dispatchers.Main) { onPicked(bmp?.asImageBitmap()) }
            }
        } ?: onPicked(null)
    }

    fun decode(uri: Uri, max: Int): Bitmap? = if (Build.VERSION.SDK_INT < 28) decodeLegacy(uri, max) else try {
        val src = android.graphics.ImageDecoder.createSource(ctx.contentResolver, uri)
        android.graphics.ImageDecoder.decodeBitmap(src) { d, info, _ ->
            val s = info.size
            val scale = (max.toFloat() / maxOf(s.width, s.height)).coerceAtMost(1f)
            d.setTargetSize((s.width * scale).toInt().coerceAtLeast(1), (s.height * scale).toInt().coerceAtLeast(1))
            d.allocator = android.graphics.ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } catch (_: Throwable) { null }

    /** Android 8: read the size first, decode at the nearest power-of-two below [max], then scale to fit, upright. */
    private fun decodeLegacy(uri: Uri, max: Int): Bitmap? = try {
        val cr = ctx.contentResolver
        val bounds = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        cr.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, bounds) }
        val w = bounds.outWidth; val h = bounds.outHeight
        if (w <= 0 || h <= 0) null else {
            var sample = 1
            while (maxOf(w, h) / (sample * 2) >= max) sample *= 2
            val opts = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }
            val raw = cr.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
            raw?.let { b ->
                val rotation = try {
                    cr.openInputStream(uri)?.use { exifRotation(it) } ?: 0
                } catch (_: Throwable) { 0 }
                val scale = (max.toFloat() / maxOf(b.width, b.height)).coerceAtMost(1f)
                val m = android.graphics.Matrix().apply { postScale(scale, scale); if (rotation != 0) postRotate(rotation.toFloat()) }
                if (scale == 1f && rotation == 0) b else Bitmap.createBitmap(b, 0, 0, b.width, b.height, m, true)
            }
        }
    } catch (_: Throwable) { null }

    /** Camera photos carry their rotation in EXIF; ImageDecoder applies it, BitmapFactory does not. */
    private fun exifRotation(input: java.io.InputStream): Int = when (
        android.media.ExifInterface(input).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, android.media.ExifInterface.ORIENTATION_NORMAL)) {
        android.media.ExifInterface.ORIENTATION_ROTATE_90 -> 90
        android.media.ExifInterface.ORIENTATION_ROTATE_180 -> 180
        android.media.ExifInterface.ORIENTATION_ROTATE_270 -> 270
        else -> 0
    }

    override fun saveWallpaper(image: ImageBitmap?, name: String) {
        val f = File(ctx.filesDir, "wallpaper-$name.png")
        if (image == null) { f.delete(); return }
        try {
            f.outputStream().use { image.asAndroidBitmap().compress(if (name.endsWith("subject")) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG, 92, it) }
        } catch (_: Throwable) {}
    }

    override fun loadWallpaper(name: String): ImageBitmap? {
        val f = File(ctx.filesDir, "wallpaper-$name.png")
        if (!f.exists()) return null
        return try { android.graphics.BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() } catch (_: Throwable) { null }
    }

    override fun downscale(image: ImageBitmap, width: Int): ImageBitmap {
        val b = image.asAndroidBitmap()
        val h = (b.height * width.toFloat() / b.width).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(b, width, h, true).asImageBitmap()
    }

    override val canSetSystemWallpaper: Boolean get() = true

    override fun setSystemWallpaper(image: ImageBitmap, home: Boolean, lock: Boolean): Boolean = try {
        val flags = (if (home) WallpaperManager.FLAG_SYSTEM else 0) or (if (lock) WallpaperManager.FLAG_LOCK else 0)
        WallpaperManager.getInstance(ctx).setBitmap(image.asAndroidBitmap(), null, true, flags); true
    } catch (_: Throwable) { false }

    override suspend fun segmentSubject(image: ImageBitmap): ImageBitmap? = suspendCancellableCoroutine { cont ->
        try {
            val seg = SubjectSegmentation.getClient(SubjectSegmenterOptions.Builder().enableForegroundBitmap().build())
            seg.process(InputImage.fromBitmap(image.asAndroidBitmap(), 0))
                .addOnSuccessListener { r -> cont.resume(r.foregroundBitmap?.asImageBitmap()) }
                .addOnFailureListener { cont.resume(null) }
        } catch (_: Throwable) { cont.resume(null) }
    }

    // ---- Intelligence (on-device ML Kit) --------------------------------------------------

    override suspend fun labelImage(image: ImageBitmap): List<Pair<String, Float>> = suspendCancellableCoroutine { cont ->
        try {
            ImageLabeling.getClient(ImageLabelerOptions.Builder().setConfidenceThreshold(0.55f).build())
                .process(InputImage.fromBitmap(image.asAndroidBitmap(), 0))
                .addOnSuccessListener { labels -> cont.resume(labels.map { it.text to it.confidence }) }
                .addOnFailureListener { cont.resume(emptyList()) }
        } catch (_: Throwable) { cont.resume(emptyList()) }
    }

    override suspend fun recognizeText(image: ImageBitmap): String = suspendCancellableCoroutine { cont ->
        try {
            TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
                .process(InputImage.fromBitmap(image.asAndroidBitmap(), 0))
                .addOnSuccessListener { t -> cont.resume(t.text) }
                .addOnFailureListener { cont.resume("") }
        } catch (_: Throwable) { cont.resume("") }
    }

    override suspend fun smartReplies(messages: List<String>): List<String> = suspendCancellableCoroutine { cont ->
        try {
            val now = System.currentTimeMillis()
            val conv = messages.mapIndexed { i, m -> TextMessage.createForRemoteUser(m, now - (messages.size - i) * 1000L, "them") }
            SmartReply.getClient().suggestReplies(conv)
                .addOnSuccessListener { r -> cont.resume(if (r.status == SmartReplySuggestionResult.STATUS_SUCCESS) r.suggestions.map { it.text } else emptyList()) }
                .addOnFailureListener { cont.resume(emptyList()) }
        } catch (_: Throwable) { cont.resume(emptyList()) }
    }

    override suspend fun replyToNotification(key: String, text: String): Boolean = NotificationListener.instance?.reply(key, text) ?: false

    override fun runNotificationAction(key: String, action: String) {
        val s = NotificationListener.sbn(key) ?: return
        val idx = action.substringBefore(":").toIntOrNull() ?: return
        try { s.notification.actions?.getOrNull(idx)?.actionIntent?.send() } catch (_: Throwable) {}
    }

    override fun addCalendarEvent(title: String, startMs: Long, endMs: Long, location: String?) {
        start(Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)
            .putExtra(CalendarContract.Events.TITLE, title)
            .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMs)
            .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, endMs)
            .apply { if (location != null) putExtra(CalendarContract.Events.EVENT_LOCATION, location) })
    }

    override fun openMaps(query: String, navigate: Boolean) {
        val uri = if (navigate) Uri.parse("google.navigation:q=" + Uri.encode(query)) else Uri.parse("geo:0,0?q=" + Uri.encode(query))
        try { start(Intent(Intent.ACTION_VIEW, uri)) } catch (_: Throwable) {
            start(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=" + Uri.encode(query))))
        }
    }

    override fun openUrl(url: String) { try { start(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Throwable) {} }
    override fun dial(number: String) = start(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + number.filter { it.isDigit() || it == '+' })))

    override fun editImage(image: ImageBitmap) {
        try {
            val f = File(ctx.cacheDir, "shared").apply { mkdirs() }.let { File(it, "edit.jpg") }
            f.outputStream().use { image.asAndroidBitmap().compress(Bitmap.CompressFormat.JPEG, 95, it) }
            val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)
            start(Intent.createChooser(Intent(Intent.ACTION_EDIT).setDataAndType(uri, "image/jpeg").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION), "Edit with"))
        } catch (_: Throwable) {}
    }

    // ---- Hosted widgets ------------------------------------------------------------------

    val widgetHost by lazy { AppWidgetHost(ctx, 0x524F56) }
    private val widgetManager by lazy { AppWidgetManager.getInstance(ctx) }
    override val supportsHostedWidgets: Boolean = true

    override fun pickHostedWidget(onBound: (Int) -> Unit) {
        val id = widgetHost.allocateAppWidgetId()
        host?.pickWidget(id) { ok -> if (ok) onBound(id) else widgetHost.deleteAppWidgetId(id) } ?: widgetHost.deleteAppWidgetId(id)
    }

    override fun removeHostedWidget(id: Int) { try { widgetHost.deleteAppWidgetId(id) } catch (_: Throwable) {} }

    @Composable
    override fun HostedWidget(id: Int, modifier: Modifier) {
        AndroidView(factory = { c ->
            val info = widgetManager.getAppWidgetInfo(id)
            if (info == null) FrameLayout(c) else widgetHost.createView(c, id, info).apply { setPadding(0, 0, 0, 0) }
        }, modifier = modifier)
    }

    // ---- EXO -----------------------------------------------------------------------------

    override fun exoCapabilities(): List<ExoCapability> = registeredCapabilities() +
        RovianApps.all.filter { a -> try { pm.getPackageInfo(a.packageName, 0); true } catch (_: Throwable) { false } }
            .flatMap { builtinActions(it) }.filter { it.builtin != "open" }

    private fun registeredCapabilities(): List<ExoCapability> = try {
        pm.queryIntentActivities(Intent(EXO_ACTION), PackageManager.GET_META_DATA).map { r ->
            val md = r.activityInfo.metaData
            ExoCapability(
                packageName = r.activityInfo.packageName,
                appLabel = r.activityInfo.applicationInfo.loadLabel(pm).toString(),
                capability = md?.getString("com.rovian.exo.capability") ?: "open",
                label = md?.getString("com.rovian.exo.label") ?: r.loadLabel(pm).toString(),
                action = r.activityInfo.name,
            )
        }
    } catch (_: Throwable) { emptyList() }

    /**
     * Rovian apps, found by package name so an app installed from GitHub, a file or Soreno all show. Each lists what
     * it registered with EXO, plus the actions EXO knows from its own public intents.
     */
    override fun rovianApps(): List<InstalledRovianApp> {
        val registered = registeredCapabilities()
        return RovianApps.all.mapNotNull { app ->
            val info = try { pm.getPackageInfo(app.packageName, 0) } catch (_: Throwable) { null } ?: return@mapNotNull null
            if (info.applicationInfo?.enabled == false) return@mapNotNull null
            val installer = try {
                if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(app.packageName).installingPackageName
                else @Suppress("DEPRECATION") pm.getInstallerPackageName(app.packageName)
            } catch (_: Throwable) { null }
            val source = when (installer) {
                "com.rovian.soreno" -> InstallSource.SORENO
                ctx.packageName -> InstallSource.FORMA
                "com.android.vending" -> InstallSource.PLAY
                null, "com.google.android.packageinstaller", "com.android.packageinstaller", "com.android.shell" -> InstallSource.FILE
                else -> if (installer.contains("packageinstaller")) InstallSource.FILE else InstallSource.OTHER
            }
            val mine = registered.filter { it.packageName == app.packageName }
            InstalledRovianApp(app, info.versionName ?: "", source, mine.isNotEmpty(), mine + builtinActions(app))
        }
    }

    /** What EXO can do in an app through the intents the app already accepts (checked against its manifest). */
    private fun builtinActions(app: RovianApp): List<ExoCapability> {
        fun cap(id: String, label: String) = ExoCapability(app.packageName, app.name, id, label, "", builtin = id)
        val list = mutableListOf(cap("open", "Open"))
        fun accepts(i: Intent) = try { pm.queryIntentActivities(i.setPackage(app.packageName), 0).isNotEmpty() } catch (_: Throwable) { false }
        if (accepts(Intent(Intent.ACTION_VIEW, Uri.parse("https://rovian.app")))) list += cap("open-page", "Open a page")
        if (accepts(Intent(Intent.ACTION_WEB_SEARCH))) list += cap("search", "Search the web")
        if (app.id == "defender" && accepts(Intent(Intent.ACTION_SEND).setType("text/plain"))) list += cap("check", "Check a link")
        if (app.id == "defender") list += cap("privacy", "Privacy and calls")
        if (app.id == "soreno") list += cap("updates", "Check for updates")
        return list
    }

    override fun invokeCapability(cap: ExoCapability, payload: String?) {
        if (cap.builtin != null) { invokeBuiltin(cap, payload); return }
        try {
            start(Intent(EXO_ACTION).setComponent(ComponentName(cap.packageName, cap.action))
                .putExtra("com.rovian.exo.extra.CAPABILITY", cap.capability)
                .apply { if (payload != null) putExtra("com.rovian.exo.extra.PAYLOAD", payload) })
        } catch (_: Throwable) {}
    }

    private fun invokeBuiltin(cap: ExoCapability, payload: String?) {
        val p = cap.packageName
        val i: Intent? = when (cap.builtin) {
            "open", "updates" -> pm.getLaunchIntentForPackage(p)
            "privacy" -> pm.getLaunchIntentForPackage(p)?.putExtra("tab", "privacy")
            "open-page" -> Intent(Intent.ACTION_VIEW, Uri.parse(payload?.let { if (it.startsWith("http")) it else "https://$it" } ?: "https://www.google.com")).setPackage(p)
            "search" -> Intent(Intent.ACTION_WEB_SEARCH).putExtra(android.app.SearchManager.QUERY, payload ?: "").setPackage(p)
            "check" -> if (payload.isNullOrBlank()) pm.getLaunchIntentForPackage(p) else Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, payload).setPackage(p)
            else -> null
        }
        try { if (i != null) start(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Throwable) {}
    }

    override fun publishTheme(json: String) {
        try {
            File(ctx.filesDir, "exo-theme.json").writeText(json)
            ctx.contentResolver.notifyChange(ThemeProvider.URI, null)
        } catch (_: Throwable) {}
    }

    // ---- Sharing --------------------------------------------------------------------------

    override fun shareText(subject: String, text: String) {
        start(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, subject).putExtra(Intent.EXTRA_TEXT, text), subject))
    }

    override fun clipboardText(): String? = try {
        ctx.getSystemService(ClipboardManager::class.java).primaryClip?.getItemAt(0)?.coerceToText(ctx)?.toString()
    } catch (_: Throwable) { null }

    override fun setLightSystemBars(light: Boolean) {
        val a = host as? android.app.Activity ?: return
        a.runOnUiThread {
            val c = androidx.core.view.WindowCompat.getInsetsController(a.window, a.window.decorView)
            c.isAppearanceLightStatusBars = light
            c.isAppearanceLightNavigationBars = light
        }
    }

    override val liveBlur: Boolean get() = Build.VERSION.SDK_INT >= 31

    override suspend fun systemWallpaper(): ImageBitmap? =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { GlassAndroid.readWallpaper(ctx)?.asImageBitmap() }
    override fun systemWallpaperColor(): Long? = GlassAndroid.wallpaperColor(ctx)
    override suspend fun captureScreen(scale: Int): ImageBitmap? =
        (host as? android.app.Activity)?.window?.let { GlassAndroid.capture(it, scale)?.asImageBitmap() }

    override val tablet: Boolean get() = ctx.resources.configuration.smallestScreenWidthDp >= 600
    override val androidSdk: Int get() = Build.VERSION.SDK_INT

    // ---------------------------------------------------------------- apps from GitHub (Soreno comes with Forma)

    override val canInstallApps: Boolean get() = true

    override val unmeteredNetwork: Boolean get() = runCatching {
        val cm = ctx.getSystemService(android.net.ConnectivityManager::class.java)
        cm.activeNetwork != null && !cm.isActiveNetworkMetered
    }.getOrDefault(false)

    override suspend fun downloadApp(app: GitHubApp, report: (GetState) -> Unit): Boolean =
        GitHubInstaller.download(ctx, app, report)

    override suspend fun installApp(app: GitHubApp, report: (GetState) -> Unit) =
        GitHubInstaller.install(ctx, app, report)

    override fun systemReducedMotion(): Boolean =
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    override fun capabilityNotes(): List<Pair<String, String>> = listOf(
        "Works fully" to "Home screen, App Library, folders, widgets, themes, icons, wallpapers and Depth, search, settings routes, profiles, flashlight and volume.",
        "Needs your permission" to "Notifications and media (Notification access), calendar and contacts, brightness and rotation (Modify system settings), Do Not Disturb.",
        "Opens Android's own panel" to "Wi-Fi, mobile data, Bluetooth, airplane mode, location, hotspot, NFC and dark mode. Android doesn't allow other apps to switch these.",
        "Needs Samsung or system access" to "Replacing the lock screen, the notification shade and status bar, the Recents screen, screen recording, and changing icons inside other apps.",
        "Separate service" to "Rovian Account, EXO Sync and Handoff run through the EXO services when installed.",
    )

    companion object {
        const val EXO_ACTION = "com.rovian.exo.action.CAPABILITY"
    }
}
