package com.rovian.forma.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.rovian.forma.design.LocalPalette
import com.rovian.forma.design.Palette
import com.rovian.forma.design.RovianColors
import com.rovian.forma.design.Space
import com.rovian.forma.design.TypeScale
import com.rovian.forma.design.fromHls
import com.rovian.forma.design.hls
import com.rovian.forma.design.palette
import com.rovian.forma.model.ClockStyle
import com.rovian.forma.model.PhotoStyle
import com.rovian.forma.model.SavedWallpaper
import com.rovian.forma.model.ShuffleMode
import com.rovian.forma.model.WallpaperKind
import com.rovian.forma.model.WallpaperSpec
import com.rovian.forma.platform.FormaPlatform
import com.rovian.forma.state.FormaStore
import kotlinx.datetime.Clock
import kotlin.math.roundToInt

/* ---------------------------------------------------------------------------------------------
 * Wallpaper sets, the way iOS treats a Lock Screen: a saved card holding the picture, its clock
 * screen (page one of Home), its Home treatment, and the theme and Look it wears. Chosen from a
 * gallery, edited in place, optionally shuffled.
 * ------------------------------------------------------------------------------------------- */

/** Colour matrix for a photo style. Offsets are in 0..255, as Android's ColorMatrix expects. */
fun photoStyleFilter(style: PhotoStyle, p: Palette): ColorFilter? {
    val lr = 0.2126f; val lg = 0.7152f; val lb = 0.0722f
    return when (style) {
        PhotoStyle.NATURAL -> null
        PhotoStyle.MONO -> {
            val c = 1.12f; val t = (-0.5f * c + 0.5f) * 255f
            ColorFilter.colorMatrix(ColorMatrix(floatArrayOf(
                lr * c, lg * c, lb * c, 0f, t,
                lr * c, lg * c, lb * c, 0f, t,
                lr * c, lg * c, lb * c, 0f, t,
                0f, 0f, 0f, 1f, 0f,
            )))
        }
        PhotoStyle.DUOTONE -> {
            val a = hls(p.accent)
            val dark = fromHls(a[0], 0.12f, (a[2] * 0.8f).coerceAtMost(0.7f))
            val light = fromHls((a[0] + 0.08f) % 1f, 0.86f, (a[2] * 0.9f).coerceAtMost(0.8f))
            fun row(d: Float, l: Float) = floatArrayOf((l - d) * lr, (l - d) * lg, (l - d) * lb, 0f, d * 255f)
            ColorFilter.colorMatrix(ColorMatrix(row(dark.red, light.red) + row(dark.green, light.green) + row(dark.blue, light.blue) + floatArrayOf(0f, 0f, 0f, 1f, 0f)))
        }
        PhotoStyle.WASH -> {
            val tint = p.accent; val k = 0.6f; val keep = 1f - k
            fun row(tc: Float, self: Int): FloatArray {
                val r = floatArrayOf(k * tc * lr * 1.15f, k * tc * lg * 1.15f, k * tc * lb * 1.15f, 0f, 0f)
                r[self] += keep
                return r
            }
            ColorFilter.colorMatrix(ColorMatrix(row(tint.red, 0) + row(tint.green, 1) + row(tint.blue, 2) + floatArrayOf(0f, 0f, 0f, 1f, 0f)))
        }
    }
}

/** Average colour of a band of the small wallpaper sample. */
private fun bandColor(px: IntArray, w: Int, y0: Int, y1: Int): Color {
    var r = 0f; var g = 0f; var b = 0f; var n = 0
    for (y in y0 until y1) for (x in 0 until w) { val c = Color(px[y * w + x]); r += c.red; g += c.green; b += c.blue; n++ }
    return if (n == 0) Color.Gray else Color(r / n, g / n, b / n)
}

/**
 * Colours suggested from the picture, as iOS suggests clock colours: the picture's own hues made
 * vivid, and soft light versions of them. White comes first, it reads on most photos.
 */
