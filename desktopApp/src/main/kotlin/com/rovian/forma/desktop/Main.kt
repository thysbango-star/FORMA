package com.rovian.forma.desktop

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.rovian.forma.model.Prefs
import com.rovian.forma.model.WidgetKind
import com.rovian.forma.state.FormaStore
import com.rovian.forma.ui.CentreTab
import com.rovian.forma.ui.FormaApp
import com.rovian.forma.ui.FormaNav
import com.rovian.forma.ui.IntelMode
import com.rovian.forma.ui.Route
import com.rovian.forma.ui.SettingsPage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.swing.Swing
import java.awt.Rectangle
import java.awt.Robot
import java.io.File
import javax.imageio.ImageIO

fun main() {
    // CI films: render the UI 27 film offscreen instead of opening a window.
    System.getenv("FORMA_FILM")?.let { renderFilm(File(it)); kotlin.system.exitProcess(0) }
    val platform = DesktopPlatform()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Swing)
    val store = FormaStore(platform, scope) { System.currentTimeMillis() }
    val nav = FormaNav()
    val tour = System.getenv("FORMA_TOUR")?.let { File(it).apply { mkdirs() } }
    application {
        val state = rememberWindowState(
            placement = if (tour != null) WindowPlacement.Floating else WindowPlacement.Maximized,
            size = if (tour != null) DpSize(412.dp, 880.dp) else DpSize(1280.dp, 820.dp),
        )
        Window(
            onCloseRequest = ::exitApplication,
            title = "Rovian",
            state = state,
            onPreviewKeyEvent = { e ->
                if (e.type != KeyEventType.KeyDown) false
                else when {
                    e.key == Key.Escape -> nav.back()
                    e.isCtrlPressed && e.key == Key.K -> { nav.push(Route.Search()); true }
                    e.isCtrlPressed && e.key == Key.L -> { nav.push(Route.Library); true }
                    e.isCtrlPressed && e.key == Key.Comma -> { nav.push(Route.Settings()); true }
                    else -> false
                }
            },
        ) {
            FormaApp(store, nav)
            if (tour != null) {
                val w = window
                LaunchedEffect(Unit) {
                    runTour(store, nav, w, tour)
                    exitApplication()
                }
            }
        }
    }
}

