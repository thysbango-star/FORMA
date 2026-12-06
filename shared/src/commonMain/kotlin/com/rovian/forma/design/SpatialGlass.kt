package com.rovian.forma.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.rovian.forma.model.Look
import kotlin.math.max
import kotlin.math.min

/**
 * Rovian Spatial Glass: five materials plus Solid. A surface asks for a role, never a colour or an
 * opacity; the active theme and look decide how the role looks. Glass is for what floats.
 */
enum class GlassRole {
    /** Important floating surfaces that hold text: Control Centre panels, notifications, dialogs, sheets. */
    PRIMARY,
    /** Panels that sit straight on the wallpaper: widgets, folders, information panels. */
    SECONDARY,
    /** Floating controls that hold words: search label, menus, popovers, the edit bar. */
    SPATIAL,
    /** Floating controls that hold only icons: the dock shelf. */
    SPATIAL_ICONS,
    /** Full-screen surfaces that need clarity: Settings, studios, the drawer, Control Centre's backdrop. */
    FROSTED,
    /** Content: rows, wells, buttons and anything inside glass. */
    SOLID,
}

/**
 * Every value one theme in one look needs to draw its glass. Worked out once per theme, look or
 * wallpaper change (never per frame), with opacity raised until text reaches its contrast floor.
 */
@Immutable
data class GlassTokens(
    val tint: Color,
    val rimTop: Color,
    val rimBottom: Color,
    val lens: Color,
    val edge: Color,
    val reflection: Color,
    val ambient: Color,
    val shadow: Color,
    val shadowY: Float,
    val shadowBlur: Float,
    val saturation: Float,
    val primary: Float,
    val secondary: Float,
    val spatial: Float,
    val spatialIcons: Float,
    val frosted: Float,
) {
    /**
     * The Liquid Glass slider (iOS 27): -1 is clearer, +1 is more tinted. Panels that carry text
     * never drop below 0.5, so the contrast floor worked out for the theme still mostly holds;
     * spatial layers only ever get more solid.
     */
    fun shifted(level: Float): GlassTokens {
        val l = level.coerceIn(-1f, 1f)
        if (l == 0f) return this
        val d = if (l > 0f) 0.16f * l else 0.12f * l
        fun text(v: Float) = (v + d).coerceIn(0.5f, 0.97f)
        val up = 0.16f * l.coerceAtLeast(0f)
        return copy(
            primary = text(primary), secondary = text(secondary), frosted = text(frosted),
            spatial = (spatial + up).coerceAtMost(0.95f), spatialIcons = (spatialIcons + up).coerceAtMost(0.95f),
        )
    }

    fun opacity(role: GlassRole): Float = when (role) {
        GlassRole.PRIMARY -> primary
        GlassRole.SECONDARY -> secondary
        GlassRole.SPATIAL -> spatial
        GlassRole.SPATIAL_ICONS -> spatialIcons
        GlassRole.FROSTED -> frosted
        GlassRole.SOLID -> 1f
    }

    companion object {
        val Default = GlassTokens(
            tint = Color(0xFFF7F7F6), rimTop = Color.White.copy(alpha = 0.9f), rimBottom = Color.White.copy(alpha = 0.32f),
            lens = Color.White.copy(alpha = 0.3f), edge = Color(0x1A514F48), reflection = Color.White.copy(alpha = 0.45f),
            ambient = Color(0x1FD9D4C8), shadow = Color(0x1A3B3833), shadowY = 10f, shadowBlur = 30f, saturation = 1.8f,
            primary = 0.72f, secondary = 0.82f, spatial = 0.60f, spatialIcons = 0.60f, frosted = 0.90f,
        )
    }
}

// --- colour helpers (HLS, as Python's colorsys, so the numbers match the proposal's token script) ---

internal fun hls(c: Color): FloatArray {
    val r = c.red; val g = c.green; val b = c.blue
    val mx = max(r, max(g, b)); val mn = min(r, min(g, b))
    val l = (mx + mn) / 2f
    if (mx == mn) return floatArrayOf(0f, l, 0f)
    val d = mx - mn
    val s = if (l <= 0.5f) d / (mx + mn) else d / (2f - mx - mn)
    val rc = (mx - r) / d; val gc = (mx - g) / d; val bc = (mx - b) / d
    val h = when (mx) { r -> bc - gc; g -> 2f + rc - bc; else -> 4f + gc - rc }
    return floatArrayOf(((h / 6f) % 1f + 1f) % 1f, l, s)
}

