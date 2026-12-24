package com.rovian.forma.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.model.AppInfo
import com.rovian.forma.model.InstalledRovianApp
import com.rovian.forma.model.RovianApp
import com.rovian.forma.model.RovianApps
import com.rovian.forma.state.FormaStore
import kotlinx.coroutines.delay

/**
 * EXO, the way Rovian apps reach each other. It finds every Rovian app on the phone by its package name, so an app
 * installed from GitHub, a file or Soreno all show, and lists what EXO can ask each one to do: what the app
 * registered with EXO, and what EXO knows from the app's own public intents.
 */
internal fun LazyListScope.exoHub(store: FormaStore) {
    item(key = "exo-hero") { ExoHero(store) }
    item(key = "exo-installed-title") { SectionTitle("On this phone") }
    item(key = "exo-installed") {
        val installed = rememberRovianApps(store)
        val apps by store.platform.apps.collectAsState()
        if (installed.isEmpty()) GroupCard {
            EmptyNote(androidx.compose.material.icons.Icons.Rounded.Palette, "No Rovian apps yet",
                "Install Nebula, Soreno, Rovian Defender or another Rovian app, from Soreno or GitHub, and it appears here.")
        } else Column(verticalArrangement = Arrangement.spacedBy(Space.s3)) {
            installed.forEachIndexed { i, a -> ExoAppCard(store, a, apps.firstOrNull { it.packageName == a.app.packageName }, i) }
        }
    }
    item(key = "exo-more") {
        val installed = rememberRovianApps(store)
        val missing = RovianApps.all.filter { r -> r.repo != null && installed.none { it.app.id == r.id } }
        if (missing.isNotEmpty()) Column {
            SectionTitle("More Rovian apps")
            GroupCard { missing.forEach { MoreRow(store, it, installed.any { i -> i.app.id == "soreno" }) } }
        }
    }
    item(key = "exo-sync-title") { SectionTitle("Sync") }
    item(key = "exo-sync") {
        GroupCard {
            ToggleRow("Large transfers on Wi-Fi only", "Protects your mobile data", store.prefs.wifiOnlySync) { v -> store.updatePrefs { it.copy(wifiOnlySync = v) } }
            SettingRow("Shared theme", "Forma publishes your theme for Rovian apps that read it", Icons.Rounded.Palette)
            SettingRow("Rovian Account and Handoff", "Needs the EXO account service. Not connected on this device yet.", Icons.Rounded.AccountCircle)
        }
    }
    item(key = "exo-how") {
        Muted("EXO finds Rovian apps by their Android package name, however they were installed. It only asks an app to do things through the app's own public actions; it never reads another app's private data.",
            TypeScale.caption, modifier = Modifier.padding(Space.s3))
    }
}

/** Read once per visit (a package lookup per Rovian app), then kept for the page. */
@Composable
private fun rememberRovianApps(store: FormaStore): List<InstalledRovianApp> {
    val apps by store.platform.apps.collectAsState()   // re-checks when an app is installed or removed
    return remember(apps) { store.platform.rovianApps() }
}

@Composable
private fun ExoHero(store: FormaStore) {
    val p = LocalPalette.current
    val installed = rememberRovianApps(store)
    val apps by store.platform.apps.collectAsState()
    val talking = installed.count { it.registered }
    GroupCard {
        Column(Modifier.padding(Space.s5)) {
            T("EXO", TypeScale.title1, weight = FontWeight.Bold)
            Muted("Your Rovian apps, connected", TypeScale.callout, modifier = Modifier.padding(top = 2.dp))
            Spacer(Modifier.height(Space.s4))
            // The apps it found, fanned out like a hand of cards; each settles in on a spring.
            Box(Modifier.height(56.dp).fillMaxWidth()) {
                installed.take(7).forEachIndexed { i, a ->
                    val info = apps.firstOrNull { it.packageName == a.app.packageName }
                    val rise = remember(a.app.id) { Animatable(0f) }
                    LaunchedEffect(a.app.id) { delay(60L * i); rise.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow)) }
                    Box(Modifier.padding(start = (i * 38).dp).graphicsLayer {
                        translationY = (1f - rise.value) * 24.dp.toPx(); alpha = rise.value.coerceIn(0f, 1f)
                        scaleX = 0.8f + 0.2f * rise.value; scaleY = scaleX
                    }) {
                        if (info != null) AppIcon(info, store.appearanceFor(info.key), 52.dp, i) else Monogram(a.app, 52)
                    }
                }
                if (installed.isEmpty()) Muted("No Rovian apps found yet", TypeScale.callout, modifier = Modifier.align(Alignment.CenterStart))
            }
            Spacer(Modifier.height(Space.s3))
            T(when (installed.size) {
                0 -> "Nothing to connect yet"
                1 -> "1 Rovian app on this phone"
                else -> "${installed.size} Rovian apps on this phone"
            }, TypeScale.headline)
            Muted(if (talking == 0) "EXO can open each one and use its public actions." else "$talking registered with EXO; EXO uses the others' public actions.",
                TypeScale.caption, modifier = Modifier.padding(top = 2.dp))
        }
    }
}

