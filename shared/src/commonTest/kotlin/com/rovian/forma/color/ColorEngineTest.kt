package com.rovian.forma.color

import androidx.compose.ui.graphics.Color
import com.rovian.forma.glass.GlassStyle
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ColorEngineTest {
    private val seeds = ColorEngine.Accents + listOf(
        Color(0xFFFFD60A), Color(0xFF00C2FF), Color(0xFFFF2D95), Color(0xFF808080),
        Color(0xFF000000), Color(0xFFFFFFFF), Color(0xFFFF0000), Color(0xFF00FF00),
    )

    private fun hex(c: Color): String {
        fun h(v: Float) = (v * 255f + 0.5f).toInt().toString(16).padStart(2, '0')
        return "#" + h(c.red) + h(c.green) + h(c.blue)
    }

    private fun atLeast(min: Double, fg: Color, bg: Color, what: String) {
        val ratio = Ok.contrast(fg, bg)
        assertTrue(ratio >= min, "$what: ${hex(fg)} on ${hex(bg)} is ${(ratio * 100).toInt() / 100.0}:1, needs $min")
    }

    @Test fun everyTextRolePassesForEveryAccentInBothModes() {
        for (seed in seeds) for (dark in listOf(false, true)) {
            val t = ColorEngine.theme(seed, dark)
            val tag = "${hex(seed)} ${if (dark) "dark" else "light"}"
            for (page in listOf(t.background, t.surface)) {
                atLeast(4.5, t.ink, page, "$tag ink")
                atLeast(4.5, t.ink2, page, "$tag ink2")
                atLeast(4.5, t.accent, page, "$tag accent")
            }
            atLeast(4.5, t.onAccent, t.accentVivid, "$tag on accent")
            atLeast(4.5, t.onAccentContainer, t.accentContainer, "$tag on container")
        }
    }

    @Test fun everyButtonPassesAtRestAndPressed() {
        for (seed in seeds) for (dark in listOf(false, true)) {
            val t = ColorEngine.theme(seed, dark)
            for (kind in ButtonKind.entries) {
                val b = t.button(kind)
                val tag = "${hex(seed)} ${if (dark) "dark" else "light"} $kind"
                atLeast(4.5, b.content, Ok.over(b.container, t.background), "$tag rest")
                atLeast(4.5, b.pressedContent, Ok.over(b.pressedContainer, t.background), "$tag pressed")
                atLeast(3.0, b.disabledContent, Ok.over(b.disabledContainer, t.background), "$tag disabled")
                if (kind == ButtonKind.OUTLINE) atLeast(3.0, b.border, t.background, "$tag edge")
            }
        }
    }

    @Test fun rampsGetDarkerStepByStep() {
        for (seed in seeds) {
            val ramp = ColorEngine.ramp(seed)
            assertEquals(12, ramp.size)
            for (i in 0 until ramp.size - 1) {
                assertTrue(Ok.lab(ramp[i]).l > Ok.lab(ramp[i + 1]).l, "${hex(seed)} OKLab lightness step $i")
                assertTrue(Ok.luminance(ramp[i]) > Ok.luminance(ramp[i + 1]), "${hex(seed)} luminance step $i")
            }
        }
    }

    @Test fun electricBlueGivesTodaysRovianTokens() {
        val light = ColorEngine.theme()
        assertTrue(Ok.distance(light.background, Color(0xFFF2F1EF)) < 0.01, "background ${hex(light.background)}")
        assertTrue(Ok.distance(light.ink, Color(0xFF141312)) < 0.01, "ink ${hex(light.ink)}")
        assertTrue(Ok.distance(light.ink2, Color(0xFF6B6560)) < 0.01, "ink2 ${hex(light.ink2)}")
        assertTrue(Ok.distance(light.accentVivid, Color(0xFF1F6BFF)) < 0.005, "vivid ${hex(light.accentVivid)}")
        assertTrue(Ok.distance(light.accent, Color(0xFF1A5CE6)) < 0.04, "accent ${hex(light.accent)}")
        assertEquals(Color.White, light.onAccent)
        val dark = ColorEngine.theme(dark = true)
        assertTrue(Ok.distance(dark.background, Color(0xFF0D0C0B)) < 0.01, "dark background ${hex(dark.background)}")
        assertTrue(Ok.distance(dark.ink, Color(0xFFF5F2EF)) < 0.01, "dark ink ${hex(dark.ink)}")
        assertTrue(Ok.distance(dark.accent, Color(0xFF5C93FF)) < 0.02, "dark accent ${hex(dark.accent)}")
    }

    @Test fun darkThemesAreDarkAndLightThemesLight() {
        for (seed in seeds) {
            val d = ColorEngine.theme(seed, dark = true)
            assertTrue(Ok.luminance(d.background) < 0.02 && Ok.luminance(d.surface) < 0.05, "${hex(seed)} dark page")
            assertTrue(Ok.luminance(d.ink) > 0.8, "${hex(seed)} dark ink")
            assertTrue(Ok.luminance(d.accentContainer) < 0.1, "${hex(seed)} dark container")
            val l = ColorEngine.theme(seed, dark = false)
            assertTrue(Ok.luminance(l.background) > 0.8, "${hex(seed)} light page")
        }
    }

    @Test fun themesBlendSmoothly() {
        val a = ColorEngine.theme(ColorEngine.ElectricBlue)
        val b = ColorEngine.theme(Color(0xFFE06E1F), dark = true)
        val start = ColorEngine.lerp(a, b, 0f).all
        val end = ColorEngine.lerp(a, b, 1f).all
        a.all.zip(start).forEach { (x, y) -> assertTrue(Ok.distance(x, y) < 0.01) }
        b.all.zip(end).forEach { (x, y) -> assertTrue(Ok.distance(x, y) < 0.01) }
        val mid = ColorEngine.lerp(a, b, 0.5f)
        val la = Ok.lab(a.background).l; val lb = Ok.lab(b.background).l; val lm = Ok.lab(mid.background).l
        assertTrue(lm < la && lm > lb, "the background passes through the middle")
    }

    @Test fun electricBlueLiquidNeverTurnsPurple() {
        for (second in 0..24) {
            val stops = Liquid.stops(ColorEngine.ElectricBlue, seconds = second.toFloat(), count = 3)
            assertEquals(3, stops.size)
            assertEquals(0f, stops.first().position); assertEquals(1f, stops.last().position)
            for (i in 0 until stops.size - 1) assertTrue(stops[i].position < stops[i + 1].position)
            for (s in stops) {
                val h = Ok.lch(s.color).h
                assertTrue(h !in 275.0..335.0, "stop hue $h at $second s")
            }
        }
    }

    @Test fun liquidMoodsKeepTheirLightness() {
        for (seed in ColorEngine.Accents) {
            Liquid.stops(seed, mood = LiquidMood.SOFT, count = 4).forEach { assertTrue(Ok.lab(it.color).l > 0.8) }
            Liquid.stops(seed, mood = LiquidMood.DEEP, count = 2).forEach { assertTrue(Ok.lab(it.color).l < 0.45) }
        }
    }

    @Test fun accentGlassKeepsItsTransparency() {
        val g = GlassStyle.Light.withAccent(ColorEngine.ElectricBlue, 0.2f)
        assertEquals(GlassStyle.Light.top.alpha, g.top.alpha, 0.001f)
        assertEquals(GlassStyle.Light.bottom.alpha, g.bottom.alpha, 0.001f)
        assertTrue(Ok.lch(g.top).h in 230.0..290.0, "the tint leans blue")
        assertTrue(ColorEngine.theme(dark = true).glassStyle().dark)
    }
}
