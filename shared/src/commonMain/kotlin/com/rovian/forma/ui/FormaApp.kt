package com.rovian.forma.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.rovian.forma.color.ColorEngine
import com.rovian.forma.color.Liquid
import com.rovian.forma.color.LiquidMood
import com.rovian.forma.color.Ok
import com.rovian.forma.glass.Glass
import com.rovian.forma.glass.GlassTier
import com.rovian.forma.model.Look
import com.rovian.forma.platform.LocalPlatform
import com.rovian.forma.state.FormaStore
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt

enum class Overlay { NONE, LIBRARY, CONTROL }

/**
 * What's open over Home, kept outside composition so the activity can close it on Back or the Home button.
 * Changing [overlay] (with [open]) sets where things are heading; Home's springs take it from wherever they are.
 */
class FormaUi {
    var overlay by mutableStateOf(Overlay.NONE)
        private set
    var tab by mutableStateOf(LibraryTab.ALL)
    var focusSearch by mutableIntStateOf(0)
    var setup by mutableStateOf(false)
    internal var settle by mutableIntStateOf(0)
    /** Progress per second a released drag was moving at, so the spring carries on at the finger's speed. */
    internal var velocity = 0f

    fun open(target: Overlay, velocity: Float = 0f) { overlay = target; this.velocity = velocity; settle++ }

    /** Back: closes what's open. False when Home is already clear, so the activity can do its own thing. */
    fun back(): Boolean {
        if (setup) { setup = false; return true }
        if (overlay == Overlay.NONE) return false
        open(Overlay.NONE); return true
    }

    /** The Home button, pressed on Home: everything closes. */
    fun home() { setup = false; if (overlay != Overlay.NONE) open(Overlay.NONE) }
}

/** Forma's whole interface: the wallpaper, Home, the App library and the Control Centre, in Rovian's theme. */
@Composable
fun FormaApp(store: FormaStore, ui: FormaUi) {
    val platform = store.platform
    val prefs = store.prefs
    val systemDark = isSystemInDarkTheme()
    val dark = when (prefs.look) { Look.DARK -> true; Look.LIGHT -> false; else -> systemDark }
    val theme = remember(dark) { ColorEngine.theme(ColorEngine.ElectricBlue, dark) }
    val reduce = prefs.reduceMotion || remember { platform.systemReducedMotion() }
    val apps by platform.apps.collectAsState()
    LaunchedEffect(apps) { store.ensureLayout(apps) }

    val onWall = when {
        dark && !prefs.rovianWallpaper -> OnWallpaper(Color.White, Color(0x99000000))
        prefs.rovianWallpaper -> if (dark) OnWallpaper(Color.White, Color(0x66000000)) else OnWallpaper(Color(0xFF141312), Color(0x33FFFFFF))
        Glass.wallpaperColor != Color.Unspecified && Ok.luminance(Glass.wallpaperColor) > 0.55 -> OnWallpaper(Color(0xFF141312), Color(0x40FFFFFF))
        else -> OnWallpaper(Color.White, Color(0x99000000))
    }
    LaunchedEffect(onWall.ink, ui.overlay, dark) {
        // Status bar icons: dark over a light wallpaper, and over the library they follow the theme.
        platform.setLightSystemBars(if (ui.overlay == Overlay.NONE) onWall.ink != Color.White else !dark)
    }

    val scheme = if (dark) darkColorScheme(primary = theme.accent, onPrimary = theme.onAccent, surface = theme.surface, onSurface = theme.ink,
        background = theme.background, onBackground = theme.ink, surfaceContainer = theme.surface, onSurfaceVariant = theme.ink2)
    else lightColorScheme(primary = theme.accent, onPrimary = theme.onAccent, surface = theme.surface, onSurface = theme.ink,
        background = theme.background, onBackground = theme.ink, surfaceContainer = theme.surface, onSurfaceVariant = theme.ink2)

    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalPlatform provides platform, LocalRovian provides theme, LocalReduceMotion provides reduce, LocalOnWallpaper provides onWall) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val screen = IntSize(constraints.maxWidth, constraints.maxHeight)
                LaunchedEffect(screen, prefs.rovianWallpaper, prefs.reduceTransparency, store.wake) {
                    if (prefs.rovianWallpaper) {
                        Glass.wallpaper = null
                        Glass.wallpaperColor = Color.Unspecified
                        Glass.tier = if (prefs.reduceTransparency) GlassTier.SOLID else GlassTier.TINT
                    } else {
                        // One blur per wallpaper: on a wake, only if the wallpaper's colour says it changed.
                        val colour = platform.systemWallpaperColor()?.let { Color(it.toInt()) } ?: Color.Unspecified
                        if (Glass.wallpaper == null || colour != Glass.wallpaperColor || Glass.wallpaper?.screen != screen) {
                            try { Glass.refresh(platform, screen, prefs.reduceTransparency) } catch (_: Throwable) {}
                        }
                    }
                }
                if (prefs.rovianWallpaper) RovianWallpaper(dark, drift = false)
                // Dark mode dims the phone's own wallpaper (it is never replaced), so everything on it is dark too.
                else if (dark) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.38f)))
                if (!prefs.onboarded || ui.setup) {
                    WallpaperSetup(store, dark) { ui.setup = false }
                } else {
                    Stage(store, ui, screen)
                }
            }
        }
    }
}

