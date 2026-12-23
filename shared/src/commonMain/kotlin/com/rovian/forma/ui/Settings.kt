package com.rovian.forma.ui

import com.rovian.forma.design.LocalWide
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxHeight
import com.rovian.forma.design.GlassRole
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.overlaySurface
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.design.glass
import com.rovian.forma.design.shapeLg
import com.rovian.forma.model.CentreMode
import com.rovian.forma.model.MaterialKind
import com.rovian.forma.model.PermissionKind
import com.rovian.forma.model.PlatformKind
import com.rovian.forma.model.RenderProfile
import com.rovian.forma.model.SwipeDownAction
import com.rovian.forma.model.SystemTarget
import com.rovian.forma.state.FormaStore

@Composable
fun SettingsScreen(store: FormaStore, nav: FormaNav, page: SettingsPage, images: WallpaperImages) {
    var query by remember { mutableStateOf("") }
    // On a tablet (or any wide window) Settings is two panes, as on iPad: the sections on the left, the chosen
    // section on the right. Picking a section changes the right pane; Back leaves Settings.
    if (LocalWide.current) {
        var detail by remember(page) { mutableStateOf(if (page == SettingsPage.MAIN) SettingsPage.HOME else page) }
        val open: (Route) -> Unit = { r -> if (r is Route.Settings && r.page != SettingsPage.MAIN) detail = r.page else nav.push(r) }
        Box(Modifier.fillMaxSize().overlaySurface()) {
            Row(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
                Column(Modifier.width(360.dp).fillMaxHeight()) {
                    ScreenHeader(SettingsPage.MAIN.title, onBack = { nav.back() })
                    LazyColumn(Modifier.weight(1f).padding(horizontal = Space.s4)) {
                        mainPage(store, nav, query, { query = it }, open, selected = detail)
                        item { Spacer(Modifier.height(Space.s12)) }
                    }
                }
                Box(Modifier.width(1.dp).fillMaxHeight().background(LocalPalette.current.ink.copy(alpha = 0.08f)))
                Column(Modifier.weight(1f).fillMaxHeight()) {
                    T(detail.title, TypeScale.title2, modifier = Modifier.padding(horizontal = Space.s6, vertical = Space.s4))
                    androidx.compose.animation.AnimatedContent(detail, label = "settings-detail",
                        transitionSpec = { androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(180)) togetherWith androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(120)) },
                    ) { d ->
                        LazyColumn(Modifier.fillMaxSize().padding(horizontal = Space.s6)) {
                            settingsPage(store, nav, d, query, { query = it }, open)
                            item { Spacer(Modifier.height(Space.s12)) }
                        }
                    }
                }
            }
        }
        return
    }
    Box(Modifier.fillMaxSize().overlaySurface()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
            ScreenHeader(page.title, onBack = { nav.back() })
            LazyColumn(Modifier.weight(1f).padding(horizontal = Space.s4)) {
                settingsPage(store, nav, page, query, { query = it }) { nav.push(it) }
                item { Spacer(Modifier.height(Space.s12)) }
            }
        }
    }
}

/** One Settings section's rows. [open] opens a route: on a phone it stacks; in two panes, sections replace the right pane. */
private fun LazyListScope.settingsPage(store: FormaStore, nav: FormaNav, page: SettingsPage, query: String, onQuery: (String) -> Unit, open: (Route) -> Unit) {
    when (page) {
        SettingsPage.MAIN -> mainPage(store, nav, query, onQuery, open)
        SettingsPage.HOME -> homePage(store, nav)
        SettingsPage.APPEARANCE -> appearancePage(store, nav)
        SettingsPage.ICONS -> item { SettingRow("Open Icon Studio", null, Icons.Rounded.AutoAwesome, onClick = { nav.replace(Route.IconStudio) }) }
        SettingsPage.MOTION -> motionPage(store, nav)
        SettingsPage.NOTIFICATIONS -> notificationsPage(store)
        SettingsPage.CONTROL_CENTRE -> centrePage(store)
        SettingsPage.APPS -> appsPage(store)
        SettingsPage.SEARCH -> searchPage(store)
        SettingsPage.PRIVACY -> privacyPage(store)
        SettingsPage.EXPERIENCE -> experiencePage(store)
        SettingsPage.PROFILES -> profilesPage(store)
        SettingsPage.EXO -> exoPage(store)
        SettingsPage.NEBULA -> nebulaPage(store, nav)
        SettingsPage.BACKUP -> backupPage(store)
        SettingsPage.ABOUT -> aboutPage(store)
        SettingsPage.WEATHER -> weatherPage(store)
    }
}

