package com.rovian.forma.ui

import com.rovian.forma.design.FormFactor
import com.rovian.forma.design.LocalFormFactor
import com.rovian.forma.model.Look
import com.rovian.forma.design.LocalBackdropSample
import com.rovian.forma.design.resolve
import com.rovian.forma.design.GlassRole
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rovian.forma.design.overlaySurface
import com.rovian.forma.design.BuiltInThemes
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Space
import com.rovian.forma.design.ThemeSpec
import com.rovian.forma.design.TypeScale
import com.rovian.forma.design.glass
import com.rovian.forma.design.palette
import com.rovian.forma.design.shapeLg
import com.rovian.forma.design.shapeXl
import com.rovian.forma.model.IconAppearance
import com.rovian.forma.model.MaterialKind
import com.rovian.forma.model.WallpaperKind
import com.rovian.forma.state.FormaStore

private fun Color.toLong(): Long {
    val a = (alpha * 255).toInt(); val r = (red * 255).toInt(); val g = (green * 255).toInt(); val b = (blue * 255).toInt()
    return ((a.toLong() and 0xFF) shl 24) or ((r.toLong() and 0xFF) shl 16) or ((g.toLong() and 0xFF) shl 8) or (b.toLong() and 0xFF)
}

/**
 * A miniature of the real Home layout (date widget, app tiles, search, dock) drawn with one
 * theme's tokens, so the gallery shows what applying the theme will look like.
 */
@Composable
fun ThemePreview(spec: ThemeSpec, store: FormaStore, modifier: Modifier = Modifier) {
    val look = store.prefs.look; val sysDark = store.systemDark
    val pal = remember(spec, look, sysDark) { spec.resolve(look, sysDark).palette() }
    val now = rememberNow()
    val apps = remember(store.platform.apps.value) {
        val all = store.platform.apps.value
        all.filter { !it.isSystem }.let { if (it.size >= 12) it else (it + all.filter { a -> a.isSystem }) }.take(12)
    }
    CompositionLocalProvider(LocalPalette provides pal, LocalBackdropSample provides null) {
        androidx.compose.foundation.layout.BoxWithConstraints(modifier.clip(RoundedCornerShape(24.dp))) {
            ThemeBackdrop(pal, com.rovian.forma.design.Effects(ambientLight = false))
            val cell = (maxWidth - 16.dp) / 4
            val icon = cell * 0.72f
            Column(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 12.dp)) {
                Row(Modifier.fillMaxWidth()) {
                    // The date widget, two cells square, as on the benchmark Home.
                    Box(Modifier.size(cell * 2).padding(cell * 0.07f).glass(RoundedCornerShape(cell * 0.32f), GlassRole.SECONDARY), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            T(dateLine(now).take(3).uppercase(), TypeScale.caption.copy(fontWeight = FontWeight.Bold, letterSpacing = 0.sp, fontSize = (cell.value * 0.2f).sp), pal.ink)
                            T("${now.dayOfMonth}", TypeScale.title1.copy(fontWeight = FontWeight.SemiBold, fontSize = (cell.value * 0.62f).sp, lineHeight = (cell.value * 0.66f).sp), pal.ink)
                        }
                    }
                    Column {
                        apps.take(4).chunked(2).forEach { row ->
                            Row { row.forEach { a -> Box(Modifier.size(cell), contentAlignment = Alignment.Center) { AppIcon(a, spec.iconAppearance, icon) } } }
                        }
                    }
                }
                apps.drop(4).take(4).let { row ->
                    Row { row.forEach { a -> Box(Modifier.size(cell), contentAlignment = Alignment.Center) { AppIcon(a, spec.iconAppearance, icon) } } }
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 6.dp).size(cell * 1.1f, cell * 0.3f).glass(RoundedCornerShape(50), GlassRole.SPATIAL))
                val dock = apps.drop(8).take(4).ifEmpty { apps.take(4) }
                Row(
                    Modifier.align(Alignment.CenterHorizontally)
                        .then(if (pal.dockTiles) Modifier else Modifier.glass(RoundedCornerShape(cell * 0.4f), GlassRole.SPATIAL_ICONS).padding(horizontal = 4.dp)),
                ) { dock.forEach { a -> Box(Modifier.size(cell * 0.92f), contentAlignment = Alignment.Center) { AppIcon(a, spec.iconAppearance, icon * 0.92f) } } }
            }
        }
    }
}

