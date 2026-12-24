package com.rovian.forma.ui

import com.rovian.forma.design.RovianMotion

import androidx.compose.ui.input.pointer.util.VelocityTracker

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import com.rovian.forma.design.GlassRole
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.LocalEffects
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Motion
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.design.glass
import com.rovian.forma.design.shapeLg
import com.rovian.forma.design.shapeXl
import com.rovian.forma.model.AppInfo
import com.rovian.forma.model.CentreMode
import com.rovian.forma.model.HomeItem
import com.rovian.forma.model.IconAppearance
import com.rovian.forma.model.LaunchMode
import com.rovian.forma.model.MaterialKind
import com.rovian.forma.model.SwipeDownAction
import com.rovian.forma.model.WallpaperKind
import com.rovian.forma.model.WidgetKind
import com.rovian.forma.state.FormaStore
import kotlinx.coroutines.launch

/** Which item has its menu open, and where it sits on screen. */
private data class MenuTarget(val item: HomeItem?, val app: AppInfo?, val anchorY: Float, val fromDock: Boolean = false)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(store: FormaStore, nav: FormaNav, images: WallpaperImages) {
    val p = LocalPalette.current
    val layout = store.layout
    val prefs = store.prefs
    val platform = store.platform
    val apps by platform.apps.collectAsState()
    val notifs by platform.notifications.collectAsState()
    val badges = remember(notifs) { notifs.filter { !it.isOngoing }.groupingBy { it.packageName }.eachCount() }
    val pageCount = layout.pages.size.coerceAtLeast(1)
    val pager = rememberPagerState(initialPage = 0) { pageCount }
    val scope = rememberCoroutineScope()
    var menu by remember { mutableStateOf<MenuTarget?>(null) }
    var moving by remember { mutableStateOf<HomeItem?>(null) }
    val density = LocalDensity.current

    LaunchedEffect(nav.homePageRequest) {
        if (nav.homePageRequest >= 0) {
            val target = nav.homePageRequest.coerceIn(0, pageCount - 1)
            if (pager.currentPage != target) pager.animateScrollToPage(target)
            nav.homePageRequest = -1
        }
    }
    LaunchedEffect(nav.editMode) { if (!nav.editMode) moving = null }