fun wallpaperSwatches(sample: ImageBitmap?, p: Palette, photo: Boolean): List<Color> {
    val base = mutableListOf<Color>()
    if (photo && sample != null) {
        val w = sample.width; val h = sample.height
        val px = IntArray(w * h)
        try { sample.readPixels(px) } catch (_: Throwable) { return listOf(Color.White, p.accent) }
        for (band in 0 until 3) base += bandColor(px, w, band * h / 3, (band + 1) * h / 3)
        var best = Color.Gray; var bestS = -1f
        for (i in px.indices step 7) { val c = Color(px[i]); val q = hls(c); val score = q[2] * (1f - kotlin.math.abs(q[1] - 0.5f)); if (score > bestS) { bestS = score; best = c } }
        base += best
    } else {
        base += p.lights.take(3); base += p.accent
    }
    fun vivid(c: Color): Color { val q = hls(c); return fromHls(q[0], q[1].coerceIn(0.45f, 0.62f), (q[2] * 1.25f).coerceIn(0.35f, 0.9f)) }
    fun soft(c: Color): Color { val q = hls(c); return fromHls(q[0], 0.84f, (q[2] * 0.9f).coerceAtMost(0.7f)) }
    val out = mutableListOf(Color.White)
    base.forEach { out += vivid(it) }
    base.forEach { out += soft(it) }
    out += RovianColors.Graphite
    return out.distinctBy { (it.red * 20).roundToInt() * 10000 + (it.green * 20).roundToInt() * 100 + (it.blue * 20).roundToInt() }.take(9)
}

/** Where the separated subject begins, 0 to 1 from the top, read once after depth analysis. */
fun subjectTopOf(subject: ImageBitmap, platform: FormaPlatform): Float {
    val s = try { platform.downscale(subject, 48) } catch (_: Throwable) { return -1f }
    val px = IntArray(s.width * s.height)
    try { s.readPixels(px) } catch (_: Throwable) { return -1f }
    for (y in 0 until s.height) {
        var n = 0
        for (x in 0 until s.width) if ((px[y * s.width + x] ushr 24) > 128) n++
        if (n >= 2) return y.toFloat() / s.height
    }
    return -1f
}

private fun weightFor(style: ClockStyle) = when (style) {
    ClockStyle.MINIMAL -> FontWeight.Light
    ClockStyle.BOLD -> FontWeight.Black
    ClockStyle.FUTURISTIC -> FontWeight.Thin
    else -> FontWeight.SemiBold
}

/** The numerals, Solid (the chosen style) or Glass: a frosted body with a light rim and a soft lift. */
@Composable
fun ClockNumerals(text: String, spec: WallpaperSpec, sizeSp: Int, ink: Color) {
    if (!spec.clockGlass) { ClockText(text, spec.clockStyle, sizeSp, ink); return }
    val density = LocalDensity.current.density
    val base = TypeScale.display.copy(fontSize = sizeSp.sp, lineHeight = (sizeSp * 1.02f).sp, textAlign = TextAlign.Center, fontWeight = weightFor(spec.clockStyle))
    val bodyAlpha = if (ink.luminance() > 0.5f) 0.34f else 0.42f
    Box {
        Text(text, style = base, color = Color.Black.copy(alpha = 0.10f), modifier = Modifier.offset(0.dp, (sizeSp / 36f).dp))
        Text(text, style = base, color = ink.copy(alpha = bodyAlpha))
        Text(text, style = base.copy(drawStyle = Stroke(width = (sizeSp / 60f).coerceAtLeast(1f) * density)), color = Color.White.copy(alpha = 0.82f))
    }
}

/**
 * The clock screen's time: standard, adaptive (fills the sky above the subject), or compact beside
 * the date. [mini] draws it at preview scale.
 */