/** Screenshot tour used by CI to preview every major screen without a device. */
private suspend fun runTour(store: FormaStore, nav: FormaNav, window: ComposeWindow, dir: File) {
    val robot = Robot()
    suspend fun shot(name: String, wait: Long = 2600) {
        delay(wait)
        try {
            val p = window.contentPane.locationOnScreen
            val img = robot.createScreenCapture(Rectangle(p.x, p.y, window.contentPane.width, window.contentPane.height))
            ImageIO.write(img, "png", File(dir, "$name.png"))
        } catch (e: Throwable) { File(dir, "$name.error.txt").writeText(e.toString()) }
    }
    // Spatial Glass contrast report for every theme in both looks; CI fails on any FAIL line.
    try { File(dir, "contrast.txt").writeText(com.rovian.forma.design.glassReport()) } catch (e: Throwable) { File(dir, "contrast.error.txt").writeText(e.toString()) }
    store.updatePrefs { Prefs() }
    store.resetLayout()
    shot("00-onboarding-hello", 3500)
    store.updatePrefs { it.copy(onboarded = true, designVersion = 3) }
    shot("01-home-warm-white", 4000)
    nav.homePageRequest = 1
    shot("02-information-page")
    nav.homePageRequest = 0
    nav.push(Route.Centre(CentreTab.UNIFIED)); shot("03-control-centre")
    nav.replace(Route.Library); shot("04-app-library")
    nav.replace(Route.Search("make the screen darker")); shot("05-search-natural-language")
    nav.replace(Route.Search("open settings and organise my home screen", nebula = true)); shot("06-nebula-actions")
    nav.back()
    nav.openIntelligence(IntelMode.WRITE, "the meeting moved to friday at 14:00 at the Rosebank Mall office. i will bring the the slides. Please confirm by tommorow.")
    shot("07-writing-tools")
    nav.back(); nav.push(Route.Themes); shot("08-theme-gallery")
    nav.replace(Route.IconStudio); shot("09-icon-studio")
    nav.home(); store.updatePrefs { it.copy(iconSize = 1.18f, showLabels = false) }; shot("09b-home-large-icons", 3200)
    store.updatePrefs { it.copy(iconSize = 1f, showLabels = true) }; shot("09c-home-small-icons", 3200)
    store.updatePrefs { it.copy(iconAppearance = com.rovian.forma.model.IconAppearance.MONO) }; shot("09d-home-mono-icons", 3200)
    run {
        store.updatePrefs { it.copy(iconAppearance = com.rovian.forma.model.IconAppearance.LIQUID, liquidLook = com.rovian.forma.model.LiquidLook.DEFAULT) }; shot("09f-home-liquid-default", 3200)
        store.updatePrefs { it.copy(liquidLook = com.rovian.forma.model.LiquidLook.CLEAR, liquidTone = com.rovian.forma.model.LiquidTone.LIGHT) }; shot("09g-home-liquid-clear-light", 3200)
        store.updatePrefs { it.copy(liquidLook = com.rovian.forma.model.LiquidLook.TINTED, liquidTone = com.rovian.forma.model.LiquidTone.DARK) }; shot("09h-home-liquid-tinted-dark", 3200)
        store.updatePrefs { it.copy(liquidLook = com.rovian.forma.model.LiquidLook.DARK) }; shot("09i-home-liquid-dark", 3200)
        nav.push(Route.IconStudio); shot("09j-icon-studio-liquid", 3200); nav.home()
        store.updatePrefs { it.copy(liquidLook = com.rovian.forma.model.LiquidLook.DEFAULT, liquidTone = com.rovian.forma.model.LiquidTone.AUTO) }
    }
    store.updatePrefs { it.copy(iconAppearance = null, iconSize = 1f, showLabels = false) }
    nav.push(Route.Folder(store.layout.pages.flatMap { it.items }.filterIsInstance<com.rovian.forma.model.HomeItem.Folder>().firstOrNull()?.id ?: ""))
    shot("09e-folder-over-home")
    nav.home(); nav.push(Route.IconStudio)
    nav.replace(Route.WallpaperStudio); shot("10-wallpaper-depth-studio")
    nav.replace(Route.AddWidget(1)); shot("11-widget-gallery")
    nav.replace(Route.Settings()); shot("12-settings")
    nav.replace(Route.Settings(SettingsPage.HOME)); shot("12b-settings-home-screen")
    nav.replace(Route.Settings(SettingsPage.EXPERIENCE)); shot("13-experience-manager")
    nav.replace(Route.Settings(SettingsPage.MOTION)); shot("14-motion-profiles")
    nav.replace(Route.Ui27Lab); shot("14b-ui27-lab")
    nav.home()
    listOf("graphite", "ocean-depths", "rovian", "arctic-bloom", "terracotta-dusk", "ivory-taupe").forEachIndexed { i, t ->
        store.applyTheme(t); shot("${15 + i}-home-$t", 3200)
    }
    store.applyTheme("warm-white")
    nav.editMode = true; shot("21-edit-mode")
    nav.editMode = false
    // Tablet: the same Forma in a tablet-sized window (1180 by 820, landscape), with a tablet's 6 by 5 grid.
    javax.swing.SwingUtilities.invokeAndWait { window.setSize(1180, 820) }
    store.setGrid(6, 5)
    nav.home(); shot("t-01-home", 3600)
    nav.push(Route.Settings()); shot("t-02-settings")
    nav.replace(Route.Settings(SettingsPage.HOME)); shot("t-03-settings-home")
    nav.replace(Route.Centre(CentreTab.UNIFIED)); shot("t-04-control-centre")
    nav.replace(Route.Library); shot("t-05-app-library")
    nav.replace(Route.Themes); shot("t-06-themes")
    nav.replace(Route.IconStudio); shot("t-07-icon-studio")
    nav.home()
    // Back to the phone-sized window and grid for the theme passes.
    javax.swing.SwingUtilities.invokeAndWait { window.setSize(412, 880) }
    store.resetLayout()
    // Every built-in theme, Home and Control Centre, for design reviews (Spatial Glass audit).
    com.rovian.forma.design.BuiltInThemes.all.forEachIndexed { i, t ->
        store.applyTheme(t.id); nav.home(); shot("theme-${(i + 1).toString().padStart(2, '0')}-${t.id}-home", 3200)
        nav.push(Route.Centre(CentreTab.UNIFIED)); shot("theme-${(i + 1).toString().padStart(2, '0')}-${t.id}-centre", 2200)
        nav.home()
    }
    // ...and each theme in its other look (derived light or dark).
    com.rovian.forma.design.BuiltInThemes.all.forEachIndexed { i, t ->
        val look = if (t.dark) com.rovian.forma.model.Look.LIGHT else com.rovian.forma.model.Look.DARK
        store.setLook(look); store.applyTheme(t.id); nav.home()
        val tag = "glass-${(i + 1).toString().padStart(2, '0')}-${t.id}-${look.name.lowercase()}"
        shot("$tag-home", 3200)
        nav.push(Route.Centre(CentreTab.UNIFIED)); shot("$tag-centre", 2200)
        nav.home()
    }
    store.setLook(com.rovian.forma.model.Look.NATIVE)
    store.applyTheme("warm-white")
}