    val iconSize = ((if (LocalPalette.current.iconTiles) 72 else 58) * prefs.iconSize).dp
    val homeHeight = remember { IntArray(1) }
    Box(Modifier.fillMaxSize().onSizeChanged { homeHeight[0] = it.height }) {
        // Page one is the clock screen; swiping on fades in the Home treatment (blur, colour, gradient).
        Wallpaper(store, images, p, LocalEffects.current, home = { (pager.currentPage + pager.currentPageOffsetFraction).coerceIn(0f, 1f) }) {
            if (showsClockScreen(prefs.wallpaper) && pager.currentPage == 0) {
                DepthClock(prefs.wallpaper, wallpaperInk(p, prefs.wallpaper, images.sample, prefs.wallpaper.clockY))
            }
        }
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars).windowInsetsPadding(WindowInsets.navigationBars)
                .padding(top = LocalMenuBarInset.current)
                .pointerInput(prefs.swipeDown, prefs.centreMode) {
                    var total = 0f
                    var startX = 0f
                    val tracker = VelocityTracker()
                    // Swiping down for the Control Centre (or notifications) pulls it down with your finger.
                    val centre = prefs.swipeDown == SwipeDownAction.CONTROL_CENTRE || prefs.swipeDown == SwipeDownAction.NOTIFICATIONS
                    detectVerticalDragGestures(
                        onDragStart = { total = 0f; startX = it.x; tracker.resetTracking() },
                        onDragEnd = {
                            val threshold = 70.dp.toPx()
                            val h = size.height * 0.45f
                            val v = tracker.calculateVelocity().y
                            if (centre && nav.pull != null) {
                                val open = (total + RovianMotion.project(v)) / h > 0.5f
                                scope.launch { finishCentrePull(nav, open, v / h) }
                            } else if (total > threshold) onSwipeDown(store, nav, startX / size.width)
                            else if (total < -threshold) nav.push(Route.Library)
                        },
                        onDragCancel = { if (nav.pull != null) scope.launch { finishCentrePull(nav, false, 0f) } },
                    ) { change, dy ->
                        total += dy; change.consume()
                        tracker.addPosition(change.uptimeMillis, change.position)
                        if (centre && nav.top == null && !nav.editMode) {
                            val h = size.height * 0.45f
                            if (total > 0f) {
                                val raw = total / h
                                val p = if (raw <= 1f) raw else 1f + RovianMotion.rubberBand(total - h, h) / h
                                nav.pull = CentrePull(centreTabFor(store, startX / size.width), p)
                            } else nav.pull = null
                        }
                    }
                },
        ) {
            if (prefs.island) ContextIsland(store, nav, Modifier.align(Alignment.CenterHorizontally).padding(top = Space.s2))
            if (nav.editMode) EditBar(store, nav, pager.currentPage, moving) { moving = null }
            HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { pageIndex ->
                val page = layout.pages.getOrNull(pageIndex)
                if (page != null) PageGrid(
                    store = store, nav = nav, pageIndex = pageIndex, items = page.items, iconSize = iconSize,
                    badges = badges, moving = moving,
                    onTapItem = { item, y ->
                        val mv = moving
                        if (mv != null && nav.editMode) {
                            if (store.moveItem(mv.id, pageIndex, item.x, item.y)) moving = null
                        } else when (item) {
                            is HomeItem.App -> store.appByKey(item.appKey)?.let { store.launch(it) }
                            is HomeItem.Folder -> nav.push(Route.Folder(item.id))
                            is HomeItem.Widget -> if (nav.editMode) menu = MenuTarget(item, null, y)
                        }
                    },
                    onLongItem = { item, y ->
                        menu = MenuTarget(item, (item as? HomeItem.App)?.let { store.appByKey(it.appKey) }, y)
                    },
                    onTapCell = { x, y ->
                        val mv = moving
                        if (mv != null) { if (store.moveItem(mv.id, pageIndex, x, y)) moving = null }
                    },
                    onLongEmpty = { nav.editMode = true },
                )
            }
            if (pageCount > 1) PageDots(pageCount, pager.currentPage) { i -> scope.launch { pager.animateScrollToPage(i) } }
            SearchLabel(Modifier.align(Alignment.CenterHorizontally).padding(bottom = Space.s3)) { nav.push(Route.Search()) }
            if (prefs.nebulaEnabled) PromptBar(
                placeholder = "Ask Nebula or search",
                modifier = Modifier.padding(horizontal = Space.s5, vertical = Space.s2),
                onVoice = { platform.startVoice { nav.push(Route.Search(it, nebula = true)) } },
            ) { nav.push(Route.Search()) }
            Dock(store, layout.dock.mapNotNull { store.appByKey(it) }, iconSize * 0.92f, badges,
                onLaunch = { store.launch(it) },
                onLong = { app, y -> menu = MenuTarget(null, app, y, fromDock = true) })
            Spacer(Modifier.height(Space.s2))
        }

        val m = menu
        AnimatedVisibility(m != null, enter = fadeIn(tween(160)), exit = fadeOut(tween(140))) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)).pointerInput(Unit) { detectTapGestures { menu = null } })
        }
        // The menu grows out of the item that was pressed, not out of the middle of the screen.
        val screenH = homeHeight[0].toFloat().coerceAtLeast(1f)
        val pivot = remember { FloatArray(1) { 0.5f } } // kept after close so the exit shrinks back to the item
        if (m != null) pivot[0] = (m.anchorY / screenH).coerceIn(0.05f, 0.95f)
        val origin = TransformOrigin(0.5f, pivot[0])
        AnimatedVisibility(m != null,
            enter = scaleIn(Motion.land(), initialScale = 0.6f, transformOrigin = origin) + fadeIn(tween(Motion.QUICK)),
            exit = scaleOut(tween(Motion.QUICK), targetScale = 0.8f, transformOrigin = origin) + fadeOut(tween(Motion.QUICK))) {
            val target = m ?: menu
            if (target != null) {
                BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = Space.s6)) {
                    val maxH = maxHeight
                    val y = with(density) { target.anchorY.toDp() }
                    val top = (y - 40.dp).coerceIn(80.dp, (maxH - 420.dp).coerceAtLeast(80.dp))
                    Box(Modifier.offset(y = top).align(Alignment.TopCenter)) {
                        ItemMenu(store, nav, target.item, target.app, target.fromDock,
                            onMove = { moving = it; nav.editMode = true },
                            onDismiss = { menu = null })
                    }
                }
            }
        }
    }
}

