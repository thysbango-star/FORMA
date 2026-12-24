package com.rovian.forma.state

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.rovian.forma.design.BuiltInThemes
import com.rovian.forma.design.Motion
import com.rovian.forma.design.ThemeSpec
import com.rovian.forma.design.resolve
import com.rovian.forma.model.Look
import com.rovian.forma.model.AppInfo
import com.rovian.forma.model.AppPair
import com.rovian.forma.model.ExportBundle
import com.rovian.forma.model.HomeItem
import com.rovian.forma.model.HomeLayout
import com.rovian.forma.model.HomePage
import com.rovian.forma.model.IconAppearance
import com.rovian.forma.model.MaterialKind
import com.rovian.forma.model.Prefs
import com.rovian.forma.model.Profile
import com.rovian.forma.model.TaskItem
import com.rovian.forma.model.Weather
import com.rovian.forma.model.WidgetKind
import com.rovian.forma.platform.FormaPlatform
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlin.random.Random

val FormaJson = Json { ignoreUnknownKeys = true; encodeDefaults = true; isLenient = true }

fun newId(): String = Random.nextLong().toULong().toString(36)

/**
 * The single source of truth for Forma. Holds personalisation, the Home layout and profiles,
 * persists them through the platform, and never resets them on update: unknown fields are
 * ignored and missing ones take defaults.
 */
class FormaStore(val platform: FormaPlatform, private val scope: CoroutineScope, private val now: () -> Long) {

    var prefs by mutableStateOf(load("prefs") { Prefs() })
        private set
    // A tablet starts with a wider grid (6 by 5) than a phone (4 by 6), using the room it has.
    var layout by mutableStateOf(load("layout") { emptyLayout() })
        private set

    /** An empty Home grid for this device: 6 by 5 on a tablet (more room), 4 by 6 on a phone. */
    private fun emptyLayout() = if (platform.tablet) HomeLayout(columns = 6, rows = 5) else HomeLayout()

    /** The most Home columns this device allows: 8 on a tablet, 6 on a phone. */
    val maxColumns: Int get() = if (platform.tablet) 8 else 6
    var profiles by mutableStateOf(load<List<Profile>>("profiles") { emptyList() })
        private set
    var weather by mutableStateOf<Weather?>(null)
        private set
    var weatherError by mutableStateOf<String?>(null)
        private set
    /** Bumped to replay ambient light (on resume) without animating while idle. */
    var wake by mutableStateOf(0)
        private set

    private inline fun <reified T> load(key: String, default: () -> T): T = try {
        platform.read(key)?.let { FormaJson.decodeFromString<T>(it) } ?: default()
    } catch (e: Throwable) {
        default()
    }

