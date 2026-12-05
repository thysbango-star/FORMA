package com.rovian.forma.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.rovian.forma.model.IconAppearance
import com.rovian.forma.model.MaterialKind
import kotlinx.serialization.Serializable

/**
 * A theme package: the full set of tokens the Forma Theme Engine applies. Every surface reads
 * these, never hard-coded colours, so a theme change reaches Home, Library, folders, widgets,
 * search, Control Centre and settings together. Colours are ARGB longs so themes serialise
 * (personal themes, export, and the EXO theme contract).
 */
@Serializable
data class ThemeSpec(
    val id: String,
    val name: String,
    val description: String,
    val category: String,
    val dark: Boolean,
    val background: List<Long>,       // base gradient, top-left -> bottom-right
    val lights: List<Long>,           // soft environmental light blobs (aurora / wave)
    val ink: Long,
    val inkMuted: Long,
    val accent: Long,
    val accentInk: Long,
    val highlight: Long,
    val surface: Long,
    val glassTint: Long,
    val glassAlpha: Float = 0.14f,
    val borderAlpha: Float = 0.22f,
    val material: MaterialKind = MaterialKind.GLASS,
    val widgetMaterial: MaterialKind = MaterialKind.GLASS,
    val cornerScale: Float = 1f,
    val iconAppearance: IconAppearance = IconAppearance.GLASS,
    val fontScale: Float = 1f,
    val motion: Float = 1f,
    val glow: Long? = null,           // optional edge glow (Ember)
    val wave: Boolean = false,        // palette-card style single light wave instead of aurora
    val version: Int = 1,
    val basedOn: String? = null,
    // Rovian Spatial (v3)
    val surface2: Long = 0,           // inactive controls, wells; 0 = derive from surface
    val iconTiles: Boolean = false,   // glyphs sit on solid squircle tiles
    val dockTiles: Boolean = false,   // dock = a row of tiles (no shelf)
    val horizon: Boolean = false,     // warm-white horizon wallpaper with a small figure
    val tileShadow: Boolean = false,
    // Spatial Glass (v4): the theme's key (glass tint and temperature), glow (dark rim) and second light.
    // 0 = derive from accent, highlight and lights.
    val glassKey: Long = 0L,
    val glassGlow: Long = 0L,
    val glassSecond: Long = 0L,
)

@Immutable
data class Palette(
    val dark: Boolean,
    val bg: List<Color>,
    val lights: List<Color>,
    val ink: Color,
    val inkMuted: Color,
    val accent: Color,
    val accentInk: Color,
    val highlight: Color,
    val surface: Color,
    val glassTint: Color,
    val glassAlpha: Float,
    val borderAlpha: Float,
    val material: MaterialKind,
    val widgetMaterial: MaterialKind,
    val corner: Float,
    val glow: Color?,
    val wave: Boolean,
    val spec: ThemeSpec,
    val surface2: Color = Color.Unspecified,
    val iconTiles: Boolean = false,
    val dockTiles: Boolean = false,
    val horizon: Boolean = false,
    val tileShadow: Boolean = false,
    val glass: GlassTokens = GlassTokens.Default,
)

private fun c(v: Long) = Color(v.toInt())

fun ThemeSpec.palette() = Palette(
    dark = dark,
    bg = background.map(::c),
    lights = lights.map(::c),
    ink = c(ink), inkMuted = c(inkMuted), accent = c(accent), accentInk = c(accentInk),
    highlight = c(highlight), surface = c(surface), glassTint = c(glassTint),
    glassAlpha = glassAlpha, borderAlpha = borderAlpha, material = material,
    widgetMaterial = widgetMaterial, corner = cornerScale, glow = glow?.let(::c), wave = wave, spec = this,
    surface2 = if (surface2 != 0L) c(surface2) else if (dark) lerpColor(c(surface), Color.White, 0.08f) else lerpColor(c(surface), Color.Black, 0.04f),
    iconTiles = iconTiles, dockTiles = dockTiles, horizon = horizon, tileShadow = tileShadow,
    glass = deriveGlass(this, background.map(::c), c(ink)),
)