private fun centreTabFor(store: FormaStore, xFraction: Float): CentreTab = when {
    store.prefs.swipeDown == SwipeDownAction.NOTIFICATIONS -> CentreTab.NOTIFICATIONS
    store.prefs.centreMode == CentreMode.UNIFIED -> CentreTab.UNIFIED
    xFraction < 0.5f -> CentreTab.NOTIFICATIONS
    else -> CentreTab.CONTROLS
}

private fun onSwipeDown(store: FormaStore, nav: FormaNav, xFraction: Float) {
    when (store.prefs.swipeDown) {
        SwipeDownAction.NOTHING -> {}
        SwipeDownAction.SEARCH -> nav.push(Route.Search())
        SwipeDownAction.APP_DRAWER -> nav.push(Route.Library)
        SwipeDownAction.NOTIFICATIONS -> nav.push(Route.Centre(CentreTab.NOTIFICATIONS))
        SwipeDownAction.CONTROL_CENTRE -> nav.push(
            Route.Centre(
                when (store.prefs.centreMode) {
                    CentreMode.UNIFIED -> CentreTab.UNIFIED
                    CentreMode.SEPARATED -> if (xFraction < 0.5f) CentreTab.NOTIFICATIONS else CentreTab.CONTROLS
                }
            )
        )
    }
}