@Composable
fun ClockFace(spec: WallpaperSpec, autoInk: Color, mini: Boolean = false) {
    val now = rememberNow()
    val ink = spec.clockTint?.let { Color(it.toInt()) } ?: autoInk
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val unit = if (mini) maxWidth.value / 390f else 1f
        if (spec.clockCompact) {
            Row(Modifier.padding(start = (24 * unit).dp, top = maxHeight * 0.075f), verticalAlignment = Alignment.Bottom) {
                ClockNumerals(hm(now), spec, (46 * unit / fontScale).roundToInt().coerceAtLeast(10), ink)
                Spacer(Modifier.width((10 * unit).dp))
                T(dateLine(now), if (mini) TypeScale.caption else TypeScale.callout, ink.copy(alpha = 0.9f), modifier = Modifier.padding(bottom = (10 * unit).dp))
            }
        } else {
            val standard = 112f * unit
            val sizeDp = if (spec.clockFit && spec.subjectTop > spec.clockY + 0.08f) {
                // Digits are about 0.72 em tall: fill the sky above the subject and overlap it by a quarter.
                val room = (spec.subjectTop - spec.clockY) * maxHeight.value - 28f * unit
                (room / 0.72f * 1.25f).coerceIn(standard * 0.8f, standard * 2.3f)
            } else standard * spec.clockScale.coerceIn(0.7f, 2.2f)
            Column(Modifier.fillMaxWidth().offset(y = maxHeight * spec.clockY), horizontalAlignment = Alignment.CenterHorizontally) {
                T(dateLine(now), if (mini) TypeScale.caption else TypeScale.headline, ink.copy(alpha = 0.9f))
                ClockNumerals(hm(now), spec, (sizeDp / fontScale).roundToInt().coerceAtLeast(10), ink)
            }
        }
    }
}

/** A row of colour dots with an Auto choice first. [auto] is shown as the Auto dot's colour. */
@Composable
fun SwatchRow(colors: List<Color>, selected: Long?, auto: Color, onPick: (Long?) -> Unit) {
    val p = LocalPalette.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.s2), contentPadding = PaddingValues(vertical = Space.s2)) {
        item {
            val on = selected == null
            Box(Modifier.size(44.dp).clip(CircleShape).background(auto)
                .border(if (on) 3.dp else 1.dp, p.ink.copy(alpha = if (on) 0.9f else 0.2f), CircleShape)
                .semantics { contentDescription = "Automatic colour"; this.selected = on }
                .pressable(focusShape = CircleShape) { onPick(null) }, contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Colorize, null, tint = if (auto.luminance() > 0.5f) RovianColors.Graphite else Color.White, modifier = Modifier.size(18.dp))
            }
        }
        items(colors) { c ->
            val argb = c.toArgbLong()
            val on = selected == argb
            Box(Modifier.size(44.dp).clip(CircleShape).background(c)
                .border(if (on) 3.dp else 1.dp, p.ink.copy(alpha = if (on) 0.9f else 0.2f), CircleShape)
                .semantics { contentDescription = "Colour"; this.selected = on }
                .pressable(focusShape = CircleShape) { onPick(argb) })
        }
    }
}

fun Color.toArgbLong(): Long {
    val a = (alpha * 255).roundToInt(); val r = (red * 255).roundToInt(); val g = (green * 255).roundToInt(); val b = (blue * 255).roundToInt()
    return ((a.toLong() and 0xFF) shl 24) or ((r.toLong() and 0xFF) shl 16) or ((g.toLong() and 0xFF) shl 8) or (b.toLong() and 0xFF)
}

/** The colour the Colour and Gradient Home treatments use. */
fun homeColorOf(spec: WallpaperSpec, sample: ImageBitmap?, p: Palette): Color {
    spec.homeColor?.let { return Color(it.toInt()) }
    val sw = wallpaperSwatches(sample, p, spec.kind != WallpaperKind.THEME)
    val c = sw.getOrElse(1) { p.accent }
    val q = hls(c)
    return fromHls(q[0], if (p.dark) 0.22f else 0.5f, (q[2] * 0.85f).coerceIn(0.2f, 0.75f))
}

// ---- Saving, applying and shuffling sets ---------------------------------------------------

