package com.rovian.forma.ui

import com.rovian.forma.design.FormFactor
import com.rovian.forma.design.LocalFormFactor
import com.rovian.forma.design.GlassRole
import com.rovian.forma.design.asRole
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.em
import com.rovian.forma.design.overlaySurface
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.widgetInk
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.design.glass
import com.rovian.forma.design.shapeXl
import com.rovian.forma.model.HomeItem
import com.rovian.forma.model.MediaAction
import com.rovian.forma.model.PermissionKind
import com.rovian.forma.model.WidgetKind
import com.rovian.forma.state.FormaStore
import com.rovian.forma.state.weatherLabel
import kotlinx.datetime.Clock
import kotlin.math.roundToInt

/**
 * Vibecode Widgets: constructed objects in a chosen material, showing real data wherever the
 * permission and API exist, and saying plainly when they do not.
 */
@Composable
fun WidgetView(store: FormaStore, nav: FormaNav, item: HomeItem.Widget, edit: Boolean) {
    // Widgets sit straight on the wallpaper: Secondary glass, unless this widget was given its own material.
    val material = item.material.asRole()
    when (item.kind) {
        WidgetKind.SPATIAL_CLOCK -> SpatialSlabClock(Modifier.fillMaxSize())
        WidgetKind.HOSTED -> Box(Modifier.fillMaxSize().clip(shapeXl())) {
            if (store.platform.supportsHostedWidgets && item.hostedId >= 0) store.platform.HostedWidget(item.hostedId, Modifier.fillMaxSize())
            else WidgetFrame(material) { Muted("This widget is only available on Android.", TypeScale.caption) }
        }
        WidgetKind.STACK -> WidgetStack(store, nav, item, material)
        else -> WidgetFrame(material) { WidgetBody(store, nav, item.kind, item.w, item.h) }
    }
}

@Composable
fun WidgetFrame(material: GlassRole = GlassRole.SECONDARY, content: @Composable BoxScope.() -> Unit) {
    Box(Modifier.fillMaxSize().glass(shapeXl(), material, elevation = 6.dp).padding(Space.s4), content = content)
}

@Composable
private fun WidgetStack(store: FormaStore, nav: FormaNav, item: HomeItem.Widget, material: GlassRole) {
    val kinds = item.stack.ifEmpty { listOf(WidgetKind.CLOCK) }
    val pager = rememberPagerState { kinds.size }
    val p = LocalPalette.current
    Box(Modifier.fillMaxSize().glass(shapeXl(), material, elevation = 6.dp)) {
        VerticalPager(pager, Modifier.fillMaxSize()) { i ->
            Box(Modifier.fillMaxSize().padding(Space.s4)) { WidgetBody(store, nav, kinds[i], item.w, item.h) }
        }
        Column(Modifier.align(Alignment.CenterEnd).padding(end = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            repeat(kinds.size) { i ->
                Box(Modifier.size(4.dp, if (i == pager.currentPage) 12.dp else 4.dp).clip(CircleShape)
                    .background(p.ink.copy(alpha = if (i == pager.currentPage) 0.8f else 0.3f)))
            }
        }
    }
}

@Composable
fun WidgetBody(store: FormaStore, nav: FormaNav, kind: WidgetKind, w: Int, h: Int) {
    when (kind) {
        WidgetKind.CLOCK -> ClockWidget(w)
        WidgetKind.WEATHER -> WeatherWidget(store, nav, w)
        WidgetKind.CALENDAR -> CalendarWidget(store, w)
        WidgetKind.MUSIC -> MusicWidget(store, nav)
        WidgetKind.BATTERY -> BatteryWidget(store)
        WidgetKind.TASKS -> TasksWidget(store)
        WidgetKind.NOTES -> NotesWidget(store)
        WidgetKind.ASSISTANT -> AssistantWidget(nav)
        WidgetKind.SYSTEM -> SystemWidget(store, nav)
        WidgetKind.SUGGESTIONS -> SuggestionsWidget(store)
        WidgetKind.SPATIAL_CLOCK -> SpatialSlabClock(Modifier.fillMaxSize())
        WidgetKind.DATE -> DateWidget(store)
        WidgetKind.AGENDA -> AgendaWidget(store)
        WidgetKind.STACK, WidgetKind.HOSTED -> {}
    }
}

private val weekdayShort = listOf("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN")

/** The benchmark date tile: three-letter weekday over a large day number, nothing else. */
@Composable
private fun DateWidget(store: FormaStore) {
    val now = rememberNow()
    val p = LocalPalette.current
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().pressable(scaleDown = 0.97f) {
        store.platform.apps.value.firstOrNull { it.packageName.contains("calendar", true) }?.let { store.launch(it) }
    }, contentAlignment = Alignment.Center) {
        val unit = maxHeight.value
        val ink = p.widgetInk()
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            T(weekdayShort[now.dayOfWeek.ordinal], TypeScale.title1.copy(fontSize = (unit * 0.2f).sp, lineHeight = (unit * 0.22f).sp, fontWeight = FontWeight.Bold), ink)
            T(now.dayOfMonth.toString(), TypeScale.display.copy(fontSize = (unit * 0.5f).sp, lineHeight = (unit * 0.52f).sp, fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.03).em), ink)
        }
    }
}

