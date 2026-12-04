package com.ivor.ivormusic.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The container transform both players share. Whether the container lands on
 * the collapsed bar and on the window, and whether it ever shows Home through
 * itself, is arithmetic - everything else about the animation needs a screen.
 */
class PlayerContainerTransformTest {

    private fun progressSteps(): List<Float> = (0..20).map { it / 20f }

    @Test
    fun `each layer is solid at its own end`() {
        assertEquals(1f, containerMiniAlpha(0f), 0.001f)
        assertEquals(0f, containerMiniAlpha(1f), 0.001f)
        assertEquals(0f, containerFullAlpha(0f), 0.001f)
        assertEquals(1f, containerFullAlpha(1f), 0.001f)
        assertEquals(1f, containerBackdropAlpha(0f), 0.001f)
        assertEquals(0f, containerBackdropAlpha(1f), 0.001f)
    }

    @Test
    fun `the expanded content is solid by the halfway point`() {
        assertEquals(1f, containerFullAlpha(0.5f), 0.001f)
    }

    @Test
    fun `the container never turns see-through before the content is solid`() {
        // Fading both together showed Home through the middle of the expansion.
        progressSteps().forEach { p ->
            if (containerBackdropAlpha(p) < 1f) {
                assertEquals("content at $p", 1f, containerFullAlpha(p), 0.001f)
            }
        }
    }

    @Test
    fun `the two layers overlap rather than leaving an empty card between them`() {
        progressSteps().forEach { p ->
            assertTrue("empty at $p", containerMiniAlpha(p) > 0f || containerFullAlpha(p) > 0f)
        }
    }
}
