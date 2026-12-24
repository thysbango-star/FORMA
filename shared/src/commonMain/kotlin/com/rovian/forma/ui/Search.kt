package com.rovian.forma.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.overlaySurface
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.design.glass
import com.rovian.forma.model.AppInfo
import com.rovian.forma.model.ContactHit
import com.rovian.forma.model.ExoCapability
import com.rovian.forma.model.MaterialKind
import com.rovian.forma.model.PermissionKind
import com.rovian.forma.model.SearchScope
import com.rovian.forma.model.SystemTarget
import com.rovian.forma.state.FormaStore
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock

/** An on-device action Nebula (or local search) can take. */
data class LocalAction(val label: String, val detail: String, val icon: ImageVector, val run: () -> Unit)

/**
 * Local interpretation of a request. This runs entirely on the device; it understands common
 * requests (open an app, show devices, organise Home, find meetings, change look) and hands
 * anything else to an installed Nebula over EXO, or offers a web search.
 */
fun interpret(query: String, store: FormaStore, nav: FormaNav): List<LocalAction> {
    val q = query.lowercase().trim().removePrefix("hey nebula").removePrefix("nebula").trim(' ', ',', '.')
    if (q.isEmpty()) return emptyList()
    val out = mutableListOf<LocalAction>()
    val apps = store.visibleApps()
    val openMatch = Regex("^(open|launch|start|go to)\\s+(.+)$").find(q)
    if (openMatch != null) {
        val name = openMatch.groupValues[2].removePrefix("my ").removePrefix("the ").trim()
        apps.filter { it.label.lowercase().contains(name) || name.contains(it.label.lowercase()) }.take(2).forEach { a ->
            out += LocalAction("Open ${a.label}", "App", Icons.Rounded.OpenInNew) { store.launch(a); nav.home() }
        }
        store.platform.exoCapabilities().filter { it.builtin == null && name.split(" ").any { w -> w.length > 2 && it.appLabel.lowercase().contains(w) } }.take(2).forEach { c ->
            out += LocalAction(c.label, "${c.appLabel} · EXO", Icons.Rounded.Hub) { store.platform.invokeCapability(c, name) }
        }
    }
    Regex("https?://\\S+").find(query)?.let { m ->
        out += LocalAction("Summarise this page", "Nebula reads it on your device", Icons.Rounded.ShortText) { nav.openIntelligence(IntelMode.SUMMARY, m.value) }
    }
    if (q.startsWith("summar") || q.contains("summary")) out += LocalAction("Summarise text or a link", "Writing tools", Icons.Rounded.ShortText) { nav.openIntelligence(IntelMode.WRITE, store.platform.clipboardText() ?: "") }
    if (q.contains("write") || q.contains("proofread") || q.contains("rewrite") || q.contains("reply"))
        out += LocalAction("Writing tools", "Proofread, summarise, key points, replies", Icons.Rounded.EditNote) { nav.openIntelligence(IntelMode.WRITE, store.platform.clipboardText() ?: "") }
    if (q.contains("photo") || q.contains("image") || q.contains("what is this") || q.contains("look up") || q.contains("place"))
        out += LocalAction("Look up a photo", "Find places, text and dates in an image", Icons.Rounded.ImageSearch) { nav.openIntelligence(IntelMode.LOOKUP) }
    if (q.contains("connected devices") || q.contains("bluetooth") || q.contains("my devices"))
        out += LocalAction("Show connected devices", "Bluetooth settings", Icons.Rounded.Devices) { store.platform.openSystem(SystemTarget.BLUETOOTH) }
    if (q.contains("organise") || q.contains("organize") || q.contains("tidy") || q.contains("clean up")) {
        out += LocalAction("Edit the Home screen", "Move, group and resize", Icons.Rounded.GridView) { nav.home(); nav.editMode = true }
        out += LocalAction("Switch to a profile", "Minimal, Productivity, Gaming…", Icons.Rounded.Layers) { nav.replace(Route.Settings(SettingsPage.PROFILES)) }
    }
    if (q.contains("meeting") || q.contains("calendar") || q.contains("schedule") || q.contains("agenda") || q.contains("events"))
        out += LocalAction("Upcoming events", "Shown in the Context Island and Calendar widget", Icons.Rounded.Event) { nav.home() }
    if (q.contains("theme") || q.contains("look") || q.contains("colour") || q.contains("color"))
        out += LocalAction("Browse themes", "Theme gallery", Icons.Rounded.Palette) { nav.replace(Route.Themes) }
    if (q.contains("icon"))
        out += LocalAction("Change icon appearance", "Icon Studio", Icons.Rounded.AutoAwesome) { nav.replace(Route.IconStudio) }
    if (q.contains("wallpaper") || q.contains("background"))
        out += LocalAction("Change wallpaper", "Wallpaper and Rovian Depth", Icons.Rounded.Wallpaper) { nav.replace(Route.WallpaperStudio) }
    if (q.contains("flashlight") || q.contains("torch"))
        out += LocalAction("Toggle the flashlight", "Control Centre", Icons.Rounded.FlashlightOn) { store.platform.toggleControl("flashlight") }
    if (q.contains("one ui") || q.contains("samsung home"))
        out += LocalAction("Switch to Samsung One UI", "Experience Manager", Icons.Rounded.SwapHoriz) { nav.replace(Route.Settings(SettingsPage.EXPERIENCE)) }
    if (q.contains("faster") || q.contains("lag") || q.contains("battery"))
        out += LocalAction("Use the Essential profile", "Lighter effects, less battery", Icons.Rounded.Speed) { store.updatePrefs { it.copy(renderProfile = com.rovian.forma.model.RenderProfile.ESSENTIAL) } }
    return out
}

