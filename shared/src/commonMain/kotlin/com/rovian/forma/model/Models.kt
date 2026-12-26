package com.rovian.forma.model

import kotlinx.serialization.Serializable

/** An installed application, discovered by the platform (PackageManager / Start menu). */
data class AppInfo(
    val key: String,          // stable id: "package/activity" on Android, shortcut path on Windows
    val label: String,
    val packageName: String,
    val category: AppCategory = AppCategory.OTHER,
    val isSystem: Boolean = false,
    val installedAt: Long = 0L,
)

enum class AppCategory(val label: String) {
    SOCIAL("Social"), COMMUNICATION("Communication"), PRODUCTIVITY("Productivity"),
    MEDIA("Music and video"), PHOTOS("Photos"), GAMES("Games"), NEWS("News"),
    MAPS("Maps and travel"), TOOLS("Tools"), SHOPPING("Shopping"), FINANCE("Finance"),
    SYSTEM("System"), OTHER("Other")
}

@Serializable
enum class IconAppearance(val label: String, val blurb: String) {
    MONO("Mono", "The app's own symbol in ink, on a solid tile."),
    ORIGINAL("Original", "The app's own colours and branding."),
    DARK("Dark", "A deep version that keeps the symbol recognisable."),
    TINTED("Tinted", "One accent colour across every icon."),
    GLASS("Glass", "Translucent glass with depth and soft reflections."),
    SPATIAL("Spatial", "Layered glass objects with light and perspective."),
    LIQUID("Liquid Glass", "Every logo as a glossy glass tile that fills the whole icon: Default, Dark, Clear or Tinted."),
}

/** The four Liquid Glass looks, as on iOS. */
@Serializable
enum class LiquidLook(val label: String) {
    DEFAULT("Default"), DARK("Dark"), CLEAR("Clear"), TINTED("Tinted"),
}

/** Light or dark Clear and Tinted icons; Match theme follows the current theme. */
@Serializable
enum class LiquidTone(val label: String) {
    AUTO("Match theme"), LIGHT("Light"), DARK("Dark"),
}

@Serializable
enum class MaterialKind(val label: String) {
    GLASS("Clear glass"), CRYSTAL("Crystal"), MATTE("Matted glass"),
    FROST("Frost"), POLISHED("Polished"), DEEP("Deep glass"), SOLID("Solid"),
}

/** Which look a theme shows in. Native keeps the theme as designed; the others derive its partner look. */
@Serializable
enum class Look(val label: String) {
    NATIVE("As designed"), LIGHT("Light"), DARK("Dark"), SYSTEM("Follow the phone"),
}

@Serializable
enum class RenderProfile(val label: String, val blurb: String) {
    FULL_SPATIAL("Full Spatial", "Animated light, parallax and dimensional icons. For high-performance devices."),
    BALANCED("Balanced", "Glass and depth with calmer motion. Best for everyday use."),
    ESSENTIAL("Essential", "Solid surfaces and minimal motion. Fastest and lightest on battery."),
}

@Serializable
enum class WidgetKind(val label: String, val minW: Int, val minH: Int) {
    CLOCK("Clock", 2, 2), WEATHER("Weather", 2, 2), CALENDAR("Calendar", 2, 2),
    MUSIC("Music", 4, 2), BATTERY("Battery", 2, 2), TASKS("Tasks", 2, 2), NOTES("Notes", 2, 2),
    ASSISTANT("Nebula", 4, 2), SYSTEM("System", 2, 2), SUGGESTIONS("Suggestions", 4, 1),
    SPATIAL_CLOCK("Spatial clock", 4, 3), STACK("Widget stack", 2, 2), HOSTED("Android widget", 2, 2),
    DATE("Date", 2, 2), AGENDA("Agenda", 4, 2),
}

@Serializable
sealed class HomeItem {
    abstract val id: String
    abstract val x: Int
    abstract val y: Int
    abstract val w: Int
    abstract val h: Int

    @Serializable
    data class App(override val id: String, val appKey: String, override val x: Int, override val y: Int) : HomeItem() {
        override val w: Int get() = 1
        override val h: Int get() = 1
    }

