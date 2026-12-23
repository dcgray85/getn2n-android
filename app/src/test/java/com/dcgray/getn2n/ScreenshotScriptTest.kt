package com.dcgray.getn2n

import com.dcgray.getn2n.audio.ScriptedInput
import com.dcgray.getn2n.audio.ScriptedInput.Step
import com.dcgray.getn2n.ui.centsText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ScreenshotScriptTest {

    @Test fun parsesNotesCentsAndRests() {
        assertEquals(
            listOf(Step(40), Step(45, -18.0), Step(null)),
            ScriptedInput.parse("40, 45:-18, -"),
        )
    }

    @Test fun skipsWhatIsntAStep() {
        assertEquals(listOf(Step(50, 0.0)), ScriptedInput.parse("x,50:oops"))
        assertNull(ScriptedInput.parse("nothing"))
    }

    @Test fun silenceIsSilent() {
        val buffer = FloatArray(480) { 1f }
        ScriptedInput(listOf(Step(null, seconds = 1.0))).read(buffer)
        assertEquals(0f, buffer.maxOf { kotlin.math.abs(it) })
    }

    @Test fun centsTextNeverShowsMinusZero() {
        assertEquals("0 cents", centsText(-0.3))
        assertEquals("0 cents", centsText(0.4))
        assertEquals("+12 cents", centsText(11.6))
        assertEquals("-18 cents", centsText(-18.2))
    }

    @Test fun twelveStringOnlyWithAScript() {
        val withScript = mapOf("screenshot" to "59:0", "twelveString" to "true")
        assertEquals(true, ScreenshotMode.twelveString(withScript::get))
        assertNull(ScreenshotMode.twelveString(mapOf("screenshot" to "59:0", "twelveString" to "yes")::get))
        assertNull(ScreenshotMode.twelveString(mapOf("twelveString" to "true")::get))
    }
}
