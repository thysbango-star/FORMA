package com.rovian.forma.glass

import androidx.compose.ui.unit.IntSize
import com.rovian.forma.perf.HyperTier
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BoxBlurTest {
    private val blue = 0xFF336699.toInt()

    @Test fun aFlatPictureStaysFlatEdgesIncluded() {
        val px = IntArray(20 * 10) { blue }
        BoxBlur.blur(px, 20, 10, radius = 3)
        assertTrue(px.all { it == blue })
    }

    @Test fun radiusZeroChangesNothing() {
        val px = IntArray(9) { it * 0x010101 or 0xFF000000.toInt() }
        val before = px.copyOf()
        BoxBlur.blur(px, 3, 3, radius = 0)
        assertTrue(px.contentEquals(before))
    }

    @Test fun aPointSpreadsAndKeepsItsLight() {
        val w = 41; val h = 41
        val px = IntArray(w * h) { 0xFF000000.toInt() }
        px[20 * w + 20] = 0xFFFFFFFF.toInt()
        BoxBlur.blur(px, w, h, radius = 2)
        val red = px.map { (it shr 16) and 0xFF }
        assertTrue(red[20 * w + 20] in 1..254, "the point is softened")
        assertTrue(red[20 * w + 23] > 0, "its light reaches its neighbours")
        assertTrue(abs(red.sum() - 255) <= 40, "light is kept (sum ${red.sum()})")
        assertTrue(px.all { it ushr 24 == 0xFF }, "opaque stays opaque")
    }

    @Test fun saturationLeavesGreyAloneAndLiftsColour() {
        val px = intArrayOf(0xFF808080.toInt(), 0xFFC06060.toInt())
        BoxBlur.saturate(px, 2, 1.8f)
        assertEquals(0xFF808080.toInt(), px[0])
        val r = (px[1] shr 16) and 0xFF; val g = (px[1] shr 8) and 0xFF
        assertTrue(r > 0xC0 && g < 0x60, "red gets redder")
    }
}

class GlassGeometryTest {
    @Test fun aWideWallpaperScrollsWithThePages() {
        val c = cover(2160, 1920, 1080, 2400, scroll = true)
        assertEquals(2700f, c.virtualWidth, 0.01f)
        assertEquals(2160f, c.w, 0.01f)
        assertEquals(0f, c.x, 0.01f)
    }

    @Test fun aTallWallpaperFillsTheWidthAndIsCentred() {
        val c = cover(1080, 3000, 1080, 2400, scroll = true)
        assertEquals(1080f, c.virtualWidth, 0.01f)
        assertEquals(300f, c.y, 0.01f)
        assertEquals(2400f, c.h, 0.01f)
    }

    @Test fun withoutScrollingItIsCroppedAroundTheCentre() {
        val c = cover(2160, 1920, 1080, 2400, scroll = false)
        assertEquals(864f, c.w, 0.01f)
        assertEquals(648f, c.x, 0.01f)
        assertEquals(1080f, c.virtualWidth, 0.01f)
    }

    @Test fun theFrostUnderAPanelFollowsThePages() {
        val screen = IntSize(1080, 2400)
        val first = sourceRectOf(338, 300, 2700f, screen, 0f, 0f, 1080f, 2400f, scroll = 0f)
        val last = sourceRectOf(338, 300, 2700f, screen, 0f, 0f, 1080f, 2400f, scroll = 1f)
        assertEquals(0f, first.left, 0.01f)
        assertEquals(135.2f, first.right, 0.05f)
        assertEquals(338f, last.right, 0.05f)
        assertEquals(300f, last.bottom, 0.01f)
    }

    @Test fun tiersFollowWhatAndroidAllows() {
        assertEquals(GlassTier.FROSTED, Glass.tierFor(canReadWallpaper = true, reduceTransparency = false))
        assertEquals(GlassTier.TINT, Glass.tierFor(canReadWallpaper = false, reduceTransparency = false))
        assertEquals(GlassTier.SOLID, Glass.tierFor(canReadWallpaper = true, reduceTransparency = true))
    }

    @Test fun weakerPhonesKeepASmallerBackdrop() {
        assertTrue(Glass.qualityFor(HyperTier.LEGACY).scale > Glass.qualityFor(HyperTier.PERFORMANCE).scale)
    }
}