    @Serializable
    data class Folder(
        override val id: String, val name: String, val appKeys: List<String>,
        override val x: Int, override val y: Int,
    ) : HomeItem() {
        override val w: Int get() = 1
        override val h: Int get() = 1
    }

    @Serializable
    data class Widget(
        override val id: String, val kind: WidgetKind,
        override val x: Int, override val y: Int, override val w: Int, override val h: Int,
        val material: MaterialKind? = null,
        val stack: List<WidgetKind> = emptyList(),
        val hostedId: Int = -1,
    ) : HomeItem()

    fun moved(nx: Int, ny: Int): HomeItem = when (this) {
        is App -> copy(x = nx, y = ny)
        is Folder -> copy(x = nx, y = ny)
        is Widget -> copy(x = nx, y = ny)
    }
}

@Serializable
data class HomePage(val id: String, val items: List<HomeItem> = emptyList())

@Serializable
data class HomeLayout(
    val pages: List<HomePage> = emptyList(),
    val dock: List<String> = emptyList(),
    val columns: Int = 4,
    val rows: Int = 6,
)

@Serializable
enum class SwipeDownAction(val label: String) {
    CONTROL_CENTRE("Control Centre"), NOTIFICATIONS("Notifications"), APP_DRAWER("App drawer"), SEARCH("Search"), NOTHING("Nothing")
}

@Serializable
enum class CentreMode(val label: String, val blurb: String) {
    UNIFIED("Unified", "Notifications and controls together in one panel."),
    SEPARATED("Separated", "Swipe down on the left for notifications, on the right for controls."),
}

@Serializable
enum class NotificationGrouping(val label: String) {
    INDIVIDUAL("Individual"), BY_APP("Grouped by app"), INTELLIGENT("Intelligent")
}

@Serializable
enum class WallpaperKind { THEME, PHOTO, DEPTH }

@Serializable
data class WallpaperSpec(
    val kind: WallpaperKind = WallpaperKind.THEME,
    val dim: Float = 0.15f,
    val blur: Float = 0f,
    val parallax: Float = 0.5f,
    val depthClock: Boolean = true,
    val clockStyle: ClockStyle = ClockStyle.SPATIAL,
    val clockY: Float = 0.22f,
    val ambient: Boolean = true,
    /** Photo filter, as on the iPhone Lock Screen: Natural, Black and white, Duotone, Colour wash. */
    val photoStyle: PhotoStyle = PhotoStyle.NATURAL,
    /** Solid numerals, or frosted Glass numerals that catch the light. */
    val clockGlass: Boolean = false,
    /** Clock size, 0.7 to 2.2 times the standard 112 sp. Ignored while [clockFit] is on. */
    val clockScale: Float = 1f,
    /** Grow the clock into the empty space above the subject (adaptive time). */
    val clockFit: Boolean = false,
    /** A small clock beside the date, leaving the picture almost clear. */
    val clockCompact: Boolean = false,
    /** Clock colour; null picks dark or light ink from the picture. */
    val clockTint: Long? = null,
    /** How the other Home pages show the picture. Page one is always the clock screen. */
    val homeMode: HomeWallpaper = HomeWallpaper.PAIR,
    /** Colour for the Colour and Gradient Home treatments; null takes it from the picture. */
    val homeColor: Long? = null,
    /** Deepen photos a little while the Look is dark. */
    val dimInDark: Boolean = true,
    /** Top of the separated subject, 0 to 1 from the top; negative when unknown. */
    val subjectTop: Float = -1f,
    /** Show the big clock on page one over a plain photo too (Depth always can). */
    val photoClock: Boolean = false,
)

@Serializable
enum class PhotoStyle(val label: String) { NATURAL("Natural"), MONO("Black and white"), DUOTONE("Duotone"), WASH("Colour wash") }

@Serializable
enum class HomeWallpaper(val label: String, val blurb: String) {
    PAIR("Same", "The clock screen's picture, as it is."),
    BLUR("Blurred", "A soft copy, so icons and names read clearly."),
    COLOR("Colour", "One calm colour taken from the picture."),
    GRADIENT("Gradient", "The picture's colour fading into a deeper shade."),
}