/** Home with the App library and the Control Centre over it, each following the finger and settling on a spring. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Stage(store: FormaStore, ui: FormaUi, screen: IntSize) {
    val platform = store.platform
    val reduce = LocalReduceMotion.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val lib = remember { Animatable(0f) }
    val ctl = remember { Animatable(0f) }
    val h = screen.height.toFloat().coerceAtLeast(1f)
    val ctlTravel = h * 0.55f
    val drag = remember { DragState() }

    fun capture() {
        if (Glass.overlay != null || Glass.tier != GlassTier.FROSTED) return
        scope.launch { try { Glass.openOverlay(screen) { s -> platform.captureScreen(s) } } catch (_: Throwable) {} }
    }

    LaunchedEffect(ui.settle) {
        val target = ui.overlay
        trace("settle -> $target v=${ui.velocity}")
        val v = ui.velocity
        if (target != Overlay.NONE) capture()
        if (target != Overlay.LIBRARY) focus.clearFocusSafely()
        val moved = drag.last
        coroutineScope {
            launch { lib.animateTo(if (target == Overlay.LIBRARY) 1f else 0f, Motion.fling(reduce), if (target == Overlay.LIBRARY || moved == Overlay.LIBRARY) v else 0f) }
            launch { ctl.animateTo(if (target == Overlay.CONTROL) 1f else 0f, Motion.fling(reduce), if (target == Overlay.CONTROL || moved == Overlay.CONTROL) v else 0f) }
        }
        drag.last = Overlay.NONE
        if (target == Overlay.NONE) Glass.closeOverlay()
    }

    fun settleLibrary(pxPerSecond: Float) {
        val pv = -pxPerSecond / h
        val open = drag.lib + pv * 0.22f > 0.35f
        trace("settle library v=$pxPerSecond at=${drag.lib} open=$open")
        drag.last = Overlay.LIBRARY; drag.mode = Overlay.NONE
        ui.open(if (open) Overlay.LIBRARY else Overlay.NONE, pv)
    }
    fun settleControl(pxPerSecond: Float) {
        val pv = pxPerSecond / ctlTravel
        val open = drag.ctl + pv * 0.22f > 0.5f
        trace("settle control v=$pxPerSecond at=${drag.ctl} open=$open")
        drag.last = Overlay.CONTROL; drag.mode = Overlay.NONE
        ui.open(if (open) Overlay.CONTROL else Overlay.NONE, pv)
    }
    // A drag begins with its first movement: where things are is read then, so nothing is lost to a slow frame.
    fun begin(mode: Overlay) {
        if (drag.mode == mode) return
        drag.mode = mode; drag.lib = lib.value; drag.ctl = ctl.value
        trace("begin $mode lib=${lib.value} ctl=${ctl.value}")
        capture()
    }
    fun moveLibrary(dy: Float) { drag.lib = (drag.lib - dy / h).coerceIn(0f, 1f); trace("move library dy=$dy at=${drag.lib}"); scope.launch { lib.snapTo(drag.lib) } }
    fun moveControl(dy: Float) { drag.ctl = (drag.ctl + dy / ctlTravel).coerceIn(0f, 1f); scope.launch { ctl.snapTo(drag.ctl) } }

    val homeMove by rememberUpdatedState<(Float) -> Unit> { dy ->
        if (drag.mode == Overlay.NONE) begin(if (dy < 0) Overlay.LIBRARY else Overlay.CONTROL)
        if (drag.mode == Overlay.LIBRARY) moveLibrary(dy) else moveControl(dy)
    }
    val homeEnd by rememberUpdatedState<(Float) -> Unit> { v ->
        when (drag.mode) { Overlay.LIBRARY -> settleLibrary(v); Overlay.CONTROL -> settleControl(v); Overlay.NONE -> Unit }
    }
    val libraryDrag = rememberDraggableState { dy -> begin(Overlay.LIBRARY); moveLibrary(dy) }
    val controlDrag = rememberDraggableState { dy -> begin(Overlay.CONTROL); moveControl(dy) }

    // Pulling the app grid down from its top closes the library; pushing back up reopens it.
    val nested = remember(h) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y < 0f && drag.mode == Overlay.LIBRARY && drag.lib < 1f) {
                    moveLibrary(available.y); return Offset(0f, available.y)
                }
                return Offset.Zero
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f && ui.overlay == Overlay.LIBRARY) {
                    begin(Overlay.LIBRARY)
                    moveLibrary(available.y); return Offset(0f, available.y)
                }
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                if (drag.mode == Overlay.LIBRARY && drag.lib < 1f) { settleLibrary(available.y); return available }
                return Velocity.Zero
            }
        }
    }

    // The library is composed out of sight once Home has settled, so the first swipe up never waits for it (on an
    // Android 8 tablet that first composition took longer than the swipe). Its search field stays switched off
    // until the library is open, so a keyboard or D-pad can't focus it and pull the on-screen keyboard over Home.
    var warm by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { kotlinx.coroutines.delay(1200); warm = true }
    val libraryVisible by remember { derivedStateOf { lib.value > 0.001f } }
    val showLibrary = warm || libraryVisible
    val showControl by remember { derivedStateOf { ctl.value > 0.001f } }
    var homeMenu by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        HomeScreen(
            store,
            onSearch = { ui.tab = LibraryTab.ALL; ui.focusSearch++; drag.lib = lib.value; ui.open(Overlay.LIBRARY) },
            onRovian = { id -> if (!store.openRovian(id)) { ui.tab = LibraryTab.ROVIAN; ui.open(Overlay.LIBRARY) } },
            onApps = { ui.tab = LibraryTab.ALL; drag.lib = lib.value; ui.open(Overlay.LIBRARY) },
            onWallpaper = { ui.setup = true },
            modifier = Modifier.fillMaxSize()
                .graphicsLayer {
                    val p = max(lib.value, ctl.value * 0.6f)
                    val s = 1f - 0.06f * p
                    scaleX = s; scaleY = s
                    alpha = 1f - 0.9f * lib.value
                }
                .verticalSwipe(ui.overlay == Overlay.NONE, { homeMove(it) }, { homeEnd(it) })
                .combinedClickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null,
                    onLongClickLabel = "Home options", onLongClick = { homeMenu = true }, onClick = {},
                )
                .windowInsetsPadding(WindowInsets.safeDrawing),
        )
        Box(Modifier.align(Alignment.Center)) {
            DropdownMenu(homeMenu, { homeMenu = false }, shape = RoundedCornerShape(20.dp)) {
                DropdownMenuItem(text = { Text("Change wallpaper") }, onClick = { homeMenu = false; ui.setup = true })
                DropdownMenuItem(text = { Text("All apps") }, onClick = { homeMenu = false; ui.tab = LibraryTab.ALL; ui.open(Overlay.LIBRARY) })
            }
        }

        if (showLibrary) {
            val tablet = platform.tablet
            if (tablet) Box(
                Modifier.fillMaxSize().graphicsLayer { alpha = lib.value }.background(Color.Black.copy(alpha = 0.18f))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close the App library") { ui.open(Overlay.NONE) },
            )
            Panel(
                if (tablet) Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(top = 72.dp)
                    .widthIn(max = 720.dp).fillMaxWidth(0.82f).fillMaxHeight(0.78f)
                    .graphicsLayer {
                        val p = lib.value
                        alpha = p.coerceIn(0f, 1f)
                        val sc = 0.94f + 0.06f * p
                        scaleX = sc; scaleY = sc
                        translationY = (1f - p) * 48.dp.toPx()
                    }
                else Modifier.fillMaxSize().offset { IntOffset(0, ((1f - lib.value) * h).roundToInt()) }
                    .graphicsLayer { alpha = if (lib.value > 0.001f) 1f else 0f },
                if (tablet) RoundedCornerShape(36.dp) else RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
                overlay = true,
            ) {
                Box(Modifier.fillMaxSize().then(if (tablet) Modifier.padding(top = 4.dp) else Modifier.windowInsetsPadding(WindowInsets.safeDrawing))) {
                    LibrarySheet(
                        store, ui.tab, { ui.tab = it }, ui.focusSearch, nested, active = ui.overlay == Overlay.LIBRARY,
                        onLaunched = { ui.open(Overlay.NONE) },
                        modifier = Modifier.draggable(
                            libraryDrag, Orientation.Vertical,
                            onDragStopped = { v -> settleLibrary(v) },
                        ),
                    )
                }
            }
        }

        if (showControl) {
            Veil(Modifier.graphicsLayer { alpha = ctl.value }) { ui.open(Overlay.NONE) }
            val tablet = platform.tablet
            Box(
                Modifier.fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .graphicsLayer {
                        val p = ctl.value
                        translationY = -(1f - p) * 140.dp.toPx()
                        alpha = p.coerceIn(0f, 1f)
                        val s = 0.94f + 0.06f * p
                        scaleX = s; scaleY = s
                        transformOrigin = androidx.compose.ui.graphics.TransformOrigin(if (tablet) 1f else 0.5f, 0f)
                    }
                    .draggable(
                        controlDrag, Orientation.Vertical,
                        onDragStopped = { v -> settleControl(v) },
                    ),
                contentAlignment = if (tablet) Alignment.TopEnd else Alignment.TopCenter,
            ) {
                ControlCentre(
                    store,
                    onRovian = { id -> if (store.openRovian(id)) ui.open(Overlay.NONE) else { ui.tab = LibraryTab.ROVIAN; ui.open(Overlay.LIBRARY) } },
                    modifier = Modifier.widthIn(max = 420.dp),
                )
            }
        }
    }
}

/** Behind the Control Centre: Home frosted (from the capture taken as it opened), washed calm, tap to close. */
@Composable
private fun Veil(modifier: Modifier, onClose: () -> Unit) {
    val theme = LocalRovian.current
    Box(
        modifier.fillMaxSize()
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClickLabel = "Close the Control Centre", onClick = onClose),
    ) {
        if (Glass.overlay != null) Panel(Modifier.fillMaxSize(), androidx.compose.ui.graphics.RectangleShape, overlay = true)
        Box(Modifier.fillMaxSize().background(theme.background.copy(alpha = if (Glass.overlay != null) 0.30f else 0.88f)))
    }
}

