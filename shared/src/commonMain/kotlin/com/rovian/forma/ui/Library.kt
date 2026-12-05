package com.rovian.forma.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Motion
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.design.glass
import com.rovian.forma.design.shapeLg
import com.rovian.forma.model.AppCategory
import com.rovian.forma.model.AppInfo
import com.rovian.forma.model.LaunchMode
import com.rovian.forma.model.MaterialKind
import com.rovian.forma.state.FormaStore
import kotlinx.coroutines.launch

private enum class LibTab(val label: String) { ALL("A–Z"), CATEGORIES("Categories"), RECENT("Recent"), HIDDEN("Hidden") }

private sealed interface LibRow {
    data class Header(val text: String) : LibRow
    data class App(val app: AppInfo) : LibRow
}

/**
 * The Rovian App Library: vertical, searchable, A–Z with a letter index, categories, pinned,
 * recent and hidden apps. No ads, no promoted apps, suggestions only if the user wants them.
 */
@Composable
fun AppLibrary(store: FormaStore, nav: FormaNav) {
    val p = LocalPalette.current
    val all by store.platform.apps.collectAsState()
    var query by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf(LibTab.ALL) }
    var actions by remember { mutableStateOf<AppInfo?>(null) }
    val grid = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val cols = if (store.layout.columns >= 5) 5 else 4
    val prefs = store.prefs

    val visible = all.filter { it.key !in prefs.hiddenApps }
    val filtered = if (query.isBlank()) visible else visible.filter { it.label.contains(query, true) || it.packageName.contains(query, true) }
    val rows: List<LibRow> = remember(filtered, tab, prefs.hiddenApps, prefs.lastLaunched, query) {
        when {
            query.isNotBlank() -> filtered.map { LibRow.App(it) }
            tab == LibTab.ALL -> filtered.sortedBy { it.label.lowercase() }.groupBy { letterOf(it.label) }.flatMap { (l, a) -> listOf(LibRow.Header(l)) + a.map { LibRow.App(it) } }
            tab == LibTab.CATEGORIES -> filtered.groupBy { it.category }.entries.sortedBy { it.key.ordinal }.flatMap { (c, a) -> listOf(LibRow.Header(c.label)) + a.sortedBy { it.label.lowercase() }.map { LibRow.App(it) } }
            tab == LibTab.RECENT -> store.recents(40).map { LibRow.App(it) }
            else -> all.filter { it.key in prefs.hiddenApps }.map { LibRow.App(it) }
        }
    }

    Box(Modifier.fillMaxSize().glass(androidx.compose.ui.graphics.RectangleShape, MaterialKind.DEEP, strength = 1.6f)) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
            Row(Modifier.padding(horizontal = Space.s4, vertical = Space.s3), verticalAlignment = Alignment.CenterVertically) {
                RovianTextField(query, { query = it }, "Search ${visible.size} apps", Modifier.weight(1f), Icons.Rounded.Search,
                    onDone = { filtered.firstOrNull()?.let { store.launch(it); nav.back() } })
                Spacer(Modifier.width(Space.s2))
                RoundIconButton(Icons.Rounded.KeyboardArrowDown, "Close", onClick = { nav.back() })
            }
            if (query.isBlank()) {
                ChoiceChips(LibTab.entries, tab, { it.label }, Modifier.padding(horizontal = Space.s4)) { tab = it }
            }
            Row(Modifier.weight(1f)) {
                LazyVerticalGrid(GridCells.Fixed(cols), state = grid, modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(Space.s3), verticalArrangement = Arrangement.spacedBy(Space.s4)) {
                    if (query.isBlank() && tab == LibTab.ALL) {
                        val pinned = prefs.pinnedApps.mapNotNull { store.appByKey(it) }
                        if (pinned.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("Pinned") }
                            items(pinned, key = { "pin-" + it.key }) { a -> LibIcon(store, a, nav) { actions = a } }
                        }
                        val sugg = store.suggestions(cols)
                        if (sugg.isNotEmpty()) {
                            item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle("Suggested for now") }
                            items(sugg, key = { "sug-" + it.key }) { a -> LibIcon(store, a, nav) { actions = a } }
                        }
                    }
                    if (rows.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                        EmptyNote(Icons.Rounded.SearchOff, if (tab == LibTab.HIDDEN) "No hidden apps" else "No apps found",
                            if (query.isNotBlank()) "Try Search for settings, contacts and the web." else "Hidden apps stay installed; they're just out of sight.",
                            if (query.isNotBlank()) "Search everywhere" else null) { nav.replace(Route.Search(query)) }
                    }
                    rows.forEach { r ->
                        when (r) {
                            is LibRow.Header -> item(key = "h-" + r.text, span = { GridItemSpan(maxLineSpan) }) { SectionTitle(r.text) }
                            is LibRow.App -> item(key = "a-" + r.app.key + tab.name) { LibIcon(store, r.app, nav) { actions = r.app } }
                        }
                    }
                }
                if (query.isBlank() && tab == LibTab.ALL) {
                    val letters = rows.filterIsInstance<LibRow.Header>().map { it.text }
                    Column(Modifier.padding(end = 4.dp).align(Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                        letters.forEach { l ->
                            T(l, TypeScale.label, p.inkMuted, modifier = Modifier.padding(vertical = 1.dp).pressable(scaleDown = 0.8f) {
                                val offset = (if (prefs.pinnedApps.isNotEmpty()) 1 + prefs.pinnedApps.size else 0) +
                                    store.suggestions(cols).let { if (it.isNotEmpty()) it.size + 1 else 0 }
                                val idx = rows.indexOfFirst { it is LibRow.Header && it.text == l }
                                if (idx >= 0) scope.launch { grid.animateScrollToItem(idx + offset) }
                            })
                        }
                    }
                }
            }
        }
        val a = actions
        AnimatedVisibility(a != null, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)).pointerInput(Unit) { detectTapGestures { actions = null } })
        }
        AnimatedVisibility(a != null, modifier = Modifier.align(Alignment.Center), enter = scaleIn(Motion.land(), 0.85f) + fadeIn(), exit = scaleOut(targetScale = 0.9f) + fadeOut()) {
            val app = a ?: return@AnimatedVisibility
            Column(Modifier.padding(Space.s6).widthIn(max = 360.dp).fillMaxWidth().glass(shapeLg(), MaterialKind.DEEP, elevation = 16.dp).padding(vertical = Space.s2)
                .verticalScroll(rememberScrollState())) {
                Row(Modifier.padding(Space.s4), verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(app, store.appearanceFor(app.key), 44.dp)
                    Spacer(Modifier.width(Space.s3))
                    Column { T(app.label, TypeScale.headline, maxLines = 1); Muted(app.category.label, TypeScale.caption) }
                }
                fun go(block: () -> Unit) { actions = null; block() }
                MenuRow(Icons.Rounded.AddToHomeScreen, "Add to Home") { go { store.addAppToHome(app.key, 1) } }
                MenuRow(Icons.Rounded.PushPin, if (app.key in prefs.pinnedApps) "Unpin" else "Pin to top") { go { store.togglePinned(app.key) } }
                MenuRow(Icons.Rounded.ViewAgenda, "Open in split screen") { go { store.launch(app, LaunchMode.SPLIT); nav.back() } }
                MenuRow(if (app.key in prefs.hiddenApps) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    if (app.key in prefs.hiddenApps) "Show in library" else "Hide from library") { go { store.toggleHidden(app.key) } }
                MenuRow(Icons.Rounded.Info, "App info") { go { store.platform.openAppInfo(app) } }
                if (!app.isSystem) MenuRow(Icons.Rounded.Delete, "Uninstall", danger = true) { go { store.platform.uninstall(app) } }
            }
        }
    }
}

private fun letterOf(label: String): String {
    val c = label.trim().firstOrNull()?.uppercaseChar() ?: '#'
    return if (c.isLetter()) c.toString() else "#"
}

@Composable
private fun LibIcon(store: FormaStore, a: AppInfo, nav: FormaNav, onLong: () -> Unit) {
    LabeledIcon(a, store.appearanceFor(a.key), 54.dp, true, 0,
        modifier = Modifier.fillMaxWidth().pressable(onLongClick = onLong) { store.launch(a); nav.back() })
}

@Suppress("unused")
private val unusedCategory = AppCategory.OTHER
