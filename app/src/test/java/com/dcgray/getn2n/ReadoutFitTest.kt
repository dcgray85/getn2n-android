package com.dcgray.getn2n

import com.dcgray.getn2n.ui.ReadoutFit
import com.dcgray.getn2n.ui.readoutFit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadoutFitTest {
    /** 76 fixed, 284 shrinkable and four gaps of 24: 456 at full size. */
    private fun fit(available: Int) =
        readoutFit(available, fixed = 76, shrinkable = 284, gap = 24, minGap = 8, songRoom = 28)

    @Test fun centredAtFullSizeWhenItFits() {
        assertEquals(ReadoutFit(top = 72, gap = 24, scale = 1f, cramped = false), fit(600))
        assertEquals(ReadoutFit(top = 0, gap = 24, scale = 1f, cramped = false), fit(456))
    }

    @Test fun gapsCloseUpFirst() {
        assertEquals(ReadoutFit(top = 28, gap = 13, scale = 1f, cramped = true), fit(440))
    }

    @Test fun thenTheNoteAndDialShrink() {
        val fit = fit(336)
        assertEquals(8, fit.gap)
        assertEquals(200f / 284f, fit.scale, 0.001f)
    }

    @Test fun neverTallerThanTheSpace() {
        for (available in 136..600) {
            val fit = fit(available)
            val height = fit.top + 76 + 284 * fit.scale + 4 * fit.gap
            assertTrue("$available: $height", height <= available + 0.01f)
        }
    }

    @Test fun noSpaceAtAll() {
        assertEquals(0f, fit(0).scale)
    }
}