@Composable
private fun ExoAppCard(store: FormaStore, a: InstalledRovianApp, info: AppInfo?, index: Int) {
    val p = LocalPalette.current
    val appear = remember(a.app.id) { Animatable(0f) }
    LaunchedEffect(a.app.id) { delay(40L * index); appear.animateTo(1f, spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMediumLow)) }
    GroupCard(Modifier.graphicsLayer { alpha = appear.value; translationY = (1f - appear.value) * 16.dp.toPx() }) {
        Row(Modifier.padding(start = Space.s4, end = Space.s4, top = Space.s4), verticalAlignment = Alignment.CenterVertically) {
            if (info != null) AppIcon(info, store.appearanceFor(info.key), 52.dp, index) else Monogram(a.app, 52)
            Spacer(Modifier.width(Space.s3))
            Column(Modifier.weight(1f)) {
                T(a.app.name, TypeScale.headline, maxLines = 1)
                Muted(listOf(a.app.role, a.version.takeIf { it.isNotBlank() }?.let { "Version $it" }, a.source.label).filterNotNull().joinToString(", "),
                    TypeScale.caption, maxLines = 2)
            }
            Spacer(Modifier.width(Space.s2))
            StatusChip(if (a.registered) "Registered" else "Found", a.registered)
        }
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(Space.s4), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
            a.capabilities.forEach { c -> PillButton(c.label, primary = c.builtin == "open") { store.platform.invokeCapability(c) } }
        }
        if (!a.registered) Muted(
            if (a.app.id == "nebula") "Asking Nebula from Forma's search arrives when Nebula registers with EXO." else "More actions arrive when ${a.app.name} registers with EXO.",
            TypeScale.caption, modifier = Modifier.padding(start = Space.s4, end = Space.s4, bottom = Space.s4))
    }
}

@Composable
private fun StatusChip(label: String, on: Boolean) {
    val p = LocalPalette.current
    Box(Modifier.clip(RoundedCornerShape(50)).background(if (on) p.accent.copy(alpha = 0.16f) else p.ink.copy(alpha = 0.06f)).padding(horizontal = Space.s3, vertical = 5.dp)) {
        T(label, TypeScale.caption, if (on) p.accent else p.inkMuted, weight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
private fun MoreRow(store: FormaStore, r: RovianApp, hasSoreno: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = Space.s4, vertical = Space.s3), verticalAlignment = Alignment.CenterVertically) {
        Monogram(r, 40)
        Spacer(Modifier.width(Space.s3))
        Column(Modifier.weight(1f)) {
            T(r.name, TypeScale.body, maxLines = 1)
            Muted(r.role, TypeScale.caption, maxLines = 1)
        }
        PillButton("Get") {
            val soreno = RovianApps.byPackage("com.rovian.soreno")
            if (hasSoreno && soreno != null) store.platform.rovianApps().firstOrNull { it.app.id == "soreno" }?.capabilities?.firstOrNull { it.builtin == "open" }?.let { store.platform.invokeCapability(it) }
            else store.platform.openUrl("https://github.com/${r.repo}/releases")
        }
    }
}

/** For an app that isn't installed (no icon to draw): its first letter on a soft tile. */
@Composable
private fun Monogram(r: RovianApp, size: Int) {
    val p = LocalPalette.current
    Box(Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.27f).dp)).background(p.accent.copy(alpha = 0.14f)), contentAlignment = Alignment.Center) {
        T(r.name.first().toString(), TypeScale.headline, p.accent, weight = FontWeight.Bold)
    }
}