/**
 * Up and down swipes on Home, following the finger. Unlike a plain drag it also counts the movement that arrives
 * with the lift: on a busy frame (an Android 8 tablet drawing the library for the first time) Android batches the
 * rest of a quick swipe into the lift, and a drag that ignored it would see only the first few millimetres.
 */
private fun Modifier.verticalSwipe(enabled: Boolean, onMove: (Float) -> Unit, onEnd: (Float) -> Unit): Modifier =
    pointerInput(enabled) {
        if (!enabled) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var lastY = down.position.y
            val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, _ -> change.consume() } ?: return@awaitEachGesture
            val tracker = VelocityTracker()
            tracker.addPointerInputChange(start)
            onMove(start.position.y - lastY); lastY = start.position.y
            val lifted = verticalDrag(start.id) { change ->
                tracker.addPointerInputChange(change)
                if (change.position.y != lastY) { onMove(change.position.y - lastY); lastY = change.position.y }
                change.consume()
            }
            currentEvent.changes.firstOrNull { it.id == start.id }?.let { up ->
                if (up.position.y != lastY) { onMove(up.position.y - lastY); lastY = up.position.y }
            }
            onEnd(if (lifted) tracker.calculateVelocity().y else 0f)
        }
    }

/** Gesture trace for the CI walk-through (System.out shows in logcat as I/System.out). */
internal fun trace(line: String) = println("FormaUI: $line")