@Composable
private fun PageGrid(
    store: FormaStore,
    nav: FormaNav,
    pageIndex: Int,
    items: List<HomeItem>,
    iconSize: Dp,
    badges: Map<String, Int>,
    moving: HomeItem?,
    onTapItem: (HomeItem, Float) -> Unit,
    onLongItem: (HomeItem, Float) -> Unit,
    onTapCell: (Int, Int) -> Unit,
    onLongEmpty: () -> Unit,
) {
    val p = LocalPalette.current
    val cols = store.layout.columns
    val rows = store.layout.rows
    val edit = nav.editMode
    val wiggle by animateFloatAsState(if (edit) 0.96f else 1f, Motion.settle())
    BoxWithConstraints(
        Modifier.fillMaxSize().padding(horizontal = (Space.s3 * store.prefs.spacing))
            .graphicsLayer { scaleX = wiggle; scaleY = wiggle }
            .pointerInput(edit, moving) {
                detectTapGestures(
                    onLongPress = { onLongEmpty() },
                    onTap = { o ->
                        if (edit) {
                            val cx = (o.x / (size.width / cols)).toInt().coerceIn(0, cols - 1)
                            val cy = (o.y / (size.height / rows)).toInt().coerceIn(0, rows - 1)
                            onTapCell(cx, cy)
                        }
                    },
                )
            },
    ) {
        val cw = maxWidth / cols
        val ch = maxHeight / rows
        // Icons never outgrow their cell: with names they leave room for one line under them, and Large icons
        // (no names) may fill most of the cell. Big sizes on a dense grid shrink to fit instead of overlapping.
        val labels = store.prefs.showLabels
        val iconSize = minOf(iconSize, if (labels) minOf(cw * 0.8f, ch - 24.dp) else minOf(cw, ch) * 0.86f).coerceAtLeast(24.dp)
        if (edit) {
            for (x in 0 until cols) for (y in 0 until rows) {
                Box(Modifier.offset(cw * x, ch * y).size(cw, ch).padding(6.dp)
                    .border(1.dp, p.ink.copy(alpha = if (moving != null) 0.22f else 0.08f), RoundedCornerShape(14.dp)))
            }
        }
        items.forEachIndexed { index, item ->
            // Position kept in a plain holder: writing state here every frame of a page swipe recomposed the grid.
            val anchorHolder = remember(item.id) { FloatArray(1) }
            val isMoving = moving?.id == item.id
            val lift by animateFloatAsState(if (isMoving) 1.08f else 1f, Motion.land())
            Box(
                Modifier.offset(cw * item.x, ch * item.y).size(cw * item.w, ch * item.h)
                    .onGloballyPositioned { anchorHolder[0] = it.positionInRoot().y }
                    .graphicsLayer { scaleX = lift; scaleY = lift; alpha = if (isMoving) 0.75f else 1f },
                contentAlignment = Alignment.Center,
            ) {
                when (item) {
                    is HomeItem.App -> {
                        val app = store.appByKey(item.appKey)
                        if (app != null) LabeledIcon(
                            app, store.appearanceFor(app.key), iconSize, store.prefs.showLabels, index,
                            badges[app.packageName] ?: 0,
                            Modifier.pressable(onLongClick = { onLongItem(item, anchorHolder[0]) }) { onTapItem(item, anchorHolder[0]) },
                        ) else Box(Modifier.size(iconSize).clip(RoundedCornerShape(16.dp)).background(p.ink.copy(alpha = 0.06f))
                            .pressable(onLongClick = { onLongItem(item, anchorHolder[0]) }) { onTapItem(item, anchorHolder[0]) })
                    }
                    is HomeItem.Folder -> FolderIcon(store, item, iconSize, index,
                        Modifier.pressable(onLongClick = { onLongItem(item, anchorHolder[0]) }) { onTapItem(item, anchorHolder[0]) })
                    is HomeItem.Widget -> Box(
                        Modifier.fillMaxSize().padding(6.dp)
                            .pressable(scaleDown = 0.98f, onLongClick = { onLongItem(item, anchorHolder[0]) }) { onTapItem(item, anchorHolder[0]) }
                    ) { WidgetView(store, nav, item, edit) }
                }
            }
        }
    }
}

@Composable
fun FolderIcon(store: FormaStore, folder: HomeItem.Folder, iconSize: Dp, index: Int, modifier: Modifier = Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(iconSize).clearAndSetSemantics { contentDescription = "Folder, " + folder.name }
            .glass(RoundedCornerShape(iconSize * 0.27f), GlassRole.SECONDARY).padding(iconSize * 0.12f)) {
            val apps = folder.appKeys.take(4).mapNotNull { store.appByKey(it) }
            val mini = (iconSize - iconSize * 0.24f - 4.dp) / 2
            apps.forEachIndexed { i, a ->
                Box(Modifier.offset((mini + 4.dp) * (i % 2), (mini + 4.dp) * (i / 2))) {
                    AppIcon(a, store.appearanceFor(a.key), mini, index + i)
                }
            }
        }
        if (store.prefs.showLabels) T(folder.name, TypeScale.label, maxLines = 1, modifier = Modifier.padding(top = 5.dp).widthIn(max = iconSize + 18.dp))
    }
}

/** A small, quiet "Search" label above the dock: opens search and Rovian Intelligence. */
@Composable
fun SearchLabel(modifier: Modifier = Modifier, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(
        modifier.glass(RoundedCornerShape(50), GlassRole.SPATIAL)
            .pressable(scaleDown = 0.95f, onClick = onClick).padding(horizontal = 14.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = p.ink, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(5.dp))
        T("Search", TypeScale.caption.copy(fontWeight = FontWeight.Medium), p.ink)
    }
}