private fun LazyListScope.mainPage(store: FormaStore, nav: FormaNav, query: String, onQuery: (String) -> Unit, open: (Route) -> Unit, selected: SettingsPage? = null) {
    item {
        RovianTextField(query, onQuery, "Search settings, e.g. “make the screen darker”", Modifier.fillMaxWidth().padding(vertical = Space.s2), Icons.Rounded.Search)
    }
    if (query.isNotBlank()) {
        val hits = searchSettings(query, 8)
        item {
            GroupCard(Modifier.padding(top = Space.s2)) {
                if (hits.isEmpty()) SettingRow("No matches", "Try different words, or open Android settings.", Icons.Rounded.SearchOff, onClick = { store.platform.openSystem(SystemTarget.SETTINGS) })
                hits.forEach { e ->
                    SettingRow(e.title, e.where, if (e.system != null) Icons.Rounded.Settings else Icons.Rounded.AutoAwesome, badge = if (e.system != null) "System" else null, onClick = {
                        if (e.route != null) open(e.route) else e.system?.let { store.platform.openSystem(it) }
                    })
                }
            }
        }
        return
    }
    item { SectionTitle("Rovian") }
    item {
        GroupCard {
            SettingRow("Home screen", "Grid, labels, dock, pages, widgets", Icons.Rounded.GridView, onClick = { open(Route.Settings(SettingsPage.HOME)) })
            SettingRow("Themes", store.theme.name, Icons.Rounded.Palette, onClick = { open(Route.Themes) })
            SettingRow("Icons", store.globalAppearance.label, Icons.Rounded.AutoAwesome, onClick = { open(Route.IconStudio) })
            SettingRow("Wallpaper and Depth", null, Icons.Rounded.Wallpaper, onClick = { open(Route.WallpaperStudio) })
            SettingRow("Motion and effects", store.prefs.renderProfile.label, Icons.Rounded.Animation, onClick = { open(Route.Settings(SettingsPage.MOTION)) })
            SettingRow("Control Centre", store.prefs.centreMode.label, Icons.Rounded.Tune, onClick = { open(Route.Settings(SettingsPage.CONTROL_CENTRE)) })
            SettingRow("Notifications", store.prefs.grouping.label, Icons.Rounded.Notifications, onClick = { open(Route.Settings(SettingsPage.NOTIFICATIONS)) })
            SettingRow("Apps", "Hidden, pinned and suggestions", Icons.Rounded.Apps, onClick = { open(Route.Settings(SettingsPage.APPS)) })
            SettingRow("Search", store.prefs.searchScope.label, Icons.Rounded.Search, onClick = { open(Route.Settings(SettingsPage.SEARCH)) })
            SettingRow("Profiles", "${store.profiles.size} saved", Icons.Rounded.Layers, onClick = { open(Route.Settings(SettingsPage.PROFILES)) })
            SettingRow("Weather", store.prefs.weatherCity, Icons.Rounded.WbSunny, onClick = { open(Route.Settings(SettingsPage.WEATHER)) })
        }
    }
    item { SectionTitle("Intelligence and ecosystem") }
    item {
        GroupCard {
            SettingRow("Rovian Intelligence", "Writing tools, summaries, look-up, smart replies", Icons.Rounded.AutoAwesome, onClick = { open(Route.Settings(SettingsPage.NEBULA)) })
            SettingRow("EXO", "Connected Rovian apps and devices", Icons.Rounded.Hub, onClick = { open(Route.Settings(SettingsPage.EXO)) })
            SettingRow("Privacy and permissions", "What Rovian can access, and why", Icons.Rounded.Shield, onClick = { open(Route.Settings(SettingsPage.PRIVACY)) })
        }
    }
    item { SectionTitle("Your device") }
    item {
        GroupCard {
            SettingRow("Experience Manager", "Switch between Rovian and " + (if (store.platform.kind == PlatformKind.ANDROID) "Samsung One UI" else "the Windows desktop"),
                Icons.Rounded.SwapHoriz, onClick = { open(Route.Settings(SettingsPage.EXPERIENCE)) })
            SettingRow("Backup and restore", "Export your setup", Icons.Rounded.Backup, onClick = { open(Route.Settings(SettingsPage.BACKUP)) })
            SettingRow("All device settings", "Opens " + (if (store.platform.kind == PlatformKind.ANDROID) "Android" else "Windows") + " settings", Icons.Rounded.Settings, badge = "System",
                onClick = { store.platform.openSystem(SystemTarget.SETTINGS) })
            SettingRow("About Rovian", "What works, what needs permissions", Icons.Rounded.Info, onClick = { open(Route.Settings(SettingsPage.ABOUT)) })
        }
    }
    item { SectionTitle("Quick routes to system settings") }
    item {
        GroupCard {
            listOf(SystemTarget.DISPLAY to Icons.Rounded.LightMode, SystemTarget.SOUND to Icons.Rounded.VolumeUp, SystemTarget.BATTERY to Icons.Rounded.BatteryFull,
                SystemTarget.STORAGE to Icons.Rounded.Storage, SystemTarget.SECURITY to Icons.Rounded.Lock, SystemTarget.ACCESSIBILITY to Icons.Rounded.Accessibility,
                SystemTarget.ACCOUNTS to Icons.Rounded.AccountCircle, SystemTarget.ABOUT to Icons.Rounded.Smartphone).forEach { (t, i) ->
                SettingRow(t.label, null, i, badge = "System", onClick = { store.platform.openSystem(t) })
            }
        }
    }
}

