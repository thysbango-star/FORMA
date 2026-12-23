package com.rovian.forma.ui

import com.rovian.forma.design.LocalWide
import androidx.compose.ui.graphics.graphicsLayer

import com.rovian.forma.design.GlassRole
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon


import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.overlaySurface
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.design.glass
import com.rovian.forma.design.shapeLg
import com.rovian.forma.design.shapeXl
import com.rovian.forma.intelligence.Extract
import com.rovian.forma.intelligence.Summarizer
import com.rovian.forma.model.ControlKind
import com.rovian.forma.model.ControlTile
import com.rovian.forma.model.FormaNotification
import com.rovian.forma.model.MaterialKind
import com.rovian.forma.model.MediaAction
import com.rovian.forma.model.NotificationGrouping
import com.rovian.forma.model.PermissionKind
import com.rovian.forma.model.SystemTarget
import com.rovian.forma.state.FormaStore
import kotlinx.coroutines.launch

/**
 * Rovian Control Centre. Each tile is honest about what it can do: DIRECT controls change the
 * setting here; SYSTEM controls open Android's own panel (Android does not let a third-party
 * app toggle them); some need a one-time permission first.
 */
@Composable
fun ControlCentre(store: FormaStore, nav: FormaNav, tab: CentreTab) {
    var current by remember { mutableStateOf(tab) }
    // Closing follows your finger up; let go and it either finishes the flick or springs back.
    val lift = remember { androidx.compose.animation.core.Animatable(0f) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val tracker = remember { androidx.compose.ui.input.pointer.util.VelocityTracker() }
    Box(
        Modifier.fillMaxSize()
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f; tracker.resetTracking() },
                    onDragEnd = {
                        val v = tracker.calculateVelocity().y
                        val h = size.height.toFloat()
                        if (total + com.rovian.forma.design.RovianMotion.project(v) < -h * 0.22f) scope.launch {
                            lift.animateTo(-h, com.rovian.forma.design.RovianMotion.Firm.spec(), initialVelocity = v)
                            nav.instant = true; nav.back()
                        } else scope.launch { lift.animateTo(0f, com.rovian.forma.design.RovianMotion.Standard.spec(), initialVelocity = v) }
                    },
                    onDragCancel = { scope.launch { lift.animateTo(0f) } },
                ) { c, dy ->
                    total += dy
                    tracker.addPosition(c.uptimeMillis, c.position)
                    if (total < 0) { c.consume(); scope.launch { lift.snapTo(total) } }
                }
            }
            .graphicsLayer {
                translationY = lift.value
                alpha = (1f + lift.value / size.height * 1.4f).coerceIn(0f, 1f)
            }
            .overlaySurface()
    ) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
            CentreHeader(store, nav, current) { current = it }
            when {
                // On a tablet the panel is wide enough to show controls and notifications next to each other.
                LocalWide.current && current == CentreTab.UNIFIED -> Row(Modifier.weight(1f).padding(horizontal = Space.s4), horizontalArrangement = Arrangement.spacedBy(Space.s5)) {
                    LazyColumn(Modifier.weight(1f)) {
                        item { ControlsSection(store, nav, compact = false) }
                        item { MediaCard(store) }
                        item { InfoStrip(store) }
                    }
                    LazyColumn(Modifier.weight(1f)) {
                        item { SectionTitle("Notifications") }
                        notificationItems(store, nav)
                    }
                }
                else -> when (current) {
                CentreTab.UNIFIED -> LazyColumn(Modifier.weight(1f).padding(horizontal = Space.s4)) {
                    item { ControlsSection(store, nav, compact = true) }
                    item { MediaCard(store) }
                    item { SectionTitle("Notifications") }
                    notificationItems(store, nav)
                }
                CentreTab.CONTROLS -> LazyColumn(Modifier.weight(1f).padding(horizontal = Space.s4)) {
                    item { ControlsSection(store, nav, compact = false) }
                    item { MediaCard(store) }
                    item { InfoStrip(store) }
                }
                CentreTab.NOTIFICATIONS -> LazyColumn(Modifier.weight(1f).padding(horizontal = Space.s4)) {
                    notificationItems(store, nav)
                }
                }
            }
        }
    }
}

