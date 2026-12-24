package com.rovian.forma.ui

import com.rovian.forma.design.rememberLiveBackdrop
import com.rovian.forma.design.Adaptive
import com.rovian.forma.design.liveBackdropSource
import com.rovian.forma.design.LocalLiveBackdrop
import androidx.compose.animation.ExitTransition

import androidx.compose.animation.EnterTransition

import kotlin.math.roundToInt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import com.rovian.forma.design.makeBackdropSample
import com.rovian.forma.design.Effects
import com.rovian.forma.design.LocalBackdropSample
import com.rovian.forma.design.LocalEffects
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Motion
import com.rovian.forma.design.RovianMotion
import androidx.compose.ui.unit.IntOffset
import com.rovian.forma.design.animatedPalette
import com.rovian.forma.design.palette
import com.rovian.forma.model.Prefs
import com.rovian.forma.model.RenderProfile
import com.rovian.forma.model.WallpaperKind
import com.rovian.forma.platform.FormaPlatform
import com.rovian.forma.platform.LocalPlatform
import com.rovian.forma.state.FormaStore
import kotlinx.coroutines.flow.flowOf

enum class CentreTab { UNIFIED, NOTIFICATIONS, CONTROLS }

enum class SettingsPage(val title: String) {
    MAIN("Settings"), HOME("Home screen"), APPEARANCE("Appearance"), ICONS("Icons"), MOTION("Motion and effects"),
    NOTIFICATIONS("Notifications"), CONTROL_CENTRE("Control Centre"), APPS("Apps"), SEARCH("Search"),
    PRIVACY("Privacy and permissions"), EXPERIENCE("Experience Manager"), PROFILES("Profiles"),
    EXO("EXO"), NEBULA("Nebula"), BACKUP("Backup and restore"), ABOUT("About Rovian"), WEATHER("Weather"),
}

sealed interface Route {
    data object Library : Route
    data class Search(val query: String = "", val nebula: Boolean = false) : Route
    data class Centre(val tab: CentreTab) : Route
    data class Settings(val page: SettingsPage = SettingsPage.MAIN) : Route
    data object Themes : Route
    data object IconStudio : Route
    data object WallpaperStudio : Route
    data class Folder(val id: String) : Route
    data class AddWidget(val page: Int) : Route
    data class Intelligence(val mode: IntelMode) : Route
    /** UI 27 lab: the new type, motion and components on their own, for review. */
    data object Ui27Lab : Route
}

enum class IntelMode { WRITE, SUMMARY, LOOKUP }

/** Navigation stack. The Home button and Back are wired to it by each platform. */
/** A Control Centre that the finger is pulling down: which tab, and how far (0 = closed, 1 = open, a little more = rubber band). */
data class CentrePull(val tab: CentreTab, val progress: Float)

class FormaNav {
    val stack = mutableStateListOf<Route>()
    var editMode by mutableStateOf(false)
    /** The Control Centre being pulled down by a finger on Home, drawn over Home until you let go. */
    var pull by mutableStateOf<CentrePull?>(null)
    /** Set with a route change the finger has already animated, so the change itself doesn't animate again. */
    var instant by mutableStateOf(false)
    var homePageRequest by mutableStateOf(-1)
    /** Content handed to Nebula intelligence (shared text, a link, or an image). */
    var inboxText by mutableStateOf("")
    var inboxImage by mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null)
    fun openIntelligence(mode: IntelMode, text: String = "", image: androidx.compose.ui.graphics.ImageBitmap? = null) {
        inboxText = text; inboxImage = image; push(Route.Intelligence(mode))
    }
    val top: Route? get() = stack.lastOrNull()

    fun push(r: Route) { if (stack.lastOrNull() != r) stack.add(r) }
    fun replace(r: Route) { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex); stack.add(r) }
    fun back(): Boolean = when {
        stack.isNotEmpty() -> { stack.removeAt(stack.lastIndex); true }
        editMode -> { editMode = false; true }
        else -> false
    }
    /** Home pressed: close everything and return to the main page. */
    fun home() { stack.clear(); editMode = false; homePageRequest = 0 }
}