@Composable
private fun PageDots(count: Int, current: Int, onSelect: (Int) -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().padding(vertical = Space.s2), horizontalArrangement = Arrangement.Center) {
        repeat(count) { i ->
            val w by animateDpAsState(if (i == current) 18.dp else 6.dp, Motion.snapSpring())
            Box(Modifier.padding(horizontal = 3.dp).height(6.dp).width(w).clip(CircleShape)
                .background(p.ink.copy(alpha = if (i == current) 0.9f else 0.35f)).pressable { onSelect(i) })
        }
    }
}

@Composable
private fun Dock(store: FormaStore, apps: List<AppInfo>, size: Dp, badges: Map<String, Int>, onLaunch: (AppInfo) -> Unit, onLong: (AppInfo, Float) -> Unit) {
    if (apps.isEmpty()) return
    val p = LocalPalette.current
    // Tile themes need no shelf; glass themes get a shelf that hugs its icons, never a full-width pill.
    // Ambient glow: the theme's light pooling behind the dock shelf (never behind text).
    val glow = p.glass.ambient.let { it.copy(alpha = (it.alpha * 2.2f).coerceAtMost(0.45f)) }
    Box(Modifier.fillMaxWidth().then(if (p.dockTiles) Modifier else Modifier.drawBehind {
        val area = this.size
        val c = Offset(area.width / 2f, area.height * 0.62f); val r = area.width * 0.55f
        drawCircle(Brush.radialGradient(listOf(glow, Color.Transparent), c, r), r, c)
    }), contentAlignment = Alignment.Center) { Row(
        Modifier.padding(horizontal = if (p.dockTiles) Space.s3 else Space.s4)
            .then(if (p.dockTiles) Modifier.fillMaxWidth() else Modifier.glass(shapeXl(), GlassRole.SPATIAL_ICONS))
            .padding(vertical = if (p.dockTiles) Space.s2 else Space.s3, horizontal = Space.s3),
        horizontalArrangement = if (p.dockTiles) Arrangement.SpaceEvenly else Arrangement.spacedBy(Space.s4),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        apps.forEachIndexed { i, a ->
            val yHolder = remember { FloatArray(1) }
            Box(Modifier.onGloballyPositioned { yHolder[0] = it.positionInRoot().y }
                .pressable(onLongClick = { onLong(a, yHolder[0]) }) { onLaunch(a) }) {
                AppIcon(a, store.appearanceFor(a.key), size, 40 + i, badges[a.packageName] ?: 0)
            }
        }
    } }
}

@Composable
private fun EditBar(store: FormaStore, nav: FormaNav, page: Int, moving: HomeItem?, onCancelMove: () -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(horizontal = Space.s4, vertical = Space.s2)) {
        if (moving != null) {
            Row(Modifier.fillMaxWidth().glass(shapeLg(), GlassRole.SPATIAL).padding(Space.s3), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.OpenWith, null, tint = p.ink)
                Spacer(Modifier.width(Space.s2))
                T("Tap an empty space to place it. Tap an app to make a folder.", TypeScale.callout, modifier = Modifier.weight(1f))
                PillButton("Cancel") { onCancelMove() }
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                item { PillButton("Done", Icons.Rounded.Check, primary = true) { nav.editMode = false } }
                item { PillButton("Widgets", Icons.Rounded.Widgets) { nav.push(Route.AddWidget(page)) } }
                item { PillButton("Wallpaper", Icons.Rounded.Wallpaper) { nav.push(Route.WallpaperStudio) } }
                item { PillButton("Themes", Icons.Rounded.Palette) { nav.push(Route.Themes) } }
                item { PillButton("Icons", Icons.Rounded.AutoAwesome) { nav.push(Route.IconStudio) } }
                item { PillButton("Add page", Icons.Rounded.Add) { store.addPage() } }
                item { PillButton("Remove page", Icons.Rounded.Delete, enabled = store.layout.pages.size > 1) { store.removePage(page) } }
                item { PillButton("Home settings", Icons.Rounded.Settings) { nav.push(Route.Settings(SettingsPage.HOME)) } }
            }
        }
    }
}

