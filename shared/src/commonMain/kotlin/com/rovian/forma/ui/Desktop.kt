package com.rovian.forma.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PictureInPicture
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.rovian.forma.design.GlassRole
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Motion
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.design.glass
import com.rovian.forma.design.shapeLg
import com.rovian.forma.model.LaunchMode
import com.rovian.forma.state.FormaStore

/**
 * Tablets work like a laptop, after iPadOS 26: a menu bar along the top of Home with Forma's menus, a search field
 * that says its shortcut, and keyboard shortcuts everywhere (handled by each platform, listed in [Shortcuts]).
 *
 * An Android launcher can't put menus inside other apps, so the bar belongs to Home. Its Window menu opens your
 * recent apps side by side (split screen) or in a floating window (pop-up view) where the tablet allows it.
 */
const val MENU_BAR_HEIGHT = 40

/** How much room the menu bar takes at the top of Home (0 when it isn't shown). Home pads its content by this. */
val LocalMenuBarInset = compositionLocalOf { 0.dp }

/** Keyboard shortcuts Forma answers (shown in Settings and in Android's own shortcut list, Meta + /). */
object Shortcuts {
    val all = listOf(
        "Ctrl Space" to "Search apps, contacts, settings and the web",
        "Ctrl ," to "Settings",
        "Ctrl L" to "All apps",
        "Ctrl N" to "Notifications",
        "Ctrl J" to "Control Centre",
        "Ctrl H" to "Home",
        "Esc" to "Back",
        "Start typing on Home" to "Search for what you type",
    )
}

private enum class BarMenu { FORMA, APPS, WINDOW, GO }