private fun LazyListScope.homePage(store: FormaStore, nav: FormaNav) {
    val prefs = store.prefs
    val layout = store.layout
    item { SectionTitle("Icons") }
    item { IconSizeChooser(store) }
    item { SectionTitle("Grid") }
    item {
        GroupCard {
            SliderRow("Columns", layout.columns.toFloat(), 3f..store.maxColumns.toFloat(), "${layout.columns}") { store.setGrid(it.toInt().coerceIn(3, store.maxColumns), layout.rows) }
            SliderRow("Rows", layout.rows.toFloat(), 4f..8f, "${layout.rows}") { store.setGrid(layout.columns, it.toInt().coerceIn(4, 8)) }
            SliderRow("Spacing", prefs.spacing, 0.4f..1.8f) { v -> store.updatePrefs { it.copy(spacing = v) } }
            SliderRow("Fine-tune icon size", prefs.iconSize, 0.75f..1.3f, "${(prefs.iconSize * 100).toInt()}%") { v -> store.updatePrefs { it.copy(iconSize = v) } }
            ToggleRow("App names", checked = prefs.showLabels) { v -> store.updatePrefs { it.copy(showLabels = v) } }
        }
    }
    item { SectionTitle("Layout") }
    item {
        GroupCard {
            SettingRow("Edit Home screen", "Move, group into folders, resize widgets", Icons.Rounded.Edit, onClick = { nav.home(); nav.editMode = true })
            SettingRow("Add a widget", null, Icons.Rounded.Widgets, onClick = { nav.replace(Route.AddWidget(1)) })
            SettingRow("Add a page", "${layout.pages.size} pages", Icons.Rounded.AddBox, onClick = { store.addPage() })
            ToggleRow("Context Island", "The pill at the top that shows what matters now", prefs.island) { v -> store.updatePrefs { it.copy(island = v) } }
            ToggleRow("Nebula bar", "The prompt bar above the dock", prefs.nebulaEnabled) { v -> store.updatePrefs { it.copy(nebulaEnabled = v) } }
            SettingRow("Reset layout", "Rebuilds a starter layout. Your apps stay installed.", Icons.Rounded.RestartAlt, onClick = { store.resetLayout() })
        }
    }
    item { SectionTitle("Dock") }
    item {
        GroupCard {
            val dock = layout.dock.mapNotNull { store.appByKey(it) }
            if (dock.isEmpty()) SettingRow("No apps in the dock", "Long-press an app and choose Add to dock.", Icons.Rounded.Dock)
            dock.forEach { a -> SettingRow(a.label, null, null, onClick = { store.toggleDock(a.key) }) { Badge("Remove") } }
        }
    }
    item { SectionTitle("Gestures") }
    item {
        GroupCard {
            Column(Modifier.padding(Space.s4)) {
                Muted("Swipe down on Home", TypeScale.caption)
                Spacer(Modifier.height(Space.s2))
                ChoiceChips(SwipeDownAction.entries, prefs.swipeDown, { it.label }) { v -> store.updatePrefs { it.copy(swipeDown = v) } }
                Spacer(Modifier.height(Space.s3))
                Muted("Swipe up on Home opens the App Library.", TypeScale.caption)
            }
        }
    }
}