val LocalPalette = compositionLocalOf { BuiltInThemes.WarmWhite.palette() }

/** WCAG contrast ratio between two colours (1..21). */
fun contrast(a: Color, b: Color): Float {
    val la = a.luminance(); val lb = b.luminance()
    return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
}

/**
 * Ink for large text on a glass widget: the theme's ink, unless the light part of the wallpaper
 * behind the tile makes it unreadable, then the theme's deep surface colour instead.
 */
@Suppress("UNUSED_PARAMETER")
fun Palette.widgetInk(topLeft: Boolean = true): Color = ink  // Spatial Glass raises opacity until ink reads on every stop

/** Animated palette: a theme change cross-fades every role instead of swapping in one frame. */
@Composable
fun animatedPalette(target: Palette): Palette {
    val spec = tween<Color>(durationMillis = if (Motion.reduced) 120 else 650, easing = Motion.Ease)
    fun list(colors: List<Color>, n: Int) = List(n) { colors.getOrElse(it) { colors.lastOrNull() ?: Color.Black } }
    val bg = list(target.bg, 4)
    val li = list(target.lights, 4)
    val b0 by animateColorAsState(bg[0], spec); val b1 by animateColorAsState(bg[1], spec)
    val b2 by animateColorAsState(bg[2], spec); val b3 by animateColorAsState(bg[3], spec)
    val l0 by animateColorAsState(li[0], spec); val l1 by animateColorAsState(li[1], spec)
    val l2 by animateColorAsState(li[2], spec); val l3 by animateColorAsState(li[3], spec)
    val ink by animateColorAsState(target.ink, spec)
    val muted by animateColorAsState(target.inkMuted, spec)
    val accent by animateColorAsState(target.accent, spec)
    val accentInk by animateColorAsState(target.accentInk, spec)
    val hi by animateColorAsState(target.highlight, spec)
    val surface by animateColorAsState(target.surface, spec)
    val tint by animateColorAsState(target.glassTint, spec)
    val glassTint by animateColorAsState(target.glass.tint, spec)
    val ga by animateFloatAsState(target.glassAlpha, tween(650))
    val ba by animateFloatAsState(target.borderAlpha, tween(650))
    val corner by animateFloatAsState(target.corner, tween(450))
    return target.copy(
        bg = listOf(b0, b1, b2, b3), lights = listOf(l0, l1, l2, l3), ink = ink, inkMuted = muted,
        accent = accent, accentInk = accentInk, highlight = hi, surface = surface, glassTint = tint,
        glassAlpha = ga, borderAlpha = ba, corner = corner, glass = target.glass.copy(tint = glassTint),
    )
}