@Composable
fun ThemeGallery(store: FormaStore, nav: FormaNav) {
    var editing by remember { mutableStateOf<ThemeSpec?>(null) }
    val e = editing
    if (e != null) { ThemeEditor(store, e, onClose = { editing = null }); return }
    val p = LocalPalette.current
    Box(Modifier.fillMaxSize().overlaySurface()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
            ScreenHeader("Themes", onBack = { nav.back() })
            LazyVerticalGrid(if (LocalFormFactor.current == FormFactor.TABLET) GridCells.Adaptive(190.dp) else GridCells.Fixed(2), Modifier.weight(1f).padding(horizontal = Space.s4),
                horizontalArrangement = Arrangement.spacedBy(Space.s3), verticalArrangement = Arrangement.spacedBy(Space.s4)) {
                item(span = { GridItemSpan(2) }) {
                    // Spatial Glass: every theme in its own look, light, dark, or following the phone.
                    Column(verticalArrangement = Arrangement.spacedBy(Space.s2)) {
                        SectionTitle("Look")
                        ChoiceChips(Look.entries, store.prefs.look, { it.label }) { store.setLook(it) }
                        // Liquid Glass, as on iOS 27: clearer or more tinted, on every theme.
                        GroupCard(Modifier.padding(top = Space.s2)) {
                            val g = store.prefs.glassLevel
                            SliderRow("Glass", g, -1f..1f, when { g < -0.15f -> "Clearer"; g > 0.15f -> "Tinted"; else -> "Balanced" }) { v ->
                                store.updatePrefs { it.copy(glassLevel = if (kotlin.math.abs(v) < 0.06f) 0f else v) }
                            }
                        }
                    }
                }
                item(span = { GridItemSpan(2) }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                        PillButton("Revert", Icons.Rounded.Undo, enabled = store.prefs.previousThemeId != null) { store.revertTheme() }
                        PillButton("Restore default", Icons.Rounded.Restore) { store.restoreDefaultTheme() }
                    }
                }
                items(store.allThemes, key = { it.id }) { spec ->
                    val active = spec.id == store.prefs.themeId
                    Column(Modifier.pressable { editing = spec }) {
                        ThemePreview(spec, store, Modifier.fillMaxWidth().aspectRatio(0.62f)
                            .then(if (active) Modifier.border(2.dp, p.ink, RoundedCornerShape(24.dp)) else Modifier))
                        Row(Modifier.padding(top = Space.s2), verticalAlignment = Alignment.CenterVertically) {
                            T(spec.name, TypeScale.callout.copy(fontWeight = FontWeight.SemiBold), modifier = Modifier.weight(1f), maxLines = 1)
                            if (active) Icon(Icons.Rounded.CheckCircle, "In use", tint = p.ink, modifier = Modifier.size(18.dp))
                        }
                        Muted(spec.category + if (spec.basedOn != null) " · Personal" else "", TypeScale.caption)
                    }
                }
                item(span = { GridItemSpan(2) }) {
                    Muted("Themes change Rovian's own surfaces and widgets, and EXO apps that support shared themes. Android system screens and other apps keep their own look.",
                        TypeScale.caption, modifier = Modifier.padding(vertical = Space.s6))
                }
            }
        }
    }
}

