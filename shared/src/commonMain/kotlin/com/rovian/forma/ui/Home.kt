package com.rovian.forma.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rovian.forma.model.AppInfo
import com.rovian.forma.model.HomeItem
import com.rovian.forma.model.HomePage
import com.rovian.forma.model.MediaAction
import com.rovian.forma.model.PermissionKind
import com.rovian.forma.model.WidgetKind
import com.rovian.forma.state.FormaStore
import com.rovian.forma.state.weatherLabel
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt

/** Text that sits straight on the wallpaper: dark or light ink chosen from the wallpaper, with a soft shadow. */
data class OnWallpaper(val ink: Color, val shadow: Color)

val LocalOnWallpaper = androidx.compose.runtime.staticCompositionLocalOf { OnWallpaper(Color.White, Color(0x66000000)) }

fun localNow(): LocalDateTime = Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault())

/** The time now, updated on each new minute. */
@Composable
fun rememberNow(): LocalDateTime {
    var now by remember { mutableStateOf(localNow()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L - Clock.System.now().toEpochMilliseconds() % 60_000L + 50L)
            now = localNow()
        }
    }
    return now
}

private fun String.titleCase() = lowercase().replaceFirstChar { it.uppercase() }
private fun two(n: Int) = n.toString().padStart(2, '0')
fun clockText(t: LocalDateTime) = "${two(t.hour)}:${two(t.minute)}"

/**
 * Home: the date and Ask Nebula on glass, the apps on the wallpaper, Search, and the dock. Pages swipe sideways;
 * the first page carries the date card. Swiping up opens the App library and down the Control Centre (in [FormaApp]).
 */
@Composable
fun HomeScreen(
    store: FormaStore,
    onSearch: () -> Unit,
    onRovian: (String) -> Unit,
    onApps: () -> Unit = onSearch,
    onWallpaper: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val layout = store.layout
    val apps by store.platform.apps.collectAsState()
    val byKey = remember(apps) { apps.associateBy { it.key } }
    val pages = layout.pages.ifEmpty { listOf(HomePage("empty")) }
    val pager = rememberPagerState { pages.size }
    val tablet = store.platform.tablet
    Column(modifier.fillMaxSize()) {
        if (tablet && store.prefs.menuBar) MenuBar(onApps, onWallpaper, onSearch, Modifier.padding(horizontal = 24.dp).padding(top = 10.dp))
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { i ->
            PageView(store, pages[i], byKey, layout.columns, layout.rows, tablet, onRovian)
        }
        if (pages.size > 1) PageDots(pages.size, pager.currentPage, Modifier.align(Alignment.CenterHorizontally).padding(bottom = 10.dp))
        SearchPill(onSearch, Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(12.dp))
        Dock(layout.dock.mapNotNull { byKey[it] }, store, tablet, Modifier.align(Alignment.CenterHorizontally).padding(horizontal = 14.dp))
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun PageView(
    store: FormaStore, page: HomePage, byKey: Map<String, AppInfo>, columns: Int, rows: Int, tablet: Boolean,
    onRovian: (String) -> Unit,
) {
    val hasDate = page.items.any { it is HomeItem.Widget && it.kind == WidgetKind.DATE }
    val side = if (tablet) 48.dp else 20.dp
    val rest = page.items.filterNot { it is HomeItem.Widget && it.kind == WidgetKind.DATE }.sortedWith(compareBy({ it.y }, { it.x }))
    if (hasDate && tablet) {
        Row(Modifier.fillMaxSize().padding(horizontal = side).padding(top = 16.dp)) {
            DateCard(store, onRovian, Modifier.width(320.dp))
            Spacer(Modifier.width(32.dp))
            Box(Modifier.weight(1f)) { FlowGrid(store, rest, byKey, columns) }
        }
    } else if (hasDate) {
        Column(Modifier.fillMaxSize().padding(horizontal = side).padding(top = 12.dp)) {
            DateCard(store, onRovian, Modifier.fillMaxWidth())
            Spacer(Modifier.height(22.dp))
            FlowGrid(store, rest, byKey, columns)
        }
    } else {
        PlacedGrid(store, page.items, byKey, columns, rows, Modifier.fillMaxSize().padding(horizontal = side).padding(top = 12.dp))
    }
}

/** Apps and folders in reading order, [columns] across. Widgets on this page take whole rows after them. */
@Composable
private fun FlowGrid(store: FormaStore, items: List<HomeItem>, byKey: Map<String, AppInfo>, columns: Int) {
    val cells = items.filter { it !is HomeItem.Widget }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        cells.chunked(columns).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { item -> Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) { HomeCell(store, item, byKey) } }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        items.filterIsInstance<HomeItem.Widget>().forEach { w ->
            Panel(Modifier.fillMaxWidth().height(156.dp)) { WidgetBody(store, w.kind) }
        }
    }
}