internal fun fromHls(h: Float, l: Float, s: Float, alpha: Float = 1f): Color {
    if (s == 0f) return Color(l, l, l, alpha)
    val m2 = if (l <= 0.5f) l * (1f + s) else l + s - l * s
    val m1 = 2f * l - m2
    fun v(hue0: Float): Float {
        val hue = (hue0 % 1f + 1f) % 1f
        return when {
            hue < 1f / 6f -> m1 + (m2 - m1) * hue * 6f
            hue < 0.5f -> m2
            hue < 2f / 3f -> m1 + (m2 - m1) * (2f / 3f - hue) * 6f
            else -> m1
        }
    }
    return Color(v(h + 1f / 3f).coerceIn(0f, 1f), v(h).coerceIn(0f, 1f), v(h - 1f / 3f).coerceIn(0f, 1f), alpha)
}

private fun col(v: Long) = Color(v.toInt())
private fun Color.argb(): Long = toArgb().toLong() and 0xFFFFFFFFL

fun ThemeSpec.keyColor(): Color = if (glassKey != 0L) col(glassKey) else col(accent)
fun ThemeSpec.glowColor(): Color = if (glassGlow != 0L) col(glassGlow) else col(highlight)

/**
 * The glass for one theme in one look: frosted white with a whisper of the theme in the light
 * look, smoked glass with a hint of it in the dark. The theme shows in the rim, the glow and the
 * wallpaper, never as a coloured slab.
 */
fun deriveGlass(spec: ThemeSpec, bg: List<Color>, ink: Color): GlassTokens {
    val key = spec.keyColor()
    val (h, _, s0) = hls(key)
    val s = min(s0, 1f)
    val neutral = s < 0.12f
    val stops = bg.ifEmpty { listOf(Color.White) }
    fun floor(start: Float, tint: Color, need: Float): Float {
        var a = start
        fun worst(x: Float) = stops.minOf { contrast(ink, lerpColor(it, tint, x)) }
        // A small margin above the floor keeps rounding and screen variance from landing on the line.
        while (worst(a) < need + 0.05f && a < 0.98f) a = (a + 0.02f).coerceAtMost(0.98f)
        return a
    }
    return if (!spec.dark) {
        val tint = fromHls(h, if (neutral) 0.975f else 0.968f, if (neutral) 0.05f else min(s, 0.8f) * 0.30f)
        GlassTokens(
            tint = tint,
            rimTop = Color.White.copy(alpha = 0.90f), rimBottom = Color.White.copy(alpha = 0.32f),
            lens = Color.White.copy(alpha = 0.30f),
            edge = fromHls(h, 0.30f, min(s, 0.6f) * 0.35f, 0.10f),
            reflection = Color.White.copy(alpha = 0.45f),
            ambient = key.copy(alpha = 0.12f),
            shadow = fromHls(h, 0.22f, min(s, 0.5f) * 0.3f, 0.10f), shadowY = 10f, shadowBlur = 30f,
            saturation = 1.8f,
            primary = floor(0.72f, tint, 4.5f), secondary = floor(0.82f, tint, 4.5f),
            spatial = floor(0.60f, tint, 4.5f), spatialIcons = floor(0.60f, tint, 3f), frosted = floor(0.90f, tint, 4.5f),
        )
    } else {
        val tint = fromHls(h, if (neutral) 0.16f else 0.165f, if (neutral) 0.03f else min(s, 0.7f) * 0.24f)
        GlassTokens(
            tint = tint,
            rimTop = Color.White.copy(alpha = 0.18f), rimBottom = Color.White.copy(alpha = 0.05f),
            lens = Color.White.copy(alpha = 0.04f),
            edge = spec.glowColor().copy(alpha = 0.20f),
            reflection = Color.White.copy(alpha = 0.07f),
            ambient = key.copy(alpha = 0.18f),
            shadow = Color.Black.copy(alpha = 0.36f), shadowY = 12f, shadowBlur = 32f,
            saturation = 1.4f,
            primary = floor(0.66f, tint, 4.5f), secondary = floor(0.78f, tint, 4.5f),
            spatial = floor(0.56f, tint, 4.5f), spatialIcons = floor(0.56f, tint, 3f), frosted = floor(0.88f, tint, 4.5f),
        )
    }
}

/** The four background stops in the other look: same hues, same light-to-dark order, compressed into a band. */
private fun counterpart(stops: List<Long>, keyH: Float, neutral: Boolean, lo: Float, span: Float, sat: Float): List<Long> {
    val hl = stops.map { hls(col(it)) }
    val ls = hl.map { it[1] }
    val mn = ls.minOrNull() ?: 0f; val mx = ls.maxOrNull() ?: 1f
    return hl.map { (h0, l, s0) ->
        val r = if (mx - mn < 0.02f) 0.5f else (l - mn) / (mx - mn)
        var hh = h0; var ss = s0
        if (ss < 0.08f || l < 0.03f || l > 0.97f) { hh = keyH; ss = if (neutral) 0f else 0.12f }
        fromHls(hh, lo + span * r, min(ss, 0.7f) * sat).argb()
    }
}