/** Today at a glance: the next events in time order, each with its time and place. */
@Composable
private fun AgendaWidget(store: FormaStore) {
    val p = LocalPalette.current
    val now = rememberNow()
    val events = rememberEvents(store)
    val platform = store.platform
    val nowMs = Clock.System.now().toEpochMilliseconds()
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.Bottom) {
            T("Today", TypeScale.headline)
            Spacer(Modifier.width(8.dp))
            Muted(dateLine(now), TypeScale.caption)
        }
        Spacer(Modifier.height(8.dp))
        if (!platform.hasPermission(PermissionKind.CALENDAR)) {
            Spacer(Modifier.weight(1f))
            T("See your day here", TypeScale.headline)
            Muted("Your next events, read from the calendar on this phone.", TypeScale.caption, modifier = Modifier.padding(top = 2.dp, bottom = Space.s3))
            PillButton("Allow calendar", Icons.Rounded.Event) { platform.requestPermission(PermissionKind.CALENDAR) }
            return@Column
        }
        val upcoming = events.filter { it.end > nowMs }.take(3)
        if (upcoming.isEmpty()) { Muted("Nothing else today.", TypeScale.callout); return@Column }
        upcoming.forEach { e ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                T(if (e.allDay) "All day" else hm(localOf(e.start)), TypeScale.callout.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.width(64.dp))
                Column(Modifier.weight(1f)) {
                    T(e.title, TypeScale.callout, maxLines = 1)
                    e.location?.takeIf { it.isNotBlank() }?.let { Muted(it, TypeScale.caption, maxLines = 1) }
                }
            }
        }
    }
}

@Composable
private fun WidgetTitle(icon: ImageVector, text: String) {
    val p = LocalPalette.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = p.inkMuted, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(6.dp))
        T(text, TypeScale.section, p.inkMuted, maxLines = 1)
    }
}

@Composable
private fun ClockWidget(w: Int) {
    val now = rememberNow()
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        T(dateLine(now), TypeScale.callout, LocalPalette.current.inkMuted)
        T(hm(now), TypeScale.display.copy(fontSize = if (w >= 4) 64.sp else 44.sp, lineHeight = if (w >= 4) 66.sp else 46.sp, fontWeight = FontWeight.Light))
    }
}

fun weatherIcon(code: Int, day: Boolean): ImageVector = when (code) {
    0, 1 -> if (day) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay
    2 -> Icons.Rounded.WbCloudy
    3, 45, 48 -> Icons.Rounded.Cloud
    in 51..67, in 80..82 -> Icons.Rounded.Grain
    in 71..77, 85, 86 -> Icons.Rounded.AcUnit
    in 95..99 -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.Cloud
}