private fun newSetId(): String = "w" + Clock.System.now().toEpochMilliseconds().toString(36)

fun saveWallpaperSet(store: FormaStore, images: WallpaperImages) {
    val prefs = store.prefs
    val id = newSetId()
    val usePhoto = prefs.wallpaper.kind != WallpaperKind.THEME && images.photo != null
    if (usePhoto) images.saveSet(id)
    val name = if (usePhoto) "Photo ${prefs.wallpaperSets.count { it.hasPhoto } + 1}" else store.theme.name
    val set = SavedWallpaper(id, name, prefs.wallpaper, prefs.themeId, prefs.look, hasPhoto = usePhoto, hasSubject = usePhoto && images.subject != null)
    store.updatePrefs { it.copy(wallpaperSets = it.wallpaperSets + set, activeSetId = id) }
}

fun applyWallpaperSet(store: FormaStore, images: WallpaperImages, id: String) {
    val set = store.prefs.wallpaperSets.firstOrNull { it.id == id } ?: return
    if (set.hasPhoto) images.loadSet(set.id, set.hasSubject)
    store.updatePrefs { it.copy(wallpaper = set.spec, themeId = set.themeId, look = set.look ?: it.look, activeSetId = id) }
    store.publishTheme()
}

fun deleteWallpaperSet(store: FormaStore, images: WallpaperImages, id: String) {
    images.deleteSet(id)
    store.updatePrefs { p -> p.copy(wallpaperSets = p.wallpaperSets.filterNot { it.id == id }, activeSetId = if (p.activeSetId == id) null else p.activeSetId) }
}

/** After the picture or its subject changes, keep the active set's copy in step. */
fun syncActiveSetImages(store: FormaStore, images: WallpaperImages) {
    val id = store.prefs.activeSetId ?: return
    val usePhoto = images.photo != null
    if (usePhoto) images.saveSet(id) else images.deleteSet(id)
    store.updatePrefs { p -> p.copy(wallpaperSets = p.wallpaperSets.map { if (it.id == id) it.copy(hasPhoto = usePhoto, hasSubject = usePhoto && images.subject != null) else it }) }
}

/** Shuffles through saved sets: each wake, hourly or daily, like Photo Shuffle. */
@Composable
fun WallpaperShuffle(store: FormaStore, images: WallpaperImages) {
    val prefs = store.prefs
    LaunchedEffect(store.wake) {
        if (store.wake == 0 || prefs.shuffle == ShuffleMode.OFF || prefs.wallpaperSets.size < 2) return@LaunchedEffect
        val now = Clock.System.now().toEpochMilliseconds()
        val due = when (prefs.shuffle) {
            ShuffleMode.WAKE -> true
            ShuffleMode.HOURLY -> now - prefs.shuffleAt >= 3_600_000L
            ShuffleMode.DAILY -> now - prefs.shuffleAt >= 86_400_000L
            ShuffleMode.OFF -> false
        }
        if (!due) return@LaunchedEffect
        val sets = prefs.wallpaperSets
        val i = sets.indexOfFirst { it.id == prefs.activeSetId }
        applyWallpaperSet(store, images, sets[(i + 1).mod(sets.size)].id)
        store.updatePrefs { it.copy(shuffleAt = now) }
    }
    // A set wears a theme and a Look: changing either while it is in use updates the set too.
    LaunchedEffect(prefs.themeId, prefs.look, prefs.activeSetId) {
        val id = prefs.activeSetId ?: return@LaunchedEffect
        val set = prefs.wallpaperSets.firstOrNull { it.id == id } ?: return@LaunchedEffect
        if (set.themeId != prefs.themeId || set.look != prefs.look) {
            store.updatePrefs { p -> p.copy(wallpaperSets = p.wallpaperSets.map { if (it.id == id) it.copy(themeId = p.themeId, look = p.look) else it }) }
        }
    }
}

