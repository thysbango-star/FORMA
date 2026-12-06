package com.rovian.forma.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.rovian.forma.design.LocalEffects
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.design.overlaySurface
import com.rovian.forma.model.ClockStyle
import com.rovian.forma.model.HomeWallpaper
import com.rovian.forma.model.PhotoStyle
import com.rovian.forma.model.ShuffleMode
import com.rovian.forma.model.WallpaperKind
import com.rovian.forma.model.WallpaperSpec
import com.rovian.forma.state.FormaStore
import kotlinx.coroutines.launch

/** Which half of the wallpaper set is being edited, as iOS asks "Lock Screen or Home Screen?". */
private enum class Editing { CLOCK, HOME }

/**
 * Wallpapers, modelled on how iOS treats them:
 * - a gallery of saved sets (picture, clock screen, Home treatment, theme and Look), shuffled if you like;
 * - the clock screen and Home side by side, tap one to edit it;
 * - the clock: style, Solid or Glass, colour from the picture, size, adaptive fit and a compact layout;
 * - Home: the same picture, a blurred copy, or a colour or gradient taken from it.
 */
@Composable
fun WallpaperStudio(store: FormaStore, nav: FormaNav, images: WallpaperImages) {
    val p = LocalPalette.current
    val platform = store.platform
    val prefs = store.prefs
    val spec = prefs.wallpaper
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    var showLayer by remember { mutableStateOf("all") }
    var editing by remember { mutableStateOf(Editing.CLOCK) }
    val photo = images.photo != null && spec.kind != WallpaperKind.THEME
    val autoInk = wallpaperInk(p, spec, images.sample, spec.clockY)
    val swatches = remember(images.sample, p.accent, photo) { wallpaperSwatches(images.sample, p, photo) }
    val activeSet = prefs.wallpaperSets.firstOrNull { it.id == prefs.activeSetId }

    // Every change lands on the wallpaper in use and, when it came from the gallery, on its saved set.
    fun set(block: (WallpaperSpec) -> WallpaperSpec) = store.updatePrefs { pr ->
        val w = block(pr.wallpaper)
        pr.copy(wallpaper = w, wallpaperSets = pr.wallpaperSets.map { if (it.id == pr.activeSetId) it.copy(spec = w) else it })
    }

    Box(Modifier.fillMaxSize().overlaySurface()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
            ScreenHeader("Wallpapers", onBack = { nav.back() })
            LazyColumn(Modifier.weight(1f).padding(horizontal = Space.s4)) {
                // ---- Gallery --------------------------------------------------------------------
                item { SectionTitle("Your wallpapers") }
                item { WallpaperGallery(store, images) }
                item {
                    if (prefs.wallpaperSets.size >= 2) {
                        Column(Modifier.padding(top = Space.s2)) {
                            T("Shuffle", TypeScale.callout, p.ink, weight = FontWeight.SemiBold, modifier = Modifier.padding(start = Space.s2, bottom = Space.s2))
                            ChoiceChips(ShuffleMode.entries, prefs.shuffle, { it.label }) { m -> store.updatePrefs { it.copy(shuffle = m, shuffleAt = 0L) } }
                        }
                    } else {
                        Muted(
                            if (prefs.wallpaperSets.isEmpty()) "Save the wallpaper you like to keep it here, with its clock, Home look and theme."
                            else "Save one more to shuffle between them.",
                            TypeScale.caption, Modifier.padding(start = Space.s2, top = Space.s1),
                        )
                    }
                }

                // ---- Clock screen and Home, side by side -----------------------------------------
                item { SectionTitle("Customise") }
                item {
                    // Like the iOS clock handle: drag the time up or down in the preview.
                    val canDrag = editing == Editing.CLOCK && showsClockScreen(spec) && !spec.clockCompact
                    val dragClock: ((Float) -> Unit)? = if (!canDrag) null else ({ dy: Float -> set { it.copy(clockY = (it.clockY + dy).coerceIn(0.05f, 0.6f)) } })
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.s4)) {
                        PreviewCard("Clock screen", editing == Editing.CLOCK, Modifier.weight(1f), onClick = { editing = Editing.CLOCK }, dragClock = dragClock) {
                            if (showLayer == "subject" && images.subject != null && spec.kind == WallpaperKind.DEPTH) {
                                Image(images.subject!!, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            } else if (showLayer == "background" && images.photo != null && spec.kind == WallpaperKind.DEPTH) {
                                Image(images.photo!!, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                            } else {
                                Wallpaper(store, images, p, LocalEffects.current, Modifier.fillMaxSize()) {
                                    if (showsClockScreen(spec)) ClockFace(spec, autoInk, mini = true)
                                }
                            }
                        }
                        PreviewCard("Home", editing == Editing.HOME, Modifier.weight(1f), onClick = { editing = Editing.HOME }) {
                            Wallpaper(store, images, p, LocalEffects.current, Modifier.fillMaxSize(), home = { 1f })
                            MiniHomeTiles()
                        }
                    }
                }
                if (editing == Editing.CLOCK && showsClockScreen(spec) && !spec.clockCompact) {
                    item { Muted("Drag the clock in the preview to move it.", TypeScale.caption, Modifier.padding(start = Space.s2, top = Space.s2)) }
                }

                // ---- Picture ----------------------------------------------------------------------
                item { SectionTitle("Picture") }
                item {
                    ChoiceChips(listOf(WallpaperKind.THEME, WallpaperKind.PHOTO, WallpaperKind.DEPTH), spec.kind,
                        { when (it) { WallpaperKind.THEME -> "Theme light"; WallpaperKind.PHOTO -> "Photo"; WallpaperKind.DEPTH -> "Rovian Depth" } }) { k ->
                        when {
                            k == WallpaperKind.THEME -> set { it.copy(kind = k) }
                            images.photo == null -> status = "Choose a photo first."
                            k == WallpaperKind.DEPTH && images.subject == null -> status = "Find the subject first, so the clock can sit behind it."
                            else -> { status = null; set { it.copy(kind = k) } }
                        }
                    }
                }
                item {
                    Row(Modifier.padding(top = Space.s3), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                        PillButton(if (images.photo == null) "Choose photo" else "Change photo", Icons.Rounded.Image, primary = images.photo == null) {
                            platform.pickImage { img ->
                                if (img != null) {
                                    images.updatePhoto(img)
                                    set { it.copy(kind = WallpaperKind.PHOTO, subjectTop = -1f, clockFit = false, photoClock = true) }
                                    syncActiveSetImages(store, images)
                                    status = null
                                }
                            }
                        }
                        if (images.photo != null) PillButton("Find subject", Icons.Rounded.Layers, enabled = !working) {
                            working = true; status = "Finding the subject…"
                            scope.launch {
                                val sub = try { platform.segmentSubject(images.photo!!) } catch (_: Throwable) { null }
                                working = false
                                if (sub == null) status = "This photo has no clear subject to lift out, or depth isn't available on this phone. It still works as a photo wallpaper."
                                else {
                                    images.updateSubject(sub)
                                    val top = subjectTopOf(sub, platform)
                                    set { it.copy(kind = WallpaperKind.DEPTH, subjectTop = top, clockFit = top > it.clockY + 0.08f) }
                                    syncActiveSetImages(store, images)
                                    status = "Depth ready. The clock now sits behind the subject."
                                }
                            }
                        }
                    }
                }
                status?.let { item { Row(Modifier.padding(top = Space.s3), verticalAlignment = Alignment.CenterVertically) {
                    if (working) { GlassRing(22.dp); Spacer(Modifier.width(Space.s2)) }
                    Muted(it, TypeScale.callout)
                } } }
                if (photo) {
                    item { T("Photo style", TypeScale.callout, p.ink, weight = FontWeight.SemiBold, modifier = Modifier.padding(start = Space.s2, top = Space.s4, bottom = Space.s2)) }
                    item { ChoiceChips(PhotoStyle.entries, spec.photoStyle, { it.label }) { s -> set { it.copy(photoStyle = s) } } }
                }

                if (editing == Editing.CLOCK) clockSection(spec, images, swatches, autoInk, showLayer, { showLayer = it }, ::set)
                else homeSection(spec, photo, images, swatches, ::set)

                // ---- Shared adjustments ---------------------------------------------------------
                item { SectionTitle("Adjust") }
                item {
                    GroupCard {
                        if (photo) SliderRow("Dim", spec.dim, 0f..0.8f, "${(spec.dim * 100).toInt()}%") { v -> set { it.copy(dim = v) } }
                        if (photo) SliderRow("Blur", spec.blur, 0f..1f) { v -> set { it.copy(blur = v) } }
                        SliderRow("Motion parallax", spec.parallax, 0f..1f) { v -> set { it.copy(parallax = v) } }
                        ToggleRow("Ambient light", "Warmer at golden hour, deeper at night. Uses the clock only, no location.", spec.ambient) { v -> set { it.copy(ambient = v) } }
                    }
                }
                item { SectionTitle("Phone wallpaper") }
                item {
                    GroupCard {
                        if (platform.canSetSystemWallpaper) {
                            ToggleRow(
                                "Match the phone's wallpaper",
                                "Shows this wallpaper while the phone starts, on Samsung's lock screen and as apps open and close.",
                                store.prefs.syncSystemWallpaper,
                            ) { v -> store.updatePrefs { it.copy(syncSystemWallpaper = v, systemWallpaperKey = "") } }
                        }
                        if (images.photo != null) {
                            SettingRow("Remove photo", "Goes back to the theme's light", Icons.Rounded.HideImage, onClick = {
                                images.updatePhoto(null); set { it.copy(kind = WallpaperKind.THEME, subjectTop = -1f, clockFit = false) }
                                syncActiveSetImages(store, images)
                            })
                        }
                        if (activeSet != null) {
                            SettingRow("Remove from gallery", "Keeps it on screen until you choose another", Icons.Rounded.Collections) {
                                ConfirmDelete(activeSet.name, "Remove") { deleteWallpaperSet(store, images, activeSet.id) }
                            }
                        }
                        if (!platform.canSetSystemWallpaper && images.photo == null && activeSet == null) {
                            Muted("Nothing to manage yet.", TypeScale.callout, Modifier.padding(Space.s4))
                        }
                    }
                }
                item { Spacer(Modifier.height(Space.s10)) }
            }
        }
    }
}

