package com.rovian.forma.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AirplanemodeActive
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.rovian.forma.model.ControlKind
import com.rovian.forma.model.ControlTile
import com.rovian.forma.model.PermissionKind
import com.rovian.forma.platform.FormaPlatform
import com.rovian.forma.state.FormaStore

/**
 * The Control Centre, as designed: connections and what's playing on top, four quick switches, brightness and
 * volume, and Nebula and Defender a touch away. Real switches where Android lets an app flip them; the system's
 * own panel where it doesn't; a permission request where one is needed first.
 */
@Composable
fun ControlCentre(store: FormaStore, onRovian: (String) -> Unit, modifier: Modifier = Modifier) {
    val platform = store.platform
    val changes by platform.controlChanges.collectAsState()
    val perms by platform.permissionChanges.collectAsState()
    val tiles = remember(changes, perms) { platform.controlTiles().associateBy { it.id } }
    val tap: (String) -> Unit = { id -> tiles[id]?.let { act(platform, it) } }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth().height(172.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Panel(Modifier.weight(1f).fillMaxHeight(), overlay = true) {
                Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.SpaceEvenly) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Switch(tiles["airplane"], Icons.Rounded.AirplanemodeActive, "Airplane mode", inGlass = true, onTap = tap)
                        Switch(tiles["data"], Icons.Rounded.SignalCellularAlt, "Mobile data", inGlass = true, onTap = tap)
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Switch(tiles["wifi"], Icons.Rounded.Wifi, "Wi-Fi", inGlass = true, onTap = tap)
                        Switch(tiles["bluetooth"], Icons.Rounded.Bluetooth, "Bluetooth", inGlass = true, onTap = tap)
                    }
                }
            }
            Panel(Modifier.weight(1f).fillMaxHeight(), overlay = true) { MediaBlock(store, Modifier.fillMaxSize().padding(16.dp)) }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Switch(tiles["flashlight"], Icons.Rounded.FlashlightOn, "Torch", inGlass = false, size = 66.dp, onTap = tap)
            Switch(tiles["rotation"], Icons.Rounded.ScreenRotation, "Auto rotate", inGlass = false, size = 66.dp, onTap = tap)
            Switch(tiles["dnd"], Icons.Rounded.DarkMode, "Do not disturb", inGlass = false, size = 66.dp, onTap = tap)
            Switch(tiles["location"], Icons.Rounded.LocationOn, "Location", inGlass = false, size = 66.dp, onTap = tap)
        }
        Level(platform, tiles["brightness"], Icons.Rounded.LightMode, "Brightness")
        Level(platform, tiles["volume"], Icons.AutoMirrored.Rounded.VolumeUp, "Volume")
        Row(Modifier.fillMaxWidth().height(64.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Shortcut(store, "nebula", "Ask Nebula", Modifier.weight(1f), onRovian)
            Shortcut(store, "defender", "Defender", Modifier.weight(1f), onRovian)
        }
    }
}

private fun act(platform: FormaPlatform, tile: ControlTile) {
    when (tile.kind) {
        ControlKind.NEEDS_PERMISSION -> platform.requestPermission(if (tile.id == "dnd") PermissionKind.DND else PermissionKind.WRITE_SETTINGS)
        ControlKind.UNAVAILABLE -> Unit
        else -> platform.toggleControl(tile.id)
    }
}

/** A round switch: electric blue when on. Inside glass it sits on a chip; on its own it's a small glass lens. */
@Composable
private fun Switch(tile: ControlTile?, icon: ImageVector, label: String, inGlass: Boolean, size: Dp = 52.dp, onTap: (String) -> Unit) {
    val theme = LocalRovian.current
    val reduce = LocalReduceMotion.current
    val on = tile?.active == true
    val available = tile != null && tile.kind != ControlKind.UNAVAILABLE
    val bg by animateColorAsState(if (on) theme.accentVivid else theme.ink.copy(alpha = if (theme.dark) 0.12f else 0.07f), Motion.quick(reduce), label = "switch")
    val fg = if (on) theme.onAccent else theme.ink.copy(alpha = if (available) 1f else 0.35f)
    val body: @Composable () -> Unit = {
        Box(
            Modifier.size(size).clip(CircleShape).background(if (inGlass || on) bg else Color.Transparent)
                .clickable(enabled = available, role = Role.Switch, onClickLabel = label) { tile?.let { onTap(it.id) } }
                .semantics { contentDescription = label; stateDescription = if (on) "On" else "Off" },
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, tint = fg, modifier = Modifier.size(size * 0.42f)) }
    }
    if (inGlass || on) body() else Panel(Modifier.size(size), CircleShape, overlay = true) { body() }
}

/** Brightness or volume: a glass bar that fills as you slide along it, the way the level actually is. */
@Composable
private fun Level(platform: FormaPlatform, tile: ControlTile?, icon: ImageVector, label: String) {
    val theme = LocalRovian.current
    var level by remember { mutableFloatStateOf(tile?.level ?: 0f) }
    LaunchedEffect(tile?.level) { tile?.level?.let { level = it } }
    val needsPermission = tile?.kind == ControlKind.NEEDS_PERMISSION
    val fill = if (theme.dark) Color.White.copy(alpha = 0.88f) else Color.White.copy(alpha = 0.96f)
    Panel(Modifier.fillMaxWidth().height(58.dp), RoundedCornerShape(29.dp), overlay = true) {
        BoxWithConstraints(
            Modifier.fillMaxSize().semantics { contentDescription = "$label ${(level * 100).toInt()} percent" }
                .pointerInput(tile?.id, needsPermission) {
                    if (tile == null) return@pointerInput
                    if (needsPermission) { detectTapGestures { act(platform, tile) }; return@pointerInput }
                    detectTapGestures { o -> level = (o.x / size.width).coerceIn(0f, 1f); platform.setLevel(tile.id, level) }
                }
                .pointerInput(tile?.id, needsPermission) {
                    if (tile == null || needsPermission) return@pointerInput
                    detectHorizontalDragGestures { change, dx ->
                        change.consume()
                        level = (level + dx / size.width).coerceIn(0f, 1f)
                        platform.setLevel(tile.id, level)
                    }
                },
        ) {
            Box(Modifier.fillMaxHeight().width(maxWidth * level).clip(RoundedCornerShape(29.dp)).background(fill))
            Icon(icon, null, tint = if (level > 0.12f) Color(0xFF141312) else theme.ink, modifier = Modifier.align(Alignment.CenterStart).padding(start = 20.dp).size(20.dp))
        }
    }
}

@Composable
private fun Shortcut(store: FormaStore, id: String, label: String, modifier: Modifier, onRovian: (String) -> Unit) {
    val theme = LocalRovian.current
    val app = store.installedRovian(id)
    Panel(modifier.fillMaxHeight().clip(RoundedCornerShape(26.dp)).clickable(onClickLabel = label) { onRovian(id) }, RoundedCornerShape(26.dp), overlay = true) {
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            if (app != null) AppIcon(app, 38.dp) else RovianLetterTile(label.removePrefix("Ask "), 38.dp)
            Spacer(Modifier.width(10.dp))
            Text(label, style = Type.body.copy(color = theme.ink, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold), maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}
