package com.rovian.forma.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.graphics.toComposeImageBitmap
import com.rovian.forma.model.AppCategory
import com.rovian.forma.model.AppInfo
import com.rovian.forma.model.BatteryState
import com.rovian.forma.model.CalendarEvent
import com.rovian.forma.model.ControlKind
import com.rovian.forma.model.ControlTile
import com.rovian.forma.model.ExoCapability
import com.rovian.forma.model.FormaNotification
import com.rovian.forma.model.LaunchMode
import com.rovian.forma.model.MediaAction
import com.rovian.forma.model.MediaState
import com.rovian.forma.model.PermissionKind
import com.rovian.forma.model.PlatformKind
import com.rovian.forma.model.SystemTarget
import com.rovian.forma.platform.FormaPlatform
import com.rovian.forma.platform.IconLayers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.awt.RenderingHints
import java.awt.Toolkit
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import java.awt.image.BufferedImage
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import javax.imageio.ImageIO
import javax.swing.SwingUtilities
import javax.swing.filechooser.FileSystemView

/**
 * Windows implementation. Rovian runs as a desktop experience alongside Explorer: it lists the
 * Start menu, launches apps, routes to ms-settings pages, and adapts the same design system to
 * mouse and keyboard. Phone-only features report themselves as unavailable.
 */
class DesktopPlatform : FormaPlatform {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val isWindows = System.getProperty("os.name").lowercase().contains("win")
    private val dataDir = File(System.getProperty("user.home"), ".rovian-forma").apply { mkdirs() }

    override val kind = if (isWindows) PlatformKind.WINDOWS else PlatformKind.OTHER
    override val deviceName: String = try { java.net.InetAddress.getLocalHost().hostName } catch (_: Throwable) { "This PC" }

    // ---- Apps -------------------------------------------------------------------------------

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    override val apps: StateFlow<List<AppInfo>> = _apps
    private val files = ConcurrentHashMap<String, File>()
    private val icons = ConcurrentHashMap<String, IconLayers>()

    init {
        refreshApps()
        scope.launch { while (true) { readBattery(); delay(120_000) } }
    }

    private fun startMenuDirs(): List<File> = if (isWindows) listOfNotNull(
        System.getenv("ProgramData")?.let { File(it, "Microsoft\\Windows\\Start Menu\\Programs") },
        System.getenv("APPDATA")?.let { File(it, "Microsoft\\Windows\\Start Menu\\Programs") },
    ) else listOf(File("/usr/share/applications"), File(System.getProperty("user.home"), ".local/share/applications"), File("/Applications"))

    override fun refreshApps() {
        scope.launch {
            val found = LinkedHashMap<String, AppInfo>()
            startMenuDirs().filter { it.exists() }.forEach { dir ->
                dir.walkTopDown().maxDepth(4).filter { f ->
                    val n = f.name.lowercase()
                    f.isFile && (n.endsWith(".lnk") || n.endsWith(".url") || n.endsWith(".desktop")) || (n.endsWith(".app") && f.isDirectory)
                }.forEach { f ->
                    val label = f.nameWithoutExtension
                    val low = label.lowercase()
                    if (low.contains("uninstall") || low.contains("readme") || low.contains("help") || low.contains("documentation")) return@forEach
                    val key = f.absolutePath
                    if (found.values.none { it.label.equals(label, true) }) {
                        found[key] = AppInfo(key, label, label, category(low), isSystem = f.absolutePath.contains("Windows Tools") || f.absolutePath.contains("Accessibility"))
                        files[key] = f
                    }
                }
            }
            _apps.value = found.values.sortedBy { it.label.lowercase() }
        }
    }

    private fun category(l: String) = when {
        listOf("word", "excel", "powerpoint", "onenote", "outlook", "notion", "office", "teams", "slack").any { l.contains(it) } -> AppCategory.PRODUCTIVITY
        listOf("chrome", "edge", "firefox", "brave", "opera").any { l.contains(it) } -> AppCategory.TOOLS
        listOf("steam", "xbox", "epic", "game", "riot", "battle.net").any { l.contains(it) } -> AppCategory.GAMES
        listOf("spotify", "vlc", "media", "music", "netflix", "photos").any { l.contains(it) } -> AppCategory.MEDIA
        listOf("whatsapp", "discord", "telegram", "zoom", "skype").any { l.contains(it) } -> AppCategory.COMMUNICATION
        listOf("visual studio", "code", "android studio", "intellij", "git", "terminal", "powershell", "python").any { l.contains(it) } -> AppCategory.TOOLS
        listOf("settings", "control panel", "task manager", "windows").any { l.contains(it) } -> AppCategory.SYSTEM
        else -> AppCategory.OTHER
    }