@Composable
private fun WeatherWidget(store: FormaStore, nav: FormaNav, w: Int) {
    val p = LocalPalette.current
    LaunchedEffect(store.wake) { store.refreshWeather() }
    val wx = store.weather
    Column(Modifier.fillMaxSize().pressable(scaleDown = 0.98f) { store.refreshWeather(force = true) }) {
        WidgetTitle(Icons.Rounded.LocationOn, wx?.city ?: store.prefs.weatherCity)
        if (wx == null) {
            Spacer(Modifier.weight(1f))
            Muted(store.weatherError ?: "Getting the forecast…", TypeScale.caption)
            Muted("Change the city in Settings › Weather.", TypeScale.label, modifier = Modifier.pressable { nav.push(Route.Settings(SettingsPage.WEATHER)) })
        } else {
            val c = store.prefs.tempUnitC
            fun f(t: Double) = if (c) t.roundToInt() else (t * 9 / 5 + 32).roundToInt()
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                T("${f(wx.tempC)}°", TypeScale.display.copy(fontSize = 46.sp, lineHeight = 48.sp, fontWeight = FontWeight.Light))
                Spacer(Modifier.weight(1f))
                Icon(weatherIcon(wx.code, wx.isDay), null, tint = p.highlight, modifier = Modifier.size(30.dp))
            }
            T(weatherLabel(wx.code), TypeScale.callout, maxLines = 1)
            Muted("H ${f(wx.highC)}°  L ${f(wx.lowC)}°" + (store.weatherError?.let { "  ·  offline" } ?: ""), TypeScale.caption, maxLines = 1)
            if (w >= 4 && wx.hourly.size > 6) {
                Spacer(Modifier.height(6.dp))
                Sparkline(wx.hourly.map { it.second.toFloat() }, p.highlight, Modifier.fillMaxWidth().height(28.dp))
            }
        }
    }
}

@Composable
fun Sparkline(values: List<Float>, color: Color, modifier: Modifier) {
    Canvas(modifier) {
        if (values.size < 2) return@Canvas
        val mn = values.min(); val mx = values.max(); val span = (mx - mn).coerceAtLeast(0.1f)
        val step = size.width / (values.size - 1)
        var prev: Offset? = null
        values.forEachIndexed { i, v ->
            val pt = Offset(i * step, size.height - (v - mn) / span * size.height)
            prev?.let { drawLine(color, it, pt, 2.dp.toPx(), StrokeCap.Round) }
            prev = pt
        }
    }
}