/** Preview, customise, apply or save as a personal theme. Changes are previewed before applying. */
@Composable
private fun ThemeEditor(store: FormaStore, original: ThemeSpec, onClose: () -> Unit) {
    var spec by remember { mutableStateOf(original) }
    val look = store.prefs.look; val sysDark = store.systemDark
    val pal = remember(spec, look, sysDark) { spec.resolve(look, sysDark).palette() }
    CompositionLocalProvider(LocalPalette provides pal, LocalBackdropSample provides null) {
        Box(Modifier.fillMaxSize()) {
            ThemeBackdrop(pal, com.rovian.forma.design.Effects(ambientLight = true))
            Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
                ScreenHeader(spec.name, onBack = onClose)
                LazyColumn(Modifier.weight(1f).padding(horizontal = Space.s4)) {
                    item {
                        Muted(spec.description, TypeScale.callout, modifier = Modifier.padding(bottom = Space.s3))
                        Row(horizontalArrangement = Arrangement.spacedBy(Space.s3)) {
                            Box(Modifier.weight(1f).height(110.dp).glass(shapeXl(), GlassRole.SECONDARY).padding(Space.s4)) {
                                Column { val now = rememberNow(); Muted("Widget", TypeScale.section); T(hm(now), TypeScale.title1.copy(fontWeight = FontWeight.Light)); Muted(dateLine(now), TypeScale.caption) }
                            }
                            Box(Modifier.weight(1f).height(110.dp).glass(shapeXl(), GlassRole.PRIMARY).padding(Space.s4)) {
                                Column { Muted("Surface", TypeScale.section); T(spec.material.label, TypeScale.callout); Box(Modifier.padding(top = 8.dp).clip(RoundedCornerShape(50)).background(pal.accent).padding(horizontal = 12.dp, vertical = 6.dp)) { T("Accent", TypeScale.caption, pal.accentInk) } }
                            }
                        }
                        Row(Modifier.fillMaxWidth().padding(vertical = Space.s4), horizontalArrangement = Arrangement.SpaceEvenly) {
                            store.platform.apps.value.take(5).forEachIndexed { i, a -> AppIcon(a, spec.iconAppearance, 52.dp, i) }
                        }
                    }
                    item { SectionTitle("Accent") }
                    item {
                        val choices = (spec.lights + listOf(0xFF1769FF, 0xFFA8C7FF, 0xFFFF7A1A, 0xFF36D9C6, 0xFFCA7ED8, 0xFFF5F7FA, 0xFF080B12)).distinct()
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                            items(choices) { c ->
                                val col = Color(c.toInt())
                                Box(Modifier.size(38.dp).clip(CircleShape).background(col).border(if (c == spec.accent) 3.dp else 1.dp, pal.ink.copy(alpha = if (c == spec.accent) 0.9f else 0.2f), CircleShape)
                                    .pressable { spec = spec.copy(accent = c, accentInk = if (col.luminanceApprox() > 0.55f) 0xFF080B12 else 0xFFF5F7FA) })
                            }
                        }
                    }
                    item { SectionTitle("Material") }
                    item { ChoiceChips(MaterialKind.entries.filter { it != MaterialKind.SOLID }, spec.material, { it.label.removePrefix("Vibecode ") }) { spec = spec.copy(material = it) } }
                    item { SectionTitle("Widgets") }
                    item { ChoiceChips(MaterialKind.entries.filter { it != MaterialKind.SOLID }, spec.widgetMaterial, { it.label.removePrefix("Vibecode ") }) { spec = spec.copy(widgetMaterial = it) } }
                    item { SectionTitle("Icons") }
                    item { ChoiceChips(IconAppearance.entries, spec.iconAppearance, { it.label }) { spec = spec.copy(iconAppearance = it) } }
                    item {
                        GroupCard(Modifier.padding(top = Space.s4)) {
                            SliderRow("Transparency", spec.glassAlpha, 0.04f..0.7f, "${(spec.glassAlpha * 100).toInt()}%") { spec = spec.copy(glassAlpha = it) }
                            SliderRow("Edge light", spec.borderAlpha, 0f..1f) { spec = spec.copy(borderAlpha = it) }
                            SliderRow("Corner roundness", spec.cornerScale, 0.5f..1.4f) { spec = spec.copy(cornerScale = it) }
                            SliderRow("Animation intensity", spec.motion, 0f..1f) { spec = spec.copy(motion = it) }
                        }
                    }
                    item { Spacer(Modifier.height(120.dp)) }
                }
            }
            Row(Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.systemBars).padding(Space.s4).fillMaxWidth()
                .glass(shapeLg(), GlassRole.SPATIAL).padding(Space.s3), horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                val changed = spec != original
                if (changed) PillButton("Reset", Icons.Rounded.Restore) { spec = original }
                if (changed) PillButton("Save as mine", Icons.Rounded.BookmarkAdd) { val saved = store.saveCustomTheme(spec.copy(name = if (spec.basedOn == null) spec.name + " (mine)" else spec.name)); store.applyTheme(saved.id); onClose() }
                if (original.id.startsWith("custom-")) PillButton("Delete", Icons.Rounded.Delete) { store.deleteCustomTheme(original.id); onClose() }
                Spacer(Modifier.weight(1f))
                PillButton("Apply", Icons.Rounded.Check, primary = true) {
                    if (changed) { val saved = store.saveCustomTheme(spec.copy(name = if (spec.basedOn == null && !spec.id.startsWith("custom-")) spec.name + " (mine)" else spec.name)); store.applyTheme(saved.id) }
                    else store.applyTheme(spec.id)
                    onClose()
                }
            }
        }
    }
}

