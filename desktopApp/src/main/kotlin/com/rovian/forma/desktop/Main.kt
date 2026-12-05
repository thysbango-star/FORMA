package com.rovian.forma.desktop

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import com.rovian.forma.FormaApp

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "Rovian Forma") { FormaApp() }
}