@Composable
private fun CalendarWidget(store: FormaStore, w: Int) {
    val p = LocalPalette.current
    val now = rememberNow()
    val events = rememberEvents(store)
    val platform = store.platform
    Column(Modifier.fillMaxSize()) {
        Row(verticalAlignment = Alignment.Bottom) {
            T(now.dayOfMonth.toString(), TypeScale.title1.copy(fontWeight = FontWeight.Light))
            Spacer(Modifier.width(6.dp))
            T(dayNames[now.dayOfWeek.ordinal], TypeScale.callout, p.inkMuted, modifier = Modifier.padding(bottom = 4.dp))
        }
        if (!platform.hasPermission(PermissionKind.CALENDAR)) {
            Spacer(Modifier.weight(1f))
            Muted("Allow calendar access to see events.", TypeScale.caption, modifier = Modifier.pressable { platform.requestPermission(PermissionKind.CALENDAR) })
        } else {
            val nowMs = Clock.System.now().toEpochMilliseconds()
            val upcoming = events.filter { it.end > nowMs }.take(if (w >= 4) 3 else 2)
            if (upcoming.isEmpty()) Muted("No more events today.", TypeScale.caption, modifier = Modifier.padding(top = 4.dp))
            upcoming.forEach { e ->
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(3.dp, 26.dp).clip(CircleShape).background(p.accent))
                    Spacer(Modifier.width(6.dp))
                    Column {
                        T(e.title, TypeScale.caption.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
                        Muted(if (e.allDay) "All day" else hm(localOf(e.start)) + (e.location?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""), TypeScale.label, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun MusicWidget(store: FormaStore, nav: FormaNav) {
    val p = LocalPalette.current
    val platform = store.platform
    val media by platform.media.collectAsState()
    Column(Modifier.fillMaxSize()) {
        WidgetTitle(Icons.Rounded.MusicNote, media?.app ?: "Music")
        val m = media
        if (m == null) {
            Spacer(Modifier.weight(1f))
            if (!platform.hasPermission(PermissionKind.NOTIFICATIONS)) {
                T("Control music from Home", TypeScale.headline)
                Muted("Needs notification access, which stays on this phone.", TypeScale.caption, modifier = Modifier.padding(top = 2.dp, bottom = Space.s3))
                PillButton("Allow access", Icons.Rounded.Notifications) { platform.requestPermission(PermissionKind.NOTIFICATIONS) }
            } else {
                T("Nothing playing", TypeScale.headline)
                val player = remember(platform.apps.value) {
                    platform.apps.value.firstOrNull { it.packageName.contains("music", true) || it.packageName.contains("spotify", true) }
                        ?: platform.apps.value.firstOrNull { it.category == com.rovian.forma.model.AppCategory.MEDIA }
                }
                if (player != null) PillButton("Open ${player.label}", Icons.Rounded.PlayArrow, modifier = Modifier.padding(top = Space.s3)) { store.launch(player) }
            }
        } else {
            Spacer(Modifier.weight(1f))
            T(m.title, TypeScale.headline, maxLines = 1)
            Muted(m.artist, TypeScale.caption, maxLines = 1)
            if (m.durationMs > 0) {
                Spacer(Modifier.height(6.dp))
                Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(p.ink.copy(alpha = 0.15f))) {
                    Box(Modifier.fillMaxWidth((m.positionMs.toFloat() / m.durationMs).coerceIn(0f, 1f)).height(4.dp).clip(CircleShape).background(p.ink))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                IconAction(Icons.Rounded.SkipPrevious, "Previous", glyph = 28.dp) { platform.mediaAction(MediaAction.PREVIOUS) }
                Box(Modifier.size(42.dp).glass(CircleShape, GlassRole.SOLID, active = true).pressable { platform.mediaAction(MediaAction.PLAY_PAUSE) }, contentAlignment = Alignment.Center) {
                    Icon(if (m.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause", tint = p.ink, modifier = Modifier.size(26.dp))
                }
                IconAction(Icons.Rounded.SkipNext, "Next", glyph = 28.dp) { platform.mediaAction(MediaAction.NEXT) }
            }
        }
    }
}

@Composable
private fun BatteryWidget(store: FormaStore) {
    val p = LocalPalette.current
    val b by store.platform.battery.collectAsState()
    val low = b.level in 0..15
    val ring = when { low -> Color(0xFFFF5A5F); b.charging -> Color(0xFF3DDC97); else -> p.accent }
    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.size(78.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val st = 7.dp.toPx()
                drawArc(p.ink.copy(alpha = 0.12f), 0f, 360f, false, style = Stroke(st), topLeft = Offset(st / 2, st / 2), size = Size(size.width - st, size.height - st))
                drawArc(ring, -90f, 360f * (b.level.coerceAtLeast(0) / 100f), false, style = Stroke(st, cap = StrokeCap.Round),
                    topLeft = Offset(st / 2, st / 2), size = Size(size.width - st, size.height - st))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (b.charging) Icon(Icons.Rounded.Bolt, null, tint = ring, modifier = Modifier.size(14.dp))
                T(if (b.level >= 0) "${b.level}%" else "—", TypeScale.headline)
            }
        }
        Spacer(Modifier.height(6.dp))
        Muted(when { b.level < 0 -> "No battery"; b.charging -> "Charging"; b.powerSave -> "Power saving"; low -> "Low battery"; else -> store.platform.deviceName }, TypeScale.caption, maxLines = 1)
    }
}

@Composable
private fun TasksWidget(store: FormaStore) {
    val p = LocalPalette.current
    var draft by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize()) {
        WidgetTitle(Icons.Rounded.CheckCircle, "Tasks")
        Spacer(Modifier.height(6.dp))
        Column(Modifier.weight(1f)) {
            store.prefs.tasks.takeLast(5).forEach { t ->
                Row(Modifier.fillMaxWidth().pressable(scaleDown = 0.98f, onLongClick = { store.removeTask(t.id) }) { store.toggleTask(t.id) }.padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (t.done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (t.done) p.accent else p.inkMuted, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    T(t.text, TypeScale.caption.copy(fontWeight = FontWeight.Normal), if (t.done) p.inkMuted else p.ink, maxLines = 1)
                }
            }
            if (store.prefs.tasks.isEmpty()) Muted("Nothing to do. Add a task below.", TypeScale.caption)
        }
        BasicTextField(
            draft, { draft = it }, singleLine = true,
            textStyle = TypeScale.caption.copy(color = p.ink), cursorBrush = SolidColor(p.accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { store.addTask(draft); draft = "" }),
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(p.ink.copy(alpha = 0.08f)).padding(horizontal = 10.dp, vertical = 6.dp),
            decorationBox = { inner -> if (draft.isEmpty()) Muted("Add a task", TypeScale.caption); inner() },
        )
    }
}

@Composable
private fun NotesWidget(store: FormaStore) {
    val p = LocalPalette.current
    var text by remember { mutableStateOf(store.prefs.note) }
    Column(Modifier.fillMaxSize()) {
        WidgetTitle(Icons.Rounded.EditNote, "Note")
        Spacer(Modifier.height(6.dp))
        BasicTextField(
            text, { text = it; store.setNote(it) },
            textStyle = TypeScale.callout.copy(color = p.ink), cursorBrush = SolidColor(p.accent),
            modifier = Modifier.fillMaxSize(),
            decorationBox = { inner -> if (text.isEmpty()) Muted("Write something…", TypeScale.callout); inner() },
        )
    }
}

@Composable
private fun AssistantWidget(nav: FormaNav) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
        WidgetTitle(Icons.Rounded.AutoAwesome, "Nebula")
        T("What can I help with?", TypeScale.headline)
        PromptBar("Ask anything", onClick = { nav.push(Route.Search(nebula = true)) })
    }
}

@Composable
private fun SystemWidget(store: FormaStore, nav: FormaNav) {
    val b by store.platform.battery.collectAsState()
    Column(Modifier.fillMaxSize().pressable(scaleDown = 0.98f) { nav.push(Route.Centre(CentreTab.CONTROLS)) }) {
        WidgetTitle(Icons.Rounded.Smartphone, store.platform.deviceName)
        Spacer(Modifier.weight(1f))
        T(store.prefs.renderProfile.label, TypeScale.headline)
        Muted("Rendering profile", TypeScale.caption)
        Spacer(Modifier.height(6.dp))
        T(if (b.level >= 0) "${b.level}% battery" else "Mains power", TypeScale.callout)
        Muted("${store.platform.apps.value.size} apps", TypeScale.caption)
    }
}

@Composable
private fun SuggestionsWidget(store: FormaStore) {
    val apps = store.suggestions(4).ifEmpty { store.recents(4) }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        if (apps.isEmpty()) Muted("Suggestions appear as you use your apps. They're worked out on this device.", TypeScale.caption)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            apps.forEachIndexed { i, a ->
                Box(Modifier.pressable { store.launch(a) }) { AppIcon(a, store.appearanceFor(a.key), 44.dp, i) }
            }
        }
    }
}

/** Add-widget gallery with live previews. */
@Composable
fun WidgetPicker(store: FormaStore, nav: FormaNav, page: Int) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f))) {
        Column(Modifier.fillMaxSize().padding(top = 40.dp).clip(RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp)).overlaySurface()) {
            ScreenHeader("Add a widget", onBack = { nav.back() })
            val kinds = WidgetKind.entries.filter { it != WidgetKind.HOSTED }
            LazyVerticalGrid(if (LocalFormFactor.current == FormFactor.TABLET) GridCells.Adaptive(200.dp) else GridCells.Fixed(2), Modifier.weight(1f).padding(horizontal = Space.s3), verticalArrangement = Arrangement.spacedBy(Space.s3),
                horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                if (store.platform.supportsHostedWidgets) {
                    item {
                        Column(Modifier.pressable { store.platform.pickHostedWidget { id -> store.addWidget(WidgetKind.HOSTED, page, id) }; nav.back() }) {
                            Box(Modifier.fillMaxWidth().height(150.dp).glass(shapeXl()), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Widgets, null, tint = p.ink, modifier = Modifier.size(36.dp))
                            }
                            T("Android widgets", TypeScale.callout, modifier = Modifier.padding(Space.s2))
                        }
                    }
                }
                items(kinds) { k ->
                    Column(Modifier.pressable { store.addWidget(k, page); nav.back() }) {
                        Box(Modifier.fillMaxWidth().height(150.dp)) {
                            if (k == WidgetKind.SPATIAL_CLOCK) SpatialSlabClock(Modifier.fillMaxSize())
                            else WidgetFrame { WidgetBody(store, nav, if (k == WidgetKind.STACK) WidgetKind.CALENDAR else k, 2, 2) }
                        }
                        Row(Modifier.padding(Space.s2), verticalAlignment = Alignment.CenterVertically) {
                            T(k.label, TypeScale.callout, modifier = Modifier.weight(1f))
                            Muted("${k.minW}×${k.minH}", TypeScale.caption)
                        }
                    }
                }
            }
        }
    }
}