private fun LazyListScope.appearancePage(store: FormaStore, nav: FormaNav) {
    item {
        GroupCard {
            SettingRow("Themes", store.theme.name, Icons.Rounded.Palette, onClick = { nav.replace(Route.Themes) })
            SettingRow("Icon Studio", store.globalAppearance.label, Icons.Rounded.AutoAwesome, onClick = { nav.replace(Route.IconStudio) })
            SettingRow("Wallpaper and Depth", null, Icons.Rounded.Wallpaper, onClick = { nav.replace(Route.WallpaperStudio) })
        }
    }
}

private fun LazyListScope.motionPage(store: FormaStore, nav: FormaNav) {
    val prefs = store.prefs
    item {
        GroupCard {
            SettingRow("UI 27 lab", "The new type, motion and components, for review", Icons.Rounded.Science, onClick = { nav.push(Route.Ui27Lab) })
        }
    }
    item { SectionTitle("Rendering profile") }
    item {
        OptionList(RenderProfile.entries, prefs.renderProfile, { it.label }, { it.blurb }) { rp -> store.updatePrefs { it.copy(renderProfile = rp) } }
    }
    item { SectionTitle("Motion") }
    item {
        GroupCard {
            ToggleRow("Reduce motion", "Replaces movement with quick fades. Rovian also follows Android's setting.", prefs.reduceMotion) { v -> store.updatePrefs { it.copy(reduceMotion = v) } }
            ToggleRow("Reduce transparency", "Solid surfaces instead of glass", prefs.reduceTransparency) { v -> store.updatePrefs { it.copy(reduceTransparency = v) } }
            SliderRow("Animation intensity", prefs.motionIntensity, 0f..1f) { v -> store.updatePrefs { it.copy(motionIntensity = v) } }
            SliderRow("Parallax", prefs.wallpaper.parallax, 0f..1f) { v -> store.updatePrefs { it.copy(wallpaper = it.wallpaper.copy(parallax = v)) } }
        }
    }
    item {
        Muted("Rovian only animates when something changes. On an idle Home screen nothing moves, so it doesn't drain the battery.", TypeScale.caption, modifier = Modifier.padding(Space.s3))
    }
}

private fun LazyListScope.notificationsPage(store: FormaStore) {
    val prefs = store.prefs
    item {
        GroupCard {
            if (!store.platform.hasPermission(PermissionKind.NOTIFICATIONS))
                SettingRow("Allow notification access", PermissionKind.NOTIFICATIONS.why, Icons.Rounded.NotificationsActive, onClick = { store.platform.requestPermission(PermissionKind.NOTIFICATIONS) })
            Column(Modifier.padding(Space.s4)) {
                Muted("Grouping", TypeScale.caption)
                Spacer(Modifier.height(Space.s2))
                ChoiceChips(com.rovian.forma.model.NotificationGrouping.entries, prefs.grouping, { it.label }) { v -> store.updatePrefs { it.copy(grouping = v) } }
                Spacer(Modifier.height(Space.s2))
                Muted("Intelligent keeps priority apps, conversations and calls on their own, summarises the rest, and suggests actions such as adding a booking to your calendar.", TypeScale.caption)
            }
            ToggleRow("Hide content on the lock glance", "Shows only the app name", prefs.privateOnLock) { v -> store.updatePrefs { it.copy(privateOnLock = v) } }
            SettingRow("Android notification settings", "Per-app channels, sounds and badges", Icons.Rounded.Settings, badge = "System", onClick = { store.platform.openSystem(SystemTarget.NOTIFICATIONS) })
        }
    }
    item { SectionTitle("Per app") }
    items(store.visibleApps(), key = { it.key }) { a ->
        val pri = a.packageName in prefs.priorityApps
        val quiet = a.packageName in prefs.mutedApps
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            AppIcon(a, store.appearanceFor(a.key), 32.dp)
            Spacer(Modifier.width(Space.s3))
            T(a.label, TypeScale.callout, modifier = Modifier.weight(1f), maxLines = 1)
            ChoiceChips(listOf("Normal", "Priority", "Quiet"), if (pri) "Priority" else if (quiet) "Quiet" else "Normal", { it }) { v ->
                store.updatePrefs {
                    it.copy(priorityApps = if (v == "Priority") it.priorityApps + a.packageName else it.priorityApps - a.packageName,
                        mutedApps = if (v == "Quiet") it.mutedApps + a.packageName else it.mutedApps - a.packageName)
                }
            }
        }
    }
}