@Serializable
enum class ShuffleMode(val label: String) { OFF("Off"), WAKE("Each wake"), HOURLY("Hourly"), DAILY("Daily") }

/** A saved wallpaper set: the picture, its clock screen, its Home treatment, and the theme and Look it wears. */
@Serializable
data class SavedWallpaper(
    val id: String,
    val name: String,
    val spec: WallpaperSpec,
    val themeId: String,
    val look: Look? = null,
    val hasPhoto: Boolean = false,
    val hasSubject: Boolean = false,
)

@Serializable
enum class ClockStyle(val label: String) {
    MINIMAL("Minimal"), BOLD("Bold"), FUTURISTIC("Futuristic"), TRANSPARENT("Transparent"), SPATIAL("Spatial Glass")
}

/** Everything the user can personalise. Persisted as JSON. */
@Serializable
data class Prefs(
    val onboarded: Boolean = false,
    /** Home shows Rovian's liquid wallpaper instead of the phone's own. Off by default: the person's wallpaper stays. */
    val rovianWallpaper: Boolean = false,
    val themeId: String = "warm-white",
    val previousThemeId: String? = null,
    val look: Look = Look.NATIVE,
    val iconAppearance: IconAppearance? = null,      // null = follow theme
    val iconOverrides: Map<String, IconAppearance> = emptyMap(),
    val iconSize: Float = 1f,
    val iconDepth: Float = 0.6f,
    val iconReflection: Float = 0.6f,
    val iconTint: Long? = null,
    val liquidLook: LiquidLook = LiquidLook.DEFAULT,
    val liquidTone: LiquidTone = LiquidTone.AUTO,
    // Soreno, Rovian's app store: the App Library stops offering it after "Not now".
    val sorenoLater: Boolean = false,
    val showLabels: Boolean = false,
    val spacing: Float = 1f,
    val renderProfile: RenderProfile = RenderProfile.BALANCED,
    /** Keep the phone's own wallpaper (start-up, lock screen) the same as Rovian's. */
    val syncSystemWallpaper: Boolean = true,
    val systemWallpaperKey: String = "",
    val reduceMotion: Boolean = false,
    val reduceTransparency: Boolean = false,
    val motionIntensity: Float = 1f,
    /** HyperOH, the frame-pacing engine (tuned motion, icon sizes and a frame guard on Android 8 and weaker phones). */
    val hyperOH: Boolean = true,
    /** Tablets: the laptop-style menu bar along the top of Home. */
    val menuBar: Boolean = true,
    val swipeDown: SwipeDownAction = SwipeDownAction.CONTROL_CENTRE,
    val centreMode: CentreMode = CentreMode.UNIFIED,
    val grouping: NotificationGrouping = NotificationGrouping.INTELLIGENT,
    val hiddenApps: Set<String> = emptySet(),
    val pinnedApps: List<String> = emptyList(),
    val suggestions: Boolean = true,
    val launchCounts: Map<String, Int> = emptyMap(),
    val lastLaunched: Map<String, Long> = emptyMap(),
    val hourly: Map<String, List<Int>> = emptyMap(),   // appKey -> launches per hour bucket (24)
    val wallpaper: WallpaperSpec = WallpaperSpec(),
    val wallpaperSets: List<SavedWallpaper> = emptyList(),
    val activeSetId: String? = null,
    val shuffle: ShuffleMode = ShuffleMode.OFF,
    val shuffleAt: Long = 0L,
    /** iOS 27-style glass slider: -1 shows the most wallpaper through glass, +1 the deepest tint. */
    val glassLevel: Float = 0f,
    val weatherCity: String = "Johannesburg",
    val tempUnitC: Boolean = true,
    val tasks: List<TaskItem> = emptyList(),
    val note: String = "",
    val controlOrder: List<String> = emptyList(),
    val controlLarge: Set<String> = setOf("wifi", "bluetooth"),
    val searchScope: SearchScope = SearchScope.LOCAL,
    val wifiOnlySync: Boolean = true,
    val nebulaEnabled: Boolean = false,
    val appPairs: List<AppPair> = emptyList(),
    val priorityApps: Set<String> = emptySet(),
    val mutedApps: Set<String> = emptySet(),
    val privateOnLock: Boolean = true,
    val island: Boolean = false,
    val designVersion: Int = 0,
)

