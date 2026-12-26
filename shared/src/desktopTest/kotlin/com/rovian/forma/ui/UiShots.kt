package com.rovian.forma.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.Density
import com.rovian.forma.model.AppCategory
import com.rovian.forma.model.AppInfo
import com.rovian.forma.model.BatteryState
import com.rovian.forma.model.CalendarEvent
import com.rovian.forma.model.ControlKind
import com.rovian.forma.model.ControlTile
import com.rovian.forma.model.ExoCapability
import com.rovian.forma.model.FormaNotification
import com.rovian.forma.model.LaunchMode
import com.rovian.forma.model.Look
import com.rovian.forma.model.MediaAction
import com.rovian.forma.model.MediaState
import com.rovian.forma.model.PermissionKind
import com.rovian.forma.model.PlatformKind
import com.rovian.forma.model.RovianApps
import com.rovian.forma.model.SystemTarget
import com.rovian.forma.platform.FormaPlatform
import com.rovian.forma.platform.GetState
import com.rovian.forma.platform.GetStep
import com.rovian.forma.platform.GitHubApp
import com.rovian.forma.platform.IconLayers
import com.rovian.forma.state.FormaStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.emptyFlow
import org.jetbrains.skia.EncodedImageFormat
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Pictures of Forma's screens, rendered on the desktop JVM with a stand-in platform: Home, the App library and
 * its Rovian installer, the Control Centre, wallpaper setup, dark mode and a tablet. They land in
 * build/ui-shots for CI to publish. The stand-in's apps are ordinary app names with plain coloured icons.
 */
class UiShots {
    private val out = File("build/ui-shots").apply { mkdirs() }

    @Test
    fun screens() {
        shot("01-home", ShotSetup())
        shot("02-library", ShotSetup(open = Overlay.LIBRARY))
        shot("03-library-rovian", ShotSetup(open = Overlay.LIBRARY, tab = LibraryTab.ROVIAN, getting = "nude"))
        shot("04-control-centre", ShotSetup(open = Overlay.CONTROL))
        shot("05-wallpaper-setup", ShotSetup(onboarded = false))
        shot("06-home-dark", ShotSetup(dark = true))
        shot("07-control-centre-dark", ShotSetup(dark = true, open = Overlay.CONTROL))
        shot("08-home-rovian-wallpaper", ShotSetup(rovianWallpaper = true))
        shot("09-tablet-home", ShotSetup(tablet = true))
        assertTrue(out.listFiles()!!.count { it.extension == "png" } >= 9)
    }

    private data class ShotSetup(
        val dark: Boolean = false, val open: Overlay = Overlay.NONE, val tab: LibraryTab = LibraryTab.ALL,
        val onboarded: Boolean = true, val tablet: Boolean = false, val rovianWallpaper: Boolean = false, val getting: String? = null,
    )

    private fun shot(name: String, s: ShotSetup) {
        println("UiShots: $name")
        val platform = StandIn(s.tablet)
        val store = FormaStore(platform, CoroutineScope(SupervisorJob() + Dispatchers.Default)) { 1_798_300_000_000L }
        store.updatePrefs { it.copy(onboarded = s.onboarded, look = if (s.dark) Look.DARK else Look.LIGHT, rovianWallpaper = s.rovianWallpaper) }
        store.ensureLayout(platform.apps.value)
        val ui = FormaUi()
        val (w, h, d) = if (s.tablet) Triple(2388, 1668, 2f) else Triple(1170, 2532, 3f)
        val scene = ImageComposeScene(w, h, Density(d)) {
            Box(Modifier.fillMaxSize()) {
                Wallpaper(platform.picture)
                FormaApp(store, ui)
            }
        }
        var t = 0L
        fun run(frames: Int) = repeat(frames) { scene.render(t); t += 16_666_667L }
        run(30)
        if (s.open != Overlay.NONE) { ui.tab = s.tab; ui.open(s.open) }
        s.getting?.let { id -> RovianApps.all.firstOrNull { it.id == id }?.let { store.installer.get(it) } }
        run(150)
        val image = scene.render(t)
        File(out, "$name.png").writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
        scene.close()
    }
}