@Composable
private fun CentreHeader(store: FormaStore, nav: FormaNav, current: CentreTab, onTab: (CentreTab) -> Unit) {
    val now = rememberNow()
    Column(Modifier.padding(horizontal = Space.s5, vertical = Space.s3)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                T(hm(now), TypeScale.title1)
                Muted(dateLine(now), TypeScale.callout)
            }
            RoundIconButton(Icons.Rounded.Settings, "Settings", size = 40.dp) { nav.replace(Route.Settings()) }
            Spacer(Modifier.width(Space.s2))
            RoundIconButton(Icons.Rounded.KeyboardArrowUp, "Close", size = 40.dp) { nav.back() }
        }
        Spacer(Modifier.height(Space.s3))
        ChoiceChips(listOf(CentreTab.UNIFIED, CentreTab.CONTROLS, CentreTab.NOTIFICATIONS), current,
            { when (it) { CentreTab.UNIFIED -> "Everything"; CentreTab.CONTROLS -> "Controls"; CentreTab.NOTIFICATIONS -> "Notifications" } }, onSelect = onTab)
    }
}

private val defaultOrder = listOf("wifi", "bluetooth", "data", "flashlight", "dnd", "airplane", "rotation", "saver", "location", "hotspot", "cast", "dark", "nfc", "night", "record", "devices", "vpn")

@Composable
private fun ControlsSection(store: FormaStore, nav: FormaNav, compact: Boolean) {
    val p = LocalPalette.current
    val platform = store.platform
    val tick by platform.controlChanges.collectAsState()
    val permTick by platform.permissionChanges.collectAsState()
    val tiles = remember(tick, permTick) { platform.controlTiles() }
    var editing by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val order = store.prefs.controlOrder.ifEmpty { defaultOrder }
    val sorted = tiles.filter { it.id != "brightness" && it.id != "volume" }
        .sortedBy { t -> order.indexOf(t.id).let { if (it < 0) 999 else it } }
        .filter { query.isBlank() || it.label.contains(query, true) }
    val shown = if (compact && !editing && query.isBlank()) sorted.take(10) else sorted

    Column(Modifier.animateContentSize()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = Space.s2)) {
            RovianTextField(query, { query = it }, "Search controls", Modifier.weight(1f), Icons.Rounded.Search)
            Spacer(Modifier.width(Space.s2))
            RoundIconButton(if (editing) Icons.Rounded.Check else Icons.Rounded.Edit, "Edit controls", size = 44.dp, active = editing) { editing = !editing }
        }
        Spacer(Modifier.height(Space.s3))
        // two-column flow; large tiles take a full row half, small tiles pack 2 per half
        val large = store.prefs.controlLarge
        val rows = mutableListOf<List<ControlTile>>()
        var pending = mutableListOf<ControlTile>()
        shown.forEach { t ->
            if (t.id in large) { rows += listOf(t) } else { pending += t; if (pending.size == 4) { rows += pending.toList(); pending = mutableListOf() } }
        }
        if (pending.isNotEmpty()) rows += pending.toList()
        // pair large rows two by two
        val merged = mutableListOf<List<ControlTile>>()
        var i = 0
        while (i < rows.size) {
            val r = rows[i]
            if (r.size == 1 && r[0].id in large && i + 1 < rows.size && rows[i + 1].size == 1 && rows[i + 1][0].id in large) { merged += listOf(r[0], rows[i + 1][0]); i += 2 }
            else { merged += r; i++ }
        }
        merged.forEach { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = Space.s3), horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                if (row.all { it.id in large }) row.forEach { t -> LargeTile(store, t, editing, Modifier.weight(1f)) }
                else row.forEach { t -> SmallTile(store, t, editing, Modifier.weight(1f)) }
                if (row.size < 4 && !row.all { it.id in large }) repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                if (row.size == 1 && row[0].id in large) Spacer(Modifier.weight(1f))
            }
        }
        if (editing) Muted("Tap a tile to make it large or small. Use the arrows to reorder.", TypeScale.caption, modifier = Modifier.padding(bottom = Space.s3))
        // sliders
        tiles.firstOrNull { it.id == "brightness" }?.let { LevelSlider(store, it, Icons.Rounded.LightMode) }
        tiles.firstOrNull { it.id == "volume" }?.let { LevelSlider(store, it, Icons.Rounded.VolumeUp) }
    }
}