@Composable
fun MenuBar(store: FormaStore, nav: FormaNav, modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    var open by remember { mutableStateOf<BarMenu?>(null) }
    val rise = remember { Animatable(if (Motion.reduced) 1f else 0f) }
    LaunchedEffect(Unit) { rise.animateTo(1f, Motion.rise()) }
    Box(modifier.fillMaxWidth()) {
    Row(
        Modifier.padding(horizontal = Space.s4, vertical = 4.dp).fillMaxWidth().height(MENU_BAR_HEIGHT.dp)
            .graphicsLayer { alpha = rise.value; translationY = (1f - rise.value) * -12.dp.toPx() }
            .glass(RoundedCornerShape(50), GlassRole.SPATIAL).padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BarTitle("Forma", open == BarMenu.FORMA, bold = true) { open = if (open == BarMenu.FORMA) null else BarMenu.FORMA }
        BarTitle("Apps", open == BarMenu.APPS) { open = if (open == BarMenu.APPS) null else BarMenu.APPS }
        BarTitle("Window", open == BarMenu.WINDOW) { open = if (open == BarMenu.WINDOW) null else BarMenu.WINDOW }
        BarTitle("Go", open == BarMenu.GO) { open = if (open == BarMenu.GO) null else BarMenu.GO }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.height(30.dp).clip50().pressable(scaleDown = 0.97f) { nav.push(Route.Search()) }.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = p.inkMuted, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            T("Search", TypeScale.callout, p.inkMuted, maxLines = 1)
            Spacer(Modifier.width(10.dp))
            T("Ctrl Space", TypeScale.label, p.inkMuted, maxLines = 1)
        }
        Box(Modifier.size(34.dp).clip50().pressable { nav.push(Route.Centre(CentreTab.UNIFIED)) }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.Tune, "Control Centre", tint = p.ink, modifier = Modifier.size(18.dp))
        }
    }
    open?.let { which ->
        val x = when (which) { BarMenu.FORMA -> 22; BarMenu.APPS -> 92; BarMenu.WINDOW -> 160; BarMenu.GO -> 240 }
        BarDropdown(xDp = x.dp, onDismiss = { open = null }) {
            fun go(block: () -> Unit) { open = null; block() }
            when (which) {
                BarMenu.FORMA -> {
                    MenuRow(Icons.Rounded.Info, "About Rovian") { go { nav.push(Route.Settings(SettingsPage.ABOUT)) } }
                    KeyRow(Icons.Rounded.Settings, "Settings", "Ctrl ,") { go { nav.push(Route.Settings(SettingsPage.MAIN)) } }
                    MenuRow(Icons.Rounded.Palette, "Themes") { go { nav.push(Route.Themes) } }
                    MenuRow(Icons.Rounded.Wallpaper, "Wallpaper") { go { nav.push(Route.WallpaperStudio) } }
                    MenuRow(Icons.Rounded.AutoAwesome, "Icon Studio") { go { nav.push(Route.IconStudio) } }
                    MenuRow(Icons.Rounded.Edit, "Edit Home") { go { nav.editMode = true } }
                }
                BarMenu.APPS -> {
                    KeyRow(Icons.Rounded.Apps, "All apps", "Ctrl L") { go { nav.push(Route.Library) } }
                    KeyRow(Icons.Rounded.Search, "Search", "Ctrl Space") { go { nav.push(Route.Search()) } }
                    val recent = store.recents(6)
                    if (recent.isNotEmpty()) {
                        Muted("Recent", TypeScale.caption, Modifier.padding(start = Space.s4, top = Space.s2, bottom = 2.dp))
                        recent.forEach { app ->
                            Row(Modifier.fillMaxWidth().pressable(scaleDown = 0.98f) { go { store.launch(app) } }.padding(horizontal = Space.s4, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                AppIcon(app, store.appearanceFor(app.key), 24.dp)
                                Spacer(Modifier.width(Space.s3))
                                T(app.label, TypeScale.body, maxLines = 1)
                            }
                        }
                    }
                }
                BarMenu.WINDOW -> {
                    val recent = store.recents(5)
                    if (recent.isEmpty()) Muted("Apps you open show here, ready to open side by side or in a window.", TypeScale.callout,
                        Modifier.padding(Space.s4))
                    recent.forEach { app ->
                        Row(Modifier.fillMaxWidth().padding(start = Space.s4, end = Space.s2, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            AppIcon(app, store.appearanceFor(app.key), 24.dp)
                            Spacer(Modifier.width(Space.s3))
                            T(app.label, TypeScale.body, maxLines = 1, modifier = Modifier.weight(1f))
                            Box(Modifier.size(36.dp).clip50().pressable { go { store.launch(app, LaunchMode.SPLIT) } }, contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.ViewAgenda, "Open ${app.label} side by side", tint = p.ink, modifier = Modifier.size(18.dp))
                            }
                            Box(Modifier.size(36.dp).clip50().pressable { go { store.launch(app, LaunchMode.POPUP) } }, contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.PictureInPicture, "Open ${app.label} in a window", tint = p.ink, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
                BarMenu.GO -> {
                    KeyRow(Icons.Rounded.Notifications, "Notifications", "Ctrl N") { go { nav.push(Route.Centre(CentreTab.NOTIFICATIONS)) } }
                    KeyRow(Icons.Rounded.Tune, "Control Centre", "Ctrl J") { go { nav.push(Route.Centre(CentreTab.CONTROLS)) } }
                    MenuRow(Icons.Rounded.AutoAwesome, "Rovian Intelligence") { go { nav.openIntelligence(IntelMode.WRITE) } }
                }
            }
        }
    }
    }
}

@Composable
private fun BarTitle(label: String, open: Boolean, bold: Boolean = false, onClick: () -> Unit) {
    val p = LocalPalette.current
    Box(
        Modifier.height(30.dp).clip50().then(if (open) Modifier.glass(RoundedCornerShape(50), GlassRole.SPATIAL) else Modifier)
            .pressable(scaleDown = 0.97f, onClick = onClick).padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) { T(label, TypeScale.callout, p.ink, maxLines = 1, weight = if (bold) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Medium) }
}

@Composable
private fun BarDropdown(xDp: Dp, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val grow = remember { Animatable(if (Motion.reduced) 1f else 0.92f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, Motion.rise()) }
    Popup(
        alignment = Alignment.TopStart,
        offset = with(density) { IntOffset(xDp.roundToPx(), (MENU_BAR_HEIGHT + 10).dp.roundToPx()) },
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        Column(
            Modifier.widthIn(min = 240.dp, max = 320.dp)
                .graphicsLayer {
                    scaleX = grow.value; scaleY = grow.value; alpha = ((grow.value - 0.92f) / 0.08f).coerceIn(0f, 1f)
                    transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0f, 0f)
                }
                .glass(shapeLg(), GlassRole.SPATIAL).padding(vertical = Space.s2),
            verticalArrangement = Arrangement.spacedBy(0.dp),
        ) { content() }
    }
}

private fun Modifier.clip50() = this.clip(RoundedCornerShape(50))

/** A menu row with its keyboard shortcut on the right. */
@Composable
private fun KeyRow(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, keys: String, onClick: () -> Unit) {
    val p = LocalPalette.current
    Row(Modifier.fillMaxWidth().pressable(scaleDown = 0.98f, onClick = onClick).padding(horizontal = Space.s4, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = p.ink, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(Space.s3))
        T(label, TypeScale.body, p.ink, maxLines = 1, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(Space.s3))
        T(keys, TypeScale.caption, p.inkMuted, maxLines = 1)
    }
}