private fun LazyListScope.centrePage(store: FormaStore) {
    val prefs = store.prefs
    item { SectionTitle("Layout") }
    item {
        OptionList(CentreMode.entries, prefs.centreMode, { it.label }, { it.blurb }) { m -> store.updatePrefs { it.copy(centreMode = m) } }
    }
    item {
        GroupCard(Modifier.padding(top = Space.s4)) {
            SettingRow("Reset tile order and sizes", null, Icons.Rounded.RestartAlt, onClick = { store.updatePrefs { it.copy(controlOrder = emptyList(), controlLarge = setOf("wifi", "bluetooth")) } })
        }
    }
    item { SectionTitle("How the controls work") }
    item {
        GroupCard {
            SettingRow("Direct", "Changes the setting right away (flashlight, volume, brightness and rotation once allowed, Do Not Disturb once allowed).", Icons.Rounded.Bolt)
            SettingRow("Opens system panel  ↗", "Android doesn't let other apps switch Wi-Fi, mobile data, Bluetooth, airplane mode or location. Rovian opens Android's own panel for these.", Icons.Rounded.NorthEast)
            SettingRow("Needs permission", "Tap once to allow. You can take it back in Privacy and permissions.", Icons.Rounded.Key)
            SettingRow("Samsung's quick panel", "Still there: swipe down from the very top edge of the screen.", Icons.Rounded.Info)
        }
    }
}

private fun LazyListScope.appsPage(store: FormaStore) {
    val prefs = store.prefs
    // Soreno, Rovian's app store, comes with Forma: get it (or open it) from here any time.
    if (store.platform.canInstallApps) {
        item { SectionTitle("App store") }
        item { SorenoCard(store) }
        item { SectionTitle("Suggestions") }
    }
    item {
        GroupCard {
            ToggleRow("App suggestions", "Worked out on this device from when you use apps. Never uploaded.", prefs.suggestions) { v -> store.updatePrefs { it.copy(suggestions = v) } }
            SettingRow("Clear usage history", "Resets suggestions and recent apps", Icons.Rounded.DeleteSweep, onClick = { store.updatePrefs { it.copy(launchCounts = emptyMap(), lastLaunched = emptyMap(), hourly = emptyMap()) } })
            SettingRow("Default apps", "Choose your browser, phone and messages apps", Icons.Rounded.OpenInNew, badge = "System", onClick = { store.platform.openSystem(SystemTarget.DEFAULT_APPS) })
        }
    }
    item { SectionTitle("Hidden apps") }
    val hidden = prefs.hiddenApps.mapNotNull { store.appByKey(it) }
    if (hidden.isEmpty()) item { Muted("No hidden apps.", TypeScale.callout, modifier = Modifier.padding(Space.s3)) }
    items(hidden, key = { it.key }) { a ->
        SettingRow(a.label, null, null, onClick = { store.toggleHidden(a.key) }) { Badge("Show") }
    }
    item { SectionTitle("App pairs") }
    item {
        GroupCard {
            if (prefs.appPairs.isEmpty()) SettingRow("No app pairs yet", "Open two apps side by side in one tap. Create one from Search with “pair”, or below.", Icons.Rounded.ViewAgenda)
            prefs.appPairs.forEach { pair ->
                val a = store.appByKey(pair.first); val b = store.appByKey(pair.second)
                if (a != null && b != null) SettingRow("${a.label} + ${b.label}", "Opens in split screen", Icons.Rounded.ViewAgenda, onClick = { store.platform.launchPair(a, b) }) {
                    ConfirmDelete("pair", verb = "Remove") { store.removePair(pair.id) }
                }
            }
            val recent = store.recents(2)
            if (recent.size == 2) SettingRow("Pair ${recent[0].label} + ${recent[1].label}", "Your two most recent apps", Icons.Rounded.Add, onClick = { store.addPair(recent[0].key, recent[1].key) })
        }
    }
}