private fun move(store: FormaStore, id: String, delta: Int) {
    val order = store.prefs.controlOrder.ifEmpty { defaultOrder }.toMutableList()
    if (id !in order) order += id
    val i = order.indexOf(id); val j = (i + delta).coerceIn(0, order.lastIndex)
    order.removeAt(i); order.add(j, id)
    store.updatePrefs { it.copy(controlOrder = order) }
}

@Composable
private fun tileAction(store: FormaStore, t: ControlTile, editing: Boolean): () -> Unit = {
    if (editing) store.updatePrefs { p -> p.copy(controlLarge = if (t.id in p.controlLarge) p.controlLarge - t.id else p.controlLarge + t.id) }
    else store.platform.toggleControl(t.id)
}

@Composable
private fun LargeTile(store: FormaStore, t: ControlTile, editing: Boolean, modifier: Modifier) {
    val p = LocalPalette.current
    val on = t.active == true
    val click = tileAction(store, t, editing)
    Row(
        modifier.height(68.dp).pressable(onLongClick = { store.platform.toggleControl(t.id + ":settings") }, onClick = click)
            .glass(shapeLg(), GlassRole.PRIMARY, active = on).padding(horizontal = Space.s3),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(40.dp).clip(CircleShape).background(if (on) p.ink else p.surface2), contentAlignment = Alignment.Center) {
            Icon(controlIcon(t.id), null, tint = if (on) p.surface else p.ink, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(Space.s3))
        Column(Modifier.weight(1f)) {
            T(t.label, TypeScale.callout.copy(fontWeight = FontWeight.SemiBold), maxLines = 1)
            Muted(t.detail.ifBlank { stateText(t) }, TypeScale.caption, maxLines = 1)
        }
        KindMark(t.kind)
        if (editing) EditArrows(store, t.id)
    }
}

@Composable
private fun SmallTile(store: FormaStore, t: ControlTile, editing: Boolean, modifier: Modifier) {
    val p = LocalPalette.current
    val on = t.active == true
    val click = tileAction(store, t, editing)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f).pressable(onLongClick = { store.platform.toggleControl(t.id + ":settings") }, onClick = click)
                .then(if (on) Modifier.clip(CircleShape).background(p.ink) else Modifier.glass(CircleShape, GlassRole.PRIMARY)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(controlIcon(t.id), t.label, tint = if (on) p.surface else p.ink.copy(alpha = if (t.kind == ControlKind.UNAVAILABLE) 0.35f else 1f), modifier = Modifier.size(22.dp))
            Box(Modifier.align(Alignment.TopEnd).padding(4.dp)) { KindMark(t.kind, small = true) }
        }
        T(t.label, TypeScale.label, maxLines = 1, modifier = Modifier.padding(top = 4.dp))
        if (editing) EditArrows(store, t.id)
    }
}

@Composable
private fun EditArrows(store: FormaStore, id: String) {
    val p = LocalPalette.current
    Row {
        IconAction(Icons.Rounded.ChevronLeft, "Move earlier", tint = p.ink) { move(store, id, -1) }
        IconAction(Icons.Rounded.ChevronRight, "Move later", tint = p.ink) { move(store, id, 1) }
    }
}

/** Small marker: arrow = opens Android's panel; key = needs a permission first. */
@Composable
private fun KindMark(kind: ControlKind, small: Boolean = false) {
    val p = LocalPalette.current
    val icon = when (kind) {
        ControlKind.SYSTEM_PANEL -> Icons.Rounded.NorthEast
        ControlKind.NEEDS_PERMISSION -> Icons.Rounded.Key
        ControlKind.UNAVAILABLE -> Icons.Rounded.Block
        ControlKind.DIRECT -> null
    } ?: return
    Icon(icon, null, tint = p.inkMuted, modifier = Modifier.size(if (small) 10.dp else 14.dp))
}

private fun stateText(t: ControlTile) = when (t.kind) {
    ControlKind.SYSTEM_PANEL -> if (t.active == null) "Opens system panel" else if (t.active) "On" else "Off"
    ControlKind.NEEDS_PERMISSION -> "Tap to allow"
    ControlKind.UNAVAILABLE -> "System only"
    ControlKind.DIRECT -> if (t.active == true) "On" else "Off"
}