private class DragState {
    /** What the current drag is moving (NONE between drags), and what the last one moved, for its fling. */
    var mode = Overlay.NONE
    var last = Overlay.NONE
    var lib = 0f
    var ctl = 0f
}

private fun FocusManager.clearFocusSafely() { try { clearFocus(force = true) } catch (_: Throwable) {} }

/** Rovian's own wallpaper: the liquid electric blue, pale in light and deep in dark. Still unless [drift]. */
@Composable
fun RovianWallpaper(dark: Boolean, drift: Boolean, modifier: Modifier = Modifier.fillMaxSize()) {
    val reduce = LocalReduceMotion.current
    val seconds = if (drift && !reduce) {
        val t by rememberInfiniteTransition(label = "liquid").animateFloat(
            0f, Liquid.PERIOD_SECONDS,
            infiniteRepeatable(tween((Liquid.PERIOD_SECONDS * 1000).toInt(), easing = LinearEasing)), label = "drift",
        )
        t
    } else 0f
    val mood = if (dark) LiquidMood.DEEP else LiquidMood.SOFT
    Canvas(modifier) {
        drawRect(Liquid.linear(ColorEngine.ElectricBlue, Offset(0f, 0f), Offset(size.width * 0.8f, size.height), seconds, 3, mood))
    }
}