    private var saveJob: Job? = null
    private fun persist() {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(250)
            platform.write("prefs", FormaJson.encodeToString(Prefs.serializer(), prefs))
            platform.write("layout", FormaJson.encodeToString(HomeLayout.serializer(), layout))
            platform.write("profiles", FormaJson.encodeToString(kotlinx.serialization.builtins.ListSerializer(Profile.serializer()), profiles))
        }
    }

    fun updatePrefs(block: (Prefs) -> Prefs) {
        prefs = block(prefs)
        applyMotion()
        persist()
    }

    fun updateLayout(block: (HomeLayout) -> HomeLayout) {
        layout = block(layout)
        persist()
    }

    fun applyMotion() {
        Motion.reduced = prefs.reduceMotion || platform.systemReducedMotion()
        Motion.intensity = if (Motion.reduced) 0f else prefs.motionIntensity * theme.motion
        com.rovian.forma.perf.HyperOH.enabled = prefs.hyperOH
        val hyper = com.rovian.forma.perf.HyperOH.profile
        Motion.durationScale = hyper.durationScale
        Motion.stiffnessScale = hyper.stiffnessScale
    }

    fun wakeUp() { wake++ }

    // ---- Themes -------------------------------------------------------------------------

    val allThemes: List<ThemeSpec> get() = BuiltInThemes.all + prefs.customThemes
    val theme: ThemeSpec get() = allThemes.firstOrNull { it.id == prefs.themeId } ?: BuiltInThemes.WarmWhite

    /** Whether the phone (or Windows) is in dark mode; set by the UI, used by Follow the phone. */
    var systemDark by mutableStateOf(false)

    /** The theme as it is shown: the chosen theme in the person's Look (Spatial Glass light and dark). */
    val activeTheme: ThemeSpec get() = theme.resolve(prefs.look, systemDark)

    fun setLook(look: Look) {
        if (look == prefs.look) return
        updatePrefs { it.copy(look = look) }
        publishTheme()
    }

    fun applyTheme(id: String) {
        if (id == prefs.themeId) return
        updatePrefs { it.copy(previousThemeId = it.themeId, themeId = id) }
        publishTheme()
    }

    fun revertTheme() { prefs.previousThemeId?.let { applyTheme(it) } }
    fun restoreDefaultTheme() = applyTheme(BuiltInThemes.WarmWhite.id)

    fun saveCustomTheme(spec: ThemeSpec): ThemeSpec {
        val s = if (BuiltInThemes.all.any { it.id == spec.id } || spec.id.isBlank()) spec.copy(id = "custom-" + newId(), basedOn = spec.id) else spec
        updatePrefs { p -> p.copy(customThemes = p.customThemes.filterNot { it.id == s.id } + s) }
        return s
    }

    fun deleteCustomTheme(id: String) {
        updatePrefs { p -> p.copy(customThemes = p.customThemes.filterNot { it.id == id }, themeId = if (p.themeId == id) "rovian" else p.themeId) }
    }

    fun publishTheme() {
        try { platform.publishTheme(FormaJson.encodeToString(ThemeSpec.serializer(), activeTheme)) } catch (_: Throwable) {}
    }

    // ---- Icons --------------------------------------------------------------------------

    val globalAppearance: IconAppearance get() = prefs.iconAppearance ?: theme.iconAppearance
    fun appearanceFor(appKey: String): IconAppearance = prefs.iconOverrides[appKey] ?: globalAppearance

    fun setOverride(appKey: String, a: IconAppearance?) = updatePrefs {
        it.copy(iconOverrides = if (a == null) it.iconOverrides - appKey else it.iconOverrides + (appKey to a))
    }

    // ---- Apps ---------------------------------------------------------------------------

    fun appByKey(key: String): AppInfo? = platform.apps.value.firstOrNull { it.key == key }
    fun visibleApps(): List<AppInfo> = platform.apps.value.filter { it.key !in prefs.hiddenApps }

    fun launch(app: AppInfo, mode: com.rovian.forma.model.LaunchMode = com.rovian.forma.model.LaunchMode.NORMAL) {
        platform.launch(app, mode)
        val hour = ((now() / 3_600_000L) % 24).toInt()
        updatePrefs { p ->
            val h = (p.hourly[app.key] ?: List(24) { 0 }).toMutableList().also { it[hour] = it[hour] + 1 }
            p.copy(
                launchCounts = p.launchCounts + (app.key to ((p.launchCounts[app.key] ?: 0) + 1)),
                lastLaunched = p.lastLaunched + (app.key to now()),
                hourly = p.hourly + (app.key to h),
            )
        }
    }

    /** On-device suggestions: frequency at this hour, plus recency. Nothing is uploaded. */
    fun suggestions(count: Int = 4): List<AppInfo> {
        if (!prefs.suggestions) return emptyList()
        val hour = ((now() / 3_600_000L) % 24).toInt()
        val apps = visibleApps()
        return apps.map { a ->
            val h = prefs.hourly[a.key]
            val hourScore = if (h == null) 0.0 else (h[hour] * 3 + h[(hour + 23) % 24] + h[(hour + 1) % 24]).toDouble()
            val recency = prefs.lastLaunched[a.key]?.let { 1.0 / (1 + (now() - it) / 3_600_000.0) } ?: 0.0
            a to hourScore + recency * 4 + (prefs.launchCounts[a.key] ?: 0) * 0.05
        }.filter { it.second > 0 }.sortedByDescending { it.second }.take(count).map { it.first }
    }

    fun recents(count: Int = 8): List<AppInfo> = prefs.lastLaunched.entries.sortedByDescending { it.value }
        .mapNotNull { appByKey(it.key) }.filter { it.key !in prefs.hiddenApps }.take(count)

    fun toggleHidden(key: String) = updatePrefs { it.copy(hiddenApps = if (key in it.hiddenApps) it.hiddenApps - key else it.hiddenApps + key) }
    fun togglePinned(key: String) = updatePrefs { it.copy(pinnedApps = if (key in it.pinnedApps) it.pinnedApps - key else it.pinnedApps + key) }

    // ---- Home layout --------------------------------------------------------------------

    /**
     * The Rovian Spatial benchmark arrangement: a date widget and app tiles on the first page with the
     * lower half of the wallpaper left empty, and an information page beside it.
     */
    fun ensureLayout(apps: List<AppInfo>) {
        if (layout.pages.isNotEmpty() || apps.isEmpty()) return
        val used = mutableSetOf<String>()
        fun find(vararg hints: String): String? = apps.firstOrNull { a ->
            a.key !in used && hints.any { a.packageName.contains(it, true) || a.label.contains(it, true) }
        }?.key?.also { used += it }
        val dock = listOfNotNull(
            find("dialer", "contacts.phone", "Phone"),
            find("messaging", "mms", "Messages", "whatsapp"),
            find("sbrowser", "chrome", "browser", "Edge", "Firefox"),
            find("camera", "Camera"),
        )
        val wanted = listOf(
            arrayOf("notes", "keep", "Notes"), arrayOf("spotify", "music", "Music", "youtube.music"), arrayOf("gm", "mail", "Gmail", "Email"),
            arrayOf("maps", "Maps", "waze"), arrayOf("gallery", "photos", "Gallery", "Photos"), arrayOf("calendar", "Calendar"),
            arrayOf("weather", "Weather"), arrayOf("wallet", "pay", "Wallet"), arrayOf("clock", "Clock"),
            arrayOf("myfiles", "files", "Files"), arrayOf("settings", "Settings"), arrayOf("youtube", "YouTube"),
        )
        val picks = wanted.mapNotNull { find(*it) }.toMutableList()
        apps.filter { it.key !in used && !it.isSystem }.forEach { if (picks.size < 12) { picks += it.key; used += it.key } }
        apps.filter { it.key !in used }.forEach { if (picks.size < 12) { picks += it.key; used += it.key } }
        // A tablet gets a wider grid (6 by 5): apps fill the four columns beside the date, then a row below.
        val tablet = platform.tablet
        val cols = if (tablet) 6 else 4
        val slots = (0 until 2 * (cols - 2)).map { (2 + it % (cols - 2)) to (it / (cols - 2)) } + (0 until 2 * cols).map { (it % cols) to (2 + it / cols) }
        val main = mutableListOf<HomeItem>(HomeItem.Widget(newId(), WidgetKind.DATE, 0, 0, 2, 2))
        picks.take(minOf(12, slots.size)).forEachIndexed { i, k -> main += HomeItem.App(newId(), k, slots[i].first, slots[i].second) }
        val info = HomePage(newId(), if (tablet) listOf(
            HomeItem.Widget(newId(), WidgetKind.AGENDA, 0, 0, 4, 2),
            HomeItem.Widget(newId(), WidgetKind.WEATHER, 4, 0, 2, 2),
            HomeItem.Widget(newId(), WidgetKind.BATTERY, 0, 2, 2, 2),
            HomeItem.Widget(newId(), WidgetKind.MUSIC, 2, 2, 4, 2),
        ) else listOf(
            HomeItem.Widget(newId(), WidgetKind.AGENDA, 0, 0, 4, 2),
            HomeItem.Widget(newId(), WidgetKind.WEATHER, 0, 2, 2, 2),
            HomeItem.Widget(newId(), WidgetKind.BATTERY, 2, 2, 2, 2),
            HomeItem.Widget(newId(), WidgetKind.MUSIC, 0, 4, 4, 2),
        ))
        updateLayout { HomeLayout(pages = listOf(HomePage(newId(), main), info), dock = dock, columns = cols, rows = if (tablet) 5 else 6) }
    }

    /** One-time move to Rovian Spatial (v3) for existing installs; personal themes and data are kept. */
    private fun migrateDesign() {
        if (prefs.designVersion >= 3) return
        // Keep the person's current Home as a profile before the new design replaces it.
        if (layout.pages.any { it.items.isNotEmpty() }) {
            profiles = profiles + com.rovian.forma.model.Profile(newId(), "My Home before Rovian Spatial", layout, prefs.themeId, prefs.iconAppearance, prefs.wallpaper, prefs.showLabels)
        }
        prefs = prefs.copy(
            designVersion = 3, previousThemeId = prefs.themeId, themeId = BuiltInThemes.WarmWhite.id, iconAppearance = null,
            island = false, nebulaEnabled = false, showLabels = false, iconSize = 1f,
            wallpaper = prefs.wallpaper.copy(kind = com.rovian.forma.model.WallpaperKind.THEME),
        )
        layout = emptyLayout()
        persist()
    }

    private fun occupied(page: HomePage, except: String? = null): Set<Pair<Int, Int>> = buildSet {
        page.items.filter { it.id != except }.forEach { item ->
            for (x in item.x until item.x + item.w) for (y in item.y until item.y + item.h) add(x to y)
        }
    }

    fun fits(page: HomePage, x: Int, y: Int, w: Int, h: Int, except: String? = null): Boolean {
        if (x < 0 || y < 0 || x + w > layout.columns || y + h > layout.rows) return false
        val occ = occupied(page, except)
        for (cx in x until x + w) for (cy in y until y + h) if ((cx to cy) in occ) return false
        return true
    }

    private fun freeSpot(page: HomePage, w: Int, h: Int): Pair<Int, Int>? {
        for (y in 0..layout.rows - h) for (x in 0..layout.columns - w) if (fits(page, x, y, w, h)) return x to y
        return null
    }

    private fun placeOnPage(preferred: Int, w: Int, h: Int, make: (Int, Int) -> HomeItem) {
        updateLayout { l ->
            val pages = l.pages.toMutableList()
            val order = (listOf(preferred) + pages.indices.filter { it != preferred }).filter { it in pages.indices }
            for (i in order) {
                val spot = freeSpot(pages[i], w, h)
                if (spot != null) {
                    pages[i] = pages[i].copy(items = pages[i].items + make(spot.first, spot.second))
                    return@updateLayout l.copy(pages = pages)
                }
            }
            pages += HomePage(newId(), listOf(make(0, 0)))
            l.copy(pages = pages)
        }
    }

    fun addAppToHome(appKey: String, page: Int) = placeOnPage(page, 1, 1) { x, y -> HomeItem.App(newId(), appKey, x, y) }

    fun addWidget(kind: WidgetKind, page: Int, hostedId: Int = -1) {
        val w = if (kind.minW > layout.columns) layout.columns else kind.minW
        placeOnPage(page, w, kind.minH) { x, y ->
            HomeItem.Widget(newId(), kind, x, y, w, kind.minH, hostedId = hostedId,
                stack = if (kind == WidgetKind.STACK) listOf(WidgetKind.CALENDAR, WidgetKind.WEATHER, WidgetKind.BATTERY) else emptyList())
        }
    }

    fun removeItem(itemId: String) = updateLayout { l ->
        l.copy(pages = l.pages.map { p ->
            p.items.firstOrNull { it.id == itemId }?.let { (it as? HomeItem.Widget)?.takeIf { w -> w.hostedId >= 0 }?.let { w -> platform.removeHostedWidget(w.hostedId) } }
            p.copy(items = p.items.filterNot { it.id == itemId })
        })
    }

    fun moveItem(itemId: String, toPage: Int, x: Int, y: Int): Boolean {
        val fromPage = layout.pages.indexOfFirst { p -> p.items.any { it.id == itemId } }
        if (fromPage < 0 || toPage !in layout.pages.indices) return false
        val item = layout.pages[fromPage].items.first { it.id == itemId }
        val target = layout.pages[toPage]
        if (!fits(target, x, y, item.w, item.h, except = itemId)) {
            // dropping an app on an app makes a folder
            val hit = target.items.firstOrNull { x >= it.x && x < it.x + it.w && y >= it.y && y < it.y + it.h }
            if (item is HomeItem.App && hit is HomeItem.App && hit.id != item.id) { makeFolder(item, hit, toPage); return true }
            if (item is HomeItem.App && hit is HomeItem.Folder) { addToFolder(hit.id, item.appKey); removeItem(item.id); return true }
            return false
        }
        updateLayout { l ->
            val pages = l.pages.toMutableList()
            pages[fromPage] = pages[fromPage].copy(items = pages[fromPage].items.filterNot { it.id == itemId })
            pages[toPage] = pages[toPage].copy(items = pages[toPage].items + item.moved(x, y))
            l.copy(pages = pages)
        }
        return true
    }

    private fun makeFolder(a: HomeItem.App, b: HomeItem.App, page: Int) = updateLayout { l ->
        val pages = l.pages.map { p -> p.copy(items = p.items.filterNot { it.id == a.id || it.id == b.id }) }.toMutableList()
        pages[page] = pages[page].copy(items = pages[page].items + HomeItem.Folder(newId(), "Folder", listOf(b.appKey, a.appKey), b.x, b.y))
        l.copy(pages = pages)
    }

    fun addToFolder(folderId: String, appKey: String) = updateLayout { l ->
        l.copy(pages = l.pages.map { p -> p.copy(items = p.items.map { if (it is HomeItem.Folder && it.id == folderId && appKey !in it.appKeys) it.copy(appKeys = it.appKeys + appKey) else it }) })
    }

    fun updateFolder(folderId: String, name: String? = null, removeKey: String? = null) = updateLayout { l ->
        l.copy(pages = l.pages.map { p ->
            p.copy(items = p.items.mapNotNull {
                if (it is HomeItem.Folder && it.id == folderId) {
                    val keys = if (removeKey != null) it.appKeys - removeKey else it.appKeys
                    when {
                        keys.isEmpty() -> null
                        keys.size == 1 && removeKey != null -> HomeItem.App(newId(), keys.first(), it.x, it.y)
                        else -> it.copy(name = name ?: it.name, appKeys = keys)
                    }
                } else it
            })
        })
    }

    fun resizeWidget(itemId: String, w: Int, h: Int): Boolean {
        val pageIdx = layout.pages.indexOfFirst { p -> p.items.any { it.id == itemId } }
        if (pageIdx < 0) return false
        val item = layout.pages[pageIdx].items.first { it.id == itemId } as? HomeItem.Widget ?: return false
        if (!fits(layout.pages[pageIdx], item.x, item.y, w, h, except = itemId)) return false
        updateLayout { l -> l.copy(pages = l.pages.map { p -> p.copy(items = p.items.map { if (it.id == itemId) item.copy(w = w, h = h) else it }) }) }
        return true
    }

    fun setWidgetMaterial(itemId: String, m: MaterialKind?) = updateLayout { l ->
        l.copy(pages = l.pages.map { p -> p.copy(items = p.items.map { if (it.id == itemId && it is HomeItem.Widget) it.copy(material = m) else it }) })
    }

    fun setStack(itemId: String, kinds: List<WidgetKind>) = updateLayout { l ->
        l.copy(pages = l.pages.map { p -> p.copy(items = p.items.map { if (it.id == itemId && it is HomeItem.Widget) it.copy(stack = kinds) else it }) })
    }

    fun addPage() = updateLayout { it.copy(pages = it.pages + HomePage(newId())) }
    fun removePage(index: Int) = updateLayout { l -> if (l.pages.size <= 1) l else l.copy(pages = l.pages.filterIndexed { i, _ -> i != index }) }

    fun setDock(keys: List<String>) = updateLayout { it.copy(dock = keys.distinct().take(5)) }
    fun toggleDock(key: String) = updateLayout { l ->
        l.copy(dock = if (key in l.dock) l.dock - key else (l.dock + key).take(5))
    }

    fun setGrid(columns: Int, rows: Int) = updateLayout { l ->
        // keep items that still fit; move the rest to a new page rather than deleting them
        val overflow = mutableListOf<HomeItem>()
        val pages = l.pages.map { p ->
            val (keep, out) = p.items.partition { it.x + it.w <= columns && it.y + it.h <= rows }
            overflow += out; p.copy(items = keep)
        }.toMutableList()
        if (overflow.isNotEmpty()) {
            var x = 0; var y = 0
            val placed = overflow.map { item ->
                val w = item.w.coerceAtMost(columns); val h = item.h.coerceAtMost(rows)
                if (x + w > columns) { x = 0; y += 1 }
                val r = when (item) { is HomeItem.Widget -> item.copy(x = x, y = y, w = w, h = h); else -> item.moved(x, y) }
                x += w; r
            }
            pages += HomePage(newId(), placed)
        }
        l.copy(columns = columns, rows = rows, pages = pages)
    }

    // ---- Tasks & notes (local, real data) ----------------------------------------------

    fun addTask(text: String) { if (text.isNotBlank()) updatePrefs { it.copy(tasks = it.tasks + TaskItem(newId(), text.trim())) } }
    fun toggleTask(id: String) = updatePrefs { p -> p.copy(tasks = p.tasks.map { if (it.id == id) it.copy(done = !it.done) else it }) }
    fun removeTask(id: String) = updatePrefs { p -> p.copy(tasks = p.tasks.filterNot { it.id == id }) }
    fun setNote(text: String) = updatePrefs { it.copy(note = text) }

    fun addPair(a: String, b: String) = updatePrefs { it.copy(appPairs = it.appPairs + AppPair(newId(), a, b)) }
    fun removePair(id: String) = updatePrefs { p -> p.copy(appPairs = p.appPairs.filterNot { it.id == id }) }

    // ---- Profiles -----------------------------------------------------------------------

    fun saveProfile(name: String) {
        val p = Profile(newId(), name, layout, prefs.themeId, prefs.iconAppearance, prefs.wallpaper, prefs.showLabels)
        profiles = profiles + p; persist()
    }

    fun applyProfile(id: String) {
        val p = profiles.firstOrNull { it.id == id } ?: return
        layout = p.layout
        updatePrefs { it.copy(previousThemeId = it.themeId, themeId = p.themeId, iconAppearance = p.iconAppearance, wallpaper = p.wallpaper, showLabels = p.showLabels) }
    }

    fun deleteProfile(id: String) { profiles = profiles.filterNot { it.id == id }; persist() }

    // ------------------------------------------------------------------ Soreno comes with Forma

    /** Soreno, Rovian's app store. Forma fetches its newest release from GitHub and Android installs it. */
    val soreno = com.rovian.forma.platform.GitHubApp("Soreno", "thysbango-star/Soreno", "Soreno.apk", "com.rovian.soreno")
    var sorenoGet by mutableStateOf(com.rovian.forma.platform.GetState())
        private set
    private var sorenoJob: Job? = null
    private var sorenoInstallWanted = false

    fun sorenoInstalled(apps: List<AppInfo>): Boolean = apps.any { it.packageName == soreno.packageName }

    /**
     * Gets Soreno: downloads it (if it isn't already downloaded and checked), then, when [install], asks Android to
     * install it. A download already running carries on into the install.
     */
    fun getSoreno(install: Boolean = true) {
        if (!platform.canInstallApps || sorenoInstalled(platform.apps.value)) return
        if (install) sorenoInstallWanted = true
        if (sorenoJob?.isActive == true) return
        sorenoJob = scope.launch {
            val ready = platform.downloadApp(soreno) { sorenoGet = it }
            if (ready && sorenoInstallWanted) {
                sorenoInstallWanted = false
                platform.installApp(soreno) { sorenoGet = it }
            }
        }
    }

    /** On Wi-Fi, downloads Soreno quietly so it's ready by the time you reach it in setup. Never on mobile data. */
    fun prefetchSoreno() { if (platform.unmeteredNetwork && sorenoGet.step == com.rovian.forma.platform.GetStep.IDLE) getSoreno(install = false) }

    fun createPresetProfiles() {
        if (profiles.isNotEmpty()) return
        val base = layout
        profiles = listOf(
            Profile(newId(), "Spatial Glass", base, "rovian", IconAppearance.SPATIAL, prefs.wallpaper, true),
            Profile(newId(), "Minimal", base.copy(pages = base.pages.map { p -> p.copy(items = p.items.filter { it !is HomeItem.Widget || it.kind == WidgetKind.CLOCK || it.kind == WidgetKind.SPATIAL_CLOCK }) }), "ivory-taupe", IconAppearance.TINTED, prefs.wallpaper, false),
            Profile(newId(), "Productivity", base, "rovian-light", IconAppearance.ORIGINAL, prefs.wallpaper, true),
            Profile(newId(), "Gaming", base, "ember", IconAppearance.DARK, prefs.wallpaper, true),
            Profile(newId(), "Creative", base, "arctic-bloom", IconAppearance.GLASS, prefs.wallpaper, true),
        )
        persist()
    }

    fun exportJson(): String = FormaJson.encodeToString(ExportBundle.serializer(), ExportBundle(prefs = prefs, layout = layout, profiles = profiles))

    fun importJson(text: String): Boolean = try {
        val b = FormaJson.decodeFromString(ExportBundle.serializer(), text)
        prefs = b.prefs; layout = b.layout; profiles = b.profiles; persist(); true
    } catch (e: Throwable) { false }

    fun resetLayout() { updateLayout { emptyLayout() }; ensureLayout(platform.apps.value) }

    // ---- Weather (Open-Meteo, cached, no location tracking) -----------------------------

    private var weatherJob: Job? = null
    fun refreshWeather(force: Boolean = false) {
        val w = weather
        if (!force && w != null && now() - w.fetchedAt < 30 * 60_000L && w.city == prefs.weatherCity) return
        if (weatherJob?.isActive == true) return
        weatherJob = scope.launch(Dispatchers.Default) {
            try {
                val city = prefs.weatherCity.trim().ifEmpty { "Johannesburg" }
                val geo = platform.httpGet("https://geocoding-api.open-meteo.com/v1/search?count=1&name=" + city.replace(" ", "%20"))
                if (geo == null) { weatherError = "Offline. Showing the last forecast."; return@launch }
                val r = FormaJson.parseToJsonElement(geo).jsonObject["results"]?.jsonArray?.firstOrNull()?.jsonObject
                if (r == null) { weatherError = "Couldn't find \"$city\"."; return@launch }
                val lat = r["latitude"]!!.jsonPrimitive.double
                val lon = r["longitude"]!!.jsonPrimitive.double
                val name = r["name"]?.jsonPrimitive?.content ?: city
                val body = platform.httpGet("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,weather_code,is_day&daily=temperature_2m_max,temperature_2m_min&hourly=temperature_2m&forecast_days=1&timezone=auto")
                    ?: run { weatherError = "Offline. Showing the last forecast."; return@launch }
                val o = FormaJson.parseToJsonElement(body).jsonObject
                val cur = o["current"]!!.jsonObject
                val daily = o["daily"]!!.jsonObject
                val hourlyTemps = o["hourly"]?.jsonObject?.get("temperature_2m")?.jsonArray?.mapIndexed { i, e -> i to e.jsonPrimitive.double } ?: emptyList()
                val wx = Weather(
                    city = name,
                    tempC = cur["temperature_2m"]!!.jsonPrimitive.double,
                    code = cur["weather_code"]!!.jsonPrimitive.int,
                    isDay = cur["is_day"]?.jsonPrimitive?.int == 1,
                    highC = daily["temperature_2m_max"]!!.jsonArray[0].jsonPrimitive.double,
                    lowC = daily["temperature_2m_min"]!!.jsonArray[0].jsonPrimitive.double,
                    fetchedAt = now(), hourly = hourlyTemps,
                )
                weather = wx; weatherError = null
                platform.write("weather", "${wx.city}|${wx.tempC}|${wx.code}|${wx.highC}|${wx.lowC}|${wx.isDay}|${wx.fetchedAt}")
            } catch (e: Throwable) {
                weatherError = "Weather is unavailable right now."
            }
        }
    }

    init {
        platform.read("weather")?.split("|")?.takeIf { it.size >= 7 }?.let {
            try { weather = Weather(it[0], it[1].toDouble(), it[2].toInt(), it[3].toDouble(), it[4].toDouble(), it[5].toBoolean(), it[6].toLong()) } catch (_: Throwable) {}
        }
        migrateDesign()
        applyMotion()
    }
}

fun weatherLabel(code: Int): String = when (code) {
    0 -> "Clear"; 1 -> "Mostly clear"; 2 -> "Partly cloudy"; 3 -> "Overcast"
    45, 48 -> "Fog"; 51, 53, 55 -> "Drizzle"; 56, 57 -> "Freezing drizzle"
    61, 63, 65 -> "Rain"; 66, 67 -> "Freezing rain"; 71, 73, 75, 77 -> "Snow"
    80, 81, 82 -> "Showers"; 85, 86 -> "Snow showers"; 95 -> "Thunderstorm"; 96, 99 -> "Storm with hail"
    else -> "—"
}
