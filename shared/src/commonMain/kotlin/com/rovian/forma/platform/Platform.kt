package com.rovian.forma.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import com.rovian.forma.model.AppInfo
import com.rovian.forma.model.InstalledRovianApp
import com.rovian.forma.model.BatteryState
import com.rovian.forma.model.CalendarEvent
import com.rovian.forma.model.ContactHit
import com.rovian.forma.model.ControlTile
import com.rovian.forma.model.ExoCapability
import com.rovian.forma.model.FormaNotification
import com.rovian.forma.model.LaunchMode
import com.rovian.forma.model.MediaAction
import com.rovian.forma.model.MediaState
import com.rovian.forma.model.PermissionKind
import com.rovian.forma.model.PlatformKind
import com.rovian.forma.model.SystemTarget
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Icon source layers. On Android these come from AdaptiveIconDrawable (background, foreground,
 * monochrome); apps that only ship a flat bitmap give [full] alone, and appearances fall back
 * to safe treatments rather than guessing a segmentation.
 */
class IconLayers(
    val full: ImageBitmap,
    val background: ImageBitmap? = null,
    val foreground: ImageBitmap? = null,
    val monochrome: ImageBitmap? = null,
    val dominant: Long = 0xFF808080,
    /**
     * A one-colour symbol cut out of the whole icon (white, with alpha), made when the app has no
     * usable themed-icon layer. Covers the full icon frame, unlike [monochrome] which is a 108 dp layer.
     */
    val glyph: ImageBitmap? = null,
    /**
     * The foreground as a one-colour symbol, in the foreground's frame, for Mono, Dark and Tinted: only when the
     * foreground is a symbol (it covers a modest part of the safe zone), never for full artwork. When the symbol has
     * two tones (a white play triangle inside a red shape) the smaller tone is cut out of the larger one, so the
     * detail survives being painted in one colour instead of becoming a solid shape.
     */
    val foregroundGlyph: ImageBitmap? = null,
    /**
     * Average brightness (0 to 1) of the foreground's opaque pixels, so Dark can lift a dark symbol. -1 when the
     * foreground is empty because the app keeps its whole logo in the background layer (Chrome does).
     */
    val foregroundLuma: Float = 0.5f,
) {
    val foregroundEmpty: Boolean get() = foregroundLuma < 0f

    /**
     * A flat icon (no adaptive layers) rebuilt edge to edge: its plate cropped and scaled to fill the tile, the
     * corners filled with the plate's own edge colour. Null when the icon is a free symbol with no plate. Made once.
     */
}

/**
 * Everything Forma needs from the operating system. Each implementation does only what its
 * platform officially supports, and reports the rest honestly (see [ControlTile.kind] and
 * [capabilityNotes]).
 */
interface FormaPlatform {
    val kind: PlatformKind
    val deviceName: String

    // Apps
    val apps: StateFlow<List<AppInfo>>
    fun refreshApps()
    fun icon(app: AppInfo): IconLayers?
    fun cachedIcon(app: AppInfo): IconLayers? = null
    fun launch(app: AppInfo, mode: LaunchMode = LaunchMode.NORMAL)
    fun launchPair(first: AppInfo, second: AppInfo)
    fun openAppInfo(app: AppInfo)
    fun uninstall(app: AppInfo)
    fun appShortcuts(app: AppInfo): List<Pair<String, String>> = emptyList()   // id to label
    fun launchShortcut(app: AppInfo, shortcutId: String) {}

    // Storage
    fun read(key: String): String?
    fun write(key: String, value: String)

    // Live data
    val battery: StateFlow<BatteryState>
    val notifications: StateFlow<List<FormaNotification>>
    val media: StateFlow<MediaState?>
    fun mediaAction(action: MediaAction)
    fun dismissNotification(key: String) {}
    fun openNotification(key: String) {}
    suspend fun calendarEvents(days: Int = 2): List<CalendarEvent>
    suspend fun httpGet(url: String): String?
    suspend fun searchContacts(query: String): List<ContactHit> = emptyList()
    fun openContact(hit: ContactHit) {}
    fun tilt(): Flow<Offset>

    // Control Centre
    fun controlTiles(): List<ControlTile>
    fun toggleControl(id: String)
    fun setLevel(id: String, value: Float)
    val controlChanges: StateFlow<Int>

    // System routes and permissions
    fun openSystem(target: SystemTarget)
    fun hasPermission(kind: PermissionKind): Boolean
    fun requestPermission(kind: PermissionKind)
    val permissionChanges: StateFlow<Int>

    // Default Home (Experience Manager)
    fun isDefaultHome(): Boolean?
    fun currentHomeLabel(): String
    fun openHomeSettings()
    fun requestHomeRole()

    // Search and assistant
    fun webSearch(query: String)
    fun startVoice(onResult: (String) -> Unit)

    // Wallpaper and depth
    fun pickImage(onPicked: (ImageBitmap?) -> Unit)
    fun saveWallpaper(image: ImageBitmap?, name: String)
    fun loadWallpaper(name: String): ImageBitmap?
    fun downscale(image: ImageBitmap, width: Int): ImageBitmap
    fun setSystemWallpaper(image: ImageBitmap, home: Boolean, lock: Boolean): Boolean = false
    /** True where Rovian can set the phone's own wallpaper (Android). */
    val canSetSystemWallpaper: Boolean get() = false
    suspend fun segmentSubject(image: ImageBitmap): ImageBitmap? = null