@Composable
private fun LevelSlider(store: FormaStore, t: ControlTile, icon: androidx.compose.ui.graphics.vector.ImageVector) {
    val p = LocalPalette.current
    var v by remember(t.level) { mutableStateOf(t.level ?: 0.5f) }
    Row(Modifier.fillMaxWidth().padding(bottom = Space.s3).heightIn(min = 56.dp).glass(RoundedCornerShape(50), GlassRole.PRIMARY).padding(horizontal = Space.s4),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = p.ink, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(Space.s3))
        RovianSlider(v, { v = it; store.platform.setLevel(t.id, it) }, modifier = Modifier.weight(1f), label = t.label)
        if (t.kind == ControlKind.NEEDS_PERMISSION) { Spacer(Modifier.width(Space.s2)); Badge("Allow") }
    }
}

@Composable
private fun MediaCard(store: FormaStore) {
    val p = LocalPalette.current
    val platform = store.platform
    val media by platform.media.collectAsState()
    val m = media ?: return
    Row(Modifier.fillMaxWidth().padding(bottom = Space.s3).glass(shapeXl(), GlassRole.PRIMARY).padding(Space.s4), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).pressable { platform.mediaAction(MediaAction.OPEN) }) {
            Muted(m.app, TypeScale.caption)
            T(m.title, TypeScale.headline, maxLines = 1)
            Muted(m.artist, TypeScale.callout, maxLines = 1)
        }
        IconAction(Icons.Rounded.SkipPrevious, "Previous", glyph = 30.dp) { platform.mediaAction(MediaAction.PREVIOUS) }
        Box(Modifier.size(48.dp).glass(CircleShape, GlassRole.SOLID, active = true).pressable { platform.mediaAction(MediaAction.PLAY_PAUSE) }, contentAlignment = Alignment.Center) {
            Icon(if (m.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play or pause", tint = p.ink, modifier = Modifier.size(28.dp))
        }
        IconAction(Icons.Rounded.SkipNext, "Next", glyph = 30.dp) { platform.mediaAction(MediaAction.NEXT) }
    }
}

@Composable
private fun InfoStrip(store: FormaStore) {
    val b by store.platform.battery.collectAsState()
    GroupCard(Modifier.padding(bottom = Space.s4)) {
        SettingRow("Battery", if (b.level >= 0) "${b.level}%" + (if (b.charging) " · charging" else "") + (if (b.powerSave) " · power saving" else "") else "Mains power", Icons.Rounded.BatteryFull,
            onClick = { store.platform.openSystem(SystemTarget.BATTERY) })
        SettingRow("Connected devices", "Bluetooth and nearby devices", Icons.Rounded.Devices, onClick = { store.platform.openSystem(SystemTarget.BLUETOOTH) })
        SettingRow("Network", "Wi-Fi and mobile data", Icons.Rounded.SignalCellularAlt, onClick = { store.platform.openSystem(SystemTarget.INTERNET_PANEL) })
    }
}

// ---- Notifications -----------------------------------------------------------------------------

private fun androidx.compose.foundation.lazy.LazyListScope.notificationItems(store: FormaStore, nav: FormaNav) {
    item { NotificationList(store, nav) }
}