fun effectsFor(prefs: Prefs, systemReduced: Boolean): Effects {
    val reduce = prefs.reduceMotion || systemReduced
    return when (prefs.renderProfile) {
        RenderProfile.FULL_SPATIAL -> Effects(prefs.renderProfile, ambientLight = !reduce, parallax = !reduce && prefs.wallpaper.parallax > 0f,
            spatialIcons = !reduce, solid = false, shadows = true, reduceMotion = reduce, reduceTransparency = prefs.reduceTransparency)
        RenderProfile.BALANCED -> Effects(prefs.renderProfile, ambientLight = !reduce, parallax = !reduce && prefs.wallpaper.parallax > 0.35f,
            spatialIcons = false, solid = false, shadows = true, reduceMotion = reduce, reduceTransparency = prefs.reduceTransparency)
        RenderProfile.ESSENTIAL -> Effects(prefs.renderProfile, ambientLight = false, parallax = false, spatialIcons = false,
            solid = true, shadows = false, reduceMotion = reduce, reduceTransparency = true)
    }
}

/** Provides theme, effects and platform to everything below. */
@Composable
fun FormaTheme(store: FormaStore, content: @Composable () -> Unit) {
    val systemDark = isSystemInDarkTheme()
    LaunchedEffect(systemDark) { store.systemDark = systemDark }
    val active = store.activeTheme
    val glassLevel = store.prefs.glassLevel
    val target = remember(active, glassLevel) { active.palette().let { if (glassLevel == 0f) it else it.copy(glass = it.glass.shifted(glassLevel)) } }
    val p = animatedPalette(target)
    // HyperOH's frame guard: while frames run over budget, decoration steps back (layout never changes).
    val fx = effectsFor(store.prefs, store.platform.systemReducedMotion()).let {
        if (com.rovian.forma.perf.HyperOH.lightened) it.copy(ambientLight = false, parallax = false, spatialIcons = false, shadows = false) else it
    }
    val iconStyle = IconStyle(
        store.prefs.iconDepth, store.prefs.iconReflection, store.prefs.iconTint?.let { Color(it.toInt()) },
        liquidLook = store.prefs.liquidLook,
        liquidDark = when (store.prefs.liquidTone) {
            com.rovian.forma.model.LiquidTone.AUTO -> p.dark
            com.rovian.forma.model.LiquidTone.LIGHT -> false
            com.rovian.forma.model.LiquidTone.DARK -> true
        },
    )
    val scheme = if (p.dark) darkColorScheme(primary = p.accent, onPrimary = p.accentInk, background = p.surface, surface = p.surface, onSurface = p.ink, onBackground = p.ink)
    else lightColorScheme(primary = p.accent, onPrimary = p.accentInk, background = p.surface, surface = p.surface, onSurface = p.ink, onBackground = p.ink)
    LaunchedEffect(target.dark) { store.platform.setLightSystemBars(!target.dark) }
    CompositionLocalProvider(
        LocalPlatform provides store.platform,
        LocalPalette provides p,
        LocalEffects provides fx,
        LocalIconStyle provides iconStyle,
    ) {
        MaterialTheme(colorScheme = scheme) { content() }
    }
}