@Composable
fun SearchScreen(store: FormaStore, nav: FormaNav, initial: String, nebula: Boolean) {
    val p = LocalPalette.current
    val platform = store.platform
    var query by remember { mutableStateOf(initial) }
    var scope by remember { mutableStateOf(store.prefs.searchScope) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { delay(120); try { focus.requestFocus() } catch (_: Throwable) {} }
    val allApps by platform.apps.collectAsState()
    val caps = remember { platform.exoCapabilities() }
    val nebulaCap = caps.firstOrNull { it.capability == "assistant" }

    val apps: List<AppInfo> = remember(query, allApps) {
        if (query.isBlank()) emptyList() else store.visibleApps().filter { it.label.contains(query, true) }
            .sortedBy { if (it.label.startsWith(query, true)) 0 else 1 }.take(8)
    }
    val settings = remember(query) { searchSettings(query) }
    val actions = remember(query) { interpret(query, store, nav) }
    val contacts by produceState(emptyList<ContactHit>(), query) {
        delay(180)
        value = if (query.length >= 2 && scope != SearchScope.APPS && platform.hasPermission(PermissionKind.CONTACTS)) platform.searchContacts(query) else emptyList()
    }
    val exoHits: List<ExoCapability> = remember(query) {
        if (query.isBlank()) emptyList() else caps.filter { it.label.contains(query, true) || it.appLabel.contains(query, true) || it.capability.contains(query, true) }
    }

    Box(Modifier.fillMaxSize().overlaySurface()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).imePadding()) {
            Row(Modifier.padding(horizontal = Space.s4, vertical = Space.s3), verticalAlignment = Alignment.CenterVertically) {
                RovianTextField(query, { query = it }, if (nebula) "Ask Nebula anything" else "Search apps, settings and more",
                    Modifier.weight(1f), if (nebula) Icons.Rounded.AutoAwesome else Icons.Rounded.Search, focusRequester = focus,
                    onDone = {
                        when {
                            actions.isNotEmpty() -> actions.first().run()
                            apps.isNotEmpty() -> { store.launch(apps.first()); nav.home() }
                            nebulaCap != null -> platform.invokeCapability(nebulaCap, query)
                            query.isNotBlank() -> platform.webSearch(query)
                        }
                    })
                Spacer(Modifier.width(Space.s2))
                RoundIconButton(Icons.Rounded.Mic, "Voice", onClick = { platform.startVoice { query = it } })
                Spacer(Modifier.width(Space.s2))
                RoundIconButton(Icons.Rounded.Close, "Close", onClick = { nav.back() })
            }
            ChoiceChips(SearchScope.entries, scope, { it.label }, Modifier.padding(horizontal = Space.s4)) {
                scope = it; store.updatePrefs { pr -> pr.copy(searchScope = it) }
            }
            LazyColumn(Modifier.weight(1f).padding(horizontal = Space.s4)) {
                if (query.isBlank()) {
                    item { SectionTitle("Nebula tools") }
                    item {
                        GroupCard {
                            SettingRow("Writing tools", "Proofread, summarise, key points and reply ideas", Icons.Rounded.EditNote, onClick = { nav.openIntelligence(IntelMode.WRITE, platform.clipboardText() ?: "") })
                            SettingRow("Summarise a link", "Paste an article link and get the key points", Icons.Rounded.ShortText, onClick = { nav.openIntelligence(IntelMode.SUMMARY, platform.clipboardText() ?: "") })
                            SettingRow("Look up a photo", "Find the place, text, dates and links in an image", Icons.Rounded.ImageSearch, onClick = { nav.openIntelligence(IntelMode.LOOKUP) })
                        }
                    }
                    item { SectionTitle("Try") }
                    val tries = listOf("Make the screen darker", "Change icon appearance", "Turn off notification sounds", "Find my connected devices", "Change widget materials", "Manage battery settings")
                    items(tries) { t -> SettingRow(t, icon = Icons.Rounded.AutoAwesome, onClick = { query = t }) }
                    val rec = store.recents(5)
                    if (rec.isNotEmpty()) {
                        item { SectionTitle("Recent apps") }
                        item { AppRow(store, rec, nav) }
                    }
                    return@LazyColumn
                }
                if (actions.isNotEmpty()) {
                    item { SectionTitle(if (nebula) "Nebula can do this on your device" else "Actions") }
                    item { GroupCard { actions.forEach { a -> SettingRow(a.label, a.detail, a.icon, onClick = a.run) } } }
                }
                if (apps.isNotEmpty()) {
                    item { SectionTitle("Apps") }
                    item { AppRow(store, apps, nav) }
                }
                if (scope != SearchScope.LOCAL || true) if (settings.isNotEmpty()) {
                    item { SectionTitle("Settings") }
                    item {
                        GroupCard {
                            settings.forEach { e ->
                                SettingRow(e.title, e.where, if (e.system != null) Icons.Rounded.Settings else Icons.Rounded.AutoAwesome,
                                    badge = if (e.system != null) "System" else "Rovian", onClick = {
                                        if (e.route != null) nav.replace(e.route) else e.system?.let { platform.openSystem(it) }
                                    })
                            }
                        }
                    }
                }
                if (scope != SearchScope.APPS) {
                    if (!platform.hasPermission(PermissionKind.CONTACTS) && query.length >= 2) {
                        item { SectionTitle("Contacts") }
                        item { GroupCard { SettingRow("Search contacts too", PermissionKind.CONTACTS.why, Icons.Rounded.Person, onClick = { platform.requestPermission(PermissionKind.CONTACTS) }) } }
                    } else if (contacts.isNotEmpty()) {
                        item { SectionTitle("Contacts") }
                        item { GroupCard { contacts.take(5).forEach { c -> SettingRow(c.name, c.phone, Icons.Rounded.Person, onClick = { platform.openContact(c) }) } } }
                    }
                }
                if (exoHits.isNotEmpty() || scope == SearchScope.EXO) {
                    item { SectionTitle("EXO services") }
                    item {
                        GroupCard {
                            if (exoHits.isEmpty()) SettingRow("No Rovian apps have registered search with EXO yet", "Install Nebula, Nude or other EXO apps to search them here.", Icons.Rounded.Hub)
                            exoHits.forEach { c -> SettingRow(c.label, c.appLabel, Icons.Rounded.Hub, onClick = { platform.invokeCapability(c, exoPayload(c, query)) }) }
                        }
                    }
                }
                item { SectionTitle("Ask") }
                item {
                    GroupCard {
                        if (nebulaCap != null) SettingRow("Ask Nebula: “$query”", nebulaCap.appLabel, Icons.Rounded.AutoAwesome, onClick = { platform.invokeCapability(nebulaCap, query) })
                        else SettingRow("Nebula isn't installed", "When Nebula registers with EXO, it will answer here. For now, Rovian handles common requests on the device.", Icons.Rounded.AutoAwesome)
                        SettingRow("Search the web for “$query”", "Opens your default browser", Icons.Rounded.Language, onClick = { platform.webSearch(query) })
                    }
                }
                item { Spacer(Modifier.height(Space.s10)) }
            }
        }
    }
    @Suppress("UNUSED_VARIABLE") val unused = Clock.System
}

@Composable
private fun AppRow(store: FormaStore, apps: List<AppInfo>, nav: FormaNav) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.s3), modifier = Modifier.fillMaxWidth().padding(vertical = Space.s2)) {
        items(apps, key = { it.key }) { a ->
            LabeledIcon(a, store.appearanceFor(a.key), 54.dp, true, modifier = Modifier.pressable { store.launch(a); nav.home() })
        }
    }
}

@Suppress("unused")
private val unusedIconSize = Modifier.size(1.dp)


/** What to hand an EXO action from a search: the words for a registered action or a web search, a link only if it is one. */
internal fun exoPayload(c: ExoCapability, query: String): String? = when (c.builtin) {
    null, "search" -> query
    "check", "open-page" -> query.trim().takeIf { ' ' !in it && '.' in it }
    else -> null
}
