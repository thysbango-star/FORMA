package com.rovian.forma.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rovian.forma.model.AppInfo
import com.rovian.forma.model.RovianApp
import com.rovian.forma.model.RovianApps
import com.rovian.forma.platform.GetState
import com.rovian.forma.platform.GetStep
import com.rovian.forma.state.FormaStore

enum class LibraryTab(val label: String) { ALL("All apps"), ROVIAN("Rovian") }

/**
 * The App library: search, then every app A to Z, or Rovian's own apps. The Rovian tab is Forma's installer:
 * apps you don't have yet come straight from their GitHub releases, checked and installed from here.
 */
@Composable
fun LibrarySheet(
    store: FormaStore,
    tab: LibraryTab,
    onTab: (LibraryTab) -> Unit,
    focusSearch: Int,
    nested: NestedScrollConnection,
    active: Boolean = true,
    onLaunched: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val theme = LocalRovian.current
    val apps by store.platform.apps.collectAsState()
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    // Search was asked for (the Search pill): focus the field once, when the library is open.
    var focusedFor by remember { mutableIntStateOf(0) }
    LaunchedEffect(focusSearch, active) {
        if (active && focusSearch != focusedFor) { focusedFor = focusSearch; try { focus.requestFocus() } catch (_: Throwable) {} }
    }
    // Closing the library clears what was typed, so it opens fresh next time.
    LaunchedEffect(active) { if (!active) query = "" }
    val shown = remember(apps, query, store.prefs.hiddenApps) {
        val q = query.trim()
        store.visibleApps().filter { q.isEmpty() || it.label.contains(q, ignoreCase = true) }.sortedBy { it.label.lowercase() }
    }
    val tablet = store.platform.tablet
    val side = if (tablet) 64.dp else 18.dp
    Column(modifier.fillMaxSize().padding(horizontal = side)) {
        Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(40.dp, 5.dp).clip(CircleShape).background(theme.ink.copy(alpha = 0.18f)))
        }
        SearchField(query, { query = it; if (it.isNotBlank() && tab != LibraryTab.ALL) onTab(LibraryTab.ALL) }, focus, active) {
            shown.singleOrNull()?.let { store.launch(it); onLaunched() }
        }
        Spacer(Modifier.height(12.dp))
        Segmented(tab, onTab)
        Spacer(Modifier.height(16.dp))
        when (tab) {
            LibraryTab.ALL -> AllApps(store, shown, if (tablet) 6 else 4, nested, onLaunched)
            LibraryTab.ROVIAN -> RovianList(store, apps, nested, onLaunched)
        }
    }
}

@Composable
private fun SearchField(query: String, onChange: (String) -> Unit, focus: FocusRequester, enabled: Boolean, onGo: () -> Unit) {
    val theme = LocalRovian.current
    val shape = RoundedCornerShape(25.dp)
    Row(
        Modifier.fillMaxWidth().height(50.dp).clip(shape).background(theme.surface).border(0.5.dp, theme.hairline, shape).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Rounded.Search, null, tint = theme.ink2, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text("Search apps", style = Type.body.copy(color = theme.ink2))
            BasicTextField(
                query, onChange,
                Modifier.fillMaxWidth().focusRequester(focus),
                enabled = enabled,
                textStyle = Type.body.copy(color = theme.ink),
                singleLine = true,
                cursorBrush = SolidColor(theme.accentVivid),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { onGo() }),
            )
        }
        if (query.isNotEmpty()) {
            Box(Modifier.size(32.dp).clip(CircleShape).clickable(onClickLabel = "Clear search") { onChange("") }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Close, "Clear search", tint = theme.ink2, modifier = Modifier.size(18.dp))
            }
        }
    }
}