/** First run, and later from Home's options: keep the phone's wallpaper (the default) or take Rovian's. */
@Composable
fun WallpaperSetup(store: FormaStore, dark: Boolean, onDone: () -> Unit) {
    val theme = LocalRovian.current
    var rovian by remember { mutableStateOf(store.prefs.rovianWallpaper) }
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(Unit) { picture = try { store.platform.systemWallpaper() } catch (_: Throwable) { null } }
    Column(
        Modifier.fillMaxSize().background(theme.background).windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(28.dp))
        Text("Choose your wallpaper", style = Type.title.copy(color = theme.ink), modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(24.dp))
        Row(Modifier.weight(1f).widthIn(max = 640.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            Choice("Keep my wallpaper", !rovian, Modifier.weight(1f), { rovian = false }) {
                val p = picture
                if (p != null) Image(p, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.Medium)
                else Box(Modifier.fillMaxSize().background(theme.ink.copy(alpha = 0.08f)), contentAlignment = Alignment.Center) {
                    Text("Your wallpaper", style = Type.small.copy(color = theme.ink2))
                }
            }
            Choice("Rovian wallpaper", rovian, Modifier.weight(1f), { rovian = true }) { RovianWallpaper(dark, drift = true) }
        }
        Spacer(Modifier.height(24.dp))
        Box(
            Modifier.fillMaxWidth().widthIn(max = 480.dp).height(56.dp).clip(RoundedCornerShape(28.dp)).background(theme.ink)
                .clickable(onClickLabel = "Continue") {
                    store.updatePrefs { it.copy(onboarded = true, rovianWallpaper = rovian) }
                    onDone()
                },
            contentAlignment = Alignment.Center,
        ) { Text("Continue", style = Type.heading.copy(color = theme.background)) }
        Spacer(Modifier.height(12.dp))
        Text("Touch and hold Home to change it later.", style = Type.small.copy(color = theme.ink2, textAlign = TextAlign.Center))
    }
}

@Composable
private fun Choice(label: String, selected: Boolean, modifier: Modifier, onPick: () -> Unit, picture: @Composable () -> Unit) {
    val theme = LocalRovian.current
    val shape = RoundedCornerShape(30.dp)
    Box(
        modifier.fillMaxSize().clip(shape)
            .border(if (selected) 3.dp else 1.dp, if (selected) theme.accentVivid else theme.hairline, shape)
            .clickable(onClickLabel = label, onClick = onPick)
            .padding(if (selected) 3.dp else 1.dp)
            .clip(RoundedCornerShape(27.dp)),
    ) {
        picture()
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp).height(40.dp).clip(RoundedCornerShape(20.dp))
                .background(if (selected) Color(0xFF141312) else Color.White.copy(alpha = 0.92f)).padding(horizontal = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                label, style = Type.small.copy(color = if (selected) Color.White else Color(0xFF141312), fontWeight = FontWeight.SemiBold),
                maxLines = 1, softWrap = false, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
            )
        }
    }
}
