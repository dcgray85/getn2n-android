package com.dcgray.getn2n

import com.dcgray.getn2n.audio.ChimeCue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ChimeCueTest {
    private val text = "E on the sixth string is now in tune."

    @Test fun noSoundNoPause() {
        assertEquals(0, ChimeCue.pauseMillis(text, chimes = false, speaks = false))
    }

    @Test fun aChimeAloneIsShort() {
        assertEquals(750, ChimeCue.pauseMillis(text, chimes = true, speaks = false))
    }

    @Test fun speechPausesForItsLength() {
        val short = ChimeCue.pauseMillis(text, chimes = false, speaks = true)
        val long = ChimeCue.pauseMillis("$text All strings are in tune.", chimes = false, speaks = true)
        assertTrue(short in 3_000..4_000)
        assertTrue(long > short)
        assertEquals(short + 350, ChimeCue.pauseMillis(text, chimes = true, speaks = true))
    }
}