    override fun cachedIcon(app: AppInfo): IconLayers? = icons[app.key]

    override fun icon(app: AppInfo): IconLayers? {
        icons[app.key]?.let { return it }
        val f = files[app.key] ?: return null
        return try {
            val img = FileSystemView.getFileSystemView().getSystemIcon(f, 128, 128) ?: return null
            val bi = BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB)
            val g = bi.createGraphics()
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC)
            // put the icon on a soft plate so small Windows icons read like app tiles
            g.color = java.awt.Color(240, 242, 246); g.fillRect(0, 0, 128, 128)
            g.drawImage(img.let { (it as? javax.swing.ImageIcon)?.image ?: iconToImage(it) }, 20, 20, 88, 88, null)
            g.dispose()
            val layers = IconLayers(full = bi.toComposeImageBitmap(), dominant = dominant(bi))
            icons[app.key] = layers; layers
        } catch (_: Throwable) { null }
    }

    private fun iconToImage(icon: javax.swing.Icon): java.awt.Image {
        val bi = BufferedImage(icon.iconWidth.coerceAtLeast(1), icon.iconHeight.coerceAtLeast(1), BufferedImage.TYPE_INT_ARGB)
        val g = bi.createGraphics(); icon.paintIcon(null, g, 0, 0); g.dispose(); return bi
    }

    private fun dominant(bi: BufferedImage): Long {
        var r = 0L; var gg = 0L; var b = 0L; var n = 0
        for (x in 24 until 104 step 8) for (y in 24 until 104 step 8) {
            val px = bi.getRGB(x, y); if ((px ushr 24) < 40) continue
            val pr = (px shr 16) and 0xFF; val pg = (px shr 8) and 0xFF; val pb = px and 0xFF
            if (pr > 230 && pg > 230 && pb > 230) continue
            r += pr; gg += pg; b += pb; n++
        }
        if (n == 0) return 0xFF7A8090
        return 0xFF000000 or ((r / n) shl 16) or ((gg / n) shl 8) or (b / n)
    }

    override fun launch(app: AppInfo, mode: LaunchMode) {
        val f = files[app.key] ?: return
        open(f.absolutePath)
    }

    private fun open(target: String) {
        scope.launch {
            try {
                if (isWindows) ProcessBuilder("cmd", "/c", "start", "\"\"", "\"$target\"").start()
                else if (Desktop.isDesktopSupported()) Desktop.getDesktop().open(File(target))
            } catch (_: Throwable) {}
        }
    }

    private fun browse(uri: String) {
        scope.launch {
            try {
                if (isWindows) ProcessBuilder("cmd", "/c", "start", "\"\"", uri).start()
                else if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI(uri))
            } catch (_: Throwable) {}
        }
    }

    override fun launchPair(first: AppInfo, second: AppInfo) { launch(first); launch(second) }
    override fun openAppInfo(app: AppInfo) { if (isWindows) browse("ms-settings:appsfeatures") }
    override fun uninstall(app: AppInfo) { if (isWindows) browse("ms-settings:appsfeatures") }

    // ---- Storage -----------------------------------------------------------------------------

    override fun read(key: String): String? = File(dataDir, "$key.json").takeIf { it.exists() }?.readText()
    override fun write(key: String, value: String) { try { File(dataDir, "$key.json").writeText(value) } catch (_: Throwable) {} }

    // ---- Live data ---------------------------------------------------------------------------

    private val _battery = MutableStateFlow(BatteryState())
    override val battery: StateFlow<BatteryState> = _battery
    override val notifications: StateFlow<List<FormaNotification>> = MutableStateFlow(emptyList())
    override val media: StateFlow<MediaState?> = MutableStateFlow(null)
    override fun mediaAction(action: MediaAction) {}

    private fun powershell(cmd: String): String? = try {
        val p = ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-Command", cmd).redirectErrorStream(true).start()
        val out = p.inputStream.bufferedReader().readText().trim()
        p.waitFor(); out
    } catch (_: Throwable) { null }

    private fun readBattery() {
        if (!isWindows) return
        val out = powershell("\$b=Get-CimInstance Win32_Battery; if(\$b){\"\$(\$b.EstimatedChargeRemaining),\$(\$b.BatteryStatus)\"}") ?: return
        val parts = out.split(",")
        val level = parts.getOrNull(0)?.trim()?.toIntOrNull() ?: -1
        val status = parts.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
        _battery.value = BatteryState(level, status == 2 || status in 6..9)
    }

    override suspend fun calendarEvents(days: Int): List<CalendarEvent> = emptyList()

    override suspend fun httpGet(url: String): String? = withContext(Dispatchers.IO) {
        try {
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 8000; c.readTimeout = 10000
            c.setRequestProperty("User-Agent", "Mozilla/5.0 (Windows NT 10.0) RovianForma/1.0")
            if (c.responseCode in 200..299) c.inputStream.bufferedReader().use { it.readText() } else null
        } catch (_: Throwable) { null }
    }

    override fun tilt(): Flow<Offset> = flowOf(Offset.Zero)

    // ---- Control Centre ----------------------------------------------------------------------

    private val _controlChanges = MutableStateFlow(0)
    override val controlChanges: StateFlow<Int> = _controlChanges
    @Volatile private var brightness: Float? = null

    override fun controlTiles(): List<ControlTile> {
        if (brightness == null && isWindows) scope.launch {
            powershell("(Get-CimInstance -Namespace root/WMI -ClassName WmiMonitorBrightness).CurrentBrightness")?.trim()?.toIntOrNull()?.let { brightness = it / 100f; _controlChanges.value++ }
        }
        val panel = ControlKind.SYSTEM_PANEL
        return listOf(
            ControlTile("wifi", "Wi-Fi", "wifi", null, panel),
            ControlTile("bluetooth", "Bluetooth", "bluetooth", null, panel),
            ControlTile("airplane", "Airplane", "airplane", null, panel),
            ControlTile("saver", "Energy saver", "saver", _battery.value.powerSave, panel),
            ControlTile("dnd", "Do not disturb", "dnd", null, panel),
            ControlTile("night", "Night light", "night", null, panel),
            ControlTile("dark", "Dark mode", "dark", null, panel),
            ControlTile("location", "Location", "location", null, panel),
            ControlTile("hotspot", "Hotspot", "hotspot", null, panel),
            ControlTile("cast", "Cast", "cast", null, panel),
            ControlTile("vpn", "VPN", "vpn", null, panel),
            ControlTile("devices", "Devices", "devices", null, panel),
            ControlTile("brightness", "Brightness", "brightness", null, if (brightness != null) ControlKind.DIRECT else ControlKind.UNAVAILABLE, level = brightness ?: 0.5f),
            ControlTile("volume", "Volume", "volume", null, panel, level = 0.5f),
        )
    }

    override fun toggleControl(id: String) {
        val uri = when (id.removeSuffix(":settings")) {
            "wifi" -> "ms-settings:network-wifi"; "bluetooth", "devices" -> "ms-settings:bluetooth"
            "airplane" -> "ms-settings:network-airplanemode"; "saver" -> "ms-settings:batterysaver"
            "dnd" -> "ms-settings:notifications"; "night" -> "ms-settings:nightlight"; "dark" -> "ms-settings:colors"
            "location" -> "ms-settings:privacy-location"; "hotspot" -> "ms-settings:network-mobilehotspot"
            "cast" -> "ms-settings:project"; "vpn" -> "ms-settings:network-vpn"; "volume" -> "ms-settings:sound"
            else -> "ms-settings:"
        }
        if (isWindows) browse(uri)
    }

    override fun setLevel(id: String, value: Float) {
        if (id == "brightness" && isWindows) {
            brightness = value
            scope.launch { powershell("(Get-WmiObject -Namespace root/WMI -Class WmiMonitorBrightnessMethods).WmiSetBrightness(1, ${(value * 100).toInt()})") }
        } else if (id == "volume" && isWindows) browse("ms-settings:sound")
    }

    // ---- System routes -------------------------------------------------------------------------

    override fun openSystem(target: SystemTarget) {
        if (!isWindows) return
        browse(when (target) {
            SystemTarget.WIFI, SystemTarget.INTERNET_PANEL -> "ms-settings:network-wifi"
            SystemTarget.BLUETOOTH -> "ms-settings:bluetooth"
            SystemTarget.DISPLAY -> "ms-settings:display"
            SystemTarget.SOUND, SystemTarget.VOLUME_PANEL -> "ms-settings:sound"
            SystemTarget.NOTIFICATIONS, SystemTarget.DND -> "ms-settings:notifications"
            SystemTarget.APPS, SystemTarget.HOME_APP -> "ms-settings:appsfeatures"
            SystemTarget.DEFAULT_APPS -> "ms-settings:defaultapps"
            SystemTarget.BATTERY, SystemTarget.BATTERY_SAVER -> "ms-settings:batterysaver"
            SystemTarget.STORAGE -> "ms-settings:storagesense"
            SystemTarget.PRIVACY -> "ms-settings:privacy"
            SystemTarget.SECURITY -> "windowsdefender:"
            SystemTarget.LOCATION -> "ms-settings:privacy-location"
            SystemTarget.ACCESSIBILITY -> "ms-settings:easeofaccess"
            SystemTarget.ACCOUNTS -> "ms-settings:yourinfo"
            SystemTarget.ABOUT -> "ms-settings:about"
            SystemTarget.DEVELOPER -> "ms-settings:developers"
            SystemTarget.DATE_TIME -> "ms-settings:dateandtime"
            SystemTarget.LANGUAGE -> "ms-settings:regionlanguage"
            SystemTarget.AIRPLANE -> "ms-settings:network-airplanemode"
            SystemTarget.DATA_USAGE, SystemTarget.MOBILE_NETWORK -> "ms-settings:datausage"
            SystemTarget.HOTSPOT -> "ms-settings:network-mobilehotspot"
            SystemTarget.CAST -> "ms-settings:project"
            SystemTarget.WALLPAPER -> "ms-settings:personalization-background"
            SystemTarget.KEYBOARD -> "ms-settings:typing"
            SystemTarget.NIGHT_LIGHT -> "ms-settings:nightlight"
            SystemTarget.SECURITY_UPDATE -> "ms-settings:windowsupdate"
            SystemTarget.VPN -> "ms-settings:network-vpn"
            SystemTarget.PRINTING -> "ms-settings:printers"
            SystemTarget.USAGE -> "ms-settings:privacy-activityhistory"
            SystemTarget.NFC -> "ms-settings:network"
            else -> "ms-settings:"
        })
    }

    override fun hasPermission(kind: PermissionKind): Boolean = kind != PermissionKind.HOME_ROLE && kind != PermissionKind.NOTIFICATIONS && kind != PermissionKind.CALENDAR && kind != PermissionKind.CONTACTS
    override fun requestPermission(kind: PermissionKind) {}
    override val permissionChanges: StateFlow<Int> = MutableStateFlow(0)
    override fun isDefaultHome(): Boolean? = null
    override fun currentHomeLabel(): String = if (isWindows) "Rovian with Windows desktop" else "Rovian desktop"
    override fun openHomeSettings() { if (isWindows) browse("ms-settings:personalization") }
    override fun requestHomeRole() {}

    override fun webSearch(query: String) = browse("https://www.google.com/search?q=" + URLEncoder.encode(query, "UTF-8"))
    override fun startVoice(onResult: (String) -> Unit) { if (isWindows) browse("ms-settings:speech") }

    // ---- Wallpaper ---------------------------------------------------------------------------

    override fun pickImage(onPicked: (ImageBitmap?) -> Unit) {
        SwingUtilities.invokeLater {
            val d = FileDialog(null as Frame?, "Choose a photo", FileDialog.LOAD)
            d.setFilenameFilter { _, name -> name.lowercase().let { it.endsWith(".png") || it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".bmp") } }
            d.isVisible = true
            val f = d.file?.let { File(d.directory, it) }
            scope.launch {
                val img = f?.let { try { ImageIO.read(it) } catch (_: Throwable) { null } }?.let { scaleTo(it, 2400) }
                onPicked(img?.toComposeImageBitmap())
            }
        }
    }

    private fun scaleTo(bi: BufferedImage, max: Int): BufferedImage {
        val s = (max.toFloat() / maxOf(bi.width, bi.height)).coerceAtMost(1f)
        if (s >= 1f) return bi
        val w = (bi.width * s).toInt().coerceAtLeast(1); val h = (bi.height * s).toInt().coerceAtLeast(1)
        val out = BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB)
        val g = out.createGraphics(); g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        g.drawImage(bi, 0, 0, w, h, null); g.dispose(); return out
    }

    override fun saveWallpaper(image: ImageBitmap?, name: String) {
        val f = File(dataDir, "wallpaper-$name.png")
        if (image == null) { f.delete(); return }
        try { ImageIO.write(image.toAwtImage(), "png", f) } catch (_: Throwable) {}
    }

    override fun loadWallpaper(name: String): ImageBitmap? = File(dataDir, "wallpaper-$name.png").takeIf { it.exists() }
        ?.let { try { ImageIO.read(it)?.toComposeImageBitmap() } catch (_: Throwable) { null } }

    override fun downscale(image: ImageBitmap, width: Int): ImageBitmap {
        val bi = image.toAwtImage()
        val h = (bi.height * width.toFloat() / bi.width).toInt().coerceAtLeast(1)
        val out = BufferedImage(width, h, BufferedImage.TYPE_INT_ARGB)
        val g = out.createGraphics(); g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR)
        g.drawImage(bi, 0, 0, width, h, null); g.dispose()
        return out.toComposeImageBitmap()
    }

    override fun setSystemWallpaper(image: ImageBitmap, home: Boolean, lock: Boolean): Boolean {
        if (!isWindows || !home) return false
        return try {
            val f = File(dataDir, "desktop-wallpaper.png"); ImageIO.write(image.toAwtImage(), "png", f)
            val path = f.absolutePath.replace("'", "''")
            powershell("Add-Type -TypeDefinition 'using System.Runtime.InteropServices; public class W { [DllImport(\"user32.dll\", CharSet=CharSet.Unicode)] public static extern int SystemParametersInfo(int a, int b, string c, int d); }'; [W]::SystemParametersInfo(20, 0, '$path', 3)")
            true
        } catch (_: Throwable) { false }
    }

    // ---- EXO ---------------------------------------------------------------------------------

    /** Rovian desktop apps register by dropping a JSON file in ~/.rovian/exo (documented contract). */
    override fun exoCapabilities(): List<ExoCapability> {
        val dir = File(System.getProperty("user.home"), ".rovian/exo")
        if (!dir.exists()) return emptyList()
        return dir.listFiles { f -> f.extension == "json" }?.mapNotNull { f ->
            try {
                val o = kotlinx.serialization.json.Json.parseToJsonElement(f.readText()) as kotlinx.serialization.json.JsonObject
                fun s(k: String) = (o[k] as? kotlinx.serialization.json.JsonPrimitive)?.content
                ExoCapability(s("package") ?: f.nameWithoutExtension, s("appLabel") ?: f.nameWithoutExtension, s("capability") ?: "open", s("label") ?: f.nameWithoutExtension, s("command") ?: return@mapNotNull null)
            } catch (_: Throwable) { null }
        } ?: emptyList()
    }

    override fun invokeCapability(cap: ExoCapability, payload: String?) {
        scope.launch { try { ProcessBuilder(listOf("cmd", "/c", cap.action) + listOfNotNull(payload)).start() } catch (_: Throwable) {} }
    }

    override fun publishTheme(json: String) {
        try { File(System.getProperty("user.home"), ".rovian").apply { mkdirs() }.let { File(it, "theme.json").writeText(json) } } catch (_: Throwable) {}
    }

    override fun shareText(subject: String, text: String) {
        try { Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(text), null) } catch (_: Throwable) {}
    }

    override fun clipboardText(): String? = try { Toolkit.getDefaultToolkit().systemClipboard.getData(DataFlavor.stringFlavor) as? String } catch (_: Throwable) { null }
    override fun systemReducedMotion(): Boolean = false
    override fun openUrl(url: String) = browse(url)
    override fun openMaps(query: String, navigate: Boolean) = browse("https://www.google.com/maps/search/?api=1&query=" + URLEncoder.encode(query, "UTF-8"))

    override fun capabilityNotes(): List<Pair<String, String>> = listOf(
        "Works fully" to "Start menu apps, launching, themes, icons, wallpaper, search, writing tools, summaries, profiles and ms-settings routes.",
        "Direct on laptops" to "Screen brightness (through Windows' brightness service).",
        "Opens Windows Settings" to "Wi-Fi, Bluetooth, airplane mode, energy saver, night light, sound and notifications.",
        "Not on Windows yet" to "Phone notifications, media sessions and calendar need EXO Connect with your phone.",
        "Clipboard" to "Share copies text to the clipboard.",
    )
}