@Composable
private fun ItemMenu(
    store: FormaStore, nav: FormaNav, item: HomeItem?, app: AppInfo?, fromDock: Boolean,
    onMove: (HomeItem) -> Unit, onDismiss: () -> Unit,
) {
    val p = LocalPalette.current
    val platform = store.platform
    Column(Modifier.widthIn(max = 360.dp).fillMaxWidth().glass(shapeLg(), GlassRole.SPATIAL).padding(vertical = Space.s2)
        .verticalScroll(rememberScrollState())) {
        fun close(block: () -> Unit) { onDismiss(); block() }
        if (app != null) {
            Row(Modifier.padding(Space.s4), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app, store.appearanceFor(app.key), 40.dp)
                Spacer(Modifier.width(Space.s3))
                Column(Modifier.weight(1f)) { T(app.label, TypeScale.headline, maxLines = 1); Muted(app.packageName, TypeScale.caption, maxLines = 1) }
            }
            platform.appShortcuts(app).take(4).forEach { (id, label) ->
                MenuRow(Icons.Rounded.Bolt, label) { close { platform.launchShortcut(app, id) } }
            }
            MenuRow(Icons.Rounded.ViewAgenda, "Open in split screen") { close { store.launch(app, LaunchMode.SPLIT) } }
            MenuRow(Icons.Rounded.PictureInPicture, "Open in pop-up view") { close { store.launch(app, LaunchMode.POPUP) } }
            MenuRow(Icons.Rounded.Dock, if (app.key in store.layout.dock) "Remove from dock" else "Add to dock") { close { store.toggleDock(app.key) } }
            Row(Modifier.padding(horizontal = Space.s4, vertical = Space.s2)) {
                ChoiceChips(listOf<IconAppearance?>(null) + IconAppearance.entries, store.prefs.iconOverrides[app.key],
                    { it?.label ?: "Follow global" }) { store.setOverride(app.key, it) }
            }
        }
        if (item != null && !fromDock) {
            MenuRow(Icons.Rounded.OpenWith, "Move") { close { onMove(item) } }
            if (item is HomeItem.Widget) {
                Muted("Size", TypeScale.caption, modifier = Modifier.padding(horizontal = Space.s4, vertical = Space.s1))
                val sizes = listOf(2 to 2, 4 to 2, 2 to 1, 4 to 1, 4 to 3, 4 to 4).filter { it.first >= 1 && it.first <= store.layout.columns }
                Row(Modifier.padding(horizontal = Space.s4)) {
                    ChoiceChips(sizes, item.w to item.h, { "${it.first}×${it.second}" }) { (w, h) -> store.resizeWidget(item.id, w, h) }
                }
                Muted("Material", TypeScale.caption, modifier = Modifier.padding(horizontal = Space.s4, vertical = Space.s1))
                Row(Modifier.padding(horizontal = Space.s4)) {
                    // Spatial Glass: a widget is Glass (Secondary), Frosted or Solid.
                    ChoiceChips(listOf<MaterialKind?>(null, MaterialKind.FROST, MaterialKind.SOLID), item.material,
                        { when (it) { null -> "Glass"; MaterialKind.SOLID -> "Solid"; else -> "Frosted" } }) { store.setWidgetMaterial(item.id, it) }
                }
                if (item.kind == WidgetKind.STACK) {
                    Muted("In this stack", TypeScale.caption, modifier = Modifier.padding(horizontal = Space.s4, vertical = Space.s1))
                    val options = WidgetKind.entries.filter { it != WidgetKind.STACK && it != WidgetKind.HOSTED && it != WidgetKind.SPATIAL_CLOCK }
                    Column(Modifier.padding(horizontal = Space.s2)) {
                        options.chunked(3).forEach { row ->
                            Row { row.forEach { k ->
                                val on = k in item.stack
                                Box(Modifier.padding(4.dp).pressable { store.setStack(item.id, if (on) item.stack - k else item.stack + k) }
                                    .then(if (on) Modifier.clip(RoundedCornerShape(50)).background(p.ink) else Modifier.glass(RoundedCornerShape(50), GlassRole.SOLID))
                                    .padding(horizontal = 12.dp, vertical = 8.dp)) { T(k.label, TypeScale.callout, if (on) p.surface else p.ink) }
                            } }
                        }
                    }
                }
            }
            if (item is HomeItem.Folder) MenuRow(Icons.Rounded.Folder, "Open folder") { close { nav.push(Route.Folder(item.id)) } }
            MenuRow(Icons.Rounded.RemoveCircleOutline, "Remove from Home") { close { store.removeItem(item.id) } }
        }
        if (app != null) {
            MenuRow(Icons.Rounded.VisibilityOff, "Hide app") { close { store.toggleHidden(app.key); item?.let { store.removeItem(it.id) } } }
            MenuRow(Icons.Rounded.Info, "App info") { close { platform.openAppInfo(app) } }
            if (!app.isSystem) MenuRow(Icons.Rounded.Delete, "Uninstall", danger = true) { close { platform.uninstall(app) } }
        }
    }
}

