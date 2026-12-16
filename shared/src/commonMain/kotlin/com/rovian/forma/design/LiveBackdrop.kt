package com.rovian.forma.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import kotlin.math.ceil

/**
 * Home, recorded as it draws, so the panels above it (Control Centre, the App Library, Search, folders, Settings
 * and the studios) blur what is really behind them: your icons, widgets and wallpaper, not a copy of the wallpaper.
 *
 * Only content drawn above Home reads it. Home's own glass (dock, widgets, folder icons) has nothing but the
 * wallpaper behind it and keeps the wallpaper sample, so Home is never drawn into itself.
 */
@Stable
class LiveBackdrop internal constructor(internal val layer: GraphicsLayer) {
    /** Where Home sits in the window, so glass knows which part of it lies behind. */
    var origin by mutableStateOf(Offset.Zero)
        internal set
    var size by mutableStateOf(IntSize.Zero)
        internal set
}

@Composable
fun rememberLiveBackdrop(): LiveBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { LiveBackdrop(layer) }
}

/** Provided only around what is drawn above Home, and only where live blur works and transparency is on. */
val LocalLiveBackdrop = compositionLocalOf<LiveBackdrop?> { null }

/** Records everything this modifier's content draws into [backdrop], then draws it as usual. */
fun Modifier.liveBackdropSource(backdrop: LiveBackdrop): Modifier = this
    .onGloballyPositioned { backdrop.origin = it.positionInRoot(); backdrop.size = it.size }
    .drawWithContent {
        backdrop.layer.record { this@drawWithContent.drawContent() }
        drawLayer(backdrop.layer)
    }

/**
 * Draws the part of Home behind this surface, blurred by [radius], into [scratch] (a layer this surface owns, so
 * the blur only ever covers the surface's own area), and then draws it. [origin] is this surface's position in
 * the window. The caller clips to its shape.
 */
internal fun DrawScope.drawLiveBackdrop(
    backdrop: LiveBackdrop,
    scratch: GraphicsLayer,
    origin: Offset,
    radius: Dp,
    filter: ColorFilter? = null,
) {
    val w = ceil(size.width).toInt(); val h = ceil(size.height).toInt()
    if (w <= 0 || h <= 0 || backdrop.size.width <= 0) return
    val r = radius.toPx()
    scratch.renderEffect = if (r > 0.5f) BlurEffect(r, r, TileMode.Clamp) else null
    scratch.colorFilter = filter
    scratch.record(IntSize(w, h)) {
        translate(backdrop.origin.x - origin.x, backdrop.origin.y - origin.y) { drawLayer(backdrop.layer) }
    }
    drawLayer(scratch)
}