@Serializable
data class TaskItem(val id: String, val text: String, val done: Boolean = false)

@Serializable
data class AppPair(val id: String, val first: String, val second: String)

@Serializable
enum class SearchScope(val label: String) { LOCAL("On this device"), APPS("Apps and settings"), EXO("EXO-powered") }

@Serializable
data class Profile(
    val id: String,
    val name: String,
    val layout: HomeLayout,
    val themeId: String,
    val iconAppearance: IconAppearance?,
    val wallpaper: WallpaperSpec,
    val showLabels: Boolean,
)

@Serializable
data class ExportBundle(val version: Int = 1, val prefs: Prefs, val layout: HomeLayout, val profiles: List<Profile>)

// ---- Live system data -------------------------------------------------------------------

data class BatteryState(val level: Int = -1, val charging: Boolean = false, val powerSave: Boolean = false)

data class FormaNotification(
    val key: String,
    val appKey: String,
    val packageName: String,
    val appLabel: String,
    val title: String,
    val text: String,
    val time: Long,
    val isOngoing: Boolean = false,
    val category: String? = null,
    val actions: List<String> = emptyList(),
    val conversation: Boolean = false,
)

data class MediaState(
    val title: String,
    val artist: String,
    val app: String,
    val packageName: String,
    val playing: Boolean,
    val positionMs: Long = 0,
    val durationMs: Long = 0,
)

enum class MediaAction { PLAY_PAUSE, NEXT, PREVIOUS, OPEN }

data class CalendarEvent(val id: Long, val title: String, val start: Long, val end: Long, val location: String?, val allDay: Boolean)

data class Weather(
    val city: String, val tempC: Double, val code: Int, val highC: Double, val lowC: Double,
    val isDay: Boolean, val fetchedAt: Long, val hourly: List<Pair<Int, Double>> = emptyList(),
)

data class ContactHit(val id: String, val name: String, val phone: String?)

enum class ControlKind { DIRECT, SYSTEM_PANEL, NEEDS_PERMISSION, UNAVAILABLE }

data class ControlTile(
    val id: String,
    val label: String,
    val icon: String,
    val active: Boolean?,
    val kind: ControlKind,
    val detail: String = "",
    val level: Float? = null,
)

/**
 * Something EXO can ask a Rovian app to do. Either the app registered it (an activity for
 * com.rovian.exo.action.CAPABILITY), or EXO knows it from the app's own public intents ([builtin], such as Nude
 * opening a page). Both work the same way from Search, the Nebula bar and Settings.
 */
data class ExoCapability(
    val packageName: String,
    val appLabel: String,
    val capability: String,
    val label: String,
    val action: String,
    /** Set for actions EXO knows from the app's own intents rather than an EXO registration. */
    val builtin: String? = null,
)

/** A Rovian app, known to EXO by its Android package name so it's found however it was installed. */
data class RovianApp(
    val id: String,
    val name: String,
    val packageName: String,
    /** One or two words: what it's for. */
    val role: String,
    /** Where its Android releases are, if it has any yet ("owner/repo" on GitHub). */
    val repo: String? = null,
    val asset: String? = null,
    /** The oldest Android it runs on (API level): Nebula and the Nude family need Android 10 (29). */
    val minSdk: Int = 26,
)

/** Where an installed app came from, as Android records it. */
enum class InstallSource(val label: String) {
    SORENO("From Soreno"), FORMA("Installed by Forma"), PLAY("From Google Play"),
    FILE("From GitHub or a file"), OTHER("Installed by another app"),
}

/** A Rovian app that is on this device. */
data class InstalledRovianApp(
    val app: RovianApp,
    val version: String,
    val source: InstallSource,
    /** It registered with EXO itself (not only actions EXO knows). */
    val registered: Boolean,
    val capabilities: List<ExoCapability>,
)