@Composable
private fun NotificationList(store: FormaStore, nav: FormaNav) {
    val platform = store.platform
    val all by platform.notifications.collectAsState()
    val prefs = store.prefs
    if (!platform.hasPermission(PermissionKind.NOTIFICATIONS)) {
        GroupCard(Modifier.padding(bottom = Space.s4)) {
            EmptyNote(Icons.Rounded.NotificationsActive, "Show them here", PermissionKind.NOTIFICATIONS.why, "Allow access") {
                platform.requestPermission(PermissionKind.NOTIFICATIONS)
            }
        }
        return
    }
    val list = all.filter { !it.isOngoing || it.category == "call" }
    if (list.isEmpty()) {
        GroupCard(Modifier.padding(bottom = Space.s4)) { EmptyNote(Icons.Rounded.DoneAll, "You're all caught up", "New notifications will appear here.") }
        return
    }
    val quiet = list.filter { it.packageName in prefs.mutedApps }
    val loud = list - quiet.toSet()
    ChoiceChips(NotificationGrouping.entries, prefs.grouping, { it.label }, Modifier.padding(bottom = Space.s3)) { g -> store.updatePrefs { it.copy(grouping = g) } }
    when (prefs.grouping) {
        NotificationGrouping.INDIVIDUAL -> loud.sortedByDescending { it.time }.forEach { NotificationCard(store, it) }
        NotificationGrouping.BY_APP -> loud.groupBy { it.packageName }.values.sortedByDescending { g -> g.maxOf { it.time } }.forEach { NotificationGroup(store, it) }
        NotificationGrouping.INTELLIGENT -> {
            // Priority is never hidden inside a group: chosen apps, conversations and calls come first, one by one.
            val priority = loud.filter { it.packageName in prefs.priorityApps || it.conversation || it.category == "call" || it.category == "alarm" }
            val rest = loud - priority.toSet()
            if (priority.isNotEmpty()) { Muted("Priority", TypeScale.caption, modifier = Modifier.padding(bottom = Space.s2)); priority.sortedByDescending { it.time }.forEach { NotificationCard(store, it) } }
            val proactive = list.flatMap { n -> Extract.suggestions(n.title + ". " + n.text).map { n to it } }.take(3)
            if (proactive.isNotEmpty()) SuggestionStrip(store, proactive)
            rest.groupBy { it.packageName }.values.sortedByDescending { g -> g.maxOf { it.time } }.forEach { NotificationGroup(store, it, summarize = true) }
        }
    }
    if (quiet.isNotEmpty()) {
        var open by remember { mutableStateOf(false) }
        Row(Modifier.fillMaxWidth().padding(vertical = Space.s2).pressable { open = !open }, verticalAlignment = Alignment.CenterVertically) {
            Muted("Quiet · ${quiet.size}", TypeScale.caption, modifier = Modifier.weight(1f))
            Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = LocalPalette.current.inkMuted)
        }
        if (open) quiet.forEach { NotificationCard(store, it) }
    }
    Spacer(Modifier.height(Space.s8))
}

@Composable
private fun SuggestionStrip(store: FormaStore, items: List<Pair<FormaNotification, Extract.Suggestion>>) {
    Muted("Suggested from your notifications", TypeScale.caption, modifier = Modifier.padding(bottom = Space.s2))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.s2), modifier = Modifier.padding(bottom = Space.s3)) {
        items(items) { (_, s) ->
            PillButton(s.label, if (s.kind == Extract.Kind.EVENT) Icons.Rounded.EventAvailable else if (s.kind == Extract.Kind.PLACE) Icons.Rounded.Directions else Icons.Rounded.OpenInNew) {
                runSuggestion(store, s)
            }
        }
    }
}

fun runSuggestion(store: FormaStore, s: Extract.Suggestion) {
    when (s.kind) {
        Extract.Kind.EVENT -> store.platform.addCalendarEvent(s.title, s.startMs, s.startMs + 60 * 60_000L, s.place)
        Extract.Kind.PLACE -> store.platform.openMaps(s.place ?: s.title, navigate = true)
        Extract.Kind.LINK -> store.platform.openUrl(s.title)
        Extract.Kind.PHONE -> store.platform.dial(s.title)
    }
}

@Composable
private fun NotificationGroup(store: FormaStore, group: List<FormaNotification>, summarize: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    if (group.size == 1) { NotificationCard(store, group.first()); return }
    val first = group.maxBy { it.time }
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().padding(bottom = Space.s3).animateContentSize()) {
        Column(Modifier.fillMaxWidth().glass(shapeLg(), GlassRole.PRIMARY).pressable(scaleDown = 0.98f) { open = !open }.padding(Space.s4)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                T(first.appLabel, TypeScale.caption.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f))
                Badge("${group.size}")
                Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null, tint = p.inkMuted, modifier = Modifier.padding(start = 4.dp))
            }
            if (summarize && !open) {
                Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Rounded.AutoAwesome, null, tint = p.highlight, modifier = Modifier.size(14.dp).padding(top = 2.dp))
                    Spacer(Modifier.width(6.dp))
                    T(Summarizer.notificationSummary(group.map { it.title to it.text }), TypeScale.callout, maxLines = 3)
                }
            } else if (!open) {
                T(first.title, TypeScale.callout.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, modifier = Modifier.padding(top = 4.dp))
                Muted(first.text, TypeScale.callout, maxLines = 2)
            }
        }
        if (open) {
            group.sortedByDescending { it.time }.forEach { Box(Modifier.padding(start = Space.s3, top = Space.s2)) { NotificationCard(store, it, inGroup = true) } }
            Row(Modifier.padding(top = Space.s2), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                PillButton("Clear all", Icons.Rounded.ClearAll) { group.forEach { store.platform.dismissNotification(it.key) } }
                PillButton(if (first.packageName in store.prefs.mutedApps) "Unmute" else "Make quiet", Icons.Rounded.NotificationsPaused) {
                    store.updatePrefs { pr -> pr.copy(mutedApps = if (first.packageName in pr.mutedApps) pr.mutedApps - first.packageName else pr.mutedApps + first.packageName) }
                }
            }
        }
    }
}