    // Hosted Android widgets
    val supportsHostedWidgets: Boolean get() = false
    fun pickHostedWidget(onBound: (Int) -> Unit) {}
    fun removeHostedWidget(id: Int) {}
    @Composable
    fun HostedWidget(id: Int, modifier: Modifier) {}

    // EXO
    fun exoCapabilities(): List<ExoCapability>
    /** The Rovian apps on this device, found by package name however they were installed, with what EXO can do in each. */
    fun rovianApps(): List<InstalledRovianApp> = emptyList()
    fun invokeCapability(cap: ExoCapability, payload: String? = null)
    fun publishTheme(json: String) {}

    // Intelligence (on-device where possible)
    suspend fun smartReplies(messages: List<String>): List<String> = emptyList()
    suspend fun replyToNotification(key: String, text: String): Boolean = false
    fun runNotificationAction(key: String, action: String) {}
    suspend fun labelImage(image: ImageBitmap): List<Pair<String, Float>> = emptyList()
    suspend fun recognizeText(image: ImageBitmap): String = ""
    fun addCalendarEvent(title: String, startMs: Long, endMs: Long, location: String?) {}
    fun openMaps(query: String, navigate: Boolean = false) { webSearch(query + " map") }
    fun openUrl(url: String) {}
    fun dial(number: String) {}
    fun editImage(image: ImageBitmap) {}

    // Sharing and clipboard
    fun shareText(subject: String, text: String)
    fun clipboardText(): String?

    /** Dark status and navigation bar icons on light themes, light icons on dark themes. */
    fun setLightSystemBars(light: Boolean) {}

    // Accessibility
    fun systemReducedMotion(): Boolean

    /**
     * Whether glass can blur live content behind it (Android 12 and later, desktop). Where it can't, glass
     * falls back to the softened wallpaper sample, which looks the same over the wallpaper itself.
     */
    val liveBlur: Boolean get() = true

    // Glass (com.rovian.forma.glass): what the glass engine needs from the phone.
    /**
     * The phone's own wallpaper as a picture, when Android lets Forma read it, off the main thread. Null for a live
     * wallpaper, or without permission (Android 8.1 to 12 file the wallpaper under storage); glass then tints.
     */
    suspend fun systemWallpaper(): ImageBitmap? = null
    /** The wallpaper's main colour as ARGB (Android 8.1 and later), for glass that can't read the picture. */
    fun systemWallpaperColor(): Long? = null
    /** What's on screen right now, at 1/[scale] size, for glass that opens over Home to frost. Null where it can't. */
    suspend fun captureScreen(scale: Int): ImageBitmap? = null

    /** A tablet (smallest screen side 600 dp or more), or a computer: more room, so wider layouts. */
    val tablet: Boolean get() = false

    /** Whether this device can install apps that Forma downloads (Android). */
    val canInstallApps: Boolean get() = false

    /** Android's API level (26 is Android 8.0); 0 off Android. */
    val androidSdk: Int get() = 0

    /** Whether the current network is Wi-Fi or another unmetered one, so a large download costs no data. */
    val unmeteredNetwork: Boolean get() = false

    /**
     * Downloads the newest release of [app] from GitHub (pre-releases included) and checks it: the SHA-256 GitHub
     * published for the file, and that it's the app it says it is. Reports each step; true once it's ready to install.
     */
    suspend fun downloadApp(app: GitHubApp, report: (GetState) -> Unit): Boolean {
        report(GetState(GetStep.FAILED, error = "Installing apps isn't available here.")); return false
    }

    /** Installs the file [downloadApp] fetched. Asks for Android's "install unknown apps" permission first if needed. */
    suspend fun installApp(app: GitHubApp, report: (GetState) -> Unit) {
        report(GetState(GetStep.FAILED, error = "Installing apps isn't available here."))
    }

    /** Plain-language notes on what needs extra privileges on this platform. */
    fun capabilityNotes(): List<Pair<String, String>>
}

val LocalPlatform = compositionLocalOf<FormaPlatform> { error("No platform") }


/** An app Forma can fetch from its GitHub releases and install. Soreno, Rovian's app store, comes with Forma this way. */
data class GitHubApp(val name: String, val repo: String, val asset: String, val packageName: String)

enum class GetStep { IDLE, LOOKING, DOWNLOADING, READY, ALLOW, INSTALLING, DONE, FAILED }

/** Where getting an app has reached. [done] and [total] are bytes while downloading. */
data class GetState(val step: GetStep = GetStep.IDLE, val done: Long = 0, val total: Long = 0, val error: String? = null) {
    val fraction: Float get() = if (total > 0) (done.toFloat() / total).coerceIn(0f, 1f) else 0f
    val busy: Boolean get() = step == GetStep.LOOKING || step == GetStep.DOWNLOADING || step == GetStep.ALLOW || step == GetStep.INSTALLING
}
