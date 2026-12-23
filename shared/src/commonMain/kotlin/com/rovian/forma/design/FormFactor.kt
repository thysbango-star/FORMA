package com.rovian.forma.design

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * Phone or tablet. A tablet has room a phone doesn't, so Forma uses it instead of drawing a phone in the middle of
 * the screen: Settings shows its list and the chosen section side by side, the Control Centre puts controls and
 * notifications next to each other, grids fill the width with more columns, and Home allows a wider grid.
 */
enum class FormFactor { PHONE, TABLET }

/** Phone or tablet, by the window's shorter side (600 dp and up is a tablet, as Android defines it). */
val LocalFormFactor = compositionLocalOf { FormFactor.PHONE }

/** Wide enough for two panes side by side: tablets, and phones turned sideways. */
val LocalWide = compositionLocalOf { false }

/** Measures the window and provides [LocalFormFactor] and [LocalWide] to [content]. */
@Composable
fun Adaptive(content: @Composable () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val tablet = minOf(maxWidth, maxHeight) >= 600.dp
        CompositionLocalProvider(
            LocalFormFactor provides if (tablet) FormFactor.TABLET else FormFactor.PHONE,
            LocalWide provides (maxWidth >= 720.dp),
        ) { content() }
    }
}