@Composable
fun FormaApp(store: FormaStore, nav: FormaNav, recovery: Boolean = false, onRecovered: () -> Unit = {}) {
    val apps by store.platform.apps.collectAsState()
    LaunchedEffect(apps) { store.ensureLayout(apps) }
    LaunchedEffect(Unit) { store.refreshWeather(); store.publishTheme() }
    val images = remember { WallpaperImages(store.platform).also { it.reload() } }
    var rootSize by remember { mutableStateOf(IntSize.Zero) }

    FormaTheme(store) {
        val fx = LocalEffects.current
        val tiltFlow = remember(fx.parallax, fx.spatialIcons) {
            if (fx.parallax || fx.spatialIcons) store.platform.tilt() else flowOf(Offset.Zero)
        }
        val tilt = tiltFlow.collectAsState(Offset.Zero)
        // Glass reads a small softened copy of whatever is behind it: the photo, or the theme's own light.
        val photoSample = images.sample?.takeIf { store.prefs.wallpaper.kind != WallpaperKind.THEME }
        val active = store.activeTheme
        val sample = remember(photoSample, active, rootSize) {
            when {
                rootSize.width <= 0 || rootSize.height <= 0 -> null
                photoSample != null -> makeBackdropSample(photoSample, rootSize, photo = true)
                else -> try {
                    val h = (48f * rootSize.height / rootSize.width).roundToInt().coerceIn(24, 240)
                    makeBackdropSample(renderWallpaper(active.palette(), null, 0f, IntSize(48, h)), rootSize, photo = false)
                } catch (_: Throwable) { null }
            }
        }
        SystemWallpaperSync(store, images, rootSize)
        WallpaperShuffle(store, images)
        CompositionLocalProvider(LocalTilt provides tilt, LocalBackdropSample provides sample) {
            Box(Modifier.fillMaxSize().background(LocalPalette.current.surface).onSizeChanged { rootSize = it }) {
                when {
                    recovery -> RecoveryScreen(store, onRecovered)
                    !store.prefs.onboarded -> Onboarding(store, images)
                    else -> {
                        // Home is recorded as it draws; what sits above it (panels, the Control Centre being pulled
                        // down) blurs that recording live, so glass shows what is really behind it. Home itself never
                        // reads it, so nothing draws Home into itself.
                        val live = rememberLiveBackdrop()
                        val canBlur = store.platform.liveBlur && !fx.solid && !fx.reduceTransparency
                        Box(Modifier.fillMaxSize().liveBackdropSource(live)) {
                            Adaptive {
                                // Tablets: a laptop-style menu bar along the top of Home (iPadOS 26), and Home makes room for it.
                                val bar = com.rovian.forma.design.LocalFormFactor.current == com.rovian.forma.design.FormFactor.TABLET && store.prefs.menuBar
                                CompositionLocalProvider(LocalMenuBarInset provides if (bar) (MENU_BAR_HEIGHT + 8).dp else 0.dp) {
                                    HomeScreen(store, nav, images)
                                }
                                if (bar && nav.top == null && !nav.editMode) {
                                    MenuBar(store, nav, Modifier.windowInsetsPadding(WindowInsets.statusBars))
                                }
                            }
                        }
                        CompositionLocalProvider(LocalLiveBackdrop provides live.takeIf { canBlur }) {
                            Overlays(store, nav, images)
                            nav.pull?.let { CentrePullLayer(store, nav, it) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Overlays(store: FormaStore, nav: FormaNav, images: WallpaperImages) {
    val top = nav.top
    val instant = nav.instant
    LaunchedEffect(top) { nav.instant = false }
    AnimatedContent(
        targetState = top,
        transitionSpec = { if (instant) EnterTransition.None togetherWith ExitTransition.None else overlayTransition(initialState, targetState) },
        label = "overlay",
    ) { route ->
        if (route == null) { Box(Modifier.fillMaxSize()); return@AnimatedContent }
        Adaptive { when (route) {
            Route.Library -> AppLibrary(store, nav)
            is Route.Search -> SearchScreen(store, nav, route.query, route.nebula)
            is Route.Centre -> ControlCentre(store, nav, route.tab)
            is Route.Settings -> SettingsScreen(store, nav, route.page, images)
            Route.Themes -> ThemeGallery(store, nav)
            Route.IconStudio -> IconStudio(store, nav, images)
            Route.WallpaperStudio -> WallpaperStudio(store, nav, images)
            is Route.Folder -> FolderSheet(store, nav, route.id)
            is Route.AddWidget -> WidgetPicker(store, nav, route.page)
            is Route.Intelligence -> IntelligenceScreen(store, nav, route.mode)
            Route.Ui27Lab -> Ui27LabScreen(nav)
        } }
    }
}

/**
 * The Control Centre following your finger down from Home (UI 27 fluid): it slides and grows with the pull,
 * fades in over the first part of it, and stretches a little past fully open (rubber band). Letting go is handled
 * by Home ([finishCentrePull]).
 */
@Composable
private fun CentrePullLayer(store: FormaStore, nav: FormaNav, pull: CentrePull) {
    Box(Modifier.fillMaxSize().graphicsLayer {
        val p = pull.progress
        val k = p.coerceIn(0f, 1f)
        translationY = -(1f - k) * size.height * 0.26f + (p - 1f).coerceAtLeast(0f) * size.height * 0.4f
        alpha = (k * 1.7f).coerceIn(0f, 1f)
        val s = 0.95f + 0.05f * k; scaleX = s; scaleY = s
        transformOrigin = TransformOrigin(0.5f, 0f)
    }) { Adaptive { ControlCentre(store, nav, pull.tab) } }
}

/** Let go of a pull: settle open (then it becomes the real Control Centre, with no second animation) or closed. */
suspend fun finishCentrePull(nav: FormaNav, open: Boolean, velocity: Float) {
    val start = nav.pull ?: return
    val a = androidx.compose.animation.core.Animatable(start.progress)
    a.animateTo(if (open) 1f else 0f, RovianMotion.Soft.spec(), initialVelocity = velocity) { nav.pull = nav.pull?.copy(progress = value) }
    if (open) { nav.instant = true; nav.push(Route.Centre(start.tab)) }
    nav.pull = null
}

private fun overlayTransition(from: Route?, to: Route?): ContentTransform {
    // Fluid motion pass: every move is a spring (interruptible, keeps its speed when retargeted); fades stay short
    // and use the UI 27 Enter / Exit curves. Reduced motion falls back to quick fades.
    if (Motion.reduced) return fadeIn(tween(120)) togetherWith fadeOut(tween(120))
    val fadeInSpec = tween<Float>(RovianMotion.Duration.Quick, easing = RovianMotion.Ease.Enter)
    val fadeOutSpec = tween<Float>(RovianMotion.Duration.Quick, easing = RovianMotion.Ease.Exit)
    val soft = RovianMotion.Soft.spec<IntOffset>()
    val firm = RovianMotion.Firm.spec<IntOffset>()
    return when {
        to is Route.Centre -> (slideInVertically(soft) { -it / 3 } + fadeIn(fadeInSpec)) togetherWith fadeOut(fadeOutSpec)
        from is Route.Centre && to == null -> fadeIn(fadeInSpec) togetherWith (slideOutVertically(firm) { -it / 4 } + fadeOut(fadeOutSpec))
        to == Route.Library -> (slideInVertically(soft) { it / 3 } + fadeIn(fadeInSpec)) togetherWith fadeOut(fadeOutSpec)
        // Search grows out of the Search label at the bottom of Home, and shrinks back into it.
        to is Route.Search && from == null -> (scaleIn(RovianMotion.Standard.spec(), initialScale = 0.9f, transformOrigin = TransformOrigin(0.5f, 0.94f)) + fadeIn(fadeInSpec)) togetherWith fadeOut(fadeOutSpec)
        from is Route.Search && to == null -> fadeIn(fadeInSpec) togetherWith (scaleOut(RovianMotion.Firm.spec(), targetScale = 0.92f, transformOrigin = TransformOrigin(0.5f, 0.94f)) + fadeOut(fadeOutSpec))
        from == Route.Library && to == null -> fadeIn(fadeInSpec) togetherWith (slideOutVertically(firm) { it / 4 } + fadeOut(fadeOutSpec))
        // Panels and sheets (UI 27 floating panel): rise 16 dp, scale from 0.97, Soft spring.
        else -> (scaleIn(RovianMotion.Soft.spec(), initialScale = RovianMotion.PanelScaleFrom) + slideInVertically(soft) { it / 40 } + fadeIn(fadeInSpec)) togetherWith
            (scaleOut(RovianMotion.Firm.spec(), targetScale = 0.98f) + fadeOut(fadeOutSpec))
    }
}