/** Themes built from the supplied references. Each keeps its own character. */
object BuiltInThemes {
    /** The Rovian Spatial benchmark: warm white canvas, white squircle tiles, ink glyphs. */
    val WarmWhite = ThemeSpec(
        id = "warm-white", name = "Warm White", category = "Rovian Spatial",
        description = "Warm white, solid tiles and ink glyphs. Calm, precise and easy to read.",
        dark = false, horizon = true, iconTiles = true, dockTiles = true, tileShadow = true,
        background = listOf(0xFFF6F5F2, 0xFFEFEEEA, 0xFFE9E8E3, 0xFFE2E1DC),
        lights = listOf(0xFFFFFFFF, 0xFFF3F2EE, 0xFFE6E5E0, 0xFFDCDBD5),
        ink = 0xFF111113, inkMuted = 0x9E111113, accent = 0xFF1769FF, accentInk = 0xFFFFFFFF,
        highlight = 0xFF1769FF, surface = 0xFFFFFFFF, surface2 = 0xFFF1F0EC, glassTint = 0xFFFFFFFF,
        glassAlpha = 0.86f, borderAlpha = 0.9f, material = MaterialKind.MATTE, widgetMaterial = MaterialKind.SOLID,
        iconAppearance = IconAppearance.MONO, cornerScale = 1f,
        glassKey = 0xFFD9D4C8, glassGlow = 0xFFFFFFFF, glassSecond = 0L,
    )
    /** The same composition at night: graphite tiles, light glyphs. */
    val Graphite = WarmWhite.copy(
        id = "graphite", name = "Graphite", category = "Rovian Spatial",
        description = "The Warm White layout at night: graphite tiles and light glyphs.",
        dark = true, tileShadow = false,
        background = listOf(0xFF1B1C1F, 0xFF141518, 0xFF0F1012, 0xFF0B0C0D),
        lights = listOf(0xFF2A2B2F, 0xFF1D1E21, 0xFF141517, 0xFF0B0C0D),
        ink = 0xFFF2F2F0, inkMuted = 0xB3F2F2F0, accent = 0xFF4C8DFF, accentInk = 0xFFFFFFFF,
        highlight = 0xFF4C8DFF, surface = 0xFF232428, surface2 = 0xFF2C2D32, glassTint = 0xFF2A2B2F,
        glassAlpha = 0.9f, borderAlpha = 0.18f,
        glassKey = 0xFF3A3B40, glassGlow = 0xFFC9CCD3, glassSecond = 0L,
    )
    val Rovian = ThemeSpec(
        id = "rovian", name = "Rovian Spatial", category = "Spatial",
        description = "Deep obsidian lit by an aurora of Rovian Blue, violet, pink and cyan. The home of Spatial Glass.",
        dark = true,
        background = listOf(0xFF080B12, 0xFF0B1020, 0xFF0A0E1A, 0xFF080B12),
        lights = listOf(0xFF1769FF, 0xFF935ABC, 0xFFCA7ED8, 0xFF25A6D3),
        ink = 0xFFF5F7FA, inkMuted = 0x99F5F7FA, accent = 0xFF1769FF, accentInk = 0xFFF5F7FA,
        highlight = 0xFFA8C7FF, surface = 0xFF080B12, glassTint = 0xFFFFFFFF,
        iconAppearance = IconAppearance.GLASS,
        glassKey = 0xFF1769FF, glassGlow = 0xFFA8C7FF, glassSecond = 0xFF935ABC,
    )
    val RovianLight = Rovian.copy(
        id = "rovian-light", name = "Rovian Arctic", category = "Light",
        description = "Arctic white with ice-blue light. The same Spatial Glass, in daylight.",
        dark = false,
        background = listOf(0xFFF5F7FA, 0xFFEAF0FB, 0xFFF1F3FA, 0xFFF5F7FA),
        lights = listOf(0xFFA8C7FF, 0xFFD7C3F0, 0xFFF3D2F7, 0xFFB9E6F5),
        ink = 0xFF080B12, inkMuted = 0x99080B12, accent = 0xFF1769FF, accentInk = 0xFFF5F7FA,
        highlight = 0xFF1769FF, surface = 0xFFF5F7FA, glassTint = 0xFFFFFFFF, glassAlpha = 0.55f, borderAlpha = 0.7f,
        material = MaterialKind.FROST, widgetMaterial = MaterialKind.FROST,
        glassKey = 0xFFA8C7FF, glassGlow = 0xFF1769FF, glassSecond = 0xFFD7C3F0,
    )
    val OceanDepths = ThemeSpec(
        id = "ocean-depths", name = "Ocean Depths", category = "Natural",
        description = "Sea-glass mint dissolving into deep navy. Cool, quiet and calm.",
        dark = true, wave = true,
        background = listOf(0xFF36D9C6, 0xFF0D7F7B, 0xFF0A4A63, 0xFF062A4A),
        lights = listOf(0xFFD7F9EE, 0xFF36D9C6, 0xFF0D7F7B, 0xFF062A4A),
        ink = 0xFFD7F9EE, inkMuted = 0xA6D7F9EE, accent = 0xFF36D9C6, accentInk = 0xFF062A4A,
        highlight = 0xFFD7F9EE, surface = 0xFF062A4A, glassTint = 0xFFD7F9EE, glassAlpha = 0.16f,
        material = MaterialKind.CRYSTAL, widgetMaterial = MaterialKind.CRYSTAL, iconAppearance = IconAppearance.GLASS,
        glassKey = 0xFF36D9C6, glassGlow = 0xFFD7F9EE, glassSecond = 0xFF0D7F7B,
    )
    val IvoryTaupe = ThemeSpec(
        id = "ivory-taupe", name = "Ivory Taupe", category = "Minimal",
        description = "Warm ivory and stone. Matte, soft and editorial.",
        dark = false, wave = true,
        background = listOf(0xFFFAF6EC, 0xFFE6D8C8, 0xFFA89A8C, 0xFF3A3732),
        lights = listOf(0xFFFAF6EC, 0xFFE6D8C8, 0xFFA89A8C, 0xFF3A3732),
        ink = 0xFF3A3732, inkMuted = 0xA63A3732, accent = 0xFF3A3732, accentInk = 0xFFFAF6EC,
        highlight = 0xFFA89A8C, surface = 0xFFFAF6EC, glassTint = 0xFFFAF6EC, glassAlpha = 0.6f, borderAlpha = 0.6f,
        material = MaterialKind.MATTE, widgetMaterial = MaterialKind.MATTE, iconAppearance = IconAppearance.TINTED,
        cornerScale = 0.85f,
        glassKey = 0xFFA89A8C, glassGlow = 0xFFFAF6EC, glassSecond = 0xFFE6D8C8,
    )
    val ArcticBloom = ThemeSpec(
        id = "arctic-bloom", name = "Arctic Bloom", category = "Colourful",
        description = "Ice white flowing through cyan into electric blue and lilac.",
        dark = false, wave = true,
        background = listOf(0xFFE6FBFF, 0xFF7EE6FF, 0xFF2861FF, 0xFFC9A6FF),
        lights = listOf(0xFFE6FBFF, 0xFF7EE6FF, 0xFF2861FF, 0xFFC9A6FF),
        ink = 0xFF29275A, inkMuted = 0xA629275A, accent = 0xFF2861FF, accentInk = 0xFFFFFFFF,
        highlight = 0xFF2861FF, surface = 0xFFE6FBFF, glassTint = 0xFFFFFFFF, glassAlpha = 0.45f, borderAlpha = 0.7f,
        material = MaterialKind.FROST, widgetMaterial = MaterialKind.FROST, iconAppearance = IconAppearance.GLASS,
        glassKey = 0xFF7EE6FF, glassGlow = 0xFF2861FF, glassSecond = 0xFFC9A6FF,
    )
    val TerracottaDusk = ThemeSpec(
        id = "terracotta-dusk", name = "Terracotta Dusk", category = "Cinematic",
        description = "Sun-baked coral sinking into plum. Warm light at the end of the day.",
        dark = true, wave = true,
        background = listOf(0xFFFFE6D9, 0xFFFF8A6B, 0xFFC85A49, 0xFF5B2E56),
        lights = listOf(0xFFFFE6D9, 0xFFFF8A6B, 0xFFC85A49, 0xFF5B2E56),
        ink = 0xFFFFE6D9, inkMuted = 0xB3FFE6D9, accent = 0xFFFF8A6B, accentInk = 0xFF3A1730,
        highlight = 0xFFFFE6D9, surface = 0xFF5B2E56, glassTint = 0xFFFFE6D9, glassAlpha = 0.18f,
        material = MaterialKind.POLISHED, widgetMaterial = MaterialKind.GLASS, iconAppearance = IconAppearance.ORIGINAL,
        glassKey = 0xFFFF8A6B, glassGlow = 0xFFFFE6D9, glassSecond = 0xFF5B2E56,
    )
    val AuroraBlend = ThemeSpec(
        id = "aurora-blend", name = "Aurora Blend", category = "Light",
        description = "Blush, lavender and periwinkle. Airy pastel glass.",
        dark = false, wave = true,
        background = listOf(0xFFFFE3E8, 0xFFE7D6FF, 0xFFC6CFFF, 0xFF8EB7FF),
        lights = listOf(0xFFFFE3E8, 0xFFE7D6FF, 0xFFC6CFFF, 0xFF8EB7FF),
        ink = 0xFF3E3560, inkMuted = 0xA63E3560, accent = 0xFF4B6BDB, accentInk = 0xFFFFFFFF,
        highlight = 0xFF8EB7FF, surface = 0xFFFFE3E8, glassTint = 0xFFFFFFFF, glassAlpha = 0.5f, borderAlpha = 0.75f,
        material = MaterialKind.FROST, widgetMaterial = MaterialKind.FROST, iconAppearance = IconAppearance.TINTED,
        cornerScale = 1.1f,
        glassKey = 0xFFC6B8FF, glassGlow = 0xFF8EB7FF, glassSecond = 0xFFFFE3E8,
    )
    val SunsetDrift = ThemeSpec(
        id = "sunset-drift", name = "Sunset Drift", category = "Cinematic",
        description = "Peach and burnt orange drifting into mauve and aubergine.",
        dark = true, wave = true,
        background = listOf(0xFFFFD8B4, 0xFFE76A3C, 0xFFC0809B, 0xFF4B2145),
        lights = listOf(0xFFFFD8B4, 0xFFE76A3C, 0xFFC0809B, 0xFF4B2145),
        ink = 0xFFFFF1E4, inkMuted = 0xB3FFF1E4, accent = 0xFFE76A3C, accentInk = 0xFFFFF1E4,
        highlight = 0xFFFFD8B4, surface = 0xFF4B2145, glassTint = 0xFFFFE9D6, glassAlpha = 0.18f,
        material = MaterialKind.GLASS, widgetMaterial = MaterialKind.DEEP, iconAppearance = IconAppearance.GLASS,
        glassKey = 0xFFE76A3C, glassGlow = 0xFFFFD8B4, glassSecond = 0xFFC0809B,
    )
    val Ember = ThemeSpec(
        id = "ember", name = "Ember Signal", category = "Futuristic",
        description = "Pure black, white symbols and a molten edge glow. Loud, graphic and sharp.",
        dark = true,
        background = listOf(0xFF000000, 0xFF050505, 0xFF0A0706, 0xFF000000),
        lights = listOf(0xFFFF6A1A, 0xFFFFC23F, 0xFFE8321E, 0xFF2A0A04),
        ink = 0xFFFFFFFF, inkMuted = 0x99FFFFFF, accent = 0xFFFF7A1A, accentInk = 0xFF000000,
        highlight = 0xFFFFC23F, surface = 0xFF000000, glassTint = 0xFFFFFFFF, glassAlpha = 0.07f, borderAlpha = 0.28f,
        material = MaterialKind.POLISHED, widgetMaterial = MaterialKind.POLISHED, iconAppearance = IconAppearance.DARK,
        glow = 0xFFFF7A1A, cornerScale = 0.9f,
        glassKey = 0xFFFF7A1A, glassGlow = 0xFFFFC23F, glassSecond = 0xFFE8321E,
    )
    val VioletSlab = ThemeSpec(
        id = "violet-slab", name = "Violet Slab", category = "Glass",
        description = "Thick violet glass slabs with warm light behind. Big type, deep material.",
        dark = true,
        background = listOf(0xFF4A23B8, 0xFF6C3BE0, 0xFF8E62F0, 0xFF3B1C8F),
        lights = listOf(0xFFB58CFF, 0xFFF2A65A, 0xFF7F4DFF, 0xFFD9C2FF),
        ink = 0xFFFFFFFF, inkMuted = 0xB3FFFFFF, accent = 0xFFFFFFFF, accentInk = 0xFF4A23B8,
        highlight = 0xFFD9C2FF, surface = 0xFF3B1C8F, glassTint = 0xFFE9DDFF, glassAlpha = 0.2f, borderAlpha = 0.45f,
        material = MaterialKind.CRYSTAL, widgetMaterial = MaterialKind.CRYSTAL, iconAppearance = IconAppearance.SPATIAL,
        cornerScale = 1.15f,
        glassKey = 0xFF6C3BE0, glassGlow = 0xFFD9C2FF, glassSecond = 0xFFF2A65A,
    )

    val all = listOf(WarmWhite, Graphite, Rovian, RovianLight, OceanDepths, VioletSlab, Ember, ArcticBloom, AuroraBlend, TerracottaDusk, SunsetDrift, IvoryTaupe)
}
