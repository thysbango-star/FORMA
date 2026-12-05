package com.rovian.forma.ui

import com.rovian.forma.design.GlassRole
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Motion
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.design.glass
import com.rovian.forma.design.overlaySurface
import com.rovian.forma.design.shapeLg
import com.rovian.forma.model.AppCategory
import com.rovian.forma.model.AppInfo
import com.rovian.forma.model.LaunchMode
import com.rovian.forma.model.MaterialKind
import com.rovian.forma.state.FormaStore
import kotlinx.coroutines.launch

/** Order of categories in the drawer: the ones people open most often come first. */
private val CategoryOrder = listOf(
    AppCategory.COMMUNICATION, AppCategory.SOCIAL, AppCategory.MEDIA, AppCategory.PHOTOS, AppCategory.GAMES,
    AppCategory.PRODUCTIVITY, AppCategory.MAPS, AppCategory.SHOPPING, AppCategory.FINANCE, AppCategory.NEWS,
    AppCategory.TOOLS, AppCategory.SYSTEM, AppCategory.OTHER,
)

fun AppCategory.icon(): ImageVector = when (this) {
    AppCategory.SOCIAL -> Icons.Rounded.Forum
    AppCategory.COMMUNICATION -> Icons.Rounded.Chat
    AppCategory.PRODUCTIVITY -> Icons.Rounded.Work
    AppCategory.MEDIA -> Icons.Rounded.MusicNote
    AppCategory.PHOTOS -> Icons.Rounded.PhotoCamera
    AppCategory.GAMES -> Icons.Rounded.SportsEsports
    AppCategory.NEWS -> Icons.Rounded.Newspaper
    AppCategory.MAPS -> Icons.Rounded.Map
    AppCategory.TOOLS -> Icons.Rounded.Build
    AppCategory.SHOPPING -> Icons.Rounded.ShoppingBag
    AppCategory.FINANCE -> Icons.Rounded.AccountBalanceWallet
    AppCategory.SYSTEM -> Icons.Rounded.Settings
    AppCategory.OTHER -> Icons.Rounded.Apps
}

/** One page of the drawer: every app, recent ones, one category, or hidden apps. */
private sealed interface DrawerPage {
    val key: String
    val title: String
    val icon: ImageVector

    data object All : DrawerPage {
        override val key = "all"; override val title = "All apps"; override val icon = Icons.Rounded.GridView
    }
    data object Recent : DrawerPage {
        override val key = "recent"; override val title = "Recent"; override val icon = Icons.Rounded.History
    }
    data class Category(val category: AppCategory) : DrawerPage {
        override val key get() = "c-" + category.name
        override val title get() = category.label
        override val icon get() = category.icon()
    }
    data object Hidden : DrawerPage {
        override val key = "hidden"; override val title = "Hidden"; override val icon = Icons.Rounded.VisibilityOff
    }
}

private sealed interface GridEntry {
    data class Header(val text: String) : GridEntry
    data class App(val app: AppInfo, val group: String) : GridEntry
}

/**
 * The Rovian app drawer. Apps sort themselves into categories (Android's own app category, then
 * the package name), shown as a row of category buttons at the bottom of the screen where the
 * thumb is, with search under them. Swipe sideways to move between categories. The name of the
 * open category sits large at the top, where the eye is.
 */