/** The gallery: one card per saved set, tap to wear it, and a card to save the current wallpaper. */
@Composable
fun WallpaperGallery(store: FormaStore, images: WallpaperImages) {
    val p = LocalPalette.current
    val prefs = store.prefs
    val now = rememberNow()
    val shape = RoundedCornerShape(22.dp)
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Space.s3), contentPadding = PaddingValues(vertical = Space.s2)) {
        items(prefs.wallpaperSets, key = { it.id }) { set ->
            val on = set.id == prefs.activeSetId
            val thumb = remember(set.id, set.hasPhoto, prefs.wallpaperSets.size) { if (set.hasPhoto) images.thumb(set.id) else null }
            val theme = store.allThemes.firstOrNull { it.id == set.themeId } ?: store.theme
            val tp = remember(theme) { theme.palette() }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.width(88.dp).height(184.dp).clip(shape)
                        .border(if (on) 3.dp else 1.dp, if (on) p.accent else p.ink.copy(alpha = 0.16f), shape)
                        .semantics { contentDescription = set.name + if (on) ", in use" else ""; selected = on }
                        .pressable(focusShape = shape) { if (!on) applyWallpaperSet(store, images, set.id) },
                ) {
                    if (thumb != null) Image(thumb, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize(), colorFilter = photoStyleFilter(set.spec.photoStyle, tp))
                    else Canvas(Modifier.fillMaxSize()) { drawThemeLight(tp, 0f) }
                    val ink = if (thumb == null) (if (tp.dark) Color.White else tp.ink) else Color.White
                    Text(hm(now), Modifier.fillMaxWidth().padding(top = 18.dp), style = TypeScale.display.copy(fontSize = 24.sp, lineHeight = 26.sp, textAlign = TextAlign.Center, fontWeight = weightFor(set.spec.clockStyle)), color = (set.spec.clockTint?.let { Color(it.toInt()) } ?: ink))
                }
                Spacer(Modifier.height(6.dp))
                T(set.name, TypeScale.caption, if (on) p.ink else p.inkMuted, maxLines = 1, weight = if (on) FontWeight.SemiBold else null)
            }
        }
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.width(88.dp).height(184.dp).clip(shape)
                        .drawBehind {
                            drawRoundRect(p.ink.copy(alpha = 0.35f), cornerRadius = CornerRadius(22.dp.toPx()),
                                style = Stroke(width = 1.5f.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 6.dp.toPx()))))
                        }
                        .semantics { contentDescription = "Save the current wallpaper as a new set" }
                        .pressable(focusShape = shape) { saveWallpaperSet(store, images) },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.Add, null, tint = p.ink, modifier = Modifier.size(28.dp)) }
                Spacer(Modifier.height(6.dp))
                T("Save current", TypeScale.caption, p.inkMuted, maxLines = 1)
            }
        }
    }
}

/** A tiny Home page for previews: glass tiles where icons sit, so legibility can be judged. */
@Composable
fun MiniHomeTiles(modifier: Modifier = Modifier) {
    val p = LocalPalette.current
    BoxWithConstraints(modifier.fillMaxSize()) {
        val cell = maxWidth / 5.2f
        Column(Modifier.fillMaxWidth().padding(top = maxHeight * 0.12f), verticalArrangement = Arrangement.spacedBy(cell * 0.45f), horizontalAlignment = Alignment.CenterHorizontally) {
            repeat(4) {
                Row(horizontalArrangement = Arrangement.spacedBy(cell * 0.3f)) {
                    repeat(4) { Box(Modifier.size(cell).clip(RoundedCornerShape(cell * 0.28f)).background(Color.White.copy(alpha = if (p.dark) 0.16f else 0.55f)).border(1.dp, Color.White.copy(alpha = 0.35f), RoundedCornerShape(cell * 0.28f))) }
                }
            }
        }
        Box(Modifier.align(Alignment.BottomCenter).padding(bottom = maxHeight * 0.03f).fillMaxWidth(0.88f).height(cell * 1.3f)
            .clip(RoundedCornerShape(cell * 0.5f)).background(Color.White.copy(alpha = if (p.dark) 0.12f else 0.4f)))
    }
}