/** One phone-shaped preview. The one being edited wears the accent ring; tapping the other switches. */
@Composable
private fun PreviewCard(
    label: String,
    on: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
    dragClock: ((Float) -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val p = LocalPalette.current
    val shape = RoundedCornerShape(26.dp)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(0.48f).clip(shape).background(Color.Black)
                .border(if (on) 3.dp else 1.dp, if (on) p.accent else p.ink.copy(alpha = 0.14f), shape)
                .semantics { contentDescription = "$label preview"; selected = on }
                .then(if (dragClock != null) Modifier.pointerInput(Unit) {
                    detectVerticalDragGestures { change, dy -> change.consume(); dragClock(dy / size.height) }
                } else Modifier)
                .pressable(focusShape = shape, scaleDown = 0.98f, onClick = onClick),
        ) { content() }
        Spacer(Modifier.height(Space.s2))
        T(label, TypeScale.callout, if (on) p.ink else p.inkMuted, maxLines = 1, weight = if (on) FontWeight.SemiBold else null)
    }
}

/** Clock screen controls: the clock's look, its colour, how big it is and where it sits. */
private fun androidx.compose.foundation.lazy.LazyListScope.clockSection(
    spec: WallpaperSpec,
    images: WallpaperImages,
    swatches: List<Color>,
    autoInk: Color,
    showLayer: String,
    onLayer: (String) -> Unit,
    set: ((WallpaperSpec) -> WallpaperSpec) -> Unit,
) {
    item { SectionTitle("Clock") }
    if (spec.kind == WallpaperKind.PHOTO) {
        item { GroupCard { ToggleRow("Big clock on page one", "The first Home page becomes your clock screen", spec.photoClock) { v -> set { it.copy(photoClock = v) } } } }
    }
    if (spec.kind == WallpaperKind.DEPTH) {
        item { GroupCard { ToggleRow("Clock behind the subject", "The time tucks behind the person or pet, and stays readable", spec.depthClock) { v -> set { it.copy(depthClock = v) } } } }
    }
    if (spec.kind == WallpaperKind.THEME) {
        item { Muted("The big clock shows over a photo. With the theme's light, the Island keeps the time.", TypeScale.callout, Modifier.padding(start = Space.s2)) }
    }
    if (!showsClockScreen(spec)) return
    item { T("Font", TypeScale.callout, LocalPaletteInk(), weight = FontWeight.SemiBold, modifier = Modifier.padding(start = Space.s2, top = Space.s4, bottom = Space.s2)) }
    item { ChoiceChips(ClockStyle.entries, spec.clockStyle, { it.label }) { s -> set { it.copy(clockStyle = s) } } }
    item { T("Finish", TypeScale.callout, LocalPaletteInk(), weight = FontWeight.SemiBold, modifier = Modifier.padding(start = Space.s2, top = Space.s4, bottom = Space.s2)) }
    item { ChoiceChips(listOf(false, true), spec.clockGlass, { if (it) "Glass" else "Solid" }) { g -> set { it.copy(clockGlass = g) } } }
    item { T("Colour", TypeScale.callout, LocalPaletteInk(), weight = FontWeight.SemiBold, modifier = Modifier.padding(start = Space.s2, top = Space.s4)) }
    item { SwatchRow(swatches, spec.clockTint, autoInk) { c -> set { it.copy(clockTint = c) } } }
    item {
        GroupCard(Modifier.padding(top = Space.s3)) {
            ToggleRow("Compact", "A small clock beside the date, so the picture stays clear", spec.clockCompact) { v -> set { it.copy(clockCompact = v) } }
            if (!spec.clockCompact) {
                val canFit = spec.kind == WallpaperKind.DEPTH && spec.subjectTop > spec.clockY + 0.08f
                if (canFit) ToggleRow("Fit to the picture", "Grows into the sky above the subject", spec.clockFit) { v -> set { it.copy(clockFit = v) } }
                if (!(canFit && spec.clockFit)) SliderRow("Size", spec.clockScale, 0.7f..2.2f, "${(spec.clockScale * 100).toInt()}%") { v -> set { it.copy(clockScale = v) } }
                SliderRow("Position", spec.clockY, 0.05f..0.6f) { v -> set { it.copy(clockY = v) } }
            }
        }
    }
    if (spec.kind == WallpaperKind.DEPTH && images.subject != null) {
        item { T("Layers", TypeScale.callout, LocalPaletteInk(), weight = FontWeight.SemiBold, modifier = Modifier.padding(start = Space.s2, top = Space.s4, bottom = Space.s2)) }
        item { ChoiceChips(listOf("all", "background", "subject"), showLayer, { when (it) { "all" -> "Scene"; "background" -> "Background"; else -> "Subject" } }, onSelect = onLayer) }
        item { GroupCard(Modifier.padding(top = Space.s3)) { SliderRow("Depth intensity", spec.parallax, 0f..1f) { v -> set { it.copy(parallax = v) } } } }
    }
}