@Composable
fun AppLibrary(store: FormaStore, nav: FormaNav) {
    val all by store.platform.apps.collectAsState()
    val prefs = store.prefs
    var query by remember { mutableStateOf("") }
    var actions by remember { mutableStateOf<AppInfo?>(null) }
    val scope = rememberCoroutineScope()
    val cols = if (store.layout.columns >= 5) 5 else 4

    val visible = remember(all, prefs.hiddenApps) { all.filter { it.key !in prefs.hiddenApps } }
    val recents = remember(all, prefs.lastLaunched) { store.recents(24) }
    val pages: List<DrawerPage> = remember(visible, prefs.hiddenApps, recents.isNotEmpty()) {
        buildList {
            add(DrawerPage.All)
            if (recents.isNotEmpty()) add(DrawerPage.Recent)
            val present = visible.map { it.category }.toSet()
            CategoryOrder.filter { it in present }.forEach { add(DrawerPage.Category(it)) }
            if (prefs.hiddenApps.isNotEmpty()) add(DrawerPage.Hidden)
        }
    }
    val pager = rememberPagerState { pages.size }
    val page = pages.getOrElse(pager.currentPage) { DrawerPage.All }
    fun appsFor(pg: DrawerPage): List<AppInfo> = when (pg) {
        DrawerPage.All -> visible.sortedBy { it.label.lowercase() }
        DrawerPage.Recent -> recents
        is DrawerPage.Category -> visible.filter { it.category == pg.category }.sortedBy { it.label.lowercase() }
        DrawerPage.Hidden -> all.filter { it.key in prefs.hiddenApps }.sortedBy { it.label.lowercase() }
    }
    val matches = remember(query, visible) {
        if (query.isBlank()) emptyList()
        else visible.filter { it.label.contains(query, true) || it.packageName.contains(query, true) }
            .sortedWith(compareBy({ !it.label.startsWith(query, true) }, { it.label.lowercase() }))
    }

    Box(Modifier.fillMaxSize().overlaySurface()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.ime))) {
            Row(Modifier.fillMaxWidth().padding(start = Space.s6, end = Space.s4, top = Space.s4, bottom = Space.s2), verticalAlignment = Alignment.Bottom) {
                val searching = query.isNotBlank()
                val count = if (searching) matches.size else appsFor(page).size
                Column(Modifier.weight(1f)) {
                    T(if (searching) "Results" else page.title, TypeScale.title1, maxLines = 1)
                    Muted(if (count == 1) "1 app" else "$count apps", TypeScale.callout)
                }
                RoundIconButton(Icons.Rounded.KeyboardArrowDown, "Close", onClick = { nav.back() })
            }
            Box(Modifier.weight(1f)) {
                if (query.isNotBlank()) {
                    AppGrid(store, nav, matches, cols, onLong = { actions = it }) {
                        EmptyNote(Icons.Rounded.SearchOff, "No apps match", "Search can also find settings, contacts and the web.", "Search everywhere") {
                            nav.replace(Route.Search(query))
                        }
                    }
                } else {
                    HorizontalPager(pager, Modifier.fillMaxSize(), key = { pages[it].key }, beyondViewportPageCount = 0) { i ->
                        val pg = pages[i]
                        val top = if (pg == DrawerPage.All) {
                            val pinned = prefs.pinnedApps.mapNotNull { store.appByKey(it) }
                            buildList {
                                if (pinned.isNotEmpty()) add("Pinned" to pinned)
                                store.suggestions(cols).takeIf { it.isNotEmpty() }?.let { add("Suggested for now" to it) }
                            }
                        } else emptyList()
                        AppGrid(store, nav, appsFor(pg), cols, letters = pg == DrawerPage.All, top = top, onLong = { actions = it })
                    }
                }
            }
            if (query.isBlank() && pages.size > 1) {
                CategoryBar(pages, pager.currentPage) { i -> scope.launch { pager.animateScrollToPage(i) } }
            }
            RovianTextField(
                query, { query = it }, "Search ${visible.size} apps",
                Modifier.fillMaxWidth().padding(horizontal = Space.s4, vertical = Space.s3), Icons.Rounded.Search,
                onDone = { matches.firstOrNull()?.let { store.launch(it); nav.back() } },
            )
        }
        val a = actions
        AnimatedVisibility(a != null, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.32f)).pointerInput(Unit) { detectTapGestures { actions = null } })
        }
        AnimatedVisibility(a != null, modifier = Modifier.align(Alignment.Center), enter = scaleIn(Motion.land(), 0.85f) + fadeIn(), exit = scaleOut(targetScale = 0.9f) + fadeOut()) {
            val app = a ?: return@AnimatedVisibility
            Column(Modifier.padding(Space.s6).widthIn(max = 360.dp).fillMaxWidth().glass(shapeLg(), GlassRole.SPATIAL).padding(vertical = Space.s2)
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
                    if (app.key in prefs.hiddenApps) "Show in the drawer" else "Hide from the drawer") { go { store.toggleHidden(app.key) } }
                MenuRow(Icons.Rounded.Info, "App info") { go { store.platform.openAppInfo(app) } }
                if (!app.isSystem) MenuRow(Icons.Rounded.Delete, "Uninstall", danger = true) { go { store.platform.uninstall(app) } }
            }
        }
    }
}

