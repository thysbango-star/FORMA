package com.rovian.forma.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.overlaySurface
import com.rovian.forma.design.LocalEffects
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.design.glass
import com.rovian.forma.design.shapeLg
import com.rovian.forma.model.ClockStyle
import com.rovian.forma.model.MaterialKind
import com.rovian.forma.model.WallpaperKind
import com.rovian.forma.state.FormaStore
import kotlinx.coroutines.launch

@Composable
fun WallpaperStudio(store: FormaStore, nav: FormaNav, images: WallpaperImages) {
    val p = LocalPalette.current
    val platform = store.platform
    val spec = store.prefs.wallpaper
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    var showLayer by remember { mutableStateOf("all") }
    fun set(block: (com.rovian.forma.model.WallpaperSpec) -> com.rovian.forma.model.WallpaperSpec) = store.updatePrefs { it.copy(wallpaper = block(it.wallpaper)) }

    Box(Modifier.fillMaxSize().overlaySurface()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
            ScreenHeader("Wallpaper and Depth", onBack = { nav.back() })
            LazyColumn(Modifier.weight(1f).padding(horizontal = Space.s4)) {
                item {
                    // Live preview: the actual layers, in the same order Home draws them.
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Box(Modifier.fillMaxWidth(0.62f).aspectRatio(0.48f).clip(RoundedCornerShape(30.dp)).background(Color.Black)) {
                        val photo = images.photo
                        if (showLayer == "subject" && images.subject != null) {
                            Image(images.subject!!, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else if (showLayer == "background" && photo != null) {
                            Image(photo, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Wallpaper(store, images, p, LocalEffects.current, Modifier.fillMaxSize()) {
                                if (spec.depthClock) DepthClockMini(spec.clockStyle, spec.clockY)
                            }
                        }
                    } }
                }
                item { SectionTitle("Source") }
                item {
                    ChoiceChips(listOf(WallpaperKind.THEME, WallpaperKind.PHOTO, WallpaperKind.DEPTH), spec.kind,
                        { when (it) { WallpaperKind.THEME -> "Theme light"; WallpaperKind.PHOTO -> "Photo"; WallpaperKind.DEPTH -> "Rovian Depth" } }) { k ->
                        when {
                            k == WallpaperKind.THEME -> set { it.copy(kind = k) }
                            images.photo == null -> status = "Choose a photo first."
                            k == WallpaperKind.DEPTH && images.subject == null -> status = "Analyse the photo for depth first."
                            else -> set { it.copy(kind = k) }
                        }
                    }
                }
                item {
                    Row(Modifier.padding(top = Space.s3), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                        PillButton("Choose photo", Icons.Rounded.Image, primary = images.photo == null) {
                            platform.pickImage { img ->
                                if (img != null) { images.updatePhoto(img); set { it.copy(kind = WallpaperKind.PHOTO) }; status = null }
                            }
                        }
                        if (images.photo != null) PillButton("Analyse for depth", Icons.Rounded.Layers, enabled = !working) {
                            working = true; status = "Finding the subject…"
                            scope.launch {
                                val sub = try { platform.segmentSubject(images.photo!!) } catch (_: Throwable) { null }
                                working = false
                                if (sub == null) status = "This photo doesn't have a clear subject to separate, or depth isn't available on this device. It still works as a normal wallpaper."
                                else { images.updateSubject(sub); set { it.copy(kind = WallpaperKind.DEPTH) }; status = "Depth ready. The clock now sits behind the subject." }
                            }
                        }
                    }
                }
                status?.let { item { Row(Modifier.padding(top = Space.s3), verticalAlignment = Alignment.CenterVertically) {
                    if (working) { GlassRing(22.dp); Spacer(Modifier.width(Space.s2)) }
                    Muted(it, TypeScale.callout)
                } } }
                if (spec.kind == WallpaperKind.DEPTH && images.subject != null) {
                    item { SectionTitle("Layer Studio") }
                    item {
                        ChoiceChips(listOf("all", "background", "subject"), showLayer, { when (it) { "all" -> "Scene"; "background" -> "Background"; else -> "Subject" } }) { showLayer = it }
                    }
                    item {
                        GroupCard(Modifier.padding(top = Space.s3)) {
                            ToggleRow("Clock behind subject", "Masked so the time stays readable", spec.depthClock) { v -> set { it.copy(depthClock = v) } }
                            SliderRow("Clock position", spec.clockY, 0.05f..0.6f) { v -> set { it.copy(clockY = v) } }
                            SliderRow("Depth intensity", spec.parallax, 0f..1f) { v -> set { it.copy(parallax = v) } }
                        }
                    }
                }
                item { SectionTitle("Clock style") }
                item { ChoiceChips(ClockStyle.entries, spec.clockStyle, { it.label }) { s -> set { it.copy(clockStyle = s) } } }
                item { SectionTitle("Adjust") }
                item {
                    GroupCard {
                        SliderRow("Dim", spec.dim, 0f..0.8f, "${(spec.dim * 100).toInt()}%") { v -> set { it.copy(dim = v) } }
                        if (spec.kind != WallpaperKind.THEME) SliderRow("Blur", spec.blur, 0f..1f) { v -> set { it.copy(blur = v) } }
                        SliderRow("Motion parallax", spec.parallax, 0f..1f) { v -> set { it.copy(parallax = v) } }
                        ToggleRow("Ambient light", "Warmer at golden hour, deeper at night. Uses the clock only, no location.", spec.ambient) { v -> set { it.copy(ambient = v) } }
                    }
                }
                if (images.photo != null) {
                    item { SectionTitle("Phone wallpaper") }
                    item {
                        GroupCard {
                            SettingRow("Set as Home screen wallpaper", "Also used behind other apps and One UI", Icons.Rounded.Smartphone, onClick = {
                                status = if (platform.setSystemWallpaper(images.photo!!, home = true, lock = false)) "Set as the system wallpaper." else "Couldn't set the system wallpaper on this device."
                            })
                            SettingRow("Set as lock screen wallpaper", "The lock screen itself stays Samsung's; Rovian can't replace it.", Icons.Rounded.Lock, onClick = {
                                status = if (platform.setSystemWallpaper(images.photo!!, home = false, lock = true)) "Set as the lock screen wallpaper." else "Couldn't set the lock screen wallpaper on this device."
                            })
                            SettingRow("Remove photo", null, Icons.Rounded.Delete, onClick = { images.updatePhoto(null); set { it.copy(kind = WallpaperKind.THEME) } })
                        }
                    }
                }
                item { Spacer(Modifier.height(Space.s10)) }
            }
        }
    }
}

@Composable
private fun DepthClockMini(style: ClockStyle, y: Float) {
    val now = rememberNow()
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(top = maxHeight * y), horizontalAlignment = Alignment.CenterHorizontally) {
            T(dateLine(now), TypeScale.caption, Color.White.copy(alpha = 0.9f))
            ClockText(hm(now), style, 44)
        }
    }
}