/** Home controls: how pages two onwards show the picture. */
private fun androidx.compose.foundation.lazy.LazyListScope.homeSection(
    spec: WallpaperSpec,
    photo: Boolean,
    images: WallpaperImages,
    swatches: List<Color>,
    set: ((WallpaperSpec) -> WallpaperSpec) -> Unit,
) {
    item { SectionTitle("Home") }
    val modes = if (photo) HomeWallpaper.entries else HomeWallpaper.entries.filter { it != HomeWallpaper.BLUR }
    val mode = if (!photo && spec.homeMode == HomeWallpaper.BLUR) HomeWallpaper.PAIR else spec.homeMode
    item { ChoiceChips(modes, mode, { it.label }) { m -> set { it.copy(homeMode = m) } } }
    item { Muted(mode.blurb, TypeScale.caption, Modifier.padding(start = Space.s2, top = Space.s2)) }
    if (mode == HomeWallpaper.COLOR || mode == HomeWallpaper.GRADIENT) {
        item { T("Colour", TypeScale.callout, LocalPaletteInk(), weight = FontWeight.SemiBold, modifier = Modifier.padding(start = Space.s2, top = Space.s4)) }
        item {
            val p = LocalPalette.current
            val auto = remember(spec.kind, images.sample, p.accent, p.dark) { homeColorOf(spec.copy(homeColor = null), images.sample, p) }
            SwatchRow(swatches.filter { it != Color.White }, spec.homeColor, auto) { c -> set { it.copy(homeColor = c) } }
        }
    }
    if (photo) {
        item { GroupCard(Modifier.padding(top = Space.s3)) { ToggleRow("Deepen in Dark", "Photos dim a little when the Look is dark, so glass and names keep their contrast", spec.dimInDark) { v -> set { it.copy(dimInDark = v) } } } }
    }
}

@Composable
private fun LocalPaletteInk(): Color = LocalPalette.current.ink
