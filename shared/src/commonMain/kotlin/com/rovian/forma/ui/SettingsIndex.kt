package com.rovian.forma.ui

import com.rovian.forma.model.SystemTarget

/**
 * Settings search that understands plain language. Each entry opens either a Rovian screen or
 * the real Android / Windows settings page (never a fake copy of a system setting).
 */
data class SettingEntry(
    val title: String,
    val where: String,
    val keywords: List<String>,
    val route: Route? = null,
    val system: SystemTarget? = null,
)

val settingsIndex: List<SettingEntry> = listOf(
    SettingEntry("Brightness", "Display", listOf("brightness", "darker", "brighter", "dim", "screen light", "dark screen"), system = SystemTarget.DISPLAY),
    SettingEntry("Dark mode (system)", "Display", listOf("dark mode", "night mode", "darker", "black theme", "dark theme"), system = SystemTarget.DISPLAY),
    SettingEntry("Rovian appearance and themes", "Rovian", listOf("theme", "themes", "colour", "color", "look", "appearance", "dark", "light", "style"), route = Route.Themes),
    SettingEntry("Icon appearance", "Rovian › Icons", listOf("icon", "icons", "glass", "spatial", "tinted", "app icon", "icon appearance", "icon size"), route = Route.IconStudio),
    SettingEntry("Wallpaper and Rovian Depth", "Rovian", listOf("wallpaper", "background", "photo", "depth", "clock", "lock screen", "parallax"), route = Route.WallpaperStudio),
    SettingEntry("Widget materials", "Rovian › Home screen", listOf("widget", "widgets", "material", "vibecode", "matte", "crystal", "frost"), route = Route.Settings(SettingsPage.HOME)),
    SettingEntry("Home screen grid and labels", "Rovian › Home screen", listOf("grid", "columns", "rows", "labels", "spacing", "layout", "home screen"), route = Route.Settings(SettingsPage.HOME)),
    SettingEntry("Animations and effects", "Rovian › Motion", listOf("animation", "animations", "motion", "reduce motion", "effects", "blur", "transparency", "performance", "lag", "laggy", "faster", "smooth"), route = Route.Settings(SettingsPage.MOTION)),
    SettingEntry("UI 27 lab", "Rovian › Motion", listOf("ui 27", "ui27", "lab", "inter", "font", "typography", "motion demo", "generation box", "fluid"), route = Route.Ui27Lab),
    SettingEntry("Rendering profile", "Rovian › Motion", listOf("battery", "performance", "essential", "balanced", "full spatial", "speed", "lag"), route = Route.Settings(SettingsPage.MOTION)),
    SettingEntry("Notification sounds", "Sound", listOf("notification sound", "sounds", "ringtone", "silent", "turn off notification sounds", "mute"), system = SystemTarget.SOUND),
    SettingEntry("Sound and vibration", "Sound", listOf("sound", "volume", "vibration", "vibrate", "ringtone", "loud", "quiet"), system = SystemTarget.SOUND),
    SettingEntry("App notifications", "Notifications", listOf("notifications", "notification", "alerts", "badges", "app notifications"), system = SystemTarget.NOTIFICATIONS),
    SettingEntry("Rovian notification grouping", "Rovian › Notifications", listOf("group", "grouping", "priority", "notifications", "quiet", "filter"), route = Route.Settings(SettingsPage.NOTIFICATIONS)),
    SettingEntry("Do Not Disturb", "Notifications", listOf("do not disturb", "dnd", "quiet", "focus", "silence"), system = SystemTarget.DND),
    SettingEntry("Connected devices", "Connections", listOf("bluetooth", "connected devices", "devices", "headphones", "earbuds", "pair", "watch", "find my connected devices"), system = SystemTarget.BLUETOOTH),
    SettingEntry("Wi-Fi", "Connections", listOf("wifi", "wi-fi", "wireless", "internet", "network"), system = SystemTarget.WIFI),
    SettingEntry("Mobile data", "Connections", listOf("mobile data", "data", "data usage", "sim", "cellular", "bundle"), system = SystemTarget.DATA_USAGE),
    SettingEntry("Mobile networks", "Connections", listOf("mobile network", "apn", "roaming", "sim", "4g", "5g", "lte"), system = SystemTarget.MOBILE_NETWORK),
    SettingEntry("Hotspot and tethering", "Connections", listOf("hotspot", "tethering", "share internet"), system = SystemTarget.HOTSPOT),
    SettingEntry("Airplane mode", "Connections", listOf("airplane", "flight mode", "aeroplane"), system = SystemTarget.AIRPLANE),
    SettingEntry("NFC and payments", "Connections", listOf("nfc", "tap to pay", "payments", "contactless"), system = SystemTarget.NFC),
    SettingEntry("Cast", "Connections", listOf("cast", "screen cast", "mirror", "tv", "smart view"), system = SystemTarget.CAST),
    SettingEntry("VPN", "Connections", listOf("vpn", "private network"), system = SystemTarget.VPN),
    SettingEntry("Battery", "Battery", listOf("battery", "battery usage", "manage battery", "charging", "power"), system = SystemTarget.BATTERY),
    SettingEntry("Battery saver", "Battery", listOf("battery saver", "power saving", "save battery", "low power"), system = SystemTarget.BATTERY_SAVER),
    SettingEntry("Storage", "Device care", listOf("storage", "space", "memory", "free up", "files"), system = SystemTarget.STORAGE),
    SettingEntry("Apps", "Apps", listOf("apps", "applications", "uninstall", "permissions", "app info", "force stop"), system = SystemTarget.APPS),
    SettingEntry("Default apps", "Apps", listOf("default apps", "default browser", "browser", "default", "open links"), system = SystemTarget.DEFAULT_APPS),
    SettingEntry("Default Home app", "Apps", listOf("launcher", "home app", "one ui", "samsung", "default home", "switch launcher"), system = SystemTarget.HOME_APP),
    SettingEntry("Switch to Samsung One UI", "Rovian › Experience Manager", listOf("one ui", "samsung", "switch", "go back", "original launcher", "experience"), route = Route.Settings(SettingsPage.EXPERIENCE)),
    SettingEntry("Hidden apps", "Rovian › Apps", listOf("hidden", "hide apps", "hidden apps"), route = Route.Settings(SettingsPage.APPS)),
    SettingEntry("Soreno, Rovian's app store", "Rovian › Apps", listOf("soreno", "app store", "store", "get apps", "rovian apps", "install apps"), route = Route.Settings(SettingsPage.APPS)),
    SettingEntry("Privacy", "Privacy", listOf("privacy", "permission manager", "camera access", "microphone access", "tracking"), system = SystemTarget.PRIVACY),
    SettingEntry("Rovian permissions", "Rovian › Privacy", listOf("permissions", "access", "allow", "calendar", "contacts", "notification access"), route = Route.Settings(SettingsPage.PRIVACY)),
    SettingEntry("Security and lock screen", "Security", listOf("security", "fingerprint", "face", "pin", "password", "lock", "biometrics", "screen lock"), system = SystemTarget.SECURITY),
    SettingEntry("Location", "Privacy", listOf("location", "gps", "where"), system = SystemTarget.LOCATION),
    SettingEntry("Accessibility", "Accessibility", listOf("accessibility", "talkback", "font size", "bigger text", "contrast", "hearing", "vision"), system = SystemTarget.ACCESSIBILITY),
    SettingEntry("Accounts", "Accounts", listOf("accounts", "google account", "samsung account", "backup", "sync"), system = SystemTarget.ACCOUNTS),
    SettingEntry("Language", "General", listOf("language", "languages", "afrikaans", "zulu", "xhosa", "english"), system = SystemTarget.LANGUAGE),
    SettingEntry("Keyboard", "General", listOf("keyboard", "typing", "autocorrect", "samsung keyboard", "gboard"), system = SystemTarget.KEYBOARD),
    SettingEntry("Date and time", "General", listOf("date", "time", "time zone", "clock format", "24 hour"), system = SystemTarget.DATE_TIME),
    SettingEntry("Eye comfort", "Display", listOf("blue light", "eye comfort", "night light", "warm screen"), system = SystemTarget.NIGHT_LIGHT),
    SettingEntry("Digital wellbeing", "Wellbeing", listOf("screen time", "wellbeing", "usage", "app timer"), system = SystemTarget.USAGE),
    SettingEntry("Software update", "Device", listOf("update", "software update", "upgrade", "patch"), system = SystemTarget.SECURITY_UPDATE),
    SettingEntry("About phone", "Device", listOf("about", "model", "version", "imei", "phone info", "device information"), system = SystemTarget.ABOUT),
    SettingEntry("Developer options", "Device", listOf("developer", "animation scale", "usb debugging"), system = SystemTarget.DEVELOPER),
    SettingEntry("Control Centre layout", "Rovian › Control Centre", listOf("control centre", "control center", "quick settings", "tiles", "toggles", "swipe down"), route = Route.Settings(SettingsPage.CONTROL_CENTRE)),
    SettingEntry("Personalisation profiles", "Rovian › Profiles", listOf("profile", "profiles", "gaming", "minimal", "productivity", "save layout", "organise home", "organize home"), route = Route.Settings(SettingsPage.PROFILES)),
    SettingEntry("Backup and restore Rovian", "Rovian › Backup", listOf("export", "import", "backup", "restore", "transfer"), route = Route.Settings(SettingsPage.BACKUP)),
    SettingEntry("EXO connected services", "Rovian › EXO", listOf("exo", "connected", "rovian apps", "ecosystem", "devices", "sync", "handoff"), route = Route.Settings(SettingsPage.EXO)),
    SettingEntry("Nebula assistant", "Rovian › Nebula", listOf("nebula", "assistant", "ai", "voice"), route = Route.Settings(SettingsPage.NEBULA)),
    SettingEntry("Weather city", "Rovian › Weather", listOf("weather", "city", "temperature", "celsius", "fahrenheit"), route = Route.Settings(SettingsPage.WEATHER)),
)

private val stop = setOf("the", "a", "an", "my", "to", "of", "and", "make", "change", "turn", "set", "how", "do", "i", "can", "please", "find", "open", "show", "me", "where", "is", "on", "off", "manage")

/** Scores entries against a natural-language query. */
fun searchSettings(query: String, limit: Int = 6): List<SettingEntry> {
    val q = query.lowercase().trim()
    if (q.length < 2) return emptyList()
    val words = q.split(Regex("[^a-z0-9-]+")).filter { it.isNotBlank() && it !in stop }
    return settingsIndex.map { e ->
        var score = 0
        if (e.title.lowercase().contains(q)) score += 10
        e.keywords.forEach { k ->
            if (q.contains(k)) score += 6 + k.length / 4
            words.forEach { w -> if (w.length > 2 && (k == w || k.startsWith(w) || w.startsWith(k))) score += 3 }
        }
        words.forEach { w -> if (w.length > 2 && e.title.lowercase().contains(w)) score += 2 }
        e to score
    }.filter { it.second > 2 }.sortedByDescending { it.second }.take(limit).map { it.first }
}
