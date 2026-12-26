package com.rovian.forma.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rovian.forma.color.ColorEngine
import com.rovian.forma.color.Liquid
import com.rovian.forma.model.AppInfo
import com.rovian.forma.platform.IconLayers
import com.rovian.forma.platform.LocalPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The squircle-ish corner every icon tile shares, as a share of its size. */
private const val CORNER = 0.27f

/** An app's own icon on a rounded tile, loaded off the main thread the first time and cached by the platform. */
@Composable
fun AppIcon(app: AppInfo, size: Dp, modifier: Modifier = Modifier) {
    val platform = LocalPlatform.current
    val theme = LocalRovian.current
    var layers by remember(app.key) { mutableStateOf<IconLayers?>(platform.cachedIcon(app)) }
    LaunchedEffect(app.key) {
        if (layers == null) layers = try { withContext(Dispatchers.Default) { platform.icon(app) } } catch (_: Throwable) { null }
    }
    val shape = RoundedCornerShape(size * CORNER)
    Box(
        modifier.size(size).clip(shape).background(theme.surface).border(0.5.dp, theme.hairline, shape),
        contentAlignment = Alignment.Center,
    ) {
        val l = layers
        if (l != null && (l.background != null || l.foreground != null)) {
            // An adaptive icon: both layers span a 108 dp canvas of which a launcher shows the inner 72 dp.
            val zoom = Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f }
            l.background?.let { Image(it, null, zoom, contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.Medium) }
            l.foreground?.let { Image(it, null, zoom, contentScale = ContentScale.FillBounds, filterQuality = FilterQuality.Medium) }
        } else if (l != null) {
            Image(l.full, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.Medium)
        } else {
            Text(app.label.take(1).uppercase(), color = theme.ink2, fontSize = (size.value * 0.4f).sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

/** A Rovian app that isn't installed yet: its first letter on Rovian's liquid electric blue. */
@Composable
fun RovianLetterTile(name: String, size: Dp, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(size * CORNER)
    val px = size.value * 3f
    Box(
        modifier.size(size).clip(shape)
            .background(Liquid.linear(ColorEngine.ElectricBlue, Offset.Zero, Offset(px, px))),
        contentAlignment = Alignment.Center,
    ) {
        Text(name.take(1).uppercase(), color = Color.White, fontSize = (size.value * 0.42f).sp, fontWeight = FontWeight.Bold)
    }
}

/** A folder: up to four of its apps, small, on a glass-coloured tile. */
@Composable
fun FolderIcon(apps: List<AppInfo>, size: Dp, modifier: Modifier = Modifier) {
    val theme = LocalRovian.current
    val shape = RoundedCornerShape(size * CORNER)
    val mini = (size - 18.dp) / 2
    Box(
        modifier.size(size).clip(shape).background(theme.glassTop).border(0.5.dp, theme.hairline, shape).padding(7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            apps.take(4).chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { row.forEach { AppIcon(it, mini) } }
            }
        }
    }
}