@Composable
fun MenuRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, danger: Boolean = false, onClick: () -> Unit) {
    val p = LocalPalette.current
    val c = if (danger) Color(0xFFFF5A5F) else p.ink
    Row(Modifier.fillMaxWidth().pressable(scaleDown = 0.98f, onClick = onClick).padding(horizontal = Space.s4, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = c, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(Space.s3))
        T(label, TypeScale.body, c, maxLines = 1)
    }
}

/** Folder contents: a glass sheet that pulls itself round from the icon. */
@Composable
fun FolderSheet(store: FormaStore, nav: FormaNav, id: String) {
    val folder = store.layout.pages.flatMap { it.items }.firstOrNull { it.id == id } as? HomeItem.Folder
    var renaming by remember { mutableStateOf(false) }
    var name by remember(id) { mutableStateOf(folder?.name ?: "") }
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)).pointerInput(Unit) { detectTapGestures { nav.back() } }, contentAlignment = Alignment.Center) {
        if (folder == null) return@Box
        // A folder is a centred panel on every screen; on a tablet it keeps a comfortable width, as on iPad.
        Column(Modifier.padding(Space.s6).widthIn(max = 560.dp).fillMaxWidth().glass(shapeXl(), GlassRole.SECONDARY, elevation = 8.dp).padding(Space.s5)
            .pointerInput(Unit) { detectTapGestures { } }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (renaming) {
                    RovianTextField(name, { name = it }, "Folder name", Modifier.weight(1f))
                    Spacer(Modifier.width(Space.s2))
                    PillButton("Save", primary = true) { store.updateFolder(id, name = name.ifBlank { "Folder" }); renaming = false }
                } else {
                    T(folder.name, TypeScale.title2, modifier = Modifier.weight(1f).pressable { renaming = true })
                    RoundIconButton(Icons.Rounded.Edit, "Rename", size = 36.dp) { renaming = true }
                }
            }
            Spacer(Modifier.height(Space.s4))
            val apps = folder.appKeys.mapNotNull { store.appByKey(it) }
            apps.chunked(4).forEach { row ->
                Row(Modifier.fillMaxWidth().padding(vertical = Space.s2), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEachIndexed { i, a ->
                        LabeledIcon(a, store.appearanceFor(a.key), 56.dp, true, i,
                            modifier = Modifier.pressable(onLongClick = { store.updateFolder(id, removeKey = a.key) }) { store.launch(a); nav.back() })
                    }
                    repeat(4 - row.size) { Spacer(Modifier.width(74.dp)) }
                }
            }
            Muted("Long-press an app to take it out of the folder.", TypeScale.caption, modifier = Modifier.padding(top = Space.s3))
        }
    }
}