/** Category buttons: icon-only circles, the open one widened with its name. Thumb height. */
@Composable
private fun CategoryBar(pages: List<DrawerPage>, current: Int, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current
    val state = rememberLazyListState()
    LaunchedEffect(current) { state.animateScrollToItem((current - 1).coerceAtLeast(0)) }
    LazyRow(
        Modifier.fillMaxWidth().padding(top = Space.s2).fadeTrailingEdge(state.canScrollForward),
        state = state,
        contentPadding = PaddingValues(horizontal = Space.s4),
        horizontalArrangement = Arrangement.spacedBy(Space.s2),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(pages, key = { _, pg -> pg.key }) { i, pg ->
            val on = i == current
            Row(
                Modifier.height(48.dp)
                    .semantics { selected = on }
                    .pressable(role = Role.Tab, focusShape = RoundedCornerShape(50)) { onSelect(i) }
                    .clip(RoundedCornerShape(50))
                    .background(if (on) p.ink else p.surface2)
                    .padding(horizontal = if (on) Space.s4 else 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(pg.icon, if (on) null else pg.title, tint = if (on) p.surface else p.ink, modifier = Modifier.size(22.dp))
                if (on) {
                    Spacer(Modifier.width(Space.s2))
                    T(pg.title, TypeScale.callout, p.surface, maxLines = 1, weight = FontWeight.SemiBold)
                }
            }
        }
    }
}

/** A page of apps. On the All page apps are grouped by letter with a letter index at the side. */
@Composable
private fun AppGrid(
    store: FormaStore,
    nav: FormaNav,
    apps: List<AppInfo>,
    cols: Int,
    letters: Boolean = false,
    top: List<Pair<String, List<AppInfo>>> = emptyList(),
    onLong: (AppInfo) -> Unit,
    empty: @Composable () -> Unit = {},
) {
    val p = LocalPalette.current
    val grid = rememberLazyGridState()
    val scope = rememberCoroutineScope()
    val entries: List<GridEntry> = remember(apps, letters, top) {
        buildList {
            top.forEach { (title, list) -> add(GridEntry.Header(title)); list.forEach { add(GridEntry.App(it, title)) } }
            // One continuous grid (no half-empty rows under each letter); the index at the side still jumps by letter.
            if (top.isNotEmpty() && apps.isNotEmpty()) add(GridEntry.Header(if (letters) "A to Z" else "Apps"))
            apps.forEach { add(GridEntry.App(it, if (letters) "az" else "")) }
        }
    }
    Row(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            GridCells.Fixed(cols), state = grid, modifier = Modifier.weight(1f).fillMaxSize(),
            contentPadding = PaddingValues(horizontal = Space.s3, vertical = Space.s2),
            verticalArrangement = Arrangement.spacedBy(Space.s4),
        ) {
            if (apps.isEmpty() && top.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { empty() }
            entries.forEach { e ->
                when (e) {
                    is GridEntry.Header -> item(key = "h-" + e.text, span = { GridItemSpan(maxLineSpan) }) { SectionTitle(e.text) }
                    is GridEntry.App -> item(key = "a-" + e.group + e.app.key) {
                        LabeledIcon(e.app, store.appearanceFor(e.app.key), 54.dp, true, 0,
                            modifier = Modifier.fillMaxWidth().pressable(onLongClick = { onLong(e.app) }) { store.launch(e.app); nav.back() })
                    }
                }
            }
        }
        if (letters && apps.size > 12) {
            // First grid position of each letter, in the order the apps appear.
            val firstOf = LinkedHashMap<String, Int>()
            entries.forEachIndexed { idx, e -> if (e is GridEntry.App && e.group == "az") firstOf.getOrPut(letterOf(e.app.label)) { idx } }
            Column(Modifier.padding(end = 2.dp).align(Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                firstOf.forEach { (l, idx) ->
                    Box(Modifier.size(width = 24.dp, height = 18.dp).pressable(scaleDown = 0.8f) { scope.launch { grid.animateScrollToItem(idx) } }, contentAlignment = Alignment.Center) {
                        T(l, TypeScale.label, p.inkMuted)
                    }
                }
            }
        }
    }
}

private fun letterOf(label: String): String {
    val c = label.trim().firstOrNull()?.uppercaseChar() ?: '#'
    return if (c.isLetter()) c.toString() else "#"
}
