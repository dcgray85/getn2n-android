package com.dcgray.getn2n

import com.dcgray.getn2n.tuner.TunerUiState
import com.dcgray.getn2n.tuner.TunerUiState.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TunerUiStateTest {

    @Test fun stateKindMapsToStatus() {
        assertEquals(Status.Listening, TunerUiState.status(0))
        assertEquals(Status.Hearing, TunerUiState.status(1))
        assertEquals(Status.Faded, TunerUiState.status(2))
    }

    @Test fun maskBitsAreStringIndices() {
        assertEquals(emptySet<Int>(), TunerUiState.strings(0, 6))
        assertEquals(setOf(0, 2, 5), TunerUiState.strings(0b100101, 6))
        // Bits past the tuning's strings are ignored.
        assertEquals(setOf(1), TunerUiState.strings(0b1000010, 6))
    }

    @Test fun hasNoteOnlyWhenHearingOrFaded() {
        val base = TunerUiState(tuningName = "Standard")
        assertTrue(base.copy(status = Status.Hearing).hasNote)
        assertTrue(base.copy(status = Status.Faded).hasNote)
        assertFalse(base.copy(status = Status.Listening).hasNote)
        assertFalse(base.copy(status = Status.Failed).hasNote)
    }

    @Test fun twelveStringHasPairs() {
        assertEquals(1, TunerUiState(tuningName = "Standard").stringsPerCourse)
        assertEquals(2, TunerUiState(tuningName = "Standard", twelveString = true).stringsPerCourse)
    }

    @Test fun twelveStringMasksUseAllTwelveBits() {
        assertEquals(setOf(8, 9), TunerUiState.strings(0b11 shl 8, 12))
        assertEquals((0 until 12).toSet(), TunerUiState.strings(0xFFF, 12))
    }
}