private fun LazyListScope.searchPage(store: FormaStore) {
    item {
        GroupCard {
            Column(Modifier.padding(Space.s4)) {
                Muted("Search in", TypeScale.caption)
                Spacer(Modifier.height(Space.s2))
                ChoiceChips(com.rovian.forma.model.SearchScope.entries, store.prefs.searchScope, { it.label }) { v -> store.updatePrefs { it.copy(searchScope = v) } }
                Spacer(Modifier.height(Space.s2))
                Muted("On this device searches apps, settings and (if allowed) contacts. EXO-powered also asks Rovian apps that registered search. Nothing is sent to the internet unless you choose a web search.", TypeScale.caption)
            }
        }
    }
}

private fun LazyListScope.privacyPage(store: FormaStore) {
    item {
        val tick by store.platform.permissionChanges.collectAsState()
        GroupCard {
            PermissionKind.entries.filter { store.platform.kind == PlatformKind.ANDROID || it == PermissionKind.HOME_ROLE }.forEach { k ->
                val granted = remember(tick) { store.platform.hasPermission(k) }
                SettingRow(k.label, k.why, if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, onClick = { store.platform.requestPermission(k) }) {
                    Badge(if (granted) "Allowed" else "Off")
                }
            }
        }
    }
    item {
        Muted("Rovian works inside Android's security model. It never asks for root, accessibility tricks or hidden privileges, and nothing leaves your phone unless you search the web or use an EXO service you've connected.",
            TypeScale.caption, modifier = Modifier.padding(Space.s3))
    }
}