/** Items at their saved grid places: widgets as glass cards, apps as icons. */
@Composable
private fun PlacedGrid(store: FormaStore, items: List<HomeItem>, byKey: Map<String, AppInfo>, columns: Int, rows: Int, modifier: Modifier) {
    BoxWithConstraints(modifier) {
        val cw = maxWidth / columns
        val ch = minOf(maxHeight / rows, 112.dp)
        val gap = 10.dp
        items.forEach { item ->
            val x = cw * item.x
            val y = ch * item.y
            when (item) {
                is HomeItem.Widget -> Panel(
                    Modifier.offset(x + gap / 2, y + gap / 2).size(cw * item.w - gap, ch * item.h - gap),
                    RoundedCornerShape(26.dp),
                ) { WidgetBody(store, item.kind) }
                else -> Box(Modifier.offset(x, y).size(cw, ch), contentAlignment = Alignment.TopCenter) { HomeCell(store, item, byKey) }
            }
        }
    }
}

/** One app or folder on Home, with its name; touch and hold for the app's options. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HomeCell(store: FormaStore, item: HomeItem, byKey: Map<String, AppInfo>) {
    val onWall = LocalOnWallpaper.current
    val size = if (store.platform.tablet) 64.dp else 60.dp
    var menu by remember { mutableStateOf(false) }
    val app = (item as? HomeItem.App)?.let { byKey[it.appKey] }
    val folder = item as? HomeItem.Folder
    if (app == null && folder == null) return
    Box {
        Column(
            Modifier.width(size + 22.dp).clip(RoundedCornerShape(18.dp)).combinedClickable(
                role = Role.Button,
                onClickLabel = app?.label ?: folder?.name,
                onLongClick = { menu = true },
                onClick = { if (app != null) store.launch(app) else menu = true },
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (app != null) AppIcon(app, size) else FolderIcon(folder!!.appKeys.mapNotNull { byKey[it] }, size)
            Spacer(Modifier.height(6.dp))
            Text(
                app?.label ?: folder!!.name,
                style = Type.label.copy(color = onWall.ink, fontWeight = FontWeight.SemiBold, shadow = Shadow(onWall.shadow, Offset(0f, 1f), 6f), textAlign = TextAlign.Center),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        CellMenu(store, item, app, folder, byKey, menu) { menu = false }
    }
}

@Composable
private fun CellMenu(store: FormaStore, item: HomeItem, app: AppInfo?, folder: HomeItem.Folder?, byKey: Map<String, AppInfo>, open: Boolean, close: () -> Unit) {
    DropdownMenu(open, close, shape = RoundedCornerShape(20.dp)) {
        folder?.appKeys?.mapNotNull { byKey[it] }?.forEach { a ->
            DropdownMenuItem(text = { Text(a.label) }, leadingIcon = { AppIcon(a, 28.dp) }, onClick = { close(); store.launch(a) })
        }
        if (app != null) {
            DropdownMenuItem(text = { Text("App info") }, onClick = { close(); store.platform.openAppInfo(app) })
            if (!app.isSystem) DropdownMenuItem(text = { Text("Uninstall") }, onClick = { close(); store.platform.uninstall(app) })
        }
        DropdownMenuItem(text = { Text("Remove from Home") }, onClick = { close(); store.removeItem(item.id) })
    }
}

/** The first page's card: the day, the date, and Ask Nebula. */
@Composable
private fun DateCard(store: FormaStore, onRovian: (String) -> Unit, modifier: Modifier) {
    val theme = LocalRovian.current
    val now = rememberNow()
    Panel(modifier, RoundedCornerShape(30.dp)) {
        Column(Modifier.padding(horizontal = 18.dp, vertical = 16.dp)) {
            Text(now.dayOfWeek.name.titleCase(), style = Type.small.copy(color = theme.ink2))
            Text("${now.dayOfMonth} ${now.month.name.titleCase()}", style = Type.date.copy(color = theme.ink))
            Spacer(Modifier.height(14.dp))
            AskNebula(store, onRovian)
        }
    }
}