/** All apps and Rovian, with a lens that slides to the chosen side. */
@Composable
private fun Segmented(tab: LibraryTab, onTab: (LibraryTab) -> Unit) {
    val theme = LocalRovian.current
    val reduce = LocalReduceMotion.current
    val w = 104.dp
    val x by animateDpAsState(w * tab.ordinal, Motion.fling(reduce), label = "lens")
    Box(Modifier.width(w * 2 + 8.dp).height(42.dp).clip(RoundedCornerShape(21.dp)).background(theme.ink.copy(alpha = if (theme.dark) 0.10f else 0.06f)).padding(4.dp)) {
        Box(Modifier.offset(x = x).size(w, 34.dp).clip(RoundedCornerShape(17.dp)).background(theme.surface).border(0.5.dp, theme.hairline, RoundedCornerShape(17.dp)))
        Row {
            LibraryTab.entries.forEach { t ->
                Box(
                    Modifier.size(w, 34.dp).clip(RoundedCornerShape(17.dp)).clickable(role = Role.Tab, onClickLabel = t.label) { onTab(t) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(t.label, style = Type.small.copy(color = if (t == tab) theme.ink else theme.ink2, fontWeight = FontWeight.SemiBold))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun AllApps(store: FormaStore, apps: List<AppInfo>, columns: Int, nested: NestedScrollConnection, onLaunched: () -> Unit) {
    val theme = LocalRovian.current
    if (apps.isEmpty()) {
        Text("No apps called that", style = Type.body.copy(color = theme.ink2), modifier = Modifier.fillMaxWidth().padding(top = 40.dp), textAlign = TextAlign.Center)
        return
    }
    LazyVerticalGrid(
        GridCells.Fixed(columns),
        Modifier.fillMaxSize().nestedScroll(nested),
        contentPadding = PaddingValues(bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        items(apps, key = { it.key }) { app ->
            var menu by remember { mutableStateOf(false) }
            Box(contentAlignment = Alignment.TopCenter) {
                Column(
                    Modifier.clip(RoundedCornerShape(16.dp)).combinedClickable(
                        role = Role.Button, onClickLabel = app.label, onLongClick = { menu = true },
                        onClick = { store.launch(app); onLaunched() },
                    ).padding(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    AppIcon(app, 58.dp)
                    Spacer(Modifier.height(6.dp))
                    Text(app.label, style = Type.label.copy(color = theme.ink, textAlign = TextAlign.Center), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.width(76.dp))
                }
                DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(20.dp)) {
                    DropdownMenuItem(text = { Text("Add to Home") }, onClick = { menu = false; store.addAppToHome(app.key, 0) })
                    DropdownMenuItem(text = { Text("App info") }, onClick = { menu = false; store.platform.openAppInfo(app) })
                    if (!app.isSystem) DropdownMenuItem(text = { Text("Uninstall") }, onClick = { menu = false; store.platform.uninstall(app) })
                }
            }
        }
    }
}

/** Rovian's apps: the ones you have open from here, the ones you don't come from GitHub with one touch. */
@Composable
private fun RovianList(store: FormaStore, apps: List<AppInfo>, nested: NestedScrollConnection, onLaunched: () -> Unit) {
    val installer = store.installer
    val rows = remember(apps) {
        RovianApps.all.mapNotNull { r ->
            val have = apps.firstOrNull { it.packageName == r.packageName }
            val tooOld = r.repo != null && !installer.supported(r)
            if (have != null || installer.canGet(r) || tooOld) r to have else null
        }
    }
    LazyColumn(Modifier.fillMaxSize().nestedScroll(nested), contentPadding = PaddingValues(bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(rows, key = { it.first.id }) { (r, have) ->
            LaunchedEffect(have != null) { if (have != null) installer.clear(r) }
            val needs = if (have == null && !installer.supported(r)) "Needs Android ${installer.androidName(r.minSdk)}" else null
            RovianRow(r, have, installer.state(r), needs, onOpen = { have?.let { store.launch(it); onLaunched() } }, onGet = { installer.get(r) })
        }
    }
}

@Composable
private fun RovianRow(app: RovianApp, have: AppInfo?, state: GetState, needs: String?, onOpen: () -> Unit, onGet: () -> Unit) {
    val theme = LocalRovian.current
    val shape = RoundedCornerShape(24.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(theme.surface).border(0.5.dp, theme.hairline, shape).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (have != null) AppIcon(have, 52.dp) else RovianLetterTile(app.name, 52.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(app.name, style = Type.heading.copy(color = theme.ink), maxLines = 1, overflow = TextOverflow.Ellipsis)
            val failed = have == null && state.step == GetStep.FAILED
            Text(
                if (failed) state.error ?: "That didn't work" else needs ?: app.role,
                style = Type.small.copy(color = if (failed) Color(0xFFD93A2B) else theme.ink2), maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
        if (needs != null) return@Row
        Spacer(Modifier.width(10.dp))
        val reduce = LocalReduceMotion.current
        val action = when {
            have != null -> Action.OPEN
            state.step == GetStep.LOOKING || state.step == GetStep.INSTALLING -> Action.BUSY
            state.step == GetStep.DOWNLOADING -> Action.DOWNLOADING
            state.step == GetStep.READY || state.step == GetStep.ALLOW -> Action.INSTALL
            state.step == GetStep.FAILED -> Action.RETRY
            else -> Action.GET
        }
        AnimatedContent(
            action,
            transitionSpec = { (fadeIn(Motion.quick(reduce)) + scaleIn(Motion.fling(reduce), 0.85f)) togetherWith (fadeOut(Motion.quick(reduce)) + scaleOut(Motion.quick(reduce), 0.85f)) },
            contentAlignment = Alignment.Center,
            label = "get",
        ) { a ->
            when (a) {
                Action.OPEN -> Pill("Open", filled = false, onOpen)
                Action.GET -> Pill("Get", filled = true, onGet)
                Action.INSTALL -> Pill("Install", filled = true, onGet)
                Action.RETRY -> Pill("Try again", filled = true, onGet)
                Action.BUSY -> Box(Modifier.size(76.dp, 36.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(26.dp), color = theme.accentVivid, strokeWidth = 3.dp, trackColor = theme.ink.copy(alpha = 0.08f))
                }
                Action.DOWNLOADING -> Box(Modifier.size(76.dp, 36.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator({ state.fraction }, Modifier.size(28.dp), color = theme.accentVivid, strokeWidth = 3.dp, trackColor = theme.ink.copy(alpha = 0.10f))
                }
            }
        }
    }
}

private enum class Action { OPEN, GET, INSTALL, RETRY, BUSY, DOWNLOADING }

@Composable
fun Pill(label: String, filled: Boolean, onClick: () -> Unit) {
    val theme = LocalRovian.current
    Box(
        Modifier.height(36.dp).clip(RoundedCornerShape(18.dp))
            .background(if (filled) theme.accentVivid else theme.ink.copy(alpha = if (theme.dark) 0.12f else 0.07f))
            .clickable(role = Role.Button, onClickLabel = label, onClick = onClick).padding(horizontal = 18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = Type.small.copy(color = if (filled) theme.onAccent else theme.ink, fontWeight = FontWeight.SemiBold))
    }
}
