package com.rovian.space

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpaceTest {
    private val white = 0xFFFFFFFF.toInt()
    private val red = 0xFFE0302A.toInt()

    @Test fun wordsFromNudeBecomeAnIdea() {
        assertEquals("a lighthouse in a storm", Nude.idea("  “a lighthouse   in a storm”  "))
        assertEquals("Look at this", Nude.idea("Look at this https://example.com/page?x=1"))
        assertEquals("", Nude.idea("https://example.com"))
        assertEquals("", Nude.idea(null))
        assertEquals(300, Nude.idea("a".repeat(500)).length)
    }

    @Test fun imagePromptPlacesIdeasAndStyle() {
        val p = Prompts.image(Request("a fox", listOf(Catalog.concept("crown")!!, Catalog.concept("beach")!!), Catalog.style("sketch")))
        assertTrue(p.contains("pencil sketch"))
        assertTrue(p.contains("Subject: a fox"))
        assertTrue(p.contains("The subject is wearing a small golden crown"))
        assertTrue(p.contains("Setting: on a sunny beach"))
        assertTrue(p.contains("No text"))
        assertFalse(p.contains("attached photo"))
    }

    @Test fun personAndCustomStyle() {
        val p = Prompts.image(Request("", emptyList(), Catalog.style("animation"), customStyle = "paper cut-out", withPerson = true))
        assertTrue(p.startsWith("Create one square image in paper cut-out."))
        assertTrue(p.contains("Subject: the person in the attached photo"))
        assertTrue(p.contains("keep their likeness"))
    }

    @Test fun emojiPromptAsksForAPlainBackground() {
        val p = Prompts.emoji(listOf("🦥", "💡"), "slow to get the joke")
        assertTrue(p.contains("🦥 💡"))
        assertTrue(p.contains("slow to get the joke"))
        assertTrue(p.contains("Plain pure white background"))
    }

    @Test fun backgroundBecomesClearSubjectStays() {
        val w = 12; val h = 12
        val px = IntArray(w * h) { white }
        for (y in 4 until 8) for (x in 4 until 8) px[y * w + x] = red
        Pixels.clearBackground(px, w, h)
        assertEquals(0, px[0] ushr 24)
        assertEquals(0, px[w * h - 1] ushr 24)
        assertEquals(255, px[5 * w + 5] ushr 24)
    }

    @Test fun whiteInsideTheSubjectIsKept() {
        // A red ring with a white middle: the middle isn't connected to the edge, so it stays (an emoji's eyes, say).
        val w = 15; val h = 15
        val px = IntArray(w * h) { white }
        for (y in 3 until 12) for (x in 3 until 12) {
            val ring = x == 3 || x == 11 || y == 3 || y == 11 || x == 4 || x == 10 || y == 4 || y == 10
            if (ring) px[y * w + x] = red
        }
        Pixels.clearBackground(px, w, h)
        assertEquals(0, px[0] ushr 24)
        assertEquals(255, px[7 * w + 7] ushr 24)
        assertEquals(255, px[3 * w + 7] ushr 24)
    }

    @Test fun everyConceptAndStyleHasWords() {
        assertTrue(Catalog.concepts.all { it.words.isNotBlank() && it.label.isNotBlank() })
        assertEquals(Catalog.concepts.size, Catalog.concepts.map { it.id }.toSet().size)
        assertEquals(Catalog.emoji.size, Catalog.emoji.toSet().size)
        assertTrue(Catalog.styles.size >= 3)
    }
}