@Composable
private fun AskNebula(store: FormaStore, onRovian: (String) -> Unit) {
    val theme = LocalRovian.current
    val nebula = store.installedRovian("nebula")
    Row(
        Modifier.fillMaxWidth().height(50.dp).clip(RoundedCornerShape(25.dp)).background(theme.ink.copy(alpha = if (theme.dark) 0.10f else 0.06f))
            .clickable(onClickLabel = "Ask Nebula") { onRovian("nebula") }.padding(horizontal = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (nebula != null) AppIcon(nebula, 36.dp) else RovianLetterTile("Nebula", 36.dp)
        Spacer(Modifier.width(10.dp))
        Text("Ask Nebula", style = Type.body.copy(color = theme.ink2), modifier = Modifier.weight(1f))
        Box(
            Modifier.size(38.dp).clip(CircleShape).clickable(onClickLabel = "Talk to Nebula") { onRovian("nebula") },
            contentAlignment = Alignment.Center,
        ) { Icon(Icons.Rounded.Mic, "Talk to Nebula", tint = theme.ink, modifier = Modifier.size(20.dp)) }
    }
}

@Composable
private fun SearchPill(onClick: () -> Unit, modifier: Modifier) {
    val theme = LocalRovian.current
    Panel(modifier.height(38.dp).clip(RoundedCornerShape(19.dp)).clickable(onClickLabel = "Search", onClick = onClick), RoundedCornerShape(19.dp)) {
        Row(Modifier.fillMaxHeight().padding(horizontal = 15.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Rounded.Search, null, tint = theme.ink, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text("Search", style = Type.small.copy(color = theme.ink, fontWeight = FontWeight.SemiBold))
        }
    }
}

@Composable
private fun Dock(apps: List<AppInfo>, store: FormaStore, tablet: Boolean, modifier: Modifier) {
    if (apps.isEmpty()) return
    Panel((if (tablet) modifier else modifier.fillMaxWidth()).height(86.dp), RoundedCornerShape(34.dp)) {
        Row(
            (if (tablet) Modifier.fillMaxHeight() else Modifier.fillMaxSize()).padding(horizontal = if (tablet) 14.dp else 10.dp),
            horizontalArrangement = if (tablet) Arrangement.spacedBy(16.dp) else Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically,
        ) {
            apps.take(5).forEach { a ->
                Box(Modifier.clip(RoundedCornerShape(18.dp)).clickable(onClickLabel = a.label) { store.launch(a) }) { AppIcon(a, 60.dp) }
            }
        }
    }
}

/** Tablets: a slim glass bar along the top, like a computer's menu bar. */
@Composable
private fun MenuBar(onApps: () -> Unit, onWallpaper: () -> Unit, onSearch: () -> Unit, modifier: Modifier) {
    val theme = LocalRovian.current
    Panel(modifier.fillMaxWidth().height(44.dp), RoundedCornerShape(22.dp)) {
        Row(Modifier.fillMaxSize().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            RovianLetterTile("Forma", 28.dp)
            Spacer(Modifier.width(10.dp))
            Text("Forma", style = Type.small.copy(color = theme.ink, fontWeight = FontWeight.Bold))
            Spacer(Modifier.width(18.dp))
            MenuWord("Apps", onApps)
            MenuWord("Wallpaper", onWallpaper)
            Spacer(Modifier.weight(1f))
            Row(
                Modifier.height(32.dp).clip(RoundedCornerShape(16.dp)).background(theme.ink.copy(alpha = if (theme.dark) 0.10f else 0.06f))
                    .clickable(onClickLabel = "Search", onClick = onSearch).padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Search, null, tint = theme.ink2, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Search", style = Type.small.copy(color = theme.ink2))
            }
        }
    }
}

@Composable
private fun MenuWord(word: String, onClick: () -> Unit) {
    val theme = LocalRovian.current
    Text(
        word, style = Type.small.copy(color = theme.ink, fontWeight = FontWeight.Medium),
        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(onClickLabel = word, onClick = onClick).padding(horizontal = 10.dp, vertical = 6.dp),
    )
}

@Composable
private fun PageDots(count: Int, current: Int, modifier: Modifier) {
    val onWall = LocalOnWallpaper.current
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        repeat(count) { i ->
            Box(Modifier.size(if (i == current) 18.dp else 7.dp, 7.dp).clip(CircleShape).background(onWall.ink.copy(alpha = if (i == current) 0.9f else 0.4f)))
        }
    }
}

// ---------------------------------------------------------------- widgets on glass

@Composable
fun WidgetBody(store: FormaStore, kind: WidgetKind) {
    val theme = LocalRovian.current
    val platform = store.platform
    val ink = theme.ink
    val ink2 = theme.ink2
    Box(Modifier.fillMaxSize().padding(16.dp)) {
        when (kind) {
            WidgetKind.WEATHER -> {
                LaunchedEffect(Unit) { store.refreshWeather() }
                val w = store.weather
                Column {
                    Text(w?.city ?: store.prefs.weatherCity, style = Type.small.copy(color = ink2), maxLines = 1)
                    Text(if (w != null) "${w.tempC.roundToInt()}°" else "—", style = Type.title.copy(color = ink, fontSize = 40.sp, lineHeight = 44.sp))
                    Spacer(Modifier.weight(1f))
                    if (w != null) {
                        Text(weatherLabel(w.code), style = Type.small.copy(color = ink, fontWeight = FontWeight.SemiBold), maxLines = 1)
                        Text("H ${w.highC.roundToInt()}°  L ${w.lowC.roundToInt()}°", style = Type.small.copy(color = ink2))
                    } else if (store.weatherError != null) Text("Weather isn't available", style = Type.small.copy(color = ink2))
                }
            }
            WidgetKind.BATTERY, WidgetKind.SYSTEM -> {
                val b by platform.battery.collectAsState()
                val level = b.level.coerceAtLeast(0)
                Column(horizontalAlignment = Alignment.Start) {
                    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
                        Ring(level / 100f, if (level <= 15 && !b.charging) Color(0xFFD93A2B) else Color(0xFF2E9E57), ink.copy(alpha = 0.10f), 64.dp)
                        if (b.charging) Icon(Icons.Rounded.BatteryChargingFull, "Charging", tint = ink, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.weight(1f))
                    Text(if (b.level >= 0) "${b.level}%" else "—", style = Type.heading.copy(color = ink))
                    Text(platform.deviceName, style = Type.small.copy(color = ink2), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            WidgetKind.MUSIC -> MediaBlock(store, Modifier.fillMaxSize())
            WidgetKind.AGENDA, WidgetKind.CALENDAR -> Agenda(store)
            WidgetKind.CLOCK, WidgetKind.SPATIAL_CLOCK -> {
                val now = rememberNow()
                Column { Text(clockText(now), style = Type.title.copy(color = ink, fontSize = 44.sp, lineHeight = 48.sp)); Text(now.dayOfWeek.name.titleCase(), style = Type.small.copy(color = ink2)) }
            }
            WidgetKind.TASKS -> Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Tasks", style = Type.heading.copy(color = ink))
                val open = store.prefs.tasks.filterNot { it.done }
                if (open.isEmpty()) Text("Nothing to do", style = Type.small.copy(color = ink2))
                open.take(4).forEach { t -> Text(t.text, style = Type.small.copy(color = ink), maxLines = 1, overflow = TextOverflow.Ellipsis) }
            }
            WidgetKind.NOTES -> Column {
                Text("Note", style = Type.heading.copy(color = ink))
                Text(store.prefs.note.ifBlank { "Empty" }, style = Type.small.copy(color = if (store.prefs.note.isBlank()) ink2 else ink), maxLines = 5, overflow = TextOverflow.Ellipsis)
            }
            else -> Text(kind.label, style = Type.heading.copy(color = ink2), modifier = Modifier.align(Alignment.Center))
        }
    }
}

@Composable
private fun Ring(fraction: Float, color: Color, track: Color, size: Dp) {
    Canvas(Modifier.size(size)) {
        val stroke = 7.dp.toPx()
        val inset = stroke / 2
        val arc = Size(this.size.width - stroke, this.size.height - stroke)
        drawArc(track, 0f, 360f, false, Offset(inset, inset), arc, style = Stroke(stroke))
        drawArc(color, -90f, 360f * fraction.coerceIn(0f, 1f), false, Offset(inset, inset), arc, style = Stroke(stroke, cap = StrokeCap.Round))
    }
}

/** What's playing, with previous, play or pause, and next. Says so when nothing is. */
@Composable
fun MediaBlock(store: FormaStore, modifier: Modifier) {
    val theme = LocalRovian.current
    val media by store.platform.media.collectAsState()
    val m = media
    Column(modifier) {
        Text(m?.title?.ifBlank { null } ?: "Not playing", style = Type.heading.copy(color = theme.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(m?.artist?.ifBlank { null } ?: m?.app ?: "Wave", style = Type.small.copy(color = theme.ink2), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.weight(1f))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
            RoundButton(Icons.Rounded.SkipPrevious, "Previous") { store.platform.mediaAction(MediaAction.PREVIOUS) }
            RoundButton(if (m?.playing == true) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (m?.playing == true) "Pause" else "Play") {
                store.platform.mediaAction(MediaAction.PLAY_PAUSE)
            }
            RoundButton(Icons.Rounded.SkipNext, "Next") { store.platform.mediaAction(MediaAction.NEXT) }
        }
    }
}

@Composable
fun RoundButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, size: Dp = 40.dp, onClick: () -> Unit) {
    val theme = LocalRovian.current
    Box(
        Modifier.size(size).clip(CircleShape).clickable(onClickLabel = label, role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = theme.ink, modifier = Modifier.size(size * 0.6f)) }
}

@Composable
private fun Agenda(store: FormaStore) {
    val theme = LocalRovian.current
    val platform = store.platform
    val changes by platform.permissionChanges.collectAsState()
    val allowed = remember(changes) { platform.hasPermission(PermissionKind.CALENDAR) }
    var events by remember { mutableStateOf<List<com.rovian.forma.model.CalendarEvent>?>(null) }
    LaunchedEffect(allowed, store.wake) { if (allowed) events = try { platform.calendarEvents(2) } catch (_: Throwable) { emptyList() } }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Up next", style = Type.heading.copy(color = theme.ink))
        when {
            !allowed -> Text(
                "Allow calendar", style = Type.small.copy(color = theme.accent, fontWeight = FontWeight.SemiBold),
                modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { platform.requestPermission(PermissionKind.CALENDAR) }.padding(vertical = 4.dp),
            )
            events == null -> Unit
            events!!.isEmpty() -> Text("Nothing coming up", style = Type.small.copy(color = theme.ink2))
            else -> events!!.take(3).forEach { e ->
                val t = Instant.fromEpochMilliseconds(e.start).toLocalDateTime(TimeZone.currentSystemDefault())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(width = 4.dp, height = 28.dp).clip(RoundedCornerShape(2.dp)).background(theme.accentVivid))
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(e.title, style = Type.small.copy(color = theme.ink, fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(if (e.allDay) "All day" else clockText(t), style = TextStyle(fontSize = 12.sp, color = theme.ink2))
                    }
                }
            }
        }
    }
}