private fun LazyListScope.experiencePage(store: FormaStore) {
    val platform = store.platform
    val android = platform.kind == PlatformKind.ANDROID
    item {
        val tick by platform.permissionChanges.collectAsState()
        val isDefault = remember(tick) { platform.isDefaultHome() }
        val current = remember(tick) { platform.currentHomeLabel() }
        GroupCard {
            Column(Modifier.padding(Space.s5)) {
                Muted("Active Home experience", TypeScale.section)
                T(current, TypeScale.title2, modifier = Modifier.padding(top = 4.dp))
                Muted(when (isDefault) {
                    true -> "Rovian is your Home screen. One UI is still installed and untouched."
                    false -> "Rovian isn't your Home screen right now. Your Rovian setup is saved and waiting."
                    null -> "Rovian runs as an app on this device."
                }, TypeScale.callout, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
    if (android) {
        item { SectionTitle("Switch") }
        item {
            GroupCard {
                SettingRow("Switch to Samsung One UI", "Opens Android's Home app setting. Pick “One UI Home”.", Icons.Rounded.SwapHoriz, onClick = { platform.openHomeSettings() })
                SettingRow("Make Rovian my Home screen", "Android will ask you to confirm", Icons.Rounded.Home, onClick = { platform.requestHomeRole() })
            }
        }
        item { SectionTitle("Coming back to Rovian later") }
        item {
            GroupCard {
                Column(Modifier.padding(Space.s4)) {
                    listOf(
                        "Open Settings on your phone.",
                        "Go to Apps › Choose default apps › Home app.",
                        "Choose Rovian.",
                    ).forEachIndexed { i, s ->
                        Row(Modifier.padding(vertical = 4.dp)) { T("${i + 1}.", TypeScale.callout, LocalPalette.current.inkMuted); Spacer(Modifier.width(Space.s2)); T(s, TypeScale.callout) }
                    }
                    Muted("Or just open the Rovian app from One UI and tap Make Rovian my Home screen. Your layout, widgets, profiles and EXO account are kept while you're away.", TypeScale.caption, modifier = Modifier.padding(top = Space.s2))
                }
            }
        }
        item { SectionTitle("If something goes wrong") }
        item {
            GroupCard {
                SettingRow("Recovery", "If Rovian stops unexpectedly it opens a recovery screen with a one-tap route back to One UI. Rovian never changes your default Home app on its own after an update, crash or restart.", Icons.Rounded.HealthAndSafety)
            }
        }
    } else {
        item {
            GroupCard {
                SettingRow("Use Rovian alongside Windows", "Rovian runs as a full-screen or windowed desktop experience. Windows Explorer stays your shell; close Rovian any time to return.", Icons.Rounded.Computer)
            }
        }
    }
}

private fun LazyListScope.profilesPage(store: FormaStore) {
    item {
        var name by remember { mutableStateOf("") }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = Space.s2)) {
            RovianTextField(name, { name = it }, "Name this setup", Modifier.weight(1f))
            Spacer(Modifier.width(Space.s2))
            PillButton("Save", Icons.Rounded.BookmarkAdd, primary = true, enabled = name.isNotBlank()) { store.saveProfile(name.trim()); name = "" }
        }
    }
    if (store.profiles.isEmpty()) item {
        GroupCard { SettingRow("Add starter profiles", "Spatial Glass, Minimal, Productivity, Gaming and Creative, based on your current layout", Icons.Rounded.AutoAwesome, onClick = { store.createPresetProfiles() }) }
    }
    items(store.profiles, key = { it.id }) { pr ->
        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).glass(shapeLg(), GlassRole.SOLID).padding(Space.s4), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                T(pr.name, TypeScale.headline)
                Muted("${store.allThemes.firstOrNull { it.id == pr.themeId }?.name ?: "Theme"} · ${pr.iconAppearance?.label ?: "Theme icons"} · ${pr.layout.pages.size} pages", TypeScale.caption)
            }
            PillButton("Use", primary = true) { store.applyProfile(pr.id) }
            Spacer(Modifier.width(Space.s2))
            ConfirmDelete(pr.name) { store.deleteProfile(pr.id) }
        }
    }
    item { Muted("Switching profiles changes the layout, theme, icons and wallpaper together, and you can switch back any time.", TypeScale.caption, modifier = Modifier.padding(Space.s3)) }
}