fun Color.luminanceApprox(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/** Forma Icon Studio: global appearance, intensity, tint and per-app overrides, previewed live. */
@Composable
fun IconStudio(store: FormaStore, nav: FormaNav, images: WallpaperImages? = null) {
    val p = LocalPalette.current
    val apps by store.platform.apps.collectAsState()
    val prefs = store.prefs
    val preview = remember(apps) { apps.filter { !it.isSystem }.ifEmpty { apps }.take(16) }
    Box(Modifier.fillMaxSize().overlaySurface()) {
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)) {
            ScreenHeader("Icon Studio", onBack = { nav.back() })
            LazyColumn(Modifier.weight(1f).padding(horizontal = Space.s4)) {
                item {
                    Box(Modifier.fillMaxWidth().clip(shapeXl())) {
                        ThemeBackdrop(p, com.rovian.forma.design.Effects(ambientLight = false), modifier = Modifier.matchParentSize())
                        Column(Modifier.padding(Space.s4)) {
                            preview.chunked(4).forEachIndexed { r, row ->
                                Row(Modifier.fillMaxWidth().padding(vertical = Space.s2), horizontalArrangement = Arrangement.SpaceEvenly) {
                                    row.forEachIndexed { c, a -> LabeledIcon(a, store.appearanceFor(a.key), (54 * prefs.iconSize).dp, prefs.showLabels, r * 4 + c) }
                                }
                            }
                        }
                    }
                }
                item { SectionTitle("Liquid Glass") }
                item { LiquidGallery(store, preview.firstOrNull(), remember(preview, apps) { (preview + apps).distinctBy { it.key } }) }
                item { SectionTitle("Size") }
                item { IconSizeChooser(store) }
                item { SectionTitle("Appearance") }
                item {
                    Column {
                        OptionList(
                            IconAppearance.entries, store.globalAppearance, { it.label }, { it.blurb },
                            leading = { a -> preview.firstOrNull()?.let { AppIcon(it, a, 40.dp) } },
                        ) { a -> store.updatePrefs { it.copy(iconAppearance = a) } }
                        if (prefs.iconAppearance != null) PillButton("Follow the theme's choice", Icons.Rounded.Palette, modifier = Modifier.padding(top = Space.s2)) {
                            store.updatePrefs { it.copy(iconAppearance = null) }
                        }
                    }
                }
                item { SectionTitle("Material and motion") }
                item {
                    GroupCard {
                        SliderRow("Fine-tune icon size", prefs.iconSize, 0.75f..1.3f, "${(prefs.iconSize * 100).toInt()}%") { v -> store.updatePrefs { it.copy(iconSize = v) } }
                        SliderRow("Depth", prefs.iconDepth, 0f..1f) { v -> store.updatePrefs { it.copy(iconDepth = v) } }
                        SliderRow("Reflections", prefs.iconReflection, 0f..1f) { v -> store.updatePrefs { it.copy(iconReflection = v) } }
                        ToggleRow("Show app names", checked = prefs.showLabels) { v -> store.updatePrefs { it.copy(showLabels = v) } }
                    }
                }
                item { SectionTitle("Tint colour") }
                item {
                    val tints = listOf<Long?>(null, 0xFF1769FF, 0xFFA8C7FF, 0xFF36D9C6, 0xFFCA7ED8, 0xFFFF7A1A, 0xFFF5F7FA, 0xFFE76A3C)
                    // The eyedropper, as iOS's Tinted icons: a colour picked from the wallpaper itself.
                    val photoWall = images?.photo != null && prefs.wallpaper.kind != WallpaperKind.THEME
                    val picked = remember(images?.sample, p.accent, photoWall) {
                        wallpaperSwatches(images?.sample, p, photoWall).getOrNull(1)?.toArgbLong()
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.s2)) {
                        if (picked != null) item {
                            val on = prefs.iconTint == picked
                            Box(Modifier.size(44.dp).clip(CircleShape).background(Color(picked.toInt()))
                                .border(if (on) 3.dp else 1.dp, p.ink.copy(alpha = if (on) 0.9f else 0.2f), CircleShape)
                                .semantics { contentDescription = "Colour from the wallpaper" }
                                .pressable(focusShape = CircleShape) { store.updatePrefs { it.copy(iconTint = picked) } }, contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Colorize, null, tint = if (Color(picked.toInt()).luminance() > 0.5f) com.rovian.forma.design.RovianColors.Graphite else Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                        items(tints) { t ->
                            val col = t?.let { Color(it.toInt()) } ?: p.accent
                            Box(Modifier.size(44.dp).clip(CircleShape).background(col).border(if (prefs.iconTint == t) 3.dp else 1.dp, p.ink.copy(alpha = if (prefs.iconTint == t) 0.9f else 0.2f), CircleShape)
                                .semantics { contentDescription = if (t == null) "Theme accent" else "Tint colour" }
                                .pressable(focusShape = CircleShape) { store.updatePrefs { it.copy(iconTint = t) } }, contentAlignment = Alignment.Center) {
                                if (t == null) T("A", TypeScale.caption, p.accentInk)
                            }
                        }
                    }
                }
                item {
                    Row(Modifier.padding(top = Space.s6, bottom = Space.s2), verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("Per-app overrides", Modifier.weight(1f))
                        if (prefs.iconOverrides.isNotEmpty()) PillButton("Reset all") { store.updatePrefs { it.copy(iconOverrides = emptyMap()) } }
                    }
                }
                items(apps.filter { it.key !in prefs.hiddenApps }, key = { it.key }) { a ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(a, store.appearanceFor(a.key), 36.dp)
                        Spacer(Modifier.width(Space.s3))
                        T(a.label, TypeScale.callout, modifier = Modifier.width(96.dp), maxLines = 1)
                        ChoiceChips(listOf<IconAppearance?>(null) + IconAppearance.entries, prefs.iconOverrides[a.key], { it?.label ?: "Global" }, Modifier.weight(1f)) {
                            store.setOverride(a.key, it)
                        }
                    }
                }
                item { Muted("Rovian draws these icons on its own surfaces. Android's settings, share sheet and other apps keep the original icons.", TypeScale.caption, modifier = Modifier.padding(vertical = Space.s6)) }
            }
        }
    }
}