/** Moves an accent until it reaches 3:1 against every background stop. */
private fun fitAccent(a: Color, bgs: List<Color>, dark: Boolean): Color {
    val (h, l0, s) = hls(a)
    var l = l0; var c = a
    repeat(14) {
        if (bgs.all { contrast(c, it) >= 3f }) return c
        l = if (dark) min(l + 0.05f, 0.95f) else max(l - 0.05f, 0.05f)
        c = fromHls(h, l, s)
    }
    return c
}

/**
 * The theme in the other look, derived from its own colours so it still reads as itself.
 * Returns the theme unchanged when it is already in [wantDark].
 */
fun ThemeSpec.withLook(wantDark: Boolean): ThemeSpec {
    if (dark == wantDark) return this
    val key = keyColor()
    val (h, _, s0) = hls(key)
    val s = min(s0, 1f)
    val neutral = s < 0.12f
    val bg = if (wantDark) counterpart(background, h, neutral, 0.06f, 0.10f, 0.5f) else counterpart(background, h, neutral, 0.89f, 0.08f, 0.55f)
    val li = if (wantDark) counterpart(lights, h, neutral, 0.22f, 0.16f, 0.55f) else counterpart(lights, h, neutral, 0.80f, 0.10f, 0.6f)
    val bgC = bg.map(::col)
    val newInk = if (wantDark) fromHls(h, 0.95f, min(s, 0.5f) * 0.25f) else fromHls(h, 0.13f, min(s, 0.5f) * 0.45f)
    val acc = fitAccent(col(accent), bgC, wantDark)
    val accInk = if (contrast(Color.White, acc) >= contrast(Color(0xFF111113), acc)) Color.White else Color(0xFF111113)
    val surf = if (wantDark) lerpColor(bgC[bgC.size / 2], Color.White, 0.05f) else lerpColor(bgC.first(), Color.White, 0.6f)
    val tint = if (wantDark) fromHls(h, 0.165f, if (neutral) 0.03f else min(s, 0.7f) * 0.24f) else fromHls(h, 0.968f, if (neutral) 0.05f else min(s, 0.8f) * 0.30f)
    return copy(
        dark = wantDark, background = bg, lights = li,
        ink = newInk.argb(), inkMuted = newInk.copy(alpha = 0.65f).argb(),
        accent = acc.argb(), accentInk = accInk.argb(), highlight = acc.argb(),
        surface = surf.argb(), surface2 = 0L, glassTint = tint.argb(),
        glassAlpha = if (wantDark) 0.16f else 0.55f, borderAlpha = if (wantDark) 0.22f else 0.6f,
        tileShadow = if (wantDark) false else tileShadow,
    )
}

/**
 * The theme as the person's Look setting shows it. Under Follow the phone, Warm White hands over
 * to Graphite (and back), its established partner, rather than to a derived look.
 */
fun ThemeSpec.resolve(look: Look, systemDark: Boolean): ThemeSpec = when (look) {
    Look.NATIVE -> this
    Look.LIGHT -> withLook(false)
    Look.DARK -> withLook(true)
    Look.SYSTEM -> when {
        dark == systemDark -> this
        id == BuiltInThemes.WarmWhite.id && systemDark -> BuiltInThemes.Graphite
        id == BuiltInThemes.Graphite.id && !systemDark -> BuiltInThemes.WarmWhite
        else -> withLook(systemDark)
    }
}

/** A line per theme and look with each material's opacity and lowest contrast; used by the CI contrast check. */
fun glassReport(): String = buildString {
    for (t in BuiltInThemes.all) for (wantDark in listOf(false, true)) {
        val spec = t.withLook(wantDark)
        val p = spec.palette()
        val g = p.glass
        fun worst(a: Float) = p.bg.minOf { contrast(p.ink, lerpColor(it, g.tint, a)) }
        val rows = listOf(
            Triple("primary", g.primary, 4.5f), Triple("secondary", g.secondary, 4.5f), Triple("spatial", g.spatial, 4.5f),
            Triple("spatialIcons", g.spatialIcons, 3f), Triple("frosted", g.frosted, 4.5f),
        )
        append(t.id).append(if (wantDark) " dark" else " light")
        for ((name, a, need) in rows) {
            val w = worst(a)
            append("  ").append(name).append(' ').append((a * 100 + 0.5f).toInt()).append("% ")
            append((w * 10).toInt() / 10f).append(if (w + 0.005f < need) " FAIL" else "")
        }
        append('\n')
    }
}