private fun LazyListScope.exoPage(store: FormaStore) {
    val caps = store.platform.exoCapabilities()
    item {
        GroupCard {
            Column(Modifier.padding(Space.s5)) {
                Muted("EXO Home", TypeScale.section)
                T(if (caps.isEmpty()) "No Rovian apps connected" else "${caps.map { it.packageName }.distinct().size} Rovian apps connected", TypeScale.title2, modifier = Modifier.padding(top = 4.dp))
                Muted("EXO finds Rovian apps through documented Android intents. Each app keeps its own permissions; Rovian never reads another app's private data.", TypeScale.callout, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
    item { SectionTitle("Registered services") }
    if (caps.isEmpty()) item {
        GroupCard {
            SettingRow("Nebula, Nude, Mood, PassGate, Defender, Wave", "Install a Rovian app that supports EXO and its services appear here automatically.", Icons.Rounded.Hub)
        }
    }
    items(caps) { c -> SettingRow(c.label, "${c.appLabel} · ${c.capability}", Icons.Rounded.Hub, onClick = { store.platform.invokeCapability(c) }) }
    item { SectionTitle("Sync") }
    item {
        GroupCard {
            ToggleRow("Large transfers on Wi-Fi only", "Protects your mobile data", store.prefs.wifiOnlySync) { v -> store.updatePrefs { it.copy(wifiOnlySync = v) } }
            SettingRow("Shared theme", "Rovian publishes your current theme to EXO apps that ask for it", Icons.Rounded.Palette)
            SettingRow("Rovian Account and Handoff", "Needs the EXO account service. Not connected on this device yet.", Icons.Rounded.AccountCircle)
        }
    }
}

private fun LazyListScope.nebulaPage(store: FormaStore, nav: FormaNav) {
    item {
        GroupCard {
            ToggleRow("Nebula bar on Home", null, store.prefs.nebulaEnabled) { v -> store.updatePrefs { it.copy(nebulaEnabled = v) } }
            SettingRow("Writing tools", "Proofread, summarise, key points, shorter, reply ideas", Icons.Rounded.EditNote, onClick = { nav.openIntelligence(IntelMode.WRITE, store.platform.clipboardText() ?: "") })
            SettingRow("Summarise a link", "Share an article to Rovian, or paste a link", Icons.Rounded.ShortText, onClick = { nav.openIntelligence(IntelMode.SUMMARY, store.platform.clipboardText() ?: "") })
            SettingRow("Look up a photo", "Share a photo to Rovian, or pick one", Icons.Rounded.ImageSearch, onClick = { nav.openIntelligence(IntelMode.LOOKUP) })
            SettingRow("Smart replies and suggestions", "Appear on notifications: reply ideas, add bookings to calendar, directions, links", Icons.Rounded.Reply)
        }
    }
    item {
        Muted("Rovian Intelligence runs on this device: summaries, proofreading and suggestions use built-in rules; photo look-up and replies use on-device ML Kit models. When the Nebula app is installed and registered with EXO, longer requests go to Nebula with your permission.",
            TypeScale.caption, modifier = Modifier.padding(Space.s3))
    }
}

private fun LazyListScope.backupPage(store: FormaStore) {
    item {
        var status by remember { mutableStateOf<String?>(null) }
        GroupCard {
            SettingRow("Export setup", "Shares a file with your layout, theme, icons, profiles and settings", Icons.Rounded.IosShare, onClick = { store.platform.shareText("Rovian setup", store.exportJson()) })
            SettingRow("Import from clipboard", "Copy an exported setup, then tap here", Icons.Rounded.ContentPaste, onClick = {
                val t = store.platform.clipboardText()
                status = if (t != null && store.importJson(t)) "Setup restored." else "The clipboard doesn't contain a Rovian setup."
            })
        }
        status?.let { Muted(it, TypeScale.callout, modifier = Modifier.padding(Space.s3)) }
    }
    item { Muted("Rovian never resets your preferences during updates.", TypeScale.caption, modifier = Modifier.padding(Space.s3)) }
}

private fun LazyListScope.weatherPage(store: FormaStore) {
    item {
        var city by remember { mutableStateOf(store.prefs.weatherCity) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = Space.s2)) {
            RovianTextField(city, { city = it }, "City", Modifier.weight(1f), Icons.Rounded.LocationCity, onDone = {
                store.updatePrefs { it.copy(weatherCity = city.trim()) }; store.refreshWeather(force = true)
            })
            Spacer(Modifier.width(Space.s2))
            PillButton("Save", primary = true) { store.updatePrefs { it.copy(weatherCity = city.trim()) }; store.refreshWeather(force = true) }
        }
        GroupCard(Modifier.padding(top = Space.s2)) {
            ToggleRow("Celsius", null, store.prefs.tempUnitC) { v -> store.updatePrefs { it.copy(tempUnitC = v) } }
            SettingRow("Forecast source", "Open-Meteo. Updates at most every 30 minutes and works from your saved city, not your location.", Icons.Rounded.Cloud)
        }
        store.weatherError?.let { Muted(it, TypeScale.callout, modifier = Modifier.padding(Space.s3)) }
    }
}

private fun LazyListScope.aboutPage(store: FormaStore) {
    item {
        Column(Modifier.fillMaxWidth().padding(vertical = Space.s6), horizontalAlignment = Alignment.CenterHorizontally) {
            T("Rovian", TypeScale.title1)
            Muted("Intelligence, without limits.", TypeScale.callout)
            Muted("Forma · ${store.platform.deviceName}", TypeScale.caption, modifier = Modifier.padding(top = Space.s2))
        }
    }
    item { SectionTitle("What needs extra access on this device") }
    item {
        GroupCard {
            store.platform.capabilityNotes().forEach { (t, d) -> SettingRow(t, d, Icons.Rounded.Info) }
        }
    }
}

@Suppress("unused") private val keepRound = RoundedCornerShape(1.dp)
@Suppress("unused") private val keepBg = Modifier.clip(RoundedCornerShape(1.dp)).background(androidx.compose.ui.graphics.Color.Transparent)
@Suppress("unused") private val keepFw = FontWeight.Normal
