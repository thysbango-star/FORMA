package com.rovian.forma.desktop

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
import com.rovian.forma.state.FormaStore
import com.rovian.forma.ui.FormaApp
import com.rovian.forma.ui.FormaNav
import com.rovian.forma.ui.Route
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.swing.Swing

fun main() {
    val platform = DesktopPlatform()
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Swing)
    val store = FormaStore(platform, scope) { System.currentTimeMillis() }
    val nav = FormaNav()
    application {
        val state = rememberWindowState(placement = WindowPlacement.Maximized, size = DpSize(1280.dp, 820.dp))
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
        }
    }
}