object RovianApps {
    /** Every Rovian Android app, by package. Forma itself isn't listed: it is the hub. */
    val all = listOf(
        RovianApp("nebula", "Nebula", "com.nebula.assistant", "Assistant", "thysbango-star/nebula", "Nebula.apk", minSdk = 29),
        RovianApp("soreno", "Soreno", "com.rovian.soreno", "App store", "thysbango-star/Soreno", "Soreno.apk"),
        RovianApp("defender", "Rovian Defender", "os.rovian.defender", "Security", "thysbango-star/Nude", "RovianDefender.apk", minSdk = 29),
        RovianApp("nude", "Nude Browser", "os.nude.browser", "Browser", "thysbango-star/Nude", "Nude-Android.apk", minSdk = 29),
        RovianApp("passgate", "PassGate", "os.rovian.passgate", "Passwords", "thysbango-star/Nude", "PassGate.apk", minSdk = 29),
        RovianApp("companion", "Nude Companion", "os.nude.companion", "Browser companion", "thysbango-star/Nude", "NudeCompanion.apk", minSdk = 29),
        RovianApp("wave", "Wave", "app.wave.android", "Music"),
        RovianApp("capture", "Capture", "com.rovian.capture", "Photos"),
        RovianApp("mood", "Mood", "com.rovian.mood", "TV and mood"),
        RovianApp("bootup", "BootUp", "com.rovian.bootup", "Startup and device care", "thysbango-star/FORMA", "Rovian-BootUp.apk"),
        RovianApp("workspace", "Rovian Workspace", "com.rovian.workspace", "Design and documents", "thysbango-star/FORMA", "Rovian-Workspace.apk"),
        RovianApp("space", "The Space", "com.rovian.space", "Playground", "thysbango-star/FORMA", "Rovian-The-Space.apk"),
    )
    fun byPackage(p: String) = all.firstOrNull { it.packageName == p }
}

enum class LaunchMode { NORMAL, SPLIT, POPUP }

enum class PermissionKind(val label: String, val why: String) {
    NOTIFICATIONS("Notification access", "Shows your notifications and media in Rovian. Nothing leaves the phone."),
    CALENDAR("Calendar", "Shows upcoming events in widgets and the lock glance."),
    CONTACTS("Contacts", "Lets search find people."),
    WRITE_SETTINGS("Modify system settings", "Lets the Control Centre change brightness and rotation directly."),
    DND("Do Not Disturb access", "Lets the Control Centre switch Do Not Disturb."),
    HOME_ROLE("Default Home app", "Makes Rovian your Home screen. You can switch back to One UI any time."),
    MICROPHONE("Microphone", "Lets you talk to Nebula."),
}

enum class SystemTarget(val label: String) {
    SETTINGS("Settings"), WIFI("Wi-Fi"), BLUETOOTH("Bluetooth"), DISPLAY("Display"), SOUND("Sound"),
    NOTIFICATIONS("Notifications"), APPS("Apps"), BATTERY("Battery"), STORAGE("Storage"),
    PRIVACY("Privacy"), SECURITY("Security"), LOCATION("Location"), ACCESSIBILITY("Accessibility"),
    ACCOUNTS("Accounts"), ABOUT("About phone"), DEVELOPER("Developer options"), DATE_TIME("Date and time"),
    LANGUAGE("Language"), HOME_APP("Default Home app"), DEFAULT_APPS("Default apps"), NFC("NFC"),
    AIRPLANE("Airplane mode"), DATA_USAGE("Mobile data"), HOTSPOT("Hotspot and tethering"), CAST("Cast"),
    BATTERY_SAVER("Battery saver"), DND("Do Not Disturb"), INTERNET_PANEL("Internet"), VOLUME_PANEL("Volume"),
    WALLPAPER("Wallpaper"), KEYBOARD("Keyboard"), USAGE("Digital wellbeing"), NIGHT_LIGHT("Eye comfort"),
    MOBILE_NETWORK("Mobile networks"), SECURITY_UPDATE("Software update"), VPN("VPN"), PRINTING("Printing"),
}

enum class PlatformKind { ANDROID, WINDOWS, OTHER }