@Composable
private fun NotificationCard(store: FormaStore, n: FormaNotification, inGroup: Boolean = false) {
    val p = LocalPalette.current
    val platform = store.platform
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var replying by remember(n.key) { mutableStateOf(false) }
    var reply by remember(n.key) { mutableStateOf("") }
    val canReply = n.actions.any { it.startsWith("reply:") }
    val replies by produceState(emptyList<String>(), n.key, canReply) {
        value = if (canReply && n.conversation) try { platform.smartReplies(listOf(n.text)) } catch (_: Throwable) { emptyList() } else emptyList()
    }
    Column(Modifier.fillMaxWidth().padding(bottom = if (inGroup) 0.dp else Space.s3).glass(shapeLg(), GlassRole.PRIMARY)
        .pressable(scaleDown = 0.98f, onLongClick = { replying = !replying }) { platform.openNotification(n.key) }.padding(Space.s4)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            store.platform.apps.value.firstOrNull { it.packageName == n.packageName }?.let { a ->
                AppIcon(a, store.appearanceFor(a.key), 22.dp); Spacer(Modifier.width(Space.s2))
            }
            T(n.appLabel, TypeScale.caption.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f), maxLines = 1)
            Muted(ago(n.time), TypeScale.caption)
            Icon(Icons.Rounded.Close, "Dismiss", tint = p.inkMuted, modifier = Modifier.padding(start = Space.s2).size(18.dp).pressable { platform.dismissNotification(n.key) })
        }
        if (n.title.isNotBlank()) T(n.title, TypeScale.callout.copy(fontWeight = FontWeight.SemiBold), maxLines = 2, modifier = Modifier.padding(top = 4.dp))
        if (n.text.isNotBlank()) T(n.text, TypeScale.callout, p.ink.copy(alpha = 0.85f), maxLines = 4)
        val sugg = remember(n.key) { Extract.suggestions(n.title + ". " + n.text).take(2) }
        if (sugg.isNotEmpty() || replies.isNotEmpty() || n.actions.isNotEmpty()) {
            LazyRow(Modifier.padding(top = Space.s2), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                items(replies) { r -> SmallChip(r, Icons.Rounded.AutoAwesome) { scope.launch { platform.replyToNotification(n.key, r) } } }
                items(sugg) { s -> SmallChip(s.label, Icons.Rounded.EventAvailable) { runSuggestion(store, s) } }
                items(n.actions.filterNot { it.startsWith("reply:") }.take(3)) { a -> SmallChip(a.substringAfter(":"), null) { platform.runNotificationAction(n.key, a) } }
                if (canReply) item { SmallChip("Reply", Icons.Rounded.Reply) { replying = !replying } }
            }
        }
        if (replying && canReply) {
            Row(Modifier.padding(top = Space.s2), verticalAlignment = Alignment.CenterVertically) {
                RovianTextField(reply, { reply = it }, "Reply", Modifier.weight(1f), onDone = {
                    if (reply.isNotBlank()) { val r = reply; scope.launch { platform.replyToNotification(n.key, r) }; reply = ""; replying = false }
                })
                Spacer(Modifier.width(Space.s2))
                RoundIconButton(Icons.Rounded.Send, "Send", size = 44.dp, active = true) {
                    if (reply.isNotBlank()) { val r = reply; scope.launch { platform.replyToNotification(n.key, r) }; reply = ""; replying = false }
                }
            }
        }
    }
}

@Composable
private fun SmallChip(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector?, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.clip(RoundedCornerShape(50)).background(p.ink.copy(alpha = 0.1f)).pressable(onClick = onClick).padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Icon(icon, null, tint = p.ink, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)) }
        T(label, TypeScale.caption, maxLines = 1)
    }
}

fun ago(time: Long): String {
    val now = kotlinx.datetime.Clock.System.now().toEpochMilliseconds()
    val m = ((now - time) / 60_000).toInt()
    return when { m < 1 -> "now"; m < 60 -> "${m}m"; m < 1440 -> "${m / 60}h"; else -> "${m / 1440}d" }
}