/** The stand-in's wallpaper: a soft warm gradient, the way a light photo reads behind glass. */
@Composable
private fun Wallpaper(picture: ImageBitmap) {
    Image(picture, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
}

private fun gradient(w: Int, h: Int, colors: List<Color>): ImageBitmap {
    val img = ImageBitmap(w, h)
    val canvas = Canvas(img)
    val paint = Paint().apply { shader = null }
    val brush = Brush.linearGradient(colors, Offset.Zero, Offset(w.toFloat(), h.toFloat()))
    brush.applyTo(androidx.compose.ui.geometry.Size(w.toFloat(), h.toFloat()), paint, 1f)
    canvas.drawRect(Rect(0f, 0f, w.toFloat(), h.toFloat()), paint)
    return img
}

private class StandIn(override val tablet: Boolean) : FormaPlatform {
    val picture = gradient(540, 1170, listOf(Color(0xFFF4EFE8), Color(0xFFE6DDD2), Color(0xFFD9E2EC)))
    override val kind = PlatformKind.OTHER
    override val deviceName = "Galaxy Tab A8"
    private val list = listOf(
        "com.samsung.android.dialer" to "Phone", "com.samsung.android.messaging" to "Messages", "com.sec.android.app.sbrowser" to "Internet",
        "com.sec.android.app.camera" to "Camera", "com.samsung.android.app.notes" to "Notes", "com.google.android.gm" to "Gmail",
        "com.google.android.apps.maps" to "Maps", "com.sec.android.gallery3d" to "Gallery", "com.samsung.android.calendar" to "Calendar",
        "com.sec.android.app.clockpackage" to "Clock", "com.android.settings" to "Settings", "com.google.android.youtube" to "YouTube",
        "com.nebula.assistant" to "Nebula", "com.rovian.soreno" to "Soreno", "app.wave.android" to "Wave", "os.rovian.defender" to "Rovian Defender",
        "com.sec.android.app.myfiles" to "My Files", "com.android.vending" to "Play Store", "com.whatsapp" to "WhatsApp", "com.spotify.music" to "Spotify",
    )
    private val hues = listOf(0xFF2E9E57, 0xFF1F6BFF, 0xFFE06E1F, 0xFF7A5AF5, 0xFFD24F8E, 0xFF2F7DD6, 0xFFE0A21B, 0xFF5A6B8C)
    override val apps: StateFlow<List<AppInfo>> = MutableStateFlow(list.mapIndexed { i, (p, l) ->
        AppInfo("$p/.Main", l, p, AppCategory.OTHER, isSystem = p.startsWith("com.android"))
    })
    private val icons = apps.value.mapIndexed { i, a ->
        a.key to IconLayers(gradient(96, 96, listOf(Color(hues[i % hues.size]), Color(hues[(i + 3) % hues.size]))))
    }.toMap()
    private val store = mutableMapOf<String, String>()
    override fun refreshApps() {}
    override fun icon(app: AppInfo) = icons[app.key]
    override fun cachedIcon(app: AppInfo) = icons[app.key]
    override fun launch(app: AppInfo, mode: LaunchMode) {}
    override fun launchPair(first: AppInfo, second: AppInfo) {}
    override fun openAppInfo(app: AppInfo) {}
    override fun uninstall(app: AppInfo) {}
    override fun read(key: String) = store[key]
    override fun write(key: String, value: String) { store[key] = value }
    override val battery: StateFlow<BatteryState> = MutableStateFlow(BatteryState(72, charging = true))
    override val notifications: StateFlow<List<FormaNotification>> = MutableStateFlow(emptyList())
    override val media: StateFlow<MediaState?> = MutableStateFlow(null)
    override fun mediaAction(action: MediaAction) {}
    override suspend fun calendarEvents(days: Int): List<CalendarEvent> = emptyList()
    override suspend fun httpGet(url: String): String? = null
    override fun tilt(): Flow<Offset> = emptyFlow()
    override fun controlTiles() = listOf(
        ControlTile("wifi", "Wi-Fi", "wifi", true, ControlKind.SYSTEM_PANEL),
        ControlTile("bluetooth", "Bluetooth", "bluetooth", true, ControlKind.SYSTEM_PANEL),
        ControlTile("data", "Mobile data", "data", null, ControlKind.SYSTEM_PANEL),
        ControlTile("airplane", "Airplane", "airplane", false, ControlKind.SYSTEM_PANEL),
        ControlTile("flashlight", "Flashlight", "flashlight", false, ControlKind.DIRECT),
        ControlTile("rotation", "Auto rotate", "rotation", true, ControlKind.DIRECT),
        ControlTile("dnd", "Do Not Disturb", "dnd", false, ControlKind.DIRECT),
        ControlTile("location", "Location", "location", true, ControlKind.SYSTEM_PANEL),
        ControlTile("brightness", "Brightness", "brightness", null, ControlKind.DIRECT, level = 0.62f),
        ControlTile("volume", "Volume", "volume", null, ControlKind.DIRECT, level = 0.35f),
    )
    override fun toggleControl(id: String) {}
    override fun setLevel(id: String, value: Float) {}
    override val controlChanges: StateFlow<Int> = MutableStateFlow(0)
    override fun openSystem(target: SystemTarget) {}
    override fun hasPermission(kind: PermissionKind) = false
    override fun requestPermission(kind: PermissionKind) {}
    override val permissionChanges: StateFlow<Int> = MutableStateFlow(0)
    override fun isDefaultHome(): Boolean? = true
    override fun currentHomeLabel() = "Forma"
    override fun openHomeSettings() {}
    override fun requestHomeRole() {}
    override fun webSearch(query: String) {}
    override fun startVoice(onResult: (String) -> Unit) {}
    override fun pickImage(onPicked: (ImageBitmap?) -> Unit) {}
    override fun saveWallpaper(image: ImageBitmap?, name: String) {}
    override fun loadWallpaper(name: String): ImageBitmap? = null
    override fun downscale(image: ImageBitmap, width: Int) = image
    override fun exoCapabilities(): List<ExoCapability> = emptyList()
    override fun invokeCapability(cap: ExoCapability, payload: String?) {}
    override fun shareText(subject: String, text: String) {}
    override fun clipboardText(): String? = null
    override fun systemReducedMotion() = false
    override fun capabilityNotes(): List<Pair<String, String>> = emptyList()
    override suspend fun systemWallpaper(): ImageBitmap? = picture
    override fun systemWallpaperColor(): Long? = 0xFFE9E3DA
    override val canInstallApps: Boolean get() = true
    override suspend fun downloadApp(app: GitHubApp, report: (GetState) -> Unit): Boolean {
        report(GetState(GetStep.DOWNLOADING, done = 42, total = 100))
        awaitCancellation()
    }
}
